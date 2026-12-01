package dev.silage.app.home

import org.siloserver.silo.model.section.cappedForRow
import org.siloserver.silo.model.section.offersExploreAll
import org.siloserver.silo.common.i18n.text
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.silage.app.browse.hidesImage
import dev.silage.app.browse.hidesOverview
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.silage.app.browse.CardModel
import dev.silage.app.browse.CardRow
import dev.silage.app.browse.isProgressRow
import dev.silage.app.browse.toCard
import dev.silage.app.ui.Artwork
import dev.silage.app.nav.rememberEntryViewModel
import dev.silage.app.ui.Silage
import dev.silage.app.ui.rememberInitialFocus
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.core.Koin
import org.siloserver.silo.viewmodel.HomeViewModel

/** Home: a marquee for the focused card over the server's rows. */
@Composable
fun HomeScreen(koin: Koin, onOpen: (CardModel) -> Unit, onPlay: (CardModel) -> Unit,
    /** Opens a row's full page ("Explore all"). */
    onExploreAll: (sectionId: String, title: String) -> Unit = { _, _ -> },
    /** Opens a card from a row of collections. */
    onCollection: (org.siloserver.silo.model.section.SectionCollectionCard) -> Unit = {}) {
    // Owned by this visit's back-stack entry (cleared when it's popped); it loads on creation.
    val vm = rememberEntryViewModel { koin.get<HomeViewModel>() }
    val state by vm.uiState.collectAsState()
    val playback = remember { koin.get<org.siloserver.silo.repository.PlaybackRepository>() }
    val downloads = remember { koin.get<dev.silage.app.downloads.DesktopDownloads>() }
    val finalized by playback.finalizedProgress.collectAsState()
    val synced by downloads.syncedProgress.collectAsState()
    var lastFinalized by rememberSaveable { mutableLongStateOf(finalized) }
    var lastSynced by rememberSaveable { mutableLongStateOf(synced) }
    LaunchedEffect(finalized, synced) {
        if (finalized != lastFinalized || synced != lastSynced) {
            lastFinalized = finalized
            lastSynced = synced
            vm.refreshFromRealtime()
        }
    }
    // Home's right-click menu can also remove a card from Continue Watching / Next Up.
    val base = dev.silage.app.browse.LocalCardMenu.current
    val sections = remember { koin.get<org.siloserver.silo.repository.SectionRepository>() }
    // Shows the server accepted a removal for: hidden from the progress rows at once, and kept with
    // this visit to Home (like its rows), so they stay hidden after a trip to another page.
    val removals = rememberEntryViewModel { HomeRemovals() }
    val removed by removals.shows.collectAsState()
    val menu = remember(base, vm) {
        base?.forHome(
            // Straight to the server, so its answer can be shown. It drops the whole show from both
            // rows, which is why Home reloads afterwards.
            dismiss = { card ->
                val target = dev.silage.app.browse.homeDismissal(card)
                val owner = sections.captureHomeAuthority()
                when {
                    target == null -> "The server didn't say which entry this is."
                    owner == null -> "You're signed out."
                    else -> when (val r = sections.dismissHomeItem(target.surface, card.id, target.anchor, owner)) {
                        is org.siloserver.silo.network.ApiResult.Success -> { removals.add(card.seriesId ?: card.id); null }
                        is org.siloserver.silo.network.ApiResult.Error -> "Couldn't remove it: ${r.message}"
                        else -> "Can't reach the server."
                    }
                }
            },
            changed = { vm.refresh() },
        )
    }
    androidx.compose.runtime.CompositionLocalProvider(dev.silage.app.browse.LocalCardMenu provides menu) {
        val shown = remember(state.sections, removed) { withoutRemovedShows(state.sections, removed) }
        SectionRowsScreen(shown, state.isLoading, state.error?.text(), onRetry = { vm.refresh() }, emptyText = "Nothing on Home yet", onOpen = onOpen, onPlay = onPlay,
            onExploreAll = { onExploreAll(it.id, it.title) }, onCollection = onCollection)
    }
}

