package dev.silage.app.playback

import dev.silage.player.PlayerEvent
import dev.silage.player.PlayerState
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.siloserver.silo.network.ApiResult
import org.siloserver.silo.playback.ADMIN_ENDED_PLAYBACK_NOTICE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerPlaybackEndTest {
    private val ready = LaunchResult.Ready("sess-1", "http://nas/x", emptyMap(), null)
    private fun gone(code: String) = ApiResult.Error(410, code, "Gone")

    @Test fun readsTheServersReasonsForEndingASession() {
        assertEquals(PAUSED_TIMEOUT_NOTICE, serverEndNotice(gone("playback_session_paused_timeout")))
        assertEquals(ADMIN_ENDED_PLAYBACK_NOTICE, serverEndNotice(gone("playback_session_ended")))
        assertNull(serverEndNotice(gone("something_else")))
        assertNull(serverEndNotice(ApiResult.Error(404, "playback_session_ended", "x")))
        assertNull(serverEndNotice(ApiResult.Success(Unit)))
        assertNull(serverEndNotice(Unit))
    }

    @Test fun pausedTooLongLeavesThePlayerAndStillStopsTheSession() = runTest {
        val player = FakePlayer()
        val stops = mutableListOf<String>()
        val controller = PlaybackController(player, { _, _, _ -> gone("playback_session_paused_timeout") }, { stops += it }, intervalMs = 10_000)
        val run = async { controller.run(ready) }
        runCurrent()
        player.state.value = PlayerState(positionSeconds = 600.0, loaded = true, paused = true)
        advanceTimeBy(10_001)
        assertEquals(PlayerEvent.Shutdown, run.await())
        assertEquals(PAUSED_TIMEOUT_NOTICE, controller.serverEndedNotice)
        assertTrue(player.stopped)
        assertEquals(listOf("sess-1"), stops)
    }
}
