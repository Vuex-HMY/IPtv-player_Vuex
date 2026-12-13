package com.iptv.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iptv.player.data.Show
import com.iptv.player.data.Stream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShowScreen(
    show: Show,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onPlay: (List<Stream>, Int) -> Unit,
    onBack: () -> Unit,
) {
    var season by rememberSaveable { mutableIntStateOf(show.seasons.firstOrNull() ?: 1) }
    val episodes = remember(show, season) { show.episodes.filter { it.season == season } }
    val allStreams = remember(show) { show.episodes.map { it.stream } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(show.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("back"))
                    }
                },
                actions = {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = t("favorite"),
                            tint = if (favorite) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChannelLogo(url = show.logo, icon = Icons.Filled.Tv, size = 96.dp)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(show.name, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.size(4.dp))
                        Text(
                            t("seasons_episodes", show.seasons.size, show.episodes.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (show.seasons.size > 1) {
                item {
                    LazyRow(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(show.seasons.size) { i ->
                            val s = show.seasons[i]
                            FilterChip(
                                selected = s == season,
                                onClick = { season = s },
                                label = { Text(t("season_n", s)) },
                            )
                        }
                    }
                }
            }

            items(episodes.size) { i ->
                val ep = episodes[i]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            // Tüm bölümler kuyruğa girer; "sonraki" düğmesi bir sonraki bölüme geçer
                            val index = show.episodes.indexOfFirst { it === ep }
                            onPlay(allStreams, index.coerceAtLeast(0))
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            t("episode_n", ep.number),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            ep.stream.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
