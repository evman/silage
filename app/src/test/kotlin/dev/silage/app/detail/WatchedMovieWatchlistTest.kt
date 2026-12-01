package dev.silage.app.detail

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WatchedMovieWatchlistTest {
    @Test fun onlyMoviesLeaveTheWatchlistAndOnlyWhenTurnedOn() {
        assertTrue(removesFromWatchlist("movie", enabled = true))
        assertFalse(removesFromWatchlist("movie", enabled = false))
        assertFalse(removesFromWatchlist("series", enabled = true))
        assertFalse(removesFromWatchlist("episode", enabled = true))
        assertFalse(removesFromWatchlist(null, enabled = true))
    }

    @Test fun reachingTheEndOrTheCreditsCountsAsWatched() {
        assertTrue(watchedThrough(10.0, 6000.0, completed = true, creditsStart = null))
        assertTrue(watchedThrough(5600.0, 6000.0, completed = false, creditsStart = 5500.0))
        assertFalse(watchedThrough(5400.0, 6000.0, completed = false, creditsStart = 5500.0))
    }

    @Test fun withoutACreditsMarkerNinetyPercentCounts() {
        assertTrue(watchedThrough(5400.0, 6000.0, completed = false, creditsStart = null))
        assertFalse(watchedThrough(3000.0, 6000.0, completed = false, creditsStart = null))
        assertFalse(watchedThrough(3000.0, null, completed = false, creditsStart = null))
    }
}
