package com.iptv.player.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.MainViewModel
import com.iptv.player.data.Library
import com.iptv.player.data.Playlist

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: MainViewModel,
    library: Library,
    onBack: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenTerms: () -> Unit,
) {
    val context = LocalContext.current
    val uiLang = LocalLang.current
    val audio by vm.audioLang.collectAsStateWithLifecycle()
    val subtitle by vm.subtitleLang.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val allowInvalidSsl by vm.allowInvalidSsl.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val activeId by vm.activeId.collectAsStateWithLifecycle()
    var editTarget by remember { mutableStateOf<Playlist?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Playlist?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    val languageOptions = LANGUAGES.map { it to (languageName(it, uiLang) ?: it) }
    val clearedMessage = t("history_cleared")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(t("settings")) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("back"))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Picker(
                label = t("app_language"),
                options = APP_LANGUAGES,
                selected = uiLang,
                onSelect = vm::setAppLang,
            )

            Picker(
                label = t("appearance"),
                options = listOf(
                    "system" to t("theme_system"),
                    "light" to t("theme_light"),
                    "dark" to t("theme_dark"),
                ),
                selected = themeMode,
                onSelect = vm::setThemeMode,
            )

            HorizontalDivider()

            Text(t("playlists"), style = MaterialTheme.typography.titleMedium)
            playlists.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = p.id == activeId, onClick = { vm.selectPlaylist(p.id) })
                    Text(p.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    IconButton(onClick = { editTarget = p }) {
                        Icon(Icons.Filled.Edit, contentDescription = t("edit_playlist"))
                    }
                    IconButton(onClick = { deleteTarget = p }) {
                        Icon(Icons.Filled.Delete, contentDescription = t("delete_playlist"))
                    }
                }
            }
            OutlinedButton(onClick = { adding = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(t("add_playlist"))
            }

            HorizontalDivider()

            Text(t("playback_prefs"), style = MaterialTheme.typography.titleMedium)

            Picker(
                label = t("default_audio"),
                options = listOf("" to t("auto_default")) + languageOptions,
                selected = audio,
                onSelect = vm::setAudioLang,
            )
            Picker(
                label = t("default_subtitle"),
                options = listOf("off" to t("off")) + languageOptions,
                selected = subtitle,
                onSelect = vm::setSubtitleLang,
            )
            Text(
                t("lang_hint"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider()

            Text(t("history_section"), style = MaterialTheme.typography.titleMedium)
            Text(
                t("items_count", history.size),
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(
                onClick = { confirmClear = true },
                enabled = history.isNotEmpty(),
            ) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(t("clear_history"))
            }

            HorizontalDivider()

            Text(t("list_section"), style = MaterialTheme.typography.titleMedium)
            Text(
                t("list_summary", library.live.size, library.movies.size, library.shows.size),
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(onClick = { vm.load(force = true) }) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(t("refresh_list"))
            }

            HorizontalDivider()

            Text(t("security_section"), style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("allow_invalid_ssl"), modifier = Modifier.weight(1f))
                Switch(checked = allowInvalidSsl, onCheckedChange = vm::setAllowInvalidSsl)
            }
            Text(
                t("allow_invalid_ssl_hint"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider()

            Text(t("help_section"), style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = onOpenGuide) { Text(t("guide_title")) }
            OutlinedButton(onClick = onOpenTerms) { Text(t("terms_title")) }

            HorizontalDivider()

            Text(
                "Vuex IPTV Player",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Text(
                t("project_of"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }

    if (adding) {
        PlaylistDialog(
            initial = null,
            onSave = { name, url -> adding = false; vm.addPlaylist(name, url) },
            onDismiss = { adding = false },
        )
    }
    editTarget?.let { target ->
        PlaylistDialog(
            initial = target,
            onSave = { name, url ->
                editTarget = null
                vm.updatePlaylist(target.id, name, url, forceReload = url != target.url)
            },
            onDismiss = { editTarget = null },
        )
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(t("delete_playlist_title")) },
            text = { Text(t("delete_playlist_msg", target.name)) },
            confirmButton = {
                TextButton(onClick = { deleteTarget = null; vm.removePlaylist(target.id) }) { Text(t("delete")) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(t("cancel")) } },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(t("clear_history_title")) },
            text = { Text(t("clear_history_msg")) },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearHistory()
                    confirmClear = false
                    Toast.makeText(context, clearedMessage, Toast.LENGTH_SHORT).show()
                }) { Text(t("clear")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(t("cancel")) }
            },
        )
    }
}

@Composable
private fun Picker(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val currentName = options.firstOrNull { it.first == selected }?.second ?: selected

    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(
                onClick = { open = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(currentName, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (code, name) ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        onClick = {
                            onSelect(code)
                            open = false
                        },
                        trailingIcon = if (code == selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null) }
                        } else null,
                    )
                }
            }
        }
    }
}
