package dev.silage.app.home

import dev.silage.app.browse.captionShown
import dev.silage.app.shell.groupLibraries
import dev.silage.app.ui.UiPrefs
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeTidyTest {
    @Test fun postersShowTheirTitleOnlyWhileSelectedUnlessAskedForAlways() {
        assertFalse(captionShown(landscape = false, always = false, active = false))
        assertTrue(captionShown(landscape = false, always = false, active = true))
        assertTrue(captionShown(landscape = false, always = true, active = false))
    }

    @Test fun wideCardsAlwaysShowWhichEpisodeTheyAre() {
        assertTrue(captionShown(landscape = true, always = false, active = false))
    }

    @Test fun moreThanThreeLibrariesFoldUnderOneEntry() {
        assertFalse(groupLibraries(0))
        assertFalse(groupLibraries(3))
        assertTrue(groupLibraries(4))
    }

    @Test fun aFocusedRowScrollsToTheTopWithItsTitleShowing() {
        val spec = RowTopBringIntoView(leadPx = 72f)
        // A card 500 px down the rows area: scroll so it sits 72 px from the top, leaving room for the title.
        assertEquals(428f, spec.calculateScrollDistance(offset = 500f, size = 300f, containerSize = 700f))
        // The row above, already at the top: back up to show its title.
        assertEquals(-72f, spec.calculateScrollDistance(offset = 0f, size = 300f, containerSize = 700f))
        // Already in place: no scroll.
        assertEquals(0f, spec.calculateScrollDistance(offset = 72f, size = 300f, containerSize = 700f))
    }

    @Test fun posterTitlesDefaultToTheSelectedPosterAndAreRemembered() {
        val f = Files.createTempDirectory("prefs").resolve("ui.json")
        assertFalse(UiPrefs(f).posterTitlesAlways)
        UiPrefs(f).posterTitlesAlways = true
        assertTrue(UiPrefs(f).posterTitlesAlways)
    }
}
