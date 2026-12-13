import Foundation
import SwiftUI

@MainActor
final class AppModel: ObservableObject {

    enum LoadState {
        case needUrl
        case loading
        case error(String)
        case ready(Library)
    }

    private enum Keys {
        static let legacyUrl = "playlist_url"
        static let playlists = "playlists_json"
        static let activeId = "active_playlist_id"
        static let appLang = "app_lang"
        static let theme = "theme_mode"
        static let termsVersion = "terms_accepted_version"
        static let guideSeen = "guide_seen"
        static let audio = "audio_lang"
        static let subtitle = "subtitle_lang"
        static let favorites = "favorites"
        static let history = "history_json"
    }

    /// Increase this when the terms text changes; the user must accept again.
    static let termsVersion = 1
    private static let maxHistory = 200

    @Published private(set) var state: LoadState = .needUrl
    @Published private(set) var playlists: [Playlist]
    @Published private(set) var activeId: String?
    @Published private(set) var favorites: Set<String>
    @Published private(set) var history: [HistoryEntry]
    @Published private(set) var termsAccepted: Bool
    @Published private(set) var guideSeen: Bool
    @Published var appLang: String {
        didSet { UserDefaults.standard.set(appLang, forKey: Keys.appLang) }
    }
    /// "system" | "light" | "dark"
    @Published var themeMode: String {
        didSet { UserDefaults.standard.set(themeMode, forKey: Keys.theme) }
    }
    /// "" = automatic, otherwise a language code
    @Published var audioLang: String {
        didSet { UserDefaults.standard.set(audioLang, forKey: Keys.audio) }
    }
    /// "off" = disabled, otherwise a language code
    @Published var subtitleLang: String {
        didSet { UserDefaults.standard.set(subtitleLang, forKey: Keys.subtitle) }
    }
    @Published var message: String?

    private let repo = PlaylistRepository()
    private var loadTask: Task<Void, Never>?

    var colorScheme: ColorScheme? {
        switch themeMode {
        case "light": return .light
        case "dark": return .dark
        default: return nil
        }
    }

    var activePlaylist: Playlist? { playlists.first { $0.id == activeId } }

    init() {
        let d = UserDefaults.standard
        var list: [Playlist] = []
        if let data = d.data(forKey: Keys.playlists),
           let decoded = try? JSONDecoder().decode([Playlist].self, from: data) {
            list = decoded
        }
        // From an older version: single link -> "Playlist 1"
        if list.isEmpty, let legacy = d.string(forKey: Keys.legacyUrl), !legacy.isEmpty {
            let p = Playlist(id: AppModel.newId(), name: "Playlist 1", url: legacy)
            list = [p]
            d.set(p.id, forKey: Keys.activeId)
            d.removeObject(forKey: Keys.legacyUrl)
            if let data = try? JSONEncoder().encode(list) { d.set(data, forKey: Keys.playlists) }
        }
        playlists = list
        let saved = d.string(forKey: Keys.activeId)
        activeId = list.contains { $0.id == saved } ? saved : list.first?.id
        favorites = Set(d.stringArray(forKey: Keys.favorites) ?? [])
        history = AppModel.loadHistory()
        termsAccepted = d.integer(forKey: Keys.termsVersion) >= AppModel.termsVersion
        guideSeen = d.bool(forKey: Keys.guideSeen)
        appLang = d.string(forKey: Keys.appLang) ?? AppModel.systemLang()
        themeMode = d.string(forKey: Keys.theme) ?? "system"
        audioLang = d.string(forKey: Keys.audio) ?? ""
        subtitleLang = d.string(forKey: Keys.subtitle) ?? "off"
        if activePlaylist != nil { load(force: false) }
    }

    /// Looks up a string for the current UI language.
    func t(_ key: String, _ args: Any...) -> String {
        Strings.formatArray(appLang, key, args)
    }

    var library: Library? {
        if case .ready(let lib) = state { return lib }
        return nil
    }

    static let supportedLangs = ["tr", "en", "de", "es", "fr", "it", "nl", "pl", "pt"]

    private static func systemLang() -> String {
        let code = Locale.current.language.languageCode?.identifier ?? "en"
        return supportedLangs.contains(code) ? code : "en"
    }

    private static func newId() -> String {
        String(UUID().uuidString.replacingOccurrences(of: "-", with: "").lowercased().prefix(12))
    }

    // MARK: - List

    func load(force: Bool, keepOnFailure: Bool = true) {
        loadTask?.cancel()
        guard let playlist = activePlaylist else {
            state = .needUrl
            return
        }
        let previous = library
        state = .loading
        loadTask = Task {
            do {
                let lib = try await repo.load(id: playlist.id, urlString: playlist.url, forceDownload: force)
                if Task.isCancelled { return }
                state = .ready(lib)
            } catch {
                if Task.isCancelled { return }
                let text = friendlyError(error)
                if keepOnFailure, let previous {
                    state = .ready(previous)
                    message = t("err_refresh_failed", text)
                } else {
                    state = .error(text)
                }
            }
        }
    }

