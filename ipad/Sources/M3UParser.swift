import Foundation
import CryptoKit

/// Reads an M3U / M3U8 playlist line by line and splits the entries
/// into live TV, movies and series. (Same rules as M3uParser in the Android version.)
enum M3UParser {

    private static let attrRegex = try! NSRegularExpression(pattern: #"([\w-]+)="([^"]*)""#)

    // Patterns like "Show Name S01 E02" and "Show.Name.S01E02.720p"
    private static let episodeRegex = try! NSRegularExpression(
        pattern: #"^(.*?)[\s._\-]*(?<![A-Za-z])[Ss](\d{1,2})[\s._\-]*[EeXx](\d{1,3})(?!\d).*$"#
    )

    // The "Show Name 1. Sezon 2. Bölüm" (Turkish season/episode) pattern
    private static let episodeTrRegex = try! NSRegularExpression(
        pattern: #"^(.*?)[\s._\-]*(\d{1,2})\.?\s*Sezon[\s._\-]*(\d{1,3})\.?\s*B[öo]l[üu]m.*$"#,
        options: [.caseInsensitive]
    )

    private static let vodExtensions: Set<String> = [
        "mkv", "mp4", "avi", "mov", "m4v", "wmv", "flv", "mpg", "mpeg", "webm",
    ]
    private static let seriesGroupRegex = try! NSRegularExpression(
        pattern: "dizi|series|sezon|season|tv show", options: [.caseInsensitive])
    private static let movieGroupRegex = try! NSRegularExpression(
        pattern: "vod|movie|filmler|sinema|cinema", options: [.caseInsensitive])
    private static let liveGroupHint = try! NSRegularExpression(
        pattern: "kanal|channel|canl|live|7/24|24/7|radio|radyo", options: [.caseInsensitive])

    struct EpisodeInfo {
        let show: String
        let season: Int
        let number: Int
    }

    private final class ShowBuilder {
        let name: String
        let group: String
        var logo: String?
        var episodes: [Episode] = []
        init(name: String, group: String) {
            self.name = name
            self.group = group
        }
    }

    // MARK: - Pattern matching

    private static func captures(_ re: NSRegularExpression, in s: String) -> [String]? {
        let ns = s as NSString
        guard let m = re.firstMatch(in: s, range: NSRange(location: 0, length: ns.length)) else {
            return nil
        }
        var out: [String] = []
        for i in 1..<m.numberOfRanges {
            let r = m.range(at: i)
            out.append(r.location == NSNotFound ? "" : ns.substring(with: r))
        }
        return out
    }

    private static func matches(_ re: NSRegularExpression, _ s: String) -> Bool {
        re.firstMatch(in: s, range: NSRange(location: 0, length: (s as NSString).length)) != nil
    }

    static func matchEpisode(_ name: String) -> EpisodeInfo? {
        if let g = captures(episodeRegex, in: name), g.count == 3,
           let season = Int(g[1]), let number = Int(g[2]) {
            return EpisodeInfo(show: g[0].trimmingCharacters(in: .whitespaces), season: season, number: number)
        }
        if let g = captures(episodeTrRegex, in: name), g.count == 3,
           let season = Int(g[1]), let number = Int(g[2]) {
            return EpisodeInfo(show: g[0].trimmingCharacters(in: .whitespaces), season: season, number: number)
        }
        return nil
    }

    static func classify(name: String, group: String, url: String) -> Kind {
        let path = (url.components(separatedBy: "?").first ?? url).lowercased()
        if path.contains("/series/") { return .series }
        if path.contains("/movie/") { return .movie }
        if path.contains("/live/") { return .live }

        let lastSegment = path.components(separatedBy: "/").last ?? ""
        var ext = ""
        if let dot = lastSegment.lastIndex(of: ".") {
            ext = String(lastSegment[lastSegment.index(after: dot)...])
        }
        let g = group.lowercased()

        if vodExtensions.contains(ext) {
            return matchEpisode(name) != nil ? .series : .movie
        }
        if ext == "ts" || ext == "m3u8" || ext == "m3u" { return .live }

        // URLs without an extension: guess from the group name
        if matchEpisode(name) != nil && matches(seriesGroupRegex, g) { return .series }
        if matches(movieGroupRegex, g) && !matches(liveGroupHint, g) { return .movie }
        return .live
    }

    // MARK: - Parsing

    static func parse(fileURL: URL) async throws -> Library {
        var live: [Stream] = []
        var movies: [Stream] = []
        var order: [String] = []
        var builders: [String: ShowBuilder] = [:]

        var name: String? = nil
        var logo: String? = nil
        var group = ""
        var extGroup = ""

        for try await rawLine in fileURL.lines {
            let line = rawLine.trimmingCharacters(in: .whitespacesAndNewlines)
            if line.isEmpty { continue }

            if line.hasPrefix("#") {
                let upper = line.uppercased()
                if upper.hasPrefix("#EXTINF") {
                    let comma = firstUnquotedComma(line)
                    let attrs: String
                    var title: String
                    if let c = comma {
                        attrs = String(line[..<c])
                        title = String(line[line.index(after: c)...]).trimmingCharacters(in: .whitespaces)
                    } else {
                        attrs = line
                        title = ""
                    }
                    var tvgLogo: String? = nil
                    var groupTitle: String? = nil
                    var tvgName: String? = nil
                    let ns = attrs as NSString
                    for m in attrRegex.matches(in: attrs, range: NSRange(location: 0, length: ns.length)) {
                        let key = ns.substring(with: m.range(at: 1)).lowercased()
                        let value = ns.substring(with: m.range(at: 2))
                        switch key {
                        case "tvg-logo": tvgLogo = value
                        case "group-title": groupTitle = value
                        case "tvg-name": tvgName = value
                        default: break
                        }
                    }
                    if title.isEmpty { title = tvgName?.trimmingCharacters(in: .whitespaces) ?? "" }
                    name = title.isEmpty ? "–" : title
                    let trimmedLogo = tvgLogo?.trimmingCharacters(in: .whitespaces)
                    logo = (trimmedLogo?.lowercased().hasPrefix("http") == true) ? trimmedLogo : nil
                    group = groupTitle?.trimmingCharacters(in: .whitespaces) ?? ""
                    extGroup = ""
                } else if upper.hasPrefix("#EXTGRP:") {
                    extGroup = String(line.dropFirst("#EXTGRP:".count)).trimmingCharacters(in: .whitespaces)
                }
                continue
            }

            // URL line
            guard let title = name, line.contains("://") else { continue }

            // Entries without a category keep an empty group; the UI shows it as "Other"
            let g = group.isEmpty ? extGroup : group
            let id = stableId("\(title)|\(g)")

            switch classify(name: title, group: g, url: line) {
            case .live:
                live.append(Stream(id: id, name: title, url: line, logo: logo, group: g, kind: .live))
            case .movie:
                movies.append(Stream(id: id, name: title, url: line, logo: logo, group: g, kind: .movie))
            case .series:
                let info = matchEpisode(title)
                var showName = (info?.show.isEmpty == false) ? info!.show : title
                // "The.Office.US" -> "The Office US"
                if !showName.contains(" ") {
                    showName = showName.replacingOccurrences(of: ".", with: " ")
                        .replacingOccurrences(of: "_", with: " ")
                        .trimmingCharacters(in: .whitespaces)
                }
                let key = showName.lowercased()
                let builder: ShowBuilder
                if let existing = builders[key] {
                    builder = existing
                } else {
                    builder = ShowBuilder(name: showName, group: g)
                    builders[key] = builder
                    order.append(key)
                }
                if builder.logo == nil { builder.logo = logo }
                let season = info?.season ?? 1
                let number = info?.number ?? (builder.episodes.count + 1)
                let showId = "s_" + stableId(key)
                let stream = Stream(
                    id: id, name: title, url: line, logo: logo, group: g, kind: .series,
                    showId: showId, showName: showName, season: season, number: number
                )
                builder.episodes.append(Episode(stream: stream, season: season, number: number))
            }

            name = nil
            logo = nil
            group = ""
            extGroup = ""
        }

        let shows: [Show] = order.compactMap { key in
            guard let b = builders[key] else { return nil }
            let sorted = b.episodes.sorted {
                $0.season != $1.season ? $0.season < $1.season : $0.number < $1.number
            }
            return Show(id: "s_" + stableId(key), name: b.name, logo: b.logo, group: b.group, episodes: sorted)
        }
        return Library(live: live, movies: movies, shows: shows)
    }

    /// Finds the first comma outside quotes (the channel name may contain commas).
    private static func firstUnquotedComma(_ line: String) -> String.Index? {
        var inQuotes = false
        var i = line.startIndex
        while i < line.endIndex {
            let c = line[i]
            if c == "\"" {
                inQuotes.toggle()
            } else if c == "," && !inQuotes {
                return i
            }
            i = line.index(after: i)
        }
        return nil
    }

    private static func stableId(_ s: String) -> String {
        let digest = Insecure.MD5.hash(data: Data(s.utf8))
        return digest.prefix(8).map { String(format: "%02x", $0) }.joined()
    }
}
