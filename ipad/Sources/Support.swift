import Foundation

enum Config {
    /// Liste indirirken ve yayın açarken gönderilen User-Agent.
    /// Sağlayıcın belirli bir istemci kimliği istiyorsa burayı değiştir (ör. "VLC/3.0.20 LibVLC/3.0.20").
    static let userAgent = "IPTVPlayer/1.0 (iOS)"
}

/// Bilinen bir hata: `key` metin tablosundaki anahtardır, çeviriyi arayüz yapar.
struct AppError: Error {
    let key: String
    var args: [String] = []
}

extension Strings {
    /// Yer tutucuları ({0}, {1}, ...) dizi ile doldurur.
    static func formatArray(_ lang: String, _ key: String, _ args: [Any]) -> String {
        var s = get(lang, key)
        for (i, a) in args.enumerated() {
            s = s.replacingOccurrences(of: "{\(i)}", with: "\(a)")
        }
        return s
    }
}

/// Arayüz dili seçenekleri: her dil kendi adıyla gösterilir.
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

/// Ses ve altyazı tercihlerinde sunulan dil kodları.
let preferenceLanguages: [String] = [
    "tr", "en", "de", "fr", "es", "it", "ar", "ru", "nl", "pl", "pt", "ku", "az",
]

/// Dil kodunun arayüz dilindeki adı (ör. "tr" -> "Türkçe" / "Turkish" / "Türkisch").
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

/// Altyazı dosyasını UTF-8 metne çevirir (Türkçe .srt dosyaları çoğu zaman Windows-1254'tür).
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
