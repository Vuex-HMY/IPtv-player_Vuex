import SwiftUI

struct ShowDetailView: View {
    @EnvironmentObject var model: AppModel
    let show: Show
    let play: ([Stream], Int) -> Void

    @State private var season: Int

    init(show: Show, play: @escaping ([Stream], Int) -> Void) {
        self.show = show
        self.play = play
        _season = State(initialValue: show.seasons.first ?? 1)
    }

    private var episodes: [Episode] { show.episodes.filter { $0.season == season } }
    private var allStreams: [Stream] { show.episodes.map { $0.stream } }

    var body: some View {
        List {
            HStack(spacing: 16) {
                LogoView(url: show.logo, systemImage: "rectangle.stack", size: 96)
                VStack(alignment: .leading, spacing: 4) {
                    Text(show.name).font(.title3.bold())
                    Text(model.t("seasons_episodes", show.seasons.count, show.episodes.count))
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
            }
            .padding(.vertical, 6)

            if show.seasons.count > 1 {
                Picker("", selection: $season) {
                    ForEach(show.seasons, id: \.self) { s in
                        Text(model.t("season_n", s)).tag(s)
                    }
                }
                .pickerStyle(.menu)
            }

            ForEach(episodes) { ep in
                Button {
                    let index = show.episodes.firstIndex(where: { $0.id == ep.id }) ?? 0
                    // Tüm bölümler kuyruğa girer; "sonraki" düğmesi bir sonraki bölüme geçer
                    play(allStreams, index)
                } label: {
                    HStack(spacing: 12) {
                        Image(systemName: "play.fill").foregroundStyle(.tint)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(model.t("episode_n", ep.number)).font(.body)
                            Text(ep.stream.name)
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                                .lineLimit(1)
                        }
                        Spacer()
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
        }
        .listStyle(.plain)
        .navigationTitle(show.name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    model.toggleFavorite(show.id)
                } label: {
                    Image(systemName: model.favorites.contains(show.id) ? "star.fill" : "star")
                }
                .accessibilityLabel(model.t("favorite"))
            }
        }
    }
}
