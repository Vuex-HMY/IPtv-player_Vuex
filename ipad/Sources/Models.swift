import Foundation

enum Kind: String, Codable, Sendable {
    case live, movie, series
}

/// Listedeki tek bir oynatılabilir giriş (kanal, film veya dizi bölümü).
struct Stream: Identifiable, Hashable, Codable, Sendable {
    let id: String
    let name: String
    let url: String
    let logo: String?
    let group: String
    let kind: Kind
    // Yalnızca dizi bölümleri için dolu
    var showId: String? = nil
    var showName: String? = nil
    var season: Int = 0
    var number: Int = 0
}

struct Episode: Identifiable, Hashable, Sendable {
    let stream: Stream
    let season: Int
    let number: Int
    var id: String { stream.id }
}

struct Show: Identifiable, Sendable {
    let id: String
    let name: String
    let logo: String?
    let group: String
    let episodes: [Episode]

    var seasons: [Int] { Array(Set(episodes.map { $0.season })).sorted() }
}

struct GroupInfo: Hashable, Sendable {
    let name: String
    let count: Int
}

/// İzleme geçmişindeki bir kayıt (film veya dizi bölümü) ve kalınan yer.
struct HistoryEntry: Identifiable, Codable, Sendable {
    var stream: Stream
    var positionMs: Int
    var durationMs: Int
    var finished: Bool
    var updatedAt: Date

    var id: String { stream.id }

    var progress: Double {
        if finished { return 1 }
        if durationMs > 0 { return min(max(Double(positionMs) / Double(durationMs), 0), 1) }
        return 0
    }
}

struct Library: Sendable {
    let live: [Stream]
    let movies: [Stream]
    let shows: [Show]
    let liveGroups: [GroupInfo]
    let movieGroups: [GroupInfo]
    let showGroups: [GroupInfo]
    let showsById: [String: Show]

    init(live: [Stream], movies: [Stream], shows: [Show]) {
        self.live = live
        self.movies = movies
        self.shows = shows
        self.liveGroups = Library.countGroups(live.map { $0.group })
        self.movieGroups = Library.countGroups(movies.map { $0.group })
        self.showGroups = Library.countGroups(shows.map { $0.group })
        var byId: [String: Show] = [:]
        for show in shows { byId[show.id] = show }
        self.showsById = byId
    }

    var isEmpty: Bool { live.isEmpty && movies.isEmpty && shows.isEmpty }

    private static func countGroups(_ names: [String]) -> [GroupInfo] {
        var order: [String] = []
        var counts: [String: Int] = [:]
        for n in names {
            if let c = counts[n] {
                counts[n] = c + 1
            } else {
                counts[n] = 1
                order.append(n)
            }
        }
        return order.map { GroupInfo(name: $0, count: counts[$0] ?? 0) }
    }
}

/// Oynatıcıya verilen kuyruk: `items` listesinden `startIndex`. sıradaki ile başlar.
struct PlayRequest: Identifiable {
    let id = UUID()
    let items: [Stream]
    let startIndex: Int
}

/// Kullanıcının eklediği, isimli bir M3U listesi.
struct Playlist: Identifiable, Codable, Hashable, Sendable {
    let id: String
    var name: String
    var url: String
}
