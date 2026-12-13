package com.iptv.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/** Arayüzün o anki dili ("tr", "en", "de", "es", "fr", "it", "nl", "pl", "pt"). Kök bileşende sağlanır. */
val LocalLang = staticCompositionLocalOf { "tr" }

/** Metin tablosundan o anki arayüz diline göre metin getirir. Yer tutucular: {0}, {1}, {2} */
@Composable
fun t(key: String, vararg args: Any): String = Strings.format(LocalLang.current, key, *args)

/** Arayüz dili seçenekleri: her dil kendi adıyla gösterilir. */
val APP_LANGUAGES: List<Pair<String, String>> = listOf(
    "tr" to "Türkçe",
    "en" to "English",
    "de" to "Deutsch",
    "es" to "Español",
    "fr" to "Français",
    "it" to "Italiano",
    "nl" to "Nederlands",
    "pl" to "Polski",
    "pt" to "Português",
)

/** Ses ve altyazı tercihlerinde sunulan dil kodları. */
val LANGUAGES: List<String> = listOf(
    "tr", "en", "de", "fr", "es", "it", "ar", "ru", "nl", "pl", "pt", "ku", "az",
)

// ISO 639-2/B kodlarından ISO 639-2/T kodlarına (Android bunları tanır)
private val bibliographicCodes = mapOf(
    "ger" to "deu", "fre" to "fra", "dut" to "nld", "gre" to "ell", "chi" to "zho",
    "cze" to "ces", "rum" to "ron", "slo" to "slk", "per" to "fas", "alb" to "sqi", "arm" to "hye",
)

/** Dil kodunu ("tr", "tur", "eng" ...) arayüz dilindeki ada çevirir; bilinmiyorsa null. */
fun languageName(code: String?, uiLang: String): String? {
    if (code.isNullOrBlank() || code.equals("und", ignoreCase = true)) return null
    val uiLocale = Locale.forLanguageTag(uiLang)
    val normalized = bibliographicCodes[code.lowercase()] ?: code
    val name = Locale.forLanguageTag(normalized).getDisplayLanguage(uiLocale)
    return if (name.isBlank() || name.equals(normalized, ignoreCase = true)) {
        code.uppercase()
    } else {
        name.replaceFirstChar { it.titlecase(uiLocale) }
    }
}