/** The shows removed from Home's progress rows during one visit to Home. */
class HomeRemovals : androidx.lifecycle.ViewModel() {
    private val _shows = kotlinx.coroutines.flow.MutableStateFlow(emptySet<String>())
    val shows: kotlinx.coroutines.flow.StateFlow<Set<String>> = _shows
    fun add(show: String) { _shows.value = _shows.value + show }
}

/** The progress rows (Continue Watching, Next Up) without the shows in [removed] (series ids, or the item's own id). */
internal fun withoutRemovedShows(
    sections: List<org.siloserver.silo.model.section.ResolvedSection>, removed: Set<String>,
): List<org.siloserver.silo.model.section.ResolvedSection> =
    if (removed.isEmpty()) sections else sections.map { section ->
        if (!isProgressRow(section.sectionType)) section
        else section.copy(items = section.items.filterNot { (it.seriesId ?: it.contentId) in removed })
    }

/** For You: the server's personal recommendation rows, laid out like Home. */
@Composable
fun ForYouScreen(koin: Koin, onOpen: (CardModel) -> Unit, onPlay: (CardModel) -> Unit, onPickTaste: () -> Unit = {}) {
    val vm = rememberEntryViewModel { org.siloserver.silo.viewmodel.RecommendationsViewModel(koin.get()) }
    val state by vm.uiState.collectAsState()
    // Back from the picker with new favorites: ask for the rows again.
    LaunchedEffect(Unit) {
        val extras = koin.get<dev.silage.app.server.SiloExtras>()
        if (extras.tasteChanged) { extras.tasteChanged = false; vm.refresh() }
    }
    SectionRowsScreen(state.sections, state.isLoading, state.error?.text(), onRetry = { vm.refresh() },
        emptyText = "No recommendations yet. Watch a few things and check back.", onOpen = onOpen, onPlay = onPlay,
        header = { TasteHeader(koin, onPickTaste) })
}

