import SwiftUI

// MARK: - Ana ekran (sekmeler)

struct HomeView: View {
    @EnvironmentObject var model: AppModel
    let library: Library

    @State private var tab = 0
    @State private var showSettings = false
    @State private var playing: PlayRequest?

    var body: some View {
        TabView(selection: $tab) {
            CatalogTab(kind: .live, onlyFavorites: false, library: library, play: play, openSettings: openSettings)
                .tabItem { Label(model.t("tab_live"), systemImage: "tv") }
                .tag(0)
            CatalogTab(kind: .movie, onlyFavorites: false, library: library, play: play, openSettings: openSettings)
                .tabItem { Label(model.t("tab_movies"), systemImage: "film") }
                .tag(1)
            CatalogTab(kind: .series, onlyFavorites: false, library: library, play: play, openSettings: openSettings)
                .tabItem { Label(model.t("tab_series"), systemImage: "rectangle.stack") }
                .tag(2)
            HistoryTab(library: library, play: play, openSettings: openSettings)
                .tabItem { Label(model.t("tab_history"), systemImage: "clock.arrow.circlepath") }
                .tag(3)
            CatalogTab(kind: .live, onlyFavorites: true, library: library, play: play, openSettings: openSettings)
                .tabItem { Label(model.t("tab_favorites"), systemImage: "star") }
                .tag(4)
        }
        .sheet(isPresented: $showSettings) {
            SettingsView(library: library).environmentObject(model)
        }
        .fullScreenCover(item: $playing) { request in
            PlayerScreen(request: request).environmentObject(model)
        }
    }

    private func play(_ items: [Stream], _ index: Int) {
        playing = PlayRequest(items: items, startIndex: index)
    }

    private func openSettings() {
        showSettings = true
    }
}

private func groupLabel(_ name: String, _ model: AppModel) -> String {
    name.isEmpty ? model.t("other") : name
}

/// Kanal listesinde zaplama için seçilen kanalın etrafındaki ±100 kanalı kuyruğa koyar.
private func playWindow(_ items: [Stream], _ index: Int, _ play: ([Stream], Int) -> Void) {
    let from = max(index - 100, 0)
    let to = min(index + 101, items.count)
    play(Array(items[from..<to]), index - from)
}

// MARK: - Canlı TV / Filmler / Diziler / Favoriler

struct CatalogTab: View {
    @EnvironmentObject var model: AppModel
    let kind: Kind
    let onlyFavorites: Bool
    let library: Library
    let play: ([Stream], Int) -> Void
    let openSettings: () -> Void

    @State private var favKind: Kind = .live
    @State private var query = ""
    @State private var group: String? = nil
    @State private var showGroups = false
    @State private var path: [String] = []

    private var effectiveKind: Kind { onlyFavorites ? favKind : kind }

    private var title: String {
        if onlyFavorites { return model.t("tab_favorites") }
        switch kind {
        case .live: return model.t("tab_live")
        case .movie: return model.t("tab_movies")
        case .series: return model.t("tab_series")
        }
    }

    private var groups: [GroupInfo] {
        switch effectiveKind {
        case .live: return library.liveGroups
        case .movie: return library.movieGroups
        case .series: return library.showGroups
        }
    }

