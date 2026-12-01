package dev.silage.app.shell

import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.silage.app.nav.Route
import dev.silage.app.ui.Artwork
import dev.silage.app.ui.Silage
import dev.silage.app.ui.isActive
import dev.silage.app.update.UpdateState

val SidebarRail = 96.dp
private val SidebarOpen = 320.dp

data class SidebarProfile(val name: String, val avatarUrl: String?, val avatarKey: String?)

/** The sidebar's update entry: [title] beside the icon, [subtitle] beneath it. */
data class SidebarUpdate(val title: String, val subtitle: String, val onSelect: () -> Unit)

/**
 * The update entry's title and subtitle for the offered [state]; null when there is nothing to
 * offer. While the updater's [current] state downloads the offer, the subtitle shows its progress.
 */
fun sidebarUpdateFor(state: UpdateState, current: UpdateState? = null): Pair<String, String>? = when {
    state is UpdateState.Ready && current is UpdateState.Downloading ->
        "Update ready" to "Downloading ${current.version}… ${kotlin.math.round(current.fraction * 100).toInt()}%"
    else -> sidebarOffer(state)
}

private fun sidebarOffer(state: UpdateState): Pair<String, String>? = when (state) {
    is UpdateState.Ready -> "Update ready" to "Restart to update to ${state.version}"
    is UpdateState.RestartToFinish -> "Update ready" to "Restart to finish updating to ${state.version}"
    is UpdateState.Available -> "Update available" to "Silage ${state.version}"
    else -> null
}

internal const val UpdateDotTag = "update-dot"

fun LibraryKind.icon(): ImageVector = when (this) {
    LibraryKind.Movies -> Icons.Outlined.Movie
    LibraryKind.Shows -> Icons.Outlined.Tv
    LibraryKind.Music -> Icons.Outlined.LibraryMusic
    LibraryKind.Other -> Icons.Outlined.VideoLibrary
}

/**
 * The left sidebar: an icon rail that widens with labels while focus or the
 * pointer is inside it, drawn over the page with a dark gradient.
 */
