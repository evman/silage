package dev.silage.app.playback

import dev.silage.player.MpvPlayer
import dev.silage.player.EndReason
import dev.silage.player.PlayerEvent
import dev.silage.player.PlayerState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FinalPlaybackProgress(val position: Double, val paused: Boolean, val duration: Double?, val completed: Boolean)

/** The parts of MpvPlayer the controller needs (fakeable in tests). */
interface PlayerPort {
    val state: StateFlow<PlayerState>
    val events: Flow<PlayerEvent>
    fun load(url: String, headers: Map<String, String>, startSeconds: Double?)
    fun stop()
}

fun MpvPlayer.asPort(): PlayerPort = object : PlayerPort {
    override val state = this@asPort.state
    override val events = this@asPort.events
    override fun load(url: String, headers: Map<String, String>, startSeconds: Double?) = this@asPort.load(url, headers, startSeconds)
    override fun stop() = this@asPort.stop()
}

/**
 * Runs one playback session: loads the stream, reports progress on an
 * interval and on every pause/resume, and always stops the server session
 * when playback ends, mpv shuts down, or the caller cancels.
 */
class PlaybackController(
    private val player: PlayerPort,
    /** Reports progress; its result is checked for the server ending the session ([serverEndNotice]). */
    private val progress: suspend (sessionId: String, position: Double, paused: Boolean) -> Any?,
    private val stop: suspend (sessionId: String) -> Unit,
    private val intervalMs: Long = 10_000,
    private val finish: suspend (sessionId: String, final: FinalPlaybackProgress?) -> Unit = { sessionId, _ -> stop(sessionId) },
    private val observeState: ((PlayerState) -> Unit)? = null,
) {
    /** Set when the server ended the session for good (paused too long, or an administrator's stop): what to tell the viewer. */
    @Volatile var serverEndedNotice: String? = null
        private set

    /** Returns the event that ended playback: [PlayerEvent.Ended] or [PlayerEvent.Shutdown] (also when the server ended it). */
    suspend fun run(ready: LaunchResult.Ready, onEnded: suspend (PlayerEvent) -> Unit = {}): PlayerEvent {
        var final: FinalPlaybackProgress? = null
        var ended: PlayerEvent? = null
        try {
            return coroutineScope {
                // Subscribe before load: a stream that fails instantly emits
                // Ended during load(), and a later subscriber would miss it.
                val finished = async(start = CoroutineStart.UNDISPATCHED) {
                    player.events.first { it is PlayerEvent.Ended || it is PlayerEvent.Shutdown }
                }
                val serverEnd = CompletableDeferred<String>()
                suspend fun report(s: PlayerState) {
                    val result = progress(ready.sessionId, ready.sourcePositionSeconds(s.positionSeconds), s.paused)
                    serverEndNotice(result)?.let { serverEnd.complete(it) }
                }
                player.load(ready.url, ready.headers, ready.startSeconds)
                val observations = observeState?.let { observe -> launch { player.state.collect { observe(it) } } }
                val ticker = launch {
                    while (true) {
                        delay(intervalMs)
                        val s = player.state.value
                        if (s.loaded) report(s)
                    }
                }
                val pauses = launch {
                    player.state.distinctUntilChangedBy { it.paused }.drop(1).collect { s ->
                        if (s.loaded) report(s)
                    }
                }
                val end = select {
                    finished.onAwait { it }
                    serverEnd.onAwait { notice -> serverEndedNotice = notice; finished.cancel(); PlayerEvent.Shutdown }
                }
                ended = end
                final = finalProgress(ready, player.state.value, end)
                ticker.cancel(); pauses.cancel(); observations?.cancel()
                onEnded(end)
                end
            }
        } finally {
            withContext(NonCancellable) {
                if (ended == null) final = finalProgress(ready, player.state.value, null)
                player.stop()
                runCatching { finish(ready.sessionId, final) }
            }
        }
    }
}

private fun finalProgress(ready: LaunchResult.Ready, state: PlayerState, end: PlayerEvent?): FinalPlaybackProgress? {
    val reason = (end as? PlayerEvent.Ended)?.reason
    if (reason == EndReason.ERROR || (!state.loaded && state.positionSeconds <= 0 && state.durationSeconds <= 0)) return null
    val duration = ready.sourceDurationSeconds ?: state.durationSeconds.takeIf { it.isFinite() && it > 0 }?.let(ready::sourcePositionSeconds)
    val position = if (reason == EndReason.EOF && duration != null) duration else ready.sourcePositionSeconds(state.positionSeconds)
    return position.takeIf { it.isFinite() && it >= 0 }?.let { FinalPlaybackProgress(it, state.paused, duration, reason == EndReason.EOF) }
}
