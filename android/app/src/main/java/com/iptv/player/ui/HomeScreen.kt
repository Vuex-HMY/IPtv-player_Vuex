package com.iptv.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iptv.player.data.GroupInfo
import com.iptv.player.data.HistoryEntry
import com.iptv.player.data.Kind
import com.iptv.player.data.Library
import com.iptv.player.data.Show
import com.iptv.player.data.Stream

private data class TabItem(val labelKey: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem("tab_live", Icons.Filled.LiveTv),
    TabItem("tab_movies", Icons.Filled.Movie),
    TabItem("tab_series", Icons.Filled.Tv),
    TabItem("tab_history", Icons.Filled.History),
    TabItem("tab_favorites", Icons.Filled.Star),
)

private const val TAB_HISTORY = 3
private const val TAB_FAVORITES = 4

@Composable
private fun groupLabel(name: String): String = if (name.isBlank()) t("other") else name

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    library: Library,
    favorites: Set<String>,
    history: List<HistoryEntry>,
    onToggleFavorite: (String) -> Unit,
    onPlay: (List<Stream>, Int) -> Unit,
    onOpenShow: (Show) -> Unit,
    onOpenSettings: () -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    playlists: List<com.iptv.player.data.Playlist> = emptyList(),
    activePlaylistId: String? = null,
    onSelectPlaylist: (String) -> Unit = {},
) {
    var showSwitcher by remember { mutableStateOf(false) }
    if (showSwitcher) {
        PlaylistSwitcherDialog(
            playlists = playlists,
            activeId = activePlaylistId,
            onSelect = { onSelectPlaylist(it); showSwitcher = false },
            onDismiss = { showSwitcher = false },
        )
    }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var favKind by rememberSaveable { mutableStateOf(Kind.LIVE) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(searching) {
        if (searching) runCatching { focusRequester.requestFocus() }
    }

    val kind = when (tab) {
        0 -> Kind.LIVE
        1 -> Kind.MOVIE
        2 -> Kind.SERIES
        else -> favKind
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searching) {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            placeholder = { Text(t("search_hint")) },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    } else {
                        Text(t(tabs[tab].labelKey))
                    }
                },
                actions = {
                    if (searching) {
                        IconButton(onClick = {
                            searching = false
                            query = ""
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = t("close_search"))
                        }
                    } else {
                        if (tab == TAB_HISTORY && history.isNotEmpty()) {
                            IconButton(onClick = { confirmClear = true }) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = t("clear_history"))
                            }
                        }
                        IconButton(onClick = { searching = true }) {
                            Icon(Icons.Filled.Search, contentDescription = t("search"))
                        }
                        if (playlists.size > 1) {
                            IconButton(onClick = { showSwitcher = true }) {
                                Icon(Icons.Filled.VideoLibrary, contentDescription = t("switch_playlist"))
                            }
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Filled.Settings, contentDescription = t("settings"))
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(t(item.labelKey), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            if (tab == TAB_FAVORITES) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        Kind.LIVE to "tab_live",
                        Kind.MOVIE to "tab_movies",
                        Kind.SERIES to "tab_series",
                    ).forEach { (k, labelKey) ->
                        FilterChip(
                            selected = favKind == k,
                            onClick = { favKind = k },
                            label = { Text(t(labelKey)) },
                        )
                    }
                }
            }
            if (tab == TAB_HISTORY) {
                HistoryList(
                    library = library,
                    history = history,
                    query = query,
                    onPlay = onPlay,
                    onRemove = onRemoveHistory,
                )
            } else {
                Catalog(
                    kind = kind,
                    onlyFavorites = tab == TAB_FAVORITES,
                    query = query,
                    library = library,
                    favorites = favorites,
                    onToggleFavorite = onToggleFavorite,
                    onPlay = onPlay,
                    onOpenShow = onOpenShow,
                )
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(t("clear_history_title")) },
            text = { Text(t("clear_history_msg")) },
            confirmButton = {
                TextButton(onClick = {
                    onClearHistory()
                    confirmClear = false
                }) { Text(t("clear")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(t("cancel")) }
            },
        )
    }
}