/** A marquee for the focused card over rows of cards (Home, For You). */
@Composable
fun SectionRowsScreen(
    sections: List<org.siloserver.silo.model.section.ResolvedSection>,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    emptyText: String,
    onOpen: (CardModel) -> Unit,
    onPlay: (CardModel) -> Unit,
    /** Above the rows, and under the empty message when there are none. */
    header: (@Composable () -> Unit)? = null,
    /** With this, rows show at most 20 cards and end with an "Explore all" card that opens the full row. */
    onExploreAll: ((org.siloserver.silo.model.section.ResolvedSection) -> Unit)? = null,
    /** Opens a card from a row of collections (servers can put these on Home). */
    onCollection: (org.siloserver.silo.model.section.SectionCollectionCard) -> Unit = {},
) {
    val rows = remember(sections, onExploreAll != null) {
        sections.filter { it.hasCards }.map { section ->
            if (section.isCollectionRow) return@map Triple(section, false, section.collections.map { it.toCard() })
            val progress = isProgressRow(section.sectionType)
            val shown = if (onExploreAll != null) section.cappedForRow() else section
            val cards = shown.items.map { it.toCard(landscape = progress).copy(homeRow = section.sectionType) }
            Triple(section, progress, if (onExploreAll != null && section.offersExploreAll) cards + exploreAllCard(section, progress) else cards)
        }
    }
    // The focused card. Only the marquee reads it, so moving between cards
    // (keys or mouse hover) doesn't recompose Home and every visible row.
    val focused = remember { mutableStateOf<CardModel?>(null) }
    // "rowId/cardId" of the last focused card, kept across a visit to a detail page.
    var lastFocused by rememberSaveable { mutableStateOf<String?>(null) }
    // Read without subscribing: it only matters when Home is (re)entered or its rows reload.
    val savedFocus = remember(rows) { Snapshot.withoutReadObservation { lastFocused } }
    val restoreRow = savedFocus?.substringBefore('/')?.takeIf { r -> rows.any { it.first.id == r } }
    val restoreCard = if (restoreRow != null) savedFocus?.substringAfter('/') else null
    val marquee = rows.firstOrNull { it.first.id == restoreRow }?.third?.firstOrNull { it.id == restoreCard }
        ?: rows.firstOrNull()?.third?.firstOrNull()
    val firstCard = rememberInitialFocus(rows.isNotEmpty())
    if (rows.isNotEmpty()) LaunchedEffect(Unit) { dev.silage.app.StartupTrace.mark("home rows shown") }

    val listState = rememberLazyListState()
    // Developer switch for screenshots: start scrolled down N rows.
    LaunchedEffect(rows.isNotEmpty()) { System.getenv("SILAGE_DEV_HOME_SCROLL")?.toIntOrNull()?.let { if (rows.size > it) listState.scrollToItem(it) } }
    Box(Modifier.fillMaxSize().background(Silage.Black)) {
        when {
            rows.isEmpty() && isLoading -> { Marquee(marquee); Skeleton() }
            rows.isEmpty() && error != null -> { Marquee(marquee); ErrorState(error, onRetry) }
            rows.isEmpty() -> {
                Marquee(marquee)
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    Text(emptyText, color = Silage.Text2, fontSize = 24.sp)
                    header?.invoke()
                }
            }
            else -> HomeLayout(marquee = { collapse -> FocusedMarquee(focused, marquee, collapse) }, listState = listState) {
                header?.let { content -> item(key = "header") { content() } }
                items(rows, key = { it.first.id }) { (section, progress, cards) ->
                    CardRow(
                        section.title, cards,
                        onOpen = {
                            when {
                                section.isCollectionRow -> section.collections.firstOrNull { c -> collectionCardId(c) == it.id }?.let(onCollection)
                                it.id == exploreAllId(section) -> onExploreAll?.invoke(section)
                                progress -> onPlay(it)
                                else -> onOpen(it)
                            }
                        },
                        onFocus = { focused.value = it; lastFocused = "${section.id}/${it.id}" },
                        firstCardFocus = if (section.id == (restoreRow ?: rows.first().first.id)) firstCard else null,
                        focusCardId = if (section.id == restoreRow) restoreCard else null,
                    )
                }
            }
        }
    }
}

/** How long focus must rest on a card before the banner switches to it. */
internal const val MarqueeSettleMs = 150L

/**
 * The banner, following [focused] (or [fallback] until something is focused).
 * The first focus shows at once; later moves wait [MarqueeSettleMs] so holding
 * an arrow key doesn't start a backdrop load and crossfade for every card passed.
 */
@Composable
private fun FocusedMarquee(focused: State<CardModel?>, fallback: CardModel?, collapse: Float) {
    var shown by remember { mutableStateOf<CardModel?>(null) }
    LaunchedEffect(focused) {
        snapshotFlow { focused.value }.collectLatest { card ->
            if (card == null) return@collectLatest
            if (shown != null) delay(MarqueeSettleMs)
            shown = card
        }
    }
    Marquee(shown ?: fallback, collapse)
}

/**
 * The banner for the focused card. [collapse] runs 0 (full, at the top of
 * Home) to 1 (compact, once the rows are scrolled): the logo and title shrink
 * and the description fades and folds away, leaving title and details.
 */