@Composable
fun Sidebar(
    current: Route,
    profile: SidebarProfile?,
    libraries: List<SidebarLibrary>,
    onGo: (Route) -> Unit,
    onProfile: () -> Unit,
    /** Unread notifications, shown as a badge on the bell. */
    unread: Int = 0,
    /** The server offers media requests to this profile. */
    requestsEnabled: Boolean = false,
    watchPartyOffered: Boolean = false,
    downloadsOffered: Boolean = false,
    /** The server has an in-app inbox. */
    notificationsAvailable: Boolean = true,
    /** A newer Silage to install, restart into or download; null shows no entry. */
    update: SidebarUpdate? = null,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    // After choosing a page the sidebar folds away at once, even with the pointer still over it,
    // so it never sits over the page just opened (search results, say); moving off re-arms it.
    var dismissed by remember { mutableStateOf(false) }
    LaunchedEffect(hovered, focused) { if (!hovered && !focused) dismissed = false }
    val open = (hovered || focused) && !dismissed
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val go: (Route) -> Unit = { target -> dismissed = true; focusManager.clearFocus(); onGo(target) }
    val width by animateDpAsState(if (open) SidebarOpen else SidebarRail, tween(180))
    // The group showing its entries. Opening the sidebar unfolds the group holding the current page,
    // so it's one step away; closing it folds everything back to the short rail.
    var openGroup by remember { mutableStateOf<SidebarGroup?>(null) }
    LaunchedEffect(open) { openGroup = if (open) current.sidebarGroup() else null }
    // Clicking a group header leaves focus in the sidebar, which would hold it open; when the pointer
    // then leaves without choosing anything, let it fold away as it does after a hover.
    var wasHovered by remember { mutableStateOf(false) }
    LaunchedEffect(hovered) {
        if (wasHovered && !hovered && focused) focusManager.clearFocus()
        wasHovered = hovered
    }

    Box(
        Modifier.fillMaxHeight().width(width + if (open) 160.dp else 0.dp)
            .background(
                Brush.horizontalGradient(
                    0f to Color.Black.copy(alpha = if (open) 0.97f else 0.92f),
                    (width / (width + if (open) 160.dp else 0.dp)).coerceIn(0.01f, 1f) to Color.Black.copy(alpha = if (open) 0.97f else 0.92f),
                    1f to Color.Transparent,
                ),
            )
            .onFocusChanged { focused = it.hasFocus },
    ) {
        // Only the rail itself reacts to the pointer: the soft edge beside it belongs to the page.
        Column(Modifier.width(width).fillMaxHeight().hoverable(hover).padding(vertical = 36.dp, horizontal = 16.dp)) {
            ProfileEntry(profile, open, onProfile)
            Spacer(Modifier.height(28.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Entry(Icons.Outlined.Search, "Search", current == Route.Search, open) { go(Route.Search) }
                Entry(Icons.Outlined.Home, "Home", current == Route.Home, open) { go(Route.Home) }
                Entry(Icons.Outlined.AutoAwesome, "For You", current == Route.ForYou, open) { go(Route.ForYou) }
                Entry(Icons.Outlined.CalendarMonth, "Calendar", current == Route.Calendar, open) { go(Route.Calendar) }
                if (watchPartyOffered) Entry(dev.silage.app.watchparty.WatchPartyIcon, "Watch Party", current is Route.WatchParty, open) { go(Route.WatchParty()) }
                if (requestsEnabled) Entry(Icons.Outlined.AddCircleOutline, "Requests", current == Route.Requests, open) { go(Route.Requests) }
                val shownLibraries = libraries.filter { it.visible }
                if (shownLibraries.isNotEmpty()) Box(Modifier.padding(vertical = 10.dp, horizontal = 12.dp).fillMaxWidth().height(1.dp).background(Silage.Hairline))
                val libraryEntries: @Composable (Boolean) -> Unit = { indent ->
                    shownLibraries.forEach { lib ->
                        Entry(lib.kind.icon(), lib.name, current is Route.Library && current.id == lib.id, open, indent = indent) { go(Route.Library(lib.id, lib.name)) }
                    }
                }
                if (groupLibraries(shownLibraries.size)) {
                    Group(Icons.Outlined.VideoLibrary, "Libraries", SidebarGroup.Libraries, current is Route.Library, open, openGroup) { openGroup = it }
                    if (open && openGroup == SidebarGroup.Libraries) libraryEntries(true)
                } else libraryEntries(false)
                // Watchlist, Favorites, History, Collections and Downloads: one entry that opens to show them.
                Group(Icons.Outlined.BookmarkBorder, "My stuff", SidebarGroup.MyStuff, current.inMyStuff(), open, openGroup) { openGroup = it }
                if (open && openGroup == SidebarGroup.MyStuff) {
                    Entry(Icons.Outlined.BookmarkBorder, "Watchlist", current == Route.Watchlist, open, indent = true) { go(Route.Watchlist) }
                    Entry(Icons.Outlined.FavoriteBorder, "Favorites", current == Route.Favorites, open, indent = true) { go(Route.Favorites) }
                    Entry(Icons.Outlined.History, "History", current == Route.History, open, indent = true) { go(Route.History) }
                    Entry(Icons.Outlined.CollectionsBookmark, "Collections", current == Route.Collections || current is Route.Collection, open, indent = true) { go(Route.Collections) }
                    if (downloadsOffered) Entry(Icons.Outlined.FileDownload, "Downloads", current == Route.Downloads, open, indent = true) { go(Route.Downloads) }
                }
            }
            if (notificationsAvailable) {
                Entry(Icons.Outlined.Notifications, if (unread > 0) "Notifications ($unread)" else "Notifications", current == Route.Notifications, open,
                    badge = unread) { go(Route.Notifications) }
                Spacer(Modifier.height(6.dp))
            }
            if (update != null) {
                UpdateEntry(update, open) { dismissed = true; focusManager.clearFocus(); update.onSelect() }
                Spacer(Modifier.height(6.dp))
            }
            Entry(Icons.Outlined.Settings, "Settings", current == Route.Settings, open) { go(Route.Settings) }
        }
    }
}

/** The sidebar's foldable groups. */
enum class SidebarGroup { Libraries, MyStuff }

/** More than three libraries fold under one Libraries entry; up to three stay as their own entries. */
internal fun groupLibraries(visibleLibraries: Int): Boolean = visibleLibraries > 3

private fun Route.inMyStuff(): Boolean = this == Route.Watchlist || this == Route.Favorites || this == Route.History ||
    this == Route.Collections || this is Route.Collection || this == Route.Downloads

/** The group the page belongs to, unfolded when the sidebar opens (Libraries only counts when it's a group). */
private fun Route.sidebarGroup(): SidebarGroup? = when {
    this is Route.Library -> SidebarGroup.Libraries
    inMyStuff() -> SidebarGroup.MyStuff
    else -> null
}

/** A group's header: an [Entry] with a chevron that unfolds [group] (folding any other). */
@Composable
private fun Group(icon: ImageVector, label: String, group: SidebarGroup, holdsCurrent: Boolean, open: Boolean, openGroup: SidebarGroup?,
    onToggle: (SidebarGroup?) -> Unit) {
    val expanded = open && openGroup == group
    // While folded, the header stands in for the current page inside it.
    Entry(icon, label, holdsCurrent && !expanded, open, expanded = expanded) { onToggle(if (expanded) null else group) }
}

@Composable
private fun Entry(icon: ImageVector, label: String, selected: Boolean, open: Boolean, badge: Int = 0,
    /** A group's member: drawn smaller and set in under its header. */
    indent: Boolean = false,
    /** A group header's state, shown as a chevron; null for ordinary entries. */
    expanded: Boolean? = null,
    onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val active = interaction.isActive()
    val fg = if (active) Color.Black else if (selected) Color.White else Silage.Text2
    Box(
        Modifier.fillMaxWidth().padding(start = if (indent) 20.dp else 0.dp).height(if (indent) 48.dp else 56.dp).clip(RoundedCornerShape(28.dp))
            .background(if (active) Color.White else Color.Transparent)
            .hoverable(interaction).pointerHoverIcon(PointerIcon.Hand)
            .clickable(interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (selected && !active) Box(Modifier.align(Alignment.CenterStart).padding(start = 2.dp).width(4.dp).height(28.dp).clip(CircleShape).background(Silage.Amber))
        Row(Modifier.fillMaxWidth().padding(start = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                Icon(icon, label, tint = fg, modifier = Modifier.size(if (indent) 22.dp else 26.dp))
                if (badge > 0) Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-6).dp).heightIn(min = 18.dp).widthIn(min = 18.dp)
                        .clip(CircleShape).background(Silage.Amber).padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(if (badge > 99) "99+" else badge.toString(), color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
            AnimatedVisibility(open, Modifier.weight(1f), enter = fadeIn(tween(120)), exit = fadeOut(tween(80))) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = fg, fontSize = if (indent) 17.sp else 19.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 20.dp, end = 8.dp))
                    if (expanded != null) Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = fg,
                        modifier = Modifier.padding(end = 16.dp).size(22.dp))
                }
            }
        }
    }
}