@Composable
private fun Catalog(
    kind: Kind,
    onlyFavorites: Boolean,
    query: String,
    library: Library,
    favorites: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onPlay: (List<Stream>, Int) -> Unit,
    onOpenShow: (Show) -> Unit,
) {
    var group by rememberSaveable(kind, onlyFavorites) { mutableStateOf<String?>(null) }
    var showGroupDialog by remember { mutableStateOf(false) }

    val groups = when (kind) {
        Kind.LIVE -> library.liveGroups
        Kind.MOVIE -> library.movieGroups
        Kind.SERIES -> library.showGroups
    }
    val favKey: Set<String>? = if (onlyFavorites) favorites else null
    val q = query.trim()

    val streams: List<Stream> = if (kind == Kind.SERIES) {
        emptyList()
    } else {
        val source = if (kind == Kind.LIVE) library.live else library.movies
        remember(source, group, q, favKey) {
            source.filter { s ->
                (group == null || s.group == group) &&
                    (favKey == null || s.id in favKey) &&
                    (q.isEmpty() || s.name.contains(q, ignoreCase = true))
            }
        }
    }
    val shows: List<Show> = if (kind != Kind.SERIES) {
        emptyList()
    } else {
        remember(library, group, q, favKey) {
            library.shows.filter { s ->
                (group == null || s.group == group) &&
                    (favKey == null || s.id in favKey) &&
                    (q.isEmpty() || s.name.contains(q, ignoreCase = true))
            }
        }
    }
    val count = if (kind == Kind.SERIES) shows.size else streams.size

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistChip(
                onClick = { showGroupDialog = true },
                label = {
                    Text(
                        text = group?.let { groupLabel(it) } ?: t("all_categories"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = t("items_count", count),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        when {
            count == 0 -> EmptyHint(
                if (q.isNotEmpty()) t("no_results")
                else if (onlyFavorites) t("no_favorites")
                else t("nothing_here")
            )

            kind == Kind.LIVE -> LazyColumn(Modifier.fillMaxSize()) {
                items(streams.size) { index ->
                    val s = streams[index]
                    LiveRow(
                        stream = s,
                        favorite = s.id in favorites,
                        onClick = { playWindow(streams, index, onPlay) },
                        onFavorite = { onToggleFavorite(s.id) },
                    )
                }
            }

            kind == Kind.MOVIE -> LazyVerticalGrid(
                columns = GridCells.Adaptive(112.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(streams.size) { index ->
                    val s = streams[index]
                    PosterCard(
                        title = s.name,
                        logo = s.logo,
                        icon = Icons.Filled.Movie,
                        favorite = s.id in favorites,
                        onClick = { onPlay(listOf(s), 0) },
                        onFavorite = { onToggleFavorite(s.id) },
                    )
                }
            }

            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(112.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(shows.size) { index ->
                    val show = shows[index]
                    PosterCard(
                        title = show.name,
                        logo = show.logo,
                        icon = Icons.Filled.Tv,
                        favorite = show.id in favorites,
                        onClick = { onOpenShow(show) },
                        onFavorite = { onToggleFavorite(show.id) },
                    )
                }
            }
        }
    }

    if (showGroupDialog) {
        GroupDialog(
            groups = groups,
            selected = group,
            onSelect = {
                group = it
                showGroupDialog = false
            },
            onDismiss = { showGroupDialog = false },
        )
    }
}

// ---- Watch history -----------------------------------------------------------------------

@Composable
private fun HistoryList(
    library: Library,
    history: List<HistoryEntry>,
    query: String,
    onPlay: (List<Stream>, Int) -> Unit,
    onRemove: (String) -> Unit,
) {
    val q = query.trim()
    val visible = remember(history, q) {
        if (q.isEmpty()) history
        else history.filter {
            it.stream.name.contains(q, ignoreCase = true) ||
                (it.stream.showName?.contains(q, ignoreCase = true) == true)
        }
    }

    if (visible.isEmpty()) {
        EmptyHint(if (q.isNotEmpty()) t("no_results") else t("history_empty"))
        return
    }

    LazyColumn(Modifier.fillMaxSize()) {
        items(visible.size) { index ->
            val entry = visible[index]
            HistoryRow(
                entry = entry,
                onClick = { playEntry(library, entry, onPlay) },
                onRemove = { onRemove(entry.stream.id) },
            )
        }
    }
}

/** For an episode, all episodes of the show are queued and playback starts at the saved one. */
private fun playEntry(library: Library, entry: HistoryEntry, onPlay: (List<Stream>, Int) -> Unit) {
    val s = entry.stream
    val show = s.showId?.let { library.showsById[it] }
    if (show != null) {
        val items = show.episodes.map { it.stream }
        val index = items.indexOfFirst { it.id == s.id }
        if (index >= 0) {
            onPlay(items, index)
            return
        }
    }
    onPlay(listOf(s), 0)
}

@Composable
private fun HistoryRow(entry: HistoryEntry, onClick: () -> Unit, onRemove: () -> Unit) {
    val s = entry.stream
    val isSeries = s.kind == Kind.SERIES
    val title = if (isSeries) (s.showName ?: s.name) else s.name
    val subtitle = if (isSeries) t("season_episode", s.season, s.number) else groupLabel(s.group)
    val status = if (entry.finished) t("watched") else t("left_off_at", formatTime(entry.positionMs))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogo(
            url = s.logo,
            icon = if (isSeries) Icons.Filled.Tv else Icons.Filled.Movie,
            size = 56.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { entry.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = t("remove_from_history"),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

// ---- Shared components -----------------------------------------------------------------------

/** Queues the ±100 channels around the selected one so channel zapping works. */
private fun playWindow(items: List<Stream>, index: Int, onPlay: (List<Stream>, Int) -> Unit) {
    val from = (index - 100).coerceAtLeast(0)
    val to = (index + 101).coerceAtMost(items.size)
    onPlay(items.subList(from, to).toList(), index - from)
}

@Composable
private fun LiveRow(
    stream: Stream,
    favorite: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogo(url = stream.logo, icon = Icons.Filled.LiveTv, size = 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stream.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = groupLabel(stream.group),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onFavorite) {
            Icon(
                imageVector = if (favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                contentDescription = t("favorite"),
                tint = if (favorite) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(32.dp),
        )
    }
}

@Composable
private fun GroupDialog(
    groups: List<GroupInfo>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    val visible = remember(groups, filter) {
        val f = filter.trim()
        if (f.isEmpty()) groups else groups.filter { it.name.contains(f, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("pick_category")) },
        text = {
            Column {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    singleLine = true,
                    placeholder = { Text(t("search_category")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    item {
                        GroupRow(
                            name = t("all_categories"),
                            count = null,
                            selected = selected == null,
                            onClick = { onSelect(null) },
                        )
                    }
                    items(visible.size) { i ->
                        val g = visible[i]
                        GroupRow(
                            name = groupLabel(g.name),
                            count = g.count,
                            selected = selected == g.name,
                            onClick = { onSelect(g.name) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(t("close")) } },
    )
}

@Composable
private fun GroupRow(name: String, count: Int?, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (count != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