@Composable
private fun Marquee(card: CardModel?, collapse: Float = 0f) {
    fun l(a: Float, b: Float) = a + (b - a) * collapse
    val spoilers = dev.silage.app.settings.LocalProfileUi.current.spoilers
    val hideBackdrop = card?.hidesImage(spoilers) == true
    Box(Modifier.fillMaxWidth().height(l(560f, 300f).dp)) {
        Crossfade(card?.backdropUrl to card?.backdropThumbhash, animationSpec = tween(350), modifier = Modifier.align(Alignment.TopEnd)) { (url, hash) ->
            Artwork(url, hash, "", Modifier.fillMaxWidth(0.78f).fillMaxHeight().then(if (hideBackdrop) Modifier.blur(40.dp) else Modifier), contentScale = ContentScale.Crop, showTitleTile = false)
        }
        // Fade the backdrop into black on the left and bottom so text and rows stay legible.
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black, 0.30f to Color.Black, 0.62f to Color.Black.copy(alpha = 0.35f), 1f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black)))
        if (card != null) {
            Column(Modifier.padding(start = 64.dp, top = l(52f, 26f).dp).widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(l(10f, 6f).dp)) {
                if (card.logoUrl != null) {
                    Artwork(card.logoUrl, null, card.title, Modifier.height(l(104f, 58f).dp).widthIn(max = l(420f, 240f).dp).fillMaxWidth(), contentScale = ContentScale.Fit, showTitleTile = false, alignment = Alignment.CenterStart)
                } else {
                    Text(card.title, color = Color.White, fontSize = l(42f, 30f).sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val meta = listOfNotNull(card.caption?.takeIf { card.landscape }, card.metaLine.ifBlank { null }).joinToString("  ·  ")
                if (meta.isNotBlank()) Text(meta, color = Silage.Text2, fontSize = l(18f, 16f).sp)
                card.overview?.takeIf { !card.hidesOverview(spoilers) }?.let {
                    Text(
                        it, color = Silage.Text, fontSize = 17.sp, lineHeight = 25.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.foldAway(collapse),
                    )
                }
            }
        }
    }
}

/** Fades out and folds to zero height as [progress] goes 0 → 1 (fading faster than it folds). */
private fun Modifier.foldAway(progress: Float): Modifier = this
    .graphicsLayer { alpha = (1f - progress * 1.8f).coerceIn(0f, 1f) }
    .clipToBounds()
    .layout { measurable, constraints ->
        val p = measurable.measure(constraints)
        val h = (p.height * (1f - progress)).roundToInt()
        layout(p.width, h) { p.place(0, 0) }
    }

@Composable
private fun Skeleton() {
    Column(Modifier.fillMaxSize().padding(start = 64.dp, top = 600.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        repeat(2) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                repeat(7) { Box(Modifier.size(200.dp, 300.dp).clip(RoundedCornerShape(10.dp)).background(Silage.Elevated)) }
            }
        }
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit) {
    val retry = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { retry.requestFocus() } }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(message, color = Silage.Text, fontSize = 24.sp)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRetry, modifier = Modifier.focusRequester(retry), colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)) {
            Text("Retry", fontSize = 18.sp)
        }
    }
}

private fun exploreAllId(section: org.siloserver.silo.model.section.ResolvedSection) = "explore-all:${section.id}"

internal fun collectionCardId(card: org.siloserver.silo.model.section.SectionCollectionCard) = "collection:${card.rowKey}"

/** A collection in a row of collections, as a poster card (its backdrop feeds the banner when it has one). */
internal fun org.siloserver.silo.model.section.SectionCollectionCard.toCard() = CardModel(
    id = collectionCardId(this), title = title, caption = if (itemCount == 1) "1 title" else "$itemCount titles",
    imageUrl = posterUrl?.takeIf { it.isNotBlank() }, thumbhash = posterThumbhash?.takeIf { it.isNotBlank() },
    landscape = false, progress = null, watched = false,
    backdropUrl = backdropUrl?.takeIf { it.isNotBlank() }, backdropThumbhash = backdropThumbhash?.takeIf { it.isNotBlank() },
    logoUrl = null, overview = null, metaLine = if (isUserCollection) "Your collection" else "Collection", openTarget = collectionCardId(this),
)

/** The card that ends a row and opens its full page, shaped like the row's other cards. */
internal fun exploreAllCard(section: org.siloserver.silo.model.section.ResolvedSection, landscape: Boolean) = CardModel(
    id = exploreAllId(section), title = "Explore all", caption = section.title, imageUrl = null, thumbhash = null,
    landscape = landscape, progress = null, watched = false, backdropUrl = null, backdropThumbhash = null, logoUrl = null,
    overview = "See everything in ${section.title}", metaLine = "", openTarget = exploreAllId(section),
)