    var body: some View {
        let q = query.trimmingCharacters(in: .whitespaces)
        let favs: Set<String>? = onlyFavorites ? model.favorites : nil
        let streams = filteredStreams(q: q, favs: favs)
        let shows = filteredShows(q: q, favs: favs)

        NavigationStack(path: $path) {
            VStack(spacing: 0) {
                if onlyFavorites {
                    Picker("", selection: $favKind) {
                        Text(model.t("tab_live")).tag(Kind.live)
                        Text(model.t("tab_movies")).tag(Kind.movie)
                        Text(model.t("tab_series")).tag(Kind.series)
                    }
                    .pickerStyle(.segmented)
                    .padding(.horizontal)
                    .padding(.top, 8)
                }
                filterBar(count: effectiveKind == .series ? shows.count : streams.count)
                content(streams: streams, shows: shows, searching: !q.isEmpty)
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .searchable(text: $query, prompt: model.t("search_hint"))
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    TopBarActions(openSettings: openSettings)
                }
            }
            .navigationDestination(for: String.self) { showId in
                if let show = library.showsById[showId] {
                    ShowDetailView(show: show, play: play)
                }
            }
        }
        .onChange(of: favKind) { group = nil }
        .sheet(isPresented: $showGroups) {
            GroupPickerSheet(groups: groups, selected: $group).environmentObject(model)
        }
    }

    private func filteredStreams(q: String, favs: Set<String>?) -> [Stream] {
        guard effectiveKind != .series else { return [] }
        let source = effectiveKind == .live ? library.live : library.movies
        return source.filter { s in
            (group == nil || s.group == group)
                && (favs == nil || favs!.contains(s.id))
                && (q.isEmpty || s.name.localizedCaseInsensitiveContains(q))
        }
    }

    private func filteredShows(q: String, favs: Set<String>?) -> [Show] {
        guard effectiveKind == .series else { return [] }
        return library.shows.filter { s in
            (group == nil || s.group == group)
                && (favs == nil || favs!.contains(s.id))
                && (q.isEmpty || s.name.localizedCaseInsensitiveContains(q))
        }
    }

    private func filterBar(count: Int) -> some View {
        HStack {
            Button {
                showGroups = true
            } label: {
                Label(
                    group.map { groupLabel($0, model) } ?? model.t("all_categories"),
                    systemImage: "line.3.horizontal.decrease.circle"
                )
                .lineLimit(1)
            }
            .buttonStyle(.bordered)
            Spacer()
            Text(model.t("items_count", count))
                .font(.footnote)
                .foregroundStyle(.secondary)
        }
        .padding(.horizontal)
        .padding(.vertical, 8)
    }

    @ViewBuilder
    private func content(streams: [Stream], shows: [Show], searching: Bool) -> some View {
        let count = effectiveKind == .series ? shows.count : streams.count
        if count == 0 {
            EmptyHint(text: searching ? model.t("no_results")
                      : (onlyFavorites ? model.t("no_favorites") : model.t("nothing_here")))
        } else if effectiveKind == .live {
            List {
                ForEach(Array(streams.enumerated()), id: \.element.id) { index, s in
                    LiveRow(
                        stream: s,
                        favorite: model.favorites.contains(s.id),
                        onTap: { playWindow(streams, index, play) },
                        onFavorite: { model.toggleFavorite(s.id) }
                    )
                }
            }
            .listStyle(.plain)
        } else if effectiveKind == .movie {
            ScrollView {
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 130), spacing: 12)], spacing: 16) {
                    ForEach(streams) { s in
                        PosterCard(
                            title: s.name, logo: s.logo, systemImage: "film",
                            favorite: model.favorites.contains(s.id),
                            onTap: { play([s], 0) },
                            onFavorite: { model.toggleFavorite(s.id) }
                        )
                    }
                }
                .padding(12)
            }
        } else {
            ScrollView {
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 130), spacing: 12)], spacing: 16) {
                    ForEach(shows) { show in
                        PosterCard(
                            title: show.name, logo: show.logo, systemImage: "rectangle.stack",
                            favorite: model.favorites.contains(show.id),
                            onTap: { path.append(show.id) },
                            onFavorite: { model.toggleFavorite(show.id) }
                        )
                    }
                }
                .padding(12)
            }
        }
    }
}

// MARK: - İzleme geçmişi

struct HistoryTab: View {
    @EnvironmentObject var model: AppModel
    let library: Library
    let play: ([Stream], Int) -> Void
    let openSettings: () -> Void

    @State private var query = ""
    @State private var confirmClear = false

