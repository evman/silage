package dev.silage.app.browse

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.silage.app.ui.Silage
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import dev.silage.app.nav.rememberEntry
import dev.silage.app.ui.rememberInitialFocus
import org.koin.core.Koin
import org.siloserver.silo.model.catalog.CatalogResponse
import org.siloserver.silo.network.ApiResult
import org.siloserver.silo.network.apiv2.CatalogContinuationV2
import org.siloserver.silo.network.map
import org.siloserver.silo.repository.CatalogRepository
import org.siloserver.silo.repository.SectionRepository

suspend fun ApiResult<CatalogResponse>.toPage(): ApiResult<Page<CatalogContinuationV2>> =
    map { r -> Page(r.items.map { it.toCard() }, r.hasMore, r.continuation) }

/** A library: Browse (poster grid with sort) or Collections. */
@Composable
fun LibraryScreen(koin: Koin, libraryId: Int, name: String, onOpen: (CardModel) -> Unit, onOpenCollection: (String, String) -> Unit,
    onShuffle: (contentId: String, shuffleId: String) -> Unit = { _, _ -> }) {
    val shuffle = dev.silage.app.playback.rememberShuffleStart(koin, org.siloserver.silo.model.shuffle.ShuffleScopeKind.LIBRARY, libraryId.toString(), onShuffle)
    // Saved with this visit's back-stack entry, so Back from a detail page returns here intact.
    var tab by rememberSaveable { mutableStateOf(0) }
    // Sort and filters, kept with this visit so Back from a title returns to the same results;
    // a new visit opens with this library's last choices on this device.
    val viewPrefs = remember { LibraryViewPrefs(koin.get()) }
    val filtersFlow = rememberEntry("library:$libraryId:filters") { kotlinx.coroutines.flow.MutableStateFlow(viewPrefs.initial(libraryId)) }
    val filters by filtersFlow.collectAsState()
    val setFilters: (LibraryFilters) -> Unit = { filtersFlow.value = it; viewPrefs.save(libraryId, it) }
    var panelOpen by rememberSaveable { mutableStateOf(false) }
    var vocabulary by remember(libraryId) { mutableStateOf<org.siloserver.silo.model.catalog.CatalogFiltersResponse?>(null) }
    var lastFocused by rememberSaveable { mutableStateOf<String?>(null) }
    var focused by remember(libraryId) { mutableStateOf<CardModel?>(null) }
    val scope = rememberCoroutineScope()
    val catalog = remember { koin.get<CatalogRepository>() }
    val sections = remember { koin.get<SectionRepository>() }

    LaunchedEffect(libraryId) {
        (catalog.getFilters(libraryId = libraryId, includeTechnical = true) as? ApiResult.Success)?.let { vocabulary = it.data }
    }
    // Sorted by title, the A–Z bar jumps: the list then starts at that letter, until cleared.
    val byTitle = tab == 0 && filters.sort == LibrarySortField.Title
    var letters by remember(libraryId) { mutableStateOf(emptyList<org.siloserver.silo.network.apiv2.CatalogLetterV2>()) }
    var jumpLetter by rememberSaveable { mutableStateOf<String?>(null) }
    var jumpPosition by rememberSaveable { mutableStateOf(0) }
    var jumpFilters by rememberSaveable { mutableStateOf("") }
    val jump = jumpLetter?.takeIf { byTitle && jumpFilters == filters.key }
    LaunchedEffect(libraryId, byTitle, filters.key) {
        letters = emptyList()
        if (byTitle) (catalog.letters(libraryId, filters.groups(), filters.match.takeIf { filters.activeCount > 0 }, filters.state.order) as? ApiResult.Success)?.let { letters = it.data }
    }
    val pager = rememberEntry("library:$libraryId:$tab:${if (tab == 0) filters.key else ""}:${jump.orEmpty()}") {
        if (tab == 0) {
            val f = filters
            val seek = jumpPosition.takeIf { jump != null }
            LibraryPager<CatalogContinuationV2> { c ->
                catalog.browse(libraryId = libraryId, sort = f.state.sort, order = f.state.order, continuation = c, limit = 60,
                    queryGroups = f.groups(), match = f.match.takeIf { f.activeCount > 0 }, seek = seek).toPage()
            }
        } else {
            LibraryPager<Unit> {
                sections.getLibraryCollections(libraryId).map { list ->
                    Page(list.map { c ->
                        CardModel(c.id, c.name, c.itemCount?.let { "$it items" }, c.posterUrl, c.posterThumbhash, false, null, false,
                            null, null, null, null, "", c.id)
                    }, hasMore = false, next = null)
                }
            }
        }
    }
    val state by pager.state.collectAsState()
    LaunchedEffect(pager) { if (pager.state.value.items.isEmpty()) pager.loadMore() }
    // Initial focus once per visit: changing tab or sort keeps focus on the pill.
    val first = rememberInitialFocus(state.items.isNotEmpty())

    Box(Modifier.fillMaxSize()) {
        PageBackdrop(focused)
        // Each tab/sort keeps its own scroll position.
        key(tab, filters.state.sort, jump) { PosterGrid(
            state,
            onLoadMore = { scope.launch { pager.loadMore() } },
            onRetry = { scope.launch { pager.retry() } },
            onOpen = { if (tab == 0) onOpen(it) else onOpenCollection(it.id, it.title) },
            onFocus = { focused = it; lastFocused = it.id },
            emptyText = if (tab == 1) "No collections in this library" else if (filters.activeCount > 0) "Nothing matches these filters" else "Nothing here yet",
            firstFocus = first,
            restoreId = lastFocused,
            header = {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(top = 56.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        Text(name, color = Silage.Text, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Pill("Browse", selected = tab == 0) { tab = 0 }
                            Pill("Collections", selected = tab == 1) { tab = 1 }
                            if (tab == 0) {
                                Spacer(Modifier.width(18.dp))
                                SortControls(filters, setFilters)
                                Pill(if (filters.activeCount > 0) "Filters · ${filters.activeCount}" else "Filters", selected = panelOpen || filters.activeCount > 0) { panelOpen = !panelOpen }
                                shuffle?.let { start -> Pill("Shuffle", onClick = start) }
                                jump?.let { letter -> Pill("From $letter · Show all", selected = true) { jumpLetter = null } }
                            }
                        }
                        if (tab == 0 && panelOpen) FilterPanel(filters, vocabulary, setFilters)
                    }
                }
            },
        ) }
        if (byTitle && letters.isNotEmpty()) LetterBar(letters, jump, Modifier.align(Alignment.CenterEnd).padding(end = 18.dp, top = 16.dp, bottom = 16.dp)) { entry ->
            jumpPosition = entry.position
            jumpFilters = filters.key
            jumpLetter = entry.letter
            lastFocused = null
        }
    }
}

