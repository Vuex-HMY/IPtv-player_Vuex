package com.iptv.player.data

enum class Kind { LIVE, MOVIE, SERIES }

/** Listedeki tek bir oynatılabilir giriş (kanal, film veya dizi bölümü). */
data class Stream(
    val id: String,
    val name: String,
    val url: String,
    val logo: String?,
    val group: String,
    val kind: Kind,
    // Yalnızca dizi bölümleri için dolu
    val showId: String? = null,
    val showName: String? = null,
    val season: Int = 0,
    val number: Int = 0,
)

/** İzleme geçmişindeki bir kayıt (film veya dizi bölümü) ve kalınan yer. */
data class HistoryEntry(
    val stream: Stream,
    val positionMs: Long,
    val durationMs: Long,
    val finished: Boolean,
    val updatedAt: Long,
) {
    val progress: Float
        get() = if (finished) 1f
        else if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        else 0f
}

/** Kullanıcının eklediği isimli bir M3U playlist'i. */
data class Playlist(val id: String, val name: String, val url: String)

/** Bilinen bir hata: [key] metin tablosundaki anahtardır, çeviriyi arayüz yapar. */
class AppException(val key: String, vararg val args: Any) : java.io.IOException(key)

data class Episode(
    val stream: Stream,
    val season: Int,
    val number: Int,
)

data class Show(
    val id: String,
    val name: String,
    val logo: String?,
    val group: String,
    val episodes: List<Episode>,
) {
    val seasons: List<Int> = episodes.map { it.season }.distinct().sorted()
}

data class GroupInfo(val name: String, val count: Int)

class Library(
    val live: List<Stream>,
    val movies: List<Stream>,
    val shows: List<Show>,
) {
    val liveGroups: List<GroupInfo> = countGroups(live.map { it.group })
    val movieGroups: List<GroupInfo> = countGroups(movies.map { it.group })
    val showGroups: List<GroupInfo> = countGroups(shows.map { it.group })
    val showsById: Map<String, Show> = shows.associateBy { it.id }
    val isEmpty: Boolean get() = live.isEmpty() && movies.isEmpty() && shows.isEmpty()
}

private fun countGroups(names: List<String>): List<GroupInfo> {
    val map = LinkedHashMap<String, Int>()
    for (n in names) map[n] = (map[n] ?: 0) + 1
    return map.map { GroupInfo(it.key, it.value) }
}