/** [Entry]'s shape for the update, in amber: a dot on the icon while collapsed, the subtitle beneath when open. */
@Composable
private fun UpdateEntry(update: SidebarUpdate, open: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val active = interaction.isActive()
    val fg = if (active) Color.Black else Silage.Amber
    Box(
        Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp))
            .background(if (active) Color.White else Silage.Amber.copy(alpha = 0.12f))
            .hoverable(interaction).pointerHoverIcon(PointerIcon.Hand)
            .clickable(interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(Modifier.padding(start = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                Icon(Icons.Outlined.SystemUpdateAlt, update.title, tint = fg, modifier = Modifier.size(26.dp))
                if (!open) Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp).size(9.dp).clip(CircleShape)
                        .background(Silage.Amber).testTag(UpdateDotTag),
                )
            }
            AnimatedVisibility(open, enter = fadeIn(tween(120)), exit = fadeOut(tween(80))) {
                Column(Modifier.padding(start = 20.dp, end = 12.dp)) {
                    Text(update.title, color = fg, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(update.subtitle, color = if (active) Color.Black.copy(alpha = 0.65f) else Silage.Text2, fontSize = 14.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun ProfileEntry(profile: SidebarProfile?, open: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val active = interaction.isActive()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(if (active) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .hoverable(interaction).pointerHoverIcon(PointerIcon.Hand).clickable(interaction, indication = null, onClick = onClick).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dev.silage.app.ui.ProfileAvatar(profile?.name ?: "", profile?.avatarUrl, Modifier.size(48.dp))
        AnimatedVisibility(open, enter = fadeIn(tween(120)), exit = fadeOut(tween(80))) {
            Text(profile?.name ?: "", color = Silage.Text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 16.dp))
        }
    }
}
