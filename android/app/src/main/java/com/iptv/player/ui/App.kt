package com.iptv.player.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.MainViewModel
import com.iptv.player.UiState
import com.iptv.player.data.Library
import com.iptv.player.data.Stream

sealed interface Screen {
    data object Home : Screen
    data class ShowDetail(val showId: String) : Screen
    data class Player(val request: PlayRequest) : Screen
    data object Settings : Screen
    data object Guide : Screen
    data object Terms : Screen
}

/** Queue handed to the player: starts at the [startIndex]-th item of [items]. */
class PlayRequest(val items: List<Stream>, val startIndex: Int)

@Composable
fun IptvApp(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val lang by vm.appLang.collectAsStateWithLifecycle()
    val termsAccepted by vm.termsAccepted.collectAsStateWithLifecycle()
    val guideSeen by vm.guideSeen.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val activeId by vm.activeId.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        vm.messages.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }

    CompositionLocalProvider(LocalLang provides lang) {
        val current = state
        when {
            !termsAccepted -> TermsScreen(
                readOnly = false,
                onAccept = vm::acceptTerms,
                onClose = {},
                onLangChange = vm::setAppLang,
            )

            !guideSeen -> GuideScreen(onFinish = vm::markGuideSeen)

            current is UiState.Ready -> ReadyApp(vm, current.library)

            current is UiState.NeedUrl -> SetupScreen(
                initialName = "",
                initialUrl = "",
                error = null,
                onSubmit = { name, url -> vm.addPlaylist(name, url) },
                onCancel = null,
            )

            current is UiState.Loading -> LoadingScreen()

            current is UiState.Error -> {
                var editing by rememberSaveable { mutableStateOf(false) }
                var switching by rememberSaveable { mutableStateOf(false) }
                ErrorScreen(
                    message = current.message,
                    onRetry = { vm.load(force = true) },
                    onEdit = { editing = true },
                    onSwitch = if (playlists.size > 1) ({ switching = true }) else null,
                )
                val active = vm.activePlaylist
                if (editing && active != null) {
                    PlaylistDialog(
                        initial = active,
                        onSave = { name, url ->
                            editing = false
                            vm.updatePlaylist(active.id, name, url, forceReload = true)
                        },
                        onDismiss = { editing = false },
                    )
                }
                if (switching) {
                    PlaylistSwitcherDialog(
                        playlists = playlists,
                        activeId = activeId,
                        onSelect = { switching = false; vm.selectPlaylist(it) },
                        onDismiss = { switching = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadyApp(vm: MainViewModel, library: Library) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val activeId by vm.activeId.collectAsStateWithLifecycle()
    val holder = rememberSaveableStateHolder()

    BackHandler(enabled = stack.size > 1) {
        stack.removeAt(stack.lastIndex)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    val screen = stack.last()
    val key = when (screen) {
        Screen.Home -> "home"
        is Screen.ShowDetail -> "show_${screen.showId}"
        is Screen.Player -> "player"
        Screen.Settings -> "settings"
        Screen.Guide -> "guide"
        Screen.Terms -> "terms"
    }

    // Saveable state keeps the tab, search and scroll position when returning to the home screen
    holder.SaveableStateProvider(key) {
        when (screen) {
            Screen.Home -> HomeScreen(
                library = library,
                favorites = favorites,
                history = history,
                onToggleFavorite = vm::toggleFavorite,
                onPlay = { items, index -> stack.add(Screen.Player(PlayRequest(items, index))) },
                onOpenShow = { show -> stack.add(Screen.ShowDetail(show.id)) },
                onOpenSettings = { stack.add(Screen.Settings) },
                onRemoveHistory = vm::removeFromHistory,
                onClearHistory = vm::clearHistory,
                playlists = playlists,
                activePlaylistId = activeId,
                onSelectPlaylist = vm::selectPlaylist,
            )

            is Screen.ShowDetail -> {
                val show = library.showsById[screen.showId]
                if (show == null) {
                    LaunchedEffect(Unit) { pop() }
                } else {
                    ShowScreen(
                        show = show,
                        favorite = show.id in favorites,
                        onToggleFavorite = { vm.toggleFavorite(show.id) },
                        onPlay = { items, index -> stack.add(Screen.Player(PlayRequest(items, index))) },
                        onBack = { pop() },
                    )
                }
            }

            is Screen.Player -> PlayerScreen(
                request = screen.request,
                vm = vm,
                onBack = { pop() },
            )

            Screen.Settings -> SettingsScreen(
                vm = vm,
                library = library,
                onBack = { pop() },
                onOpenGuide = { stack.add(Screen.Guide) },
                onOpenTerms = { stack.add(Screen.Terms) },
            )

            Screen.Guide -> GuideScreen(onFinish = { pop() })

            Screen.Terms -> TermsScreen(readOnly = true, onAccept = {}, onClose = { pop() })
        }
    }
}

@Composable
fun SetupScreen(
    initialName: String,
    initialUrl: String,
    error: String?,
    onSubmit: (String, String) -> Unit,
    onCancel: (() -> Unit)?,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var url by rememberSaveable { mutableStateOf(initialUrl) }
    var schemeError by rememberSaveable { mutableStateOf(false) }
    val onUrlChange = rememberPasteAwareChange({ url }) { url = it }

    fun submit() {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            schemeError = true
        } else {
            schemeError = false
            onSubmit(name.trim(), trimmed)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding() // keep the fields above the on-screen keyboard
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Filled.LiveTv,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text("Vuex IPTV Player", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            t("setup_subtitle"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(t("playlist_name")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = url,
            onValueChange = onUrlChange,
            label = { Text(t("m3u_link")) },
            placeholder = { Text("http://...") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (url.isNotBlank()) submit() }),
            modifier = Modifier.fillMaxWidth(),
        )
        val shownError = if (schemeError) t("err_link_scheme") else error
        if (shownError != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                shownError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { submit() },
            enabled = url.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(t("save_and_load"))
        }
        if (onCancel != null) {
            TextButton(onClick = onCancel) { Text(t("cancel")) }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            t("link_local_note"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Text(
            t("project_of"),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            Text(t("loading"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                t("loading_hint"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ErrorScreen(
    message: String,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onSwitch: (() -> Unit)?,
) {
    Box(Modifier.fillMaxSize().systemBarsPadding(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(20.dp))
            Button(onClick = onRetry) { Text(t("retry")) }
            TextButton(onClick = onEdit) { Text(t("edit_playlist")) }
            if (onSwitch != null) {
                TextButton(onClick = onSwitch) { Text(t("other_playlists")) }
            }
        }
    }
}