    var body: some View {
        let q = query.trimmingCharacters(in: .whitespaces)
        let visible = model.history.filter { e in
            q.isEmpty
                || e.stream.name.localizedCaseInsensitiveContains(q)
                || (e.stream.showName?.localizedCaseInsensitiveContains(q) ?? false)
        }

        NavigationStack {
            Group {
                if visible.isEmpty {
                    EmptyHint(text: q.isEmpty ? model.t("history_empty") : model.t("no_results"))
                } else {
                    List {
                        ForEach(visible) { entry in
                            HistoryRow(entry: entry)
                                .contentShape(Rectangle())
                                .onTapGesture { playEntry(entry) }
                                .swipeActions {
                                    Button(role: .destructive) {
                                        model.removeFromHistory(entry.stream.id)
                                    } label: {
                                        Label(model.t("remove_from_history"), systemImage: "trash")
                                    }
                                }
                        }
                    }
                    .listStyle(.plain)
                }
            }
            .navigationTitle(model.t("tab_history"))
            .navigationBarTitleDisplayMode(.inline)
            .searchable(text: $query, prompt: model.t("search_hint"))
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    if !model.history.isEmpty {
                        Button { confirmClear = true } label: { Image(systemName: "trash") }
                            .accessibilityLabel(model.t("clear_history"))
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    TopBarActions(openSettings: openSettings)
                }
            }
            .confirmationDialog(
                model.t("clear_history_title"),
                isPresented: $confirmClear,
                titleVisibility: .visible
            ) {
                Button(model.t("clear"), role: .destructive) { model.clearHistory() }
                Button(model.t("cancel"), role: .cancel) {}
            } message: {
                Text(model.t("clear_history_msg"))
            }
        }
    }

    /// Dizi bölümüyse dizinin tüm bölümleri kuyruğa girer ve kayıtlı bölümden başlanır.
    private func playEntry(_ entry: HistoryEntry) {
        let s = entry.stream
        if let showId = s.showId, let show = library.showsById[showId] {
            let items = show.episodes.map { $0.stream }
            if let index = items.firstIndex(where: { $0.id == s.id }) {
                play(items, index)
                return
            }
        }
        play([s], 0)
    }
}

struct HistoryRow: View {
    @EnvironmentObject var model: AppModel
    let entry: HistoryEntry

    var body: some View {
        let s = entry.stream
        let isSeries = s.kind == .series
        HStack(spacing: 12) {
            LogoView(url: s.logo, systemImage: isSeries ? "rectangle.stack" : "film", size: 56)
            VStack(alignment: .leading, spacing: 3) {
                Text(isSeries ? (s.showName ?? s.name) : s.name)
                    .font(.body)
                    .lineLimit(1)
                Text(isSeries ? model.t("season_episode", s.season, s.number) : groupLabel(s.group, model))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                ProgressView(value: entry.progress)
                    .padding(.top, 2)
                Text(entry.finished ? model.t("watched") : model.t("left_off_at", formatTime(entry.positionMs)))
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 4)
    }
}

// MARK: - Ortak parçalar

struct EmptyHint: View {
    let text: String

    var body: some View {
        VStack {
            Spacer()
            Text(text)
                .multilineTextAlignment(.center)
                .foregroundStyle(.secondary)
                .padding(32)
            Spacer()
        }
        .frame(maxWidth: .infinity)
    }
}

struct LogoView: View {
    let url: String?
    let systemImage: String
    let size: CGFloat

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 8).fill(Color(.secondarySystemFill))
            Image(systemName: systemImage)
                .foregroundStyle(.secondary.opacity(0.6))
            if let url, let u = URL(string: url) {
                AsyncImage(url: u) { phase in
                    if case .success(let image) = phase {
                        image.resizable().scaledToFit().padding(4)
                    }
                }
            }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }
}

struct LiveRow: View {
    @EnvironmentObject var model: AppModel
    let stream: Stream
    let favorite: Bool
    let onTap: () -> Void
    let onFavorite: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            LogoView(url: stream.logo, systemImage: "tv", size: 48)
            VStack(alignment: .leading, spacing: 2) {
                Text(stream.name).font(.body).lineLimit(1)
                Text(groupLabel(stream.group, model))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
            Spacer()
            Button(action: onFavorite) {
                Image(systemName: favorite ? "star.fill" : "star")
                    .foregroundStyle(favorite ? Color.yellow : Color.secondary)
                    .frame(width: 44, height: 44)
            }
            .buttonStyle(.borderless)
            .accessibilityLabel(model.t("favorite"))
        }
        .contentShape(Rectangle())
        .onTapGesture(perform: onTap)
    }
}

