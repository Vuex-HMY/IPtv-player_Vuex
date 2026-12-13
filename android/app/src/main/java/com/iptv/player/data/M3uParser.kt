package com.iptv.player.data

import java.io.BufferedReader
import java.security.MessageDigest

/**
 * Reads an M3U / M3U8 playlist line by line and splits the entries
 * into live TV, movies and series.
 */
object M3uParser {

    private val attrRegex = Regex("([\\w-]+)=\"([^\"]*)\"")

    // Patterns like "Show Name S01 E02" and "Show.Name.S01E02.720p"
    private val episodeRegex =
        Regex("^(.*?)[\\s._\\-]*(?<![A-Za-z])[Ss](\\d{1,2})[\\s._\\-]*[EeXx](\\d{1,3})(?!\\d).*$")

    // The "Show Name 1. Sezon 2. Bölüm" (Turkish season/episode) pattern
    private val episodeTrRegex =
        Regex(
            "^(.*?)[\\s._\\-]*(\\d{1,2})\\.?\\s*Sezon[\\s._\\-]*(\\d{1,3})\\.?\\s*B[öo]l[üu]m.*$",
            RegexOption.IGNORE_CASE
        )

    private val vodExtensions = setOf("mkv", "mp4", "avi", "mov", "m4v", "wmv", "flv", "mpg", "mpeg", "webm")
    private val seriesGroupRegex = Regex("dizi|series|sezon|season|tv show", RegexOption.IGNORE_CASE)
    private val movieGroupRegex = Regex("vod|movie|filmler|sinema|cinema", RegexOption.IGNORE_CASE)
    private val liveGroupHint = Regex("kanal|channel|canl|live|7/24|24/7|radio|radyo", RegexOption.IGNORE_CASE)

    private class EpisodeInfo(val show: String, val season: Int, val number: Int)

    private class ShowBuilder(val name: String, val group: String) {
        var logo: String? = null
        val episodes = ArrayList<Episode>()
    }

    fun matchEpisode(name: String): Triple<String, Int, Int>? {
        val info = matchEpisodeInfo(name) ?: return null
        return Triple(info.show, info.season, info.number)
    }

    private fun matchEpisodeInfo(name: String): EpisodeInfo? {
        episodeRegex.find(name)?.let { m ->
            return EpisodeInfo(m.groupValues[1].trim(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        episodeTrRegex.find(name)?.let { m ->
            return EpisodeInfo(m.groupValues[1].trim(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        return null
    }

    fun classify(name: String, group: String, url: String): Kind {
        val path = url.substringBefore('?').lowercase()
        if ("/series/" in path) return Kind.SERIES
        if ("/movie/" in path) return Kind.MOVIE
        if ("/live/" in path) return Kind.LIVE

        val lastSegment = path.substringAfterLast('/', "")
        val ext = lastSegment.substringAfterLast('.', "")
        val g = group.lowercase()

        if (ext in vodExtensions) {
            return if (matchEpisodeInfo(name) != null) Kind.SERIES else Kind.MOVIE
        }
        if (ext == "ts" || ext == "m3u8" || ext == "m3u") return Kind.LIVE

        // URLs without an extension: guess from the group name
        if (matchEpisodeInfo(name) != null && seriesGroupRegex.containsMatchIn(g)) return Kind.SERIES
        if (movieGroupRegex.containsMatchIn(g) && !liveGroupHint.containsMatchIn(g)) return Kind.MOVIE
        return Kind.LIVE
    }

    fun parse(reader: BufferedReader): Library {
        val md = MessageDigest.getInstance("MD5")
        val live = ArrayList<Stream>()
        val movies = ArrayList<Stream>()
        val showBuilders = LinkedHashMap<String, ShowBuilder>()

        var name: String? = null
        var logo: String? = null
        var group = ""
        var extGroup = ""

        while (true) {
            val raw = reader.readLine() ?: break
            val line = raw.trim()
            if (line.isEmpty()) continue

            if (line.startsWith("#")) {
                if (line.startsWith("#EXTINF", ignoreCase = true)) {
                    val comma = firstUnquotedComma(line)
                    val attrs = if (comma >= 0) line.substring(0, comma) else line
                    var title = if (comma >= 0) line.substring(comma + 1).trim() else ""
                    var tvgLogo: String? = null
                    var groupTitle: String? = null
                    var tvgName: String? = null
                    for (m in attrRegex.findAll(attrs)) {
                        when (m.groupValues[1].lowercase()) {
                            "tvg-logo" -> tvgLogo = m.groupValues[2]
                            "group-title" -> groupTitle = m.groupValues[2]
                            "tvg-name" -> tvgName = m.groupValues[2]
                        }
                    }
                    if (title.isEmpty()) title = tvgName?.trim() ?: ""
                    name = title.ifEmpty { "–" }
                    logo = tvgLogo?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }
                    group = groupTitle?.trim() ?: ""
                    extGroup = ""
                } else if (line.startsWith("#EXTGRP:", ignoreCase = true)) {
                    extGroup = line.substringAfter(':').trim()
                }
                continue
            }

            // URL line
            val title = name
            if (title == null || !line.contains("://")) continue

            // Entries without a category keep an empty group; the UI shows it as "Other"
            val g = group.ifBlank { extGroup }
            val id = stableId(md, "$title|$g")
            when (classify(title, g, line)) {
                Kind.LIVE -> live.add(Stream(id, title, line, logo, g, Kind.LIVE))
                Kind.MOVIE -> movies.add(Stream(id, title, line, logo, g, Kind.MOVIE))
                Kind.SERIES -> {
                    val info = matchEpisodeInfo(title)
                    val rawShowName = info?.show?.takeIf { it.isNotBlank() } ?: title
                    // "The.Office.US" -> "The Office US"
                    val showName = if (' ' in rawShowName) rawShowName
                    else rawShowName.replace('.', ' ').replace('_', ' ').trim()
                    val builder = showBuilders.getOrPut(showName.lowercase()) { ShowBuilder(showName, g) }
                    if (builder.logo == null) builder.logo = logo
                    val season = info?.season ?: 1
                    val number = info?.number ?: (builder.episodes.size + 1)
                    val showId = "s_" + stableId(md, showName.lowercase())
                    builder.episodes.add(
                        Episode(
                            Stream(id, title, line, logo, g, Kind.SERIES, showId, showName, season, number),
                            season,
                            number,
                        )
                    )
                }
            }

            name = null
            logo = null
            group = ""
            extGroup = ""
        }

        val shows = showBuilders.values.map { b ->
            Show(
                id = "s_" + stableId(md, b.name.lowercase()), // same as the showId of the episodes
                name = b.name,
                logo = b.logo,
                group = b.group,
                episodes = b.episodes.sortedWith(compareBy<Episode>({ it.season }, { it.number })),
            )
        }
        return Library(live, movies, shows)
    }

    /** Finds the first comma outside quotes (the channel name may contain commas). */
    private fun firstUnquotedComma(line: String): Int {
        var inQuotes = false
        for (i in line.indices) {
            val c = line[i]
            if (c == '"') inQuotes = !inQuotes
            else if (c == ',' && !inQuotes) return i
        }
        return -1
    }

    private const val HEX = "0123456789abcdef"

    private fun stableId(md: MessageDigest, s: String): String {
        val d = md.digest(s.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(16)
        for (i in 0 until 8) {
            val b = d[i].toInt() and 0xff
            sb.append(HEX[b shr 4]).append(HEX[b and 15])
        }
        return sb.toString()
    }
}
