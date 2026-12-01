package dev.silage.app.nav

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface Route {
    data object Connect : Route
    data object SignIn : Route
    data object Profiles : Route
    data object Home : Route
    data object Search : Route
    data object Watchlist : Route
    data object Favorites : Route
    data object History : Route
    data object ForYou : Route
    data object Calendar : Route
    data object Notifications : Route
    data object Requests : Route
    /** The Watch Party hub; [host]: a title to host a party with straight away; [invite]: a clicked invitation to offer. */
    data class WatchParty(val host: org.siloserver.silo.viewmodel.WatchPartyItem? = null,
        val invite: org.siloserver.silo.watchtogether.WatchPartyInvite? = null) : Route
    data class PartyLobby(val roomId: String) : Route
    data object Downloads : Route
    data object TastePicker : Route
    data object ManageProfiles : Route
    data object Collections : Route
    data object Settings : Route
    data class Library(val id: Int, val name: String) : Route
    /** [personal]: one of the profile's own collections (sidebar), rather than a library's. */
    data class Collection(val id: String, val name: String, val personal: Boolean = false, val libraryId: Int? = null) : Route
    data class StudioNetwork(val name: String, val facet: org.siloserver.silo.catalog.filter.CatalogFacet) : Route
    /** A Home or library row's full page ("Explore all"). */
    data class Section(val id: String, val title: String, val libraryId: Int? = null) : Route
    data class Person(val id: Long, val name: String) : Route
    /** [season] and [episode]: open a show's page on that season, at that episode (from "Go to show"). */
    data class Detail(val contentId: String, val season: Int? = null, val episode: String? = null, val libraryId: Int? = null) : Route
    data class RequestDetail(val mediaType: String, val tmdbId: Int) : Route
    /** A Discover row's See all page on Requests. */
    data class RequestRow(val key: String, val title: String) : Route
    /** [trailer]: a provider trailer (YouTube) played in the same player, rather than a title from the server. */
    data class Playing(val contentId: String, val fromStart: Boolean = false, val fileId: Int? = null, val shuffleId: String? = null,
        val trailer: Trailer? = null,
        /** A Watch Party's room: it decides what plays, and [contentId] only names the page. */
        val partyRoom: String? = null,
        /** A finished download's id: plays from this PC, with no server. */
        val offlineId: String? = null) : Route
}

/** A trailer to play: the page mpv's YouTube support opens, and its name for the player. */
data class Trailer(val url: String, val title: String)

private val authRoutes = setOf(Route.Connect, Route.SignIn, Route.Profiles)

/**
 * One visit to a page on the back stack. It holds what the page keeps while
 * you are elsewhere — loaded pages, view models, a coroutine scope — and
 * releases it all when the entry leaves the stack.
 */
class NavEntry internal constructor(val route: Route, val id: Long) {
    private val values = LinkedHashMap<String, Any>()
    private var scopeOrNull: kotlinx.coroutines.CoroutineScope? = null
    val viewModels = androidx.lifecycle.ViewModelStore()

    /** Work that should outlive recompositions but end with the entry. */
    val scope: kotlinx.coroutines.CoroutineScope
        @Synchronized get() = scopeOrNull ?: kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default,
        ).also { scopeOrNull = it }

    @Suppress("UNCHECKED_CAST")
    @Synchronized
    fun <T : Any> getOrPut(key: String, create: () -> T): T = values.getOrPut(key, create) as T

    @Synchronized
    internal fun close() {
        values.values.forEach { (it as? AutoCloseable)?.let { c -> runCatching { c.close() } } }
        values.clear()
        viewModels.clear()
        scopeOrNull?.coroutineContext?.get(kotlinx.coroutines.Job)?.cancel()
        scopeOrNull = null
    }
}

class AppNavigator(start: Route) {
    private var nextId = 0L
    private val stack = ArrayDeque(listOf(NavEntry(start, nextId++)))
    private val _entry = MutableStateFlow(stack.last())
    val entry: StateFlow<NavEntry> = _entry.asStateFlow()
    private val _route = MutableStateFlow(start)
    val route: StateFlow<Route> = _route.asStateFlow()

    /** Ids of the entries still on the stack (their saved UI state must be kept). */
    val liveIds: Set<Long> get() = stack.mapTo(HashSet()) { it.id }

    private fun publish() { _entry.value = stack.last(); _route.value = stack.last().route }

    fun go(route: Route) {
        if (stack.last().route == route) return
        stack.addLast(NavEntry(route, nextId++)); publish()
    }

    /** Explicit history reset (authentication/profile transitions); non-Home browse roots keep Home beneath them. */
    fun root(route: Route) {
        stack.forEach { it.close() }
        stack.clear()
        if (route != Route.Home && route !in authRoutes) stack.addLast(NavEntry(Route.Home, nextId++))
        stack.addLast(NavEntry(route, nextId++))
        publish()
    }

    /** Swaps the current page for [route] (e.g. the player moving on to the next episode), so Back skips it. */
    fun replace(route: Route) {
        if (stack.last().route == route) return
        stack.removeLast().close()
        stack.addLast(NavEntry(route, nextId++))
        publish()
    }

    fun back(): Boolean {
        if (stack.size <= 1) return false
        stack.removeLast().close()
        publish()
        return true
    }
}
