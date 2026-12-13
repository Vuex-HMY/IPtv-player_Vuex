package com.iptv.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/** Current UI language ("tr", "en", "de", "es", "fr", "it", "nl", "pl", "pt"). Provided at the root composable. */
val LocalLang = staticCompositionLocalOf { "tr" }

/** Looks up a string for the current UI language. Placeholders: {0}, {1}, {2} */
@Composable
fun t(key: String, vararg args: Any): String = Strings.format(LocalLang.current, key, *args)

/** UI language options: each language is shown by its own name. */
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

/** Language codes offered for audio and subtitle preferences. */
val LANGUAGES: List<String> = listOf(
    "tr", "en", "de", "fr", "es", "it", "ar", "ru", "nl", "pl", "pt", "ku", "az",
)

// From ISO 639-2/B codes to ISO 639-2/T codes (Android understands these)
private val bibliographicCodes = mapOf(
    "ger" to "deu", "fre" to "fra", "dut" to "nld", "gre" to "ell", "chi" to "zho",
    "cze" to "ces", "rum" to "ron", "slo" to "slk", "per" to "fas", "alb" to "sqi", "arm" to "hye",
)

/** Converts a language code ("tr", "tur", "eng" ...) to its name in the UI language; null if unknown. */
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