/** One collection's items as a poster grid. */
@Composable
fun CollectionScreen(koin: Koin, collectionId: String, name: String, onOpen: (CardModel) -> Unit,
    onShuffle: (contentId: String, shuffleId: String) -> Unit = { _, _ -> },
    /** A profile's own collection (catalog source `user_collection`) rather than a library's. */
    personal: Boolean = false, libraryId: Int? = null) {
    val shuffle = dev.silage.app.playback.rememberShuffleStart(koin,
        if (personal) org.siloserver.silo.model.shuffle.ShuffleScopeKind.USER_COLLECTION else org.siloserver.silo.model.shuffle.ShuffleScopeKind.LIBRARY_COLLECTION,
        collectionId, onShuffle)
    val sections = remember { koin.get<SectionRepository>() }
    val pager = rememberEntry("collection:$collectionId:$personal:$libraryId") {
        LibraryPager<CatalogContinuationV2> { c ->
            sections.getLibraryCollectionItems(collectionId, continuation = c, limit = 60, libraryId = libraryId,
                source = collectionSource(personal)).toPage()
        }
    }
    CatalogGrid(name, pager, onOpen, shuffle = shuffle)
}

@Composable
fun StudioNetworkScreen(koin: Koin, name: String, facet: org.siloserver.silo.catalog.filter.CatalogFacet, onOpen: (CardModel) -> Unit) {
    val catalog = remember { koin.get<CatalogRepository>() }
    val pager = rememberEntry("studio-network:$facet:$name") {
        val groups = LibraryFilters().toggle(facet, name).groups()
        LibraryPager<CatalogContinuationV2> { c ->
            catalog.browse(mediaType = "video", sort = "title", order = "asc", continuation = c, limit = 60,
                queryGroups = groups, match = "all").toPage()
        }
    }
    CatalogGrid(name, pager, onOpen, emptyText = "No matching titles in your libraries")
}

@Composable
private fun CatalogGrid(name: String, pager: LibraryPager<CatalogContinuationV2>, onOpen: (CardModel) -> Unit,
    emptyText: String = "Nothing here yet", shuffle: (() -> Unit)? = null) {
    val scope = rememberCoroutineScope()
    var focused by remember { mutableStateOf<CardModel?>(null) }
    var lastFocused by rememberSaveable { mutableStateOf<String?>(null) }
    val state by pager.state.collectAsState()
    LaunchedEffect(pager) { if (pager.state.value.items.isEmpty()) pager.loadMore() }
    val first = rememberInitialFocus(state.items.isNotEmpty())
    Box(Modifier.fillMaxSize()) {
        PageBackdrop(focused)
        PosterGrid(state, { scope.launch { pager.loadMore() } }, { scope.launch { pager.retry() } }, onOpen, { focused = it; lastFocused = it.id },
            firstFocus = first, restoreId = lastFocused, emptyText = emptyText, header = {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 56.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    Text(name, color = Silage.Text, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                    shuffle?.let { start -> Pill("Shuffle", onClick = start) }
                }
            }
        })
    }
}

/** The catalog source for a collection's items: a profile's own collections live under `user_collection`. */
internal fun collectionSource(personal: Boolean) = if (personal) "user_collection" else "library_collection"
