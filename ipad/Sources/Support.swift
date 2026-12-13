import Foundation

enum Config {
    /// User-Agent sent when downloading the list and opening streams.
    /// If your provider requires a specific client identifier, change it here (e.g. "VLC/3.0.20 LibVLC/3.0.20").
    static let userAgent = "IPTVPlayer/1.0 (iOS)"
}

/// A known error: `key` is the string-table key; the UI does the translation.
struct AppError: Error {
    let key: String
    var args: [String] = []
}

extension Strings {
    /// Fills the placeholders ({0}, {1}, ...) from an array.
    static func formatArray(_ lang: String, _ key: String, _ args: [Any]) -> String {
        var s = get(lang, key)
        for (i, a) in args.enumerated() {
            s = s.replacingOccurrences(of: "{\(i)}", with: "\(a)")
        }
        return s
    }
}

/// UI language options: each language is shown by its own name.
struct LangOption: Identifiable {
    let code: String
    let name: String
    var id: String { code }
}

let appLanguages: [LangOption] = [
    LangOption(code: "tr", name: "Türkçe"),
    LangOption(code: "en", name: "English"),
    LangOption(code: "de", name: "Deutsch"),
    LangOption(code: "es", name: "Español"),
    LangOption(code: "fr", name: "Français"),
    LangOption(code: "it", name: "Italiano"),
    LangOption(code: "nl", name: "Nederlands"),
    LangOption(code: "pl", name: "Polski"),
    LangOption(code: "pt", name: "Português"),
]

/// Language codes offered for audio and subtitle preferences.
let preferenceLanguages: [String] = [
    "tr", "en", "de", "fr", "es", "it", "ar", "ru", "nl", "pl", "pt", "ku", "az",
]

/// Name of a language code in the UI language (e.g. "tr" -> "Türkçe" / "Turkish" / "Türkisch").
func languageName(_ code: String, uiLang: String) -> String {
    let name = Locale(identifier: uiLang).localizedString(forLanguageCode: code) ?? code
    return name.prefix(1).uppercased() + name.dropFirst()
}

func formatTime(_ ms: Int) -> String {
    let total = max(0, ms / 1000)
    let h = total / 3600
    let m = (total % 3600) / 60
    let s = total % 60
    return h > 0 ? String(format: "%d:%02d:%02d", h, m, s) : String(format: "%d:%02d", m, s)
}

/// Converts a subtitle file to UTF-8 text (Turkish .srt files are often Windows-1254).
enum SubtitleDecoder {
    static func decode(_ data: Data) -> String {
        if data.count >= 2 {
            let b0 = data[data.startIndex]
            let b1 = data[data.startIndex + 1]
            if (b0 == 0xFF && b1 == 0xFE) || (b0 == 0xFE && b1 == 0xFF),
               let s = String(data: data, encoding: .utf16) {
                return s
            }
        }
        var body = data
        if data.count >= 3,
           data[data.startIndex] == 0xEF, data[data.startIndex + 1] == 0xBB, data[data.startIndex + 2] == 0xBF {
            body = data.dropFirst(3)
        }
        if let s = String(data: body, encoding: .utf8) { return s }
        if let s = String(data: body, encoding: .windowsCP1254) { return s }
        return String(decoding: body, as: UTF8.self)
    }
}
