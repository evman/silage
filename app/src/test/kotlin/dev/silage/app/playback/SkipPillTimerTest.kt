package dev.silage.app.playback

import dev.silage.app.playback.hud.SkipPillTimer
import dev.silage.app.playback.hud.SkipPrompt
import org.siloserver.silo.model.catalog.FileVersion
import org.siloserver.silo.model.catalog.MarkerSegment
import org.siloserver.silo.model.catalog.TimeRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SkipPillTimerTest {
    private val credits = SkipPrompt("Skip Credits", 3000.0, SkipPrompt.Kind.Credits)

    @Test fun showsForTenSecondsThenOnlyWithTheControls() {
        val t = SkipPillTimer()
        assertEquals(1f, t.update(credits, 0, paused = false, controlsUp = false)?.countdown)
        assertEquals(0.5f, t.update(credits, 5_000, paused = false, controlsUp = false)?.countdown)
        assertTrue(t.timedShowing)
        assertNull(t.update(credits, 10_001, paused = false, controlsUp = false))
        assertFalse(t.timedShowing)
        // Back with the controls: the same button, untimed.
        assertEquals(SkipPillTimer.Shown(credits, null), t.update(credits, 11_000, paused = false, controlsUp = true))
    }

    @Test fun aPauseFreezesTheTimer() {
        val t = SkipPillTimer()
        t.update(credits, 0, paused = false, controlsUp = false)
        t.update(credits, 4_000, paused = false, controlsUp = false)
        assertEquals(0.6f, t.update(credits, 60_000, paused = true, controlsUp = false)?.countdown)
    }

    @Test fun backDismissesAndLeavingTheMarkerOffersItAgain() {
        val t = SkipPillTimer()
        t.update(credits, 0, paused = false, controlsUp = false)
        t.dismiss()
        assertNull(t.update(credits, 100, paused = false, controlsUp = false))
        t.update(null, 200, paused = false, controlsUp = false)
        assertEquals(1f, t.update(credits, 300, paused = false, controlsUp = false)?.countdown)
    }

    @Test fun nextEpisodeKeepsTheCreditsTimer() {
        val t = SkipPillTimer()
        t.update(credits, 0, paused = false, controlsUp = false)
        val next = SkipPrompt("Next Episode", 3000.0, SkipPrompt.Kind.NextEpisode)
        assertEquals(0.7f, t.update(next, 3_000, paused = false, controlsUp = false)?.countdown)
    }

    @Test fun theSeekBarMarksEveryOccurrence() {
        val version = FileVersion(fileId = 1, markerSegments = listOf(
            MarkerSegment("intro", 30.0, 90.0), MarkerSegment("credits", 1500.0, 1560.0), MarkerSegment("credits", 2900.0, 3000.0)))
        assertEquals(listOf(TimeRange(30.0, 90.0), TimeRange(1500.0, 1560.0), TimeRange(2900.0, 3000.0)), seekBarMarkers(version))
        assertEquals(listOf(TimeRange(30.0, 90.0)), seekBarMarkers(FileVersion(fileId = 2, intro = TimeRange(30.0, 90.0))))
    }
}
