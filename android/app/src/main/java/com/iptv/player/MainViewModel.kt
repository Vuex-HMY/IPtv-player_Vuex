package com.iptv.player

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.data.AppException
import com.iptv.player.data.HistoryEntry
import com.iptv.player.data.Kind
import com.iptv.player.data.Library
import com.iptv.player.data.Playlist
import com.iptv.player.data.PlaylistRepository
import com.iptv.player.data.Prefs
import com.iptv.player.data.Stream
import com.iptv.player.ui.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface UiState {
    data object NeedUrl : UiState
    data object Loading : UiState
    data class Error(val message: String) : UiState
    data class Ready(val library: Library) : UiState
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private val repo = PlaylistRepository(app)

    private val _playlists = MutableStateFlow(prefs.playlists())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _activeId = MutableStateFlow(initialActiveId())
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    private val _state = MutableStateFlow<UiState>(
        if (_activeId.value == null) UiState.NeedUrl else UiState.Loading
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _favorites = MutableStateFlow(prefs.favorites())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    private val _history = MutableStateFlow(prefs.history())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    private val _appLang = MutableStateFlow(prefs.appLang)
    val appLang: StateFlow<String> = _appLang.asStateFlow()

    private val _themeMode = MutableStateFlow(prefs.themeMode)
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _termsAccepted = MutableStateFlow(prefs.termsAcceptedVersion >= Prefs.TERMS_VERSION)
    val termsAccepted: StateFlow<Boolean> = _termsAccepted.asStateFlow()

    private val _allowInvalidSsl = MutableStateFlow(prefs.allowInvalidSsl)
    val allowInvalidSsl: StateFlow<Boolean> = _allowInvalidSsl.asStateFlow()

    init { com.iptv.player.data.TlsTrust.apply(prefs.allowInvalidSsl) }

    private val _guideSeen = MutableStateFlow(prefs.guideSeen)
    val guideSeen: StateFlow<Boolean> = _guideSeen.asStateFlow()

    private val _audioLang = MutableStateFlow(prefs.audioLang)
    val audioLang: StateFlow<String> = _audioLang.asStateFlow()

    private val _subtitleLang = MutableStateFlow(prefs.subtitleLang)
    val subtitleLang: StateFlow<String> = _subtitleLang.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var loadJob: Job? = null

    /** The currently selected playlist (null if none). */
    val activePlaylist: Playlist?
        get() = _playlists.value.firstOrNull { it.id == _activeId.value }

    init {
        if (_activeId.value != null) load(force = false)
    }

    private fun initialActiveId(): String? {
        val list = _playlists.value
        val saved = prefs.activePlaylistId
        return when {
            list.isEmpty() -> null
            list.any { it.id == saved } -> saved
            else -> list.first().id
        }
    }

    // ---- Playlists ---------------------------------------------------------------------

    fun load(force: Boolean, keepOnFailure: Boolean = true) {
        val playlist = activePlaylist
        if (playlist == null) {
            _state.value = UiState.NeedUrl
            return
        }
        val previous = (_state.value as? UiState.Ready)?.library
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = UiState.Loading
            try {
                _state.value = UiState.Ready(repo.load(playlist.id, playlist.url, force))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = friendlyError(e)
                if (keepOnFailure && previous != null) {
                    _state.value = UiState.Ready(previous)
                    _messages.tryEmit(Strings.format(prefs.appLang, "err_refresh_failed", message))
                } else {
                    _state.value = UiState.Error(message)
                }
            }
        }
    }

    private fun setPlaylists(list: List<Playlist>) {
        _playlists.value = list
        prefs.savePlaylists(list)
    }

    private fun setActive(id: String?) {
        _activeId.value = id
        prefs.activePlaylistId = id
    }

    /** Adds a new playlist, selects it and loads it. A blank name becomes "Playlist N". */
    fun addPlaylist(name: String, url: String) {
        val cleanName = name.trim().ifEmpty {
            Strings.get(prefs.appLang, "playlist_default_name") + " " + (_playlists.value.size + 1)
        }
        val playlist = Playlist(Prefs.newId(), cleanName, url.trim())
        setPlaylists(_playlists.value + playlist)
        setActive(playlist.id)
        load(force = true, keepOnFailure = false)
    }

    /** Updates the name and/or link. Reloads if the selected playlist's link changed (or [forceReload]). */
    fun updatePlaylist(id: String, name: String, url: String, forceReload: Boolean = false) {
        val old = _playlists.value.firstOrNull { it.id == id } ?: return
        val newUrl = url.trim()
        val newName = name.trim().ifEmpty { old.name }
        setPlaylists(_playlists.value.map { if (it.id == id) it.copy(name = newName, url = newUrl) else it })
        val urlChanged = newUrl != old.url
        if (urlChanged) repo.clearCache(id)
        if (id == _activeId.value && (urlChanged || forceReload)) {
            load(force = true, keepOnFailure = false)
        }
    }

    fun removePlaylist(id: String) {
        repo.clearCache(id)
        val remaining = _playlists.value.filter { it.id != id }
        setPlaylists(remaining)
        if (id == _activeId.value) {
            val next = remaining.firstOrNull()
            setActive(next?.id)
            if (next == null) {
                loadJob?.cancel()
                _state.value = UiState.NeedUrl
            } else {
                load(force = false, keepOnFailure = false)
            }
        }
    }

    fun selectPlaylist(id: String) {
        if (id == _activeId.value || _playlists.value.none { it.id == id }) return
        setActive(id)
        load(force = false, keepOnFailure = false)
    }

    // ---- Favorites -----------------------------------------------------------------------

    fun toggleFavorite(id: String) {
        val updated = _favorites.value.toMutableSet()
        if (!updated.add(id)) updated.remove(id)
        _favorites.value = updated
        prefs.saveFavorites(updated)
    }

    // ---- Appearance, language, first launch --------------------------------------------------------

    fun setAppLang(code: String) {
        prefs.appLang = code
        _appLang.value = code
    }

    fun setThemeMode(mode: String) {
        prefs.themeMode = mode
        _themeMode.value = mode
    }

    fun acceptTerms() {
        prefs.termsAcceptedVersion = Prefs.TERMS_VERSION
        _termsAccepted.value = true
    }

    fun setAllowInvalidSsl(value: Boolean) {
        prefs.allowInvalidSsl = value
        _allowInvalidSsl.value = value
        com.iptv.player.data.TlsTrust.apply(value)
    }

    fun markGuideSeen() {
        prefs.guideSeen = true
        _guideSeen.value = true
    }

    fun setAudioLang(code: String) {
        prefs.audioLang = code
        _audioLang.value = code
    }

    fun setSubtitleLang(code: String) {
        prefs.subtitleLang = code
        _subtitleLang.value = code
    }

    // ---- Watch history -------------------------------------------------------------------

    /** Resume position (ms). 0 = from the start if finished or not recorded. */
    fun resumePosition(id: String): Long {
        val e = _history.value.firstOrNull { it.stream.id == id } ?: return 0L
        return if (e.finished) 0L else e.positionMs
    }

    /** Writes the position reported by the player to the history. Live streams are not recorded. */
    fun recordProgress(stream: Stream, positionMs: Long, durationMs: Long) {
        if (stream.kind == Kind.LIVE || durationMs <= 0L) return
        val finished = positionMs >= durationMs - 30_000L
        if (!finished && positionMs < 5_000L) return
        val entry = HistoryEntry(
            stream = stream,
            positionMs = if (finished) 0L else positionMs,
            durationMs = durationMs,
            finished = finished,
            updatedAt = System.currentTimeMillis(),
        )
        val list = (listOf(entry) + _history.value.filter { it.stream.id != stream.id }).take(MAX_HISTORY)
        _history.value = list
        prefs.saveHistory(list)
    }

    fun removeFromHistory(id: String) {
        val list = _history.value.filter { it.stream.id != id }
        _history.value = list
        prefs.saveHistory(list)
    }

    fun clearHistory() {
        _history.value = emptyList()
        prefs.saveHistory(emptyList())
    }

    private fun friendlyError(e: Exception): String {
        val lang = prefs.appLang
        return when (e) {
            is AppException -> Strings.format(lang, e.key, *e.args)
            is UnknownHostException -> Strings.get(lang, "err_unknown_host")
            is SocketTimeoutException -> Strings.get(lang, "err_timeout")
            is java.net.MalformedURLException -> Strings.get(lang, "err_bad_url")
            is javax.net.ssl.SSLException -> Strings.format(lang, "err_ssl", e.message ?: "")
            else -> e.message ?: Strings.get(lang, "err_unknown")
        }
    }

    private companion object {
        const val MAX_HISTORY = 200
    }
}