struct PosterCard: View {
    let title: String
    let logo: String?
    let systemImage: String
    let favorite: Bool
    let onTap: () -> Void
    let onFavorite: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            ZStack(alignment: .topTrailing) {
                Color(.secondarySystemFill)
                    .aspectRatio(2.0 / 3.0, contentMode: .fit)
                    .overlay {
                        ZStack {
                            Image(systemName: systemImage)
                                .font(.largeTitle)
                                .foregroundStyle(.secondary.opacity(0.6))
                            if let logo, let u = URL(string: logo) {
                                AsyncImage(url: u) { phase in
                                    if case .success(let image) = phase {
                                        image.resizable().scaledToFill()
                                    }
                                }
                            }
                        }
                    }
                    .clipped()
                    .clipShape(RoundedRectangle(cornerRadius: 10))

                Button(action: onFavorite) {
                    Image(systemName: favorite ? "star.fill" : "star")
                        .font(.footnote)
                        .foregroundStyle(favorite ? Color.yellow : Color.white)
                        .frame(width: 30, height: 30)
                        .background(Circle().fill(Color.black.opacity(0.55)))
                }
                .buttonStyle(.plain)
                .padding(6)
            }
            Text(title)
                .font(.caption)
                .lineLimit(2)
        }
        .contentShape(Rectangle())
        .onTapGesture(perform: onTap)
    }
}

struct GroupPickerSheet: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    let groups: [GroupInfo]
    @Binding var selected: String?

    @State private var filter = ""

    var body: some View {
        let f = filter.trimmingCharacters(in: .whitespaces)
        let visible = f.isEmpty ? groups : groups.filter { $0.name.localizedCaseInsensitiveContains(f) }

        NavigationStack {
            List {
                Button {
                    selected = nil
                    dismiss()
                } label: {
                    row(name: model.t("all_categories"), count: nil, isSelected: selected == nil)
                }
                ForEach(visible, id: \.name) { g in
                    Button {
                        selected = g.name
                        dismiss()
                    } label: {
                        row(name: groupLabel(g.name, model), count: g.count, isSelected: selected == g.name)
                    }
                }
            }
            .listStyle(.plain)
            .searchable(text: $filter, prompt: model.t("search_category"))
            .navigationTitle(model.t("pick_category"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(model.t("close")) { dismiss() }
                }
            }
        }
    }

    private func row(name: String, count: Int?, isSelected: Bool) -> some View {
        HStack {
            Text(name)
                .foregroundStyle(isSelected ? Color.accentColor : Color.primary)
                .lineLimit(2)
            Spacer()
            if let count {
                Text("\(count)").font(.footnote).foregroundStyle(.secondary)
            }
        }
        .contentShape(Rectangle())
    }
}


/// Üst çubuk sağ tarafı: (birden fazla playlist varsa) liste değiştirici + ayarlar.
struct TopBarActions: View {
    @EnvironmentObject var model: AppModel
    let openSettings: () -> Void

    var body: some View {
        HStack {
            if model.playlists.count > 1 {
                Menu {
                    ForEach(model.playlists) { p in
                        Button {
                            model.selectPlaylist(p.id)
                        } label: {
                            if p.id == model.activeId {
                                Label(p.name, systemImage: "checkmark")
                            } else {
                                Text(p.name)
                            }
                        }
                    }
                } label: {
                    Image(systemName: "rectangle.stack.badge.play")
                }
                .accessibilityLabel(model.t("switch_playlist"))
            }
            Button(action: openSettings) { Image(systemName: "gearshape") }
                .accessibilityLabel(model.t("settings"))
        }
    }
}