    // MARK: - Playlists

    private func savePlaylists() {
        if let data = try? JSONEncoder().encode(playlists) {
            UserDefaults.standard.set(data, forKey: Keys.playlists)
        }
    }

    private func setActive(_ id: String?) {
        activeId = id
        UserDefaults.standard.set(id, forKey: Keys.activeId)
    }

    func addPlaylist(name: String, url: String) {
        let trimmedName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let finalName = trimmedName.isEmpty ? "\(t("playlist_default_name")) \(playlists.count + 1)" : trimmedName
        let p = Playlist(id: AppModel.newId(), name: finalName, url: url.trimmingCharacters(in: .whitespacesAndNewlines))
        playlists.append(p)
        savePlaylists()
        setActive(p.id)
        load(force: true, keepOnFailure: false)
    }

    func updatePlaylist(id: String, name: String, url: String, forceReload: Bool = false) {
        guard let i = playlists.firstIndex(where: { $0.id == id }) else { return }
        let trimmedName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let newUrl = url.trimmingCharacters(in: .whitespacesAndNewlines)
        let urlChanged = playlists[i].url != newUrl
        if !trimmedName.isEmpty { playlists[i].name = trimmedName }
        playlists[i].url = newUrl
        savePlaylists()
        if urlChanged { repo.clearCache(id) }
        if id == activeId && (urlChanged || forceReload) {
            load(force: true, keepOnFailure: false)
        }
    }

    func removePlaylist(id: String) {
        playlists.removeAll { $0.id == id }
        repo.clearCache(id)
        savePlaylists()
        if id == activeId {
            setActive(playlists.first?.id)
            if activePlaylist != nil { load(force: false, keepOnFailure: false) } else { state = .needUrl }
        }
    }

    func selectPlaylist(_ id: String) {
        guard id != activeId, playlists.contains(where: { $0.id == id }) else { return }
        setActive(id)
        load(force: false, keepOnFailure: false)
    }

    func acceptTerms() {
        UserDefaults.standard.set(AppModel.termsVersion, forKey: Keys.termsVersion)
        termsAccepted = true
    }

    func markGuideSeen() {
        UserDefaults.standard.set(true, forKey: Keys.guideSeen)
        guideSeen = true
    }

    func friendlyError(_ error: Error) -> String {
        if let app = error as? AppError {
            return Strings.formatArray(appLang, app.key, app.args)
        }
        if let urlError = error as? URLError {
            switch urlError.code {
            case .timedOut:
                return t("err_timeout")
            case .cannotFindHost, .dnsLookupFailed, .notConnectedToInternet, .cannotConnectToHost, .networkConnectionLost:
                return t("err_unknown_host")
            case .badURL, .unsupportedURL:
                return t("err_bad_url")
            default:
                return urlError.localizedDescription
            }
        }
        let text = error.localizedDescription
        return text.isEmpty ? t("err_unknown") : text
    }

    // MARK: - Favorites

    func toggleFavorite(_ id: String) {
        if favorites.contains(id) {
            favorites.remove(id)
        } else {
            favorites.insert(id)
        }
        UserDefaults.standard.set(Array(favorites), forKey: Keys.favorites)
    }

    // MARK: - Watch history

    func resumePosition(_ id: String) -> Int {
        guard let e = history.first(where: { $0.stream.id == id }) else { return 0 }
        return e.finished ? 0 : e.positionMs
    }

    func recordProgress(stream: Stream, positionMs: Int, durationMs: Int) {
        guard stream.kind != .live, durationMs > 0 else { return }
        let finished = positionMs >= durationMs - 30_000
        if !finished && positionMs < 5_000 { return }
        let entry = HistoryEntry(
            stream: stream,
            positionMs: finished ? 0 : positionMs,
            durationMs: durationMs,
            finished: finished,
            updatedAt: Date()
        )
        var list = [entry] + history.filter { $0.stream.id != stream.id }
        if list.count > AppModel.maxHistory { list = Array(list.prefix(AppModel.maxHistory)) }
        history = list
        saveHistory()
    }

    func removeFromHistory(_ id: String) {
        history = history.filter { $0.stream.id != id }
        saveHistory()
    }

    func clearHistory() {
        history = []
        saveHistory()
    }

    private func saveHistory() {
        if let data = try? JSONEncoder().encode(history) {
            UserDefaults.standard.set(data, forKey: Keys.history)
        }
    }

    private static func loadHistory() -> [HistoryEntry] {
        guard let data = UserDefaults.standard.data(forKey: Keys.history),
              let list = try? JSONDecoder().decode([HistoryEntry].self, from: data)
        else { return [] }
        return list
    }
}
