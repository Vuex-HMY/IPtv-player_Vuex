import Foundation

final class PlaylistRepository {

    private func cacheURL(_ id: String) -> URL {
        let base = (try? FileManager.default.url(
            for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: true
        )) ?? FileManager.default.temporaryDirectory
        return base.appendingPathComponent("playlist_\(id).m3u")
    }

    func hasCache(_ id: String) -> Bool {
        let attrs = try? FileManager.default.attributesOfItem(atPath: cacheURL(id).path)
        return ((attrs?[.size] as? NSNumber)?.intValue ?? 0) > 0
    }

    func clearCache(_ id: String) {
        try? FileManager.default.removeItem(at: cacheURL(id))
    }

    /// If `forceDownload` is false and a cache exists, the network is not used.
    func load(id: String, urlString: String, forceDownload: Bool) async throws -> Library {
        let cache = cacheURL(id)
        if forceDownload || !hasCache(id) {
            try await download(urlString: urlString, to: cache)
        }
        let library = try await Task.detached(priority: .userInitiated) {
            try await M3UParser.parse(fileURL: cache)
        }.value
        if library.isEmpty {
            try? FileManager.default.removeItem(at: cache)
            throw AppError(key: "err_empty_list")
        }
        return library
    }

    private func download(urlString: String, to destination: URL) async throws {
        guard let url = URL(string: urlString.trimmingCharacters(in: .whitespacesAndNewlines)),
              let scheme = url.scheme?.lowercased(), scheme == "http" || scheme == "https"
        else {
            throw AppError(key: "err_bad_url")
        }

        var request = URLRequest(url: url)
        request.setValue(Config.userAgent, forHTTPHeaderField: "User-Agent")
        request.timeoutInterval = 60

        let configuration = URLSessionConfiguration.ephemeral
        configuration.timeoutIntervalForResource = 600
        let session = URLSession(configuration: configuration)

        let (tempURL, response) = try await session.download(for: request)
        if let http = response as? HTTPURLResponse, !(200..<300).contains(http.statusCode) {
            throw AppError(key: "err_http", args: ["\(http.statusCode)"])
        }

        let fm = FileManager.default
        try? fm.removeItem(at: destination)
        try fm.moveItem(at: tempURL, to: destination)
    }
}
