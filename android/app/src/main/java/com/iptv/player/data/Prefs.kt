package com.iptv.player.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("iptv_prefs", Context.MODE_PRIVATE)

    // ---- Playlistler ----------------------------------------------------------------------

    /**
     * Kayıtlı playlistler. Eski sürümlerde tek bir link saklanıyordu ("playlist_url");
     * böyle bir kayıt varsa ilk açılışta "Playlist 1" adıyla playlist'e dönüştürülür.
     */
    fun playlists(): List<Playlist> {
        val raw = sp.getString("playlists_json", null)
        if (raw != null) {
            return try {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Playlist(o.getString("id"), o.getString("name"), o.getString("url"))
                }
            } catch (e: Exception) {
                emptyList()
            }
        }
        val legacy = sp.getString("playlist_url", "") ?: ""
        if (legacy.isNotBlank()) {
            val migrated = listOf(Playlist(newId(), "Playlist 1", legacy))
            savePlaylists(migrated)
            activePlaylistId = migrated[0].id
            sp.edit().remove("playlist_url").apply()
            return migrated
        }
        return emptyList()
    }

    fun savePlaylists(list: List<Playlist>) {
        val arr = JSONArray()
        for (p in list) {
            arr.put(JSONObject().put("id", p.id).put("name", p.name).put("url", p.url))
        }
        sp.edit().putString("playlists_json", arr.toString()).apply()
    }

    var activePlaylistId: String?
        get() = sp.getString("active_playlist", null)
        set(value) {
            sp.edit().putString("active_playlist", value).apply()
        }

    // ---- Görünüm ve dil -------------------------------------------------------------------

    /** "system" (cihaz ayarına göre), "light" veya "dark" */
    var themeMode: String
        get() = sp.getString("theme_mode", "system") ?: "system"
        set(value) {
            sp.edit().putString("theme_mode", value).apply()
        }

    /** Arayüz dili. Seçilmediyse cihaz dili (desteklenmiyorsa İngilizce). */
    var appLang: String
        get() = sp.getString("app_lang", null) ?: systemLang()
        set(value) {
            sp.edit().putString("app_lang", value).apply()
        }

    // ---- İlk açılış ----------------------------------------------------------------------

    /** Kabul edilen kullanım şartları sürümü. Şartlar değişirse [TERMS_VERSION] artırılır ve yeniden sorulur. */
    var termsAcceptedVersion: Int
        get() = sp.getInt("terms_version", 0)
        set(value) {
            sp.edit().putInt("terms_version", value).apply()
        }

    var allowInvalidSsl: Boolean
        get() = prefs.getBoolean("allow_invalid_ssl", false)
        set(v) = prefs.edit().putBoolean("allow_invalid_ssl", v).apply()

    var guideSeen: Boolean
        get() = sp.getBoolean("guide_seen", false)
        set(value) {
            sp.edit().putBoolean("guide_seen", value).apply()
        }

    // ---- Oynatma tercihleri --------------------------------------------------------------

    /** "" = otomatik, aksi halde dil kodu (tr, en, ...) */
    var audioLang: String
        get() = sp.getString("audio_lang", "") ?: ""
        set(value) {
            sp.edit().putString("audio_lang", value).apply()
        }

    /** "off" = kapalı, aksi halde dil kodu */
    var subtitleLang: String
        get() = sp.getString("subtitle_lang", "off") ?: "off"
        set(value) {
            sp.edit().putString("subtitle_lang", value).apply()
        }

    fun favorites(): Set<String> = HashSet(sp.getStringSet("favorites", emptySet()) ?: emptySet())

    fun saveFavorites(set: Set<String>) {
        sp.edit().putStringSet("favorites", HashSet(set)).apply()
    }

    // ---- İzleme geçmişi -------------------------------------------------------------------

    fun history(): List<HistoryEntry> {
        val raw = sp.getString("history_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<HistoryEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val kind = runCatching { Kind.valueOf(o.getString("kind")) }.getOrDefault(Kind.MOVIE)
                val stream = Stream(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    url = o.getString("url"),
                    logo = o.optString("logo", "").ifEmpty { null },
                    group = o.optString("group", ""),
                    kind = kind,
                    showId = o.optString("showId", "").ifEmpty { null },
                    showName = o.optString("showName", "").ifEmpty { null },
                    season = o.optInt("season", 0),
                    number = o.optInt("number", 0),
                )
                out.add(
                    HistoryEntry(
                        stream = stream,
                        positionMs = o.optLong("pos", 0L),
                        durationMs = o.optLong("dur", 0L),
                        finished = o.optBoolean("fin", false),
                        updatedAt = o.optLong("at", 0L),
                    )
                )
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveHistory(list: List<HistoryEntry>) {
        val arr = JSONArray()
        for (e in list) {
            val s = e.stream
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("url", s.url)
                    .put("logo", s.logo ?: "")
                    .put("group", s.group)
                    .put("kind", s.kind.name)
                    .put("showId", s.showId ?: "")
                    .put("showName", s.showName ?: "")
                    .put("season", s.season)
                    .put("number", s.number)
                    .put("pos", e.positionMs)
                    .put("dur", e.durationMs)
                    .put("fin", e.finished)
                    .put("at", e.updatedAt)
            )
        }
        sp.edit().putString("history_json", arr.toString()).apply()
    }

    companion object {
        /** Arayüz için desteklenen diller (metin tablosundaki Strings.kt ile aynı). */
        val SUPPORTED_LANGS = listOf("tr", "en", "de", "es", "fr", "it", "nl", "pl", "pt")

        const val TERMS_VERSION = 1

        fun systemLang(): String {
            val code = Locale.getDefault().language
            return if (code in SUPPORTED_LANGS) code else "en"
        }

        fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(12)
    }
}
