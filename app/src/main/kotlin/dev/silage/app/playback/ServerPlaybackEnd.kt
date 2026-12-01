package dev.silage.app.playback

import org.siloserver.silo.network.ApiResult
import org.siloserver.silo.playback.ADMIN_ENDED_PLAYBACK_NOTICE

/** What the player says when the server ended a session that stayed paused past its limit (default 15 minutes). */
const val PAUSED_TIMEOUT_NOTICE = "Playback stopped because it was paused for too long."

/**
 * The notice to leave the player with when a progress report shows the server ended the session for
 * good, or null when it didn't. Silo answers 410 `playback_session_paused_timeout` to a start that
 * advertised `paused_timeout_v1` (Silage's do), and 410 `playback_session_ended` after an
 * administrator's stop. Carrying on would only report into a session that's gone.
 */
internal fun serverEndNotice(result: Any?): String? {
    val error = (result as? ApiResult.Error)?.takeIf { it.code == 410 } ?: return null
    return when (error.error) {
        "playback_session_paused_timeout" -> PAUSED_TIMEOUT_NOTICE
        "playback_session_ended" -> ADMIN_ENDED_PLAYBACK_NOTICE
        else -> null
    }
}
