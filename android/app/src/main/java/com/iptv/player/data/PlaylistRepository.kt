package com.iptv.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class PlaylistRepository(private val context: Context) {

    /** Her playlist'in kendi önbellek dosyası vardır. */
    private fun cacheFile(playlistId: String): File = File(context.filesDir, "playlist_$playlistId.m3u")

    private fun hasCache(playlistId: String): Boolean {
        val f = cacheFile(playlistId)
        return f.exists() && f.length() > 0
    }

    fun clearCache(playlistId: String) {
        cacheFile(playlistId).delete()
    }

    /** [forceDownload] false ise ve önbellek varsa internet kullanılmaz. */
    suspend fun load(playlistId: String, url: String, forceDownload: Boolean): Library =
        withContext(Dispatchers.IO) {
            val file = cacheFile(playlistId)
            if (forceDownload || !hasCache(playlistId)) download(url, file)
            val library = file.bufferedReader(Charsets.UTF_8).use { M3uParser.parse(it) }
            if (library.isEmpty) {
                file.delete()
                throw AppException("err_empty_list")
            }
            library
        }

    private fun download(startUrl: String, destination: File) {
        var current = startUrl
        var redirects = 0
        while (true) {
            val conn = URL(current).openConnection() as HttpURLConnection
            conn.connectTimeout = 20_000
            conn.readTimeout = 60_000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", Config.USER_AGENT)
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                        ?: throw AppException("err_redirect_missing")
                    redirects++
                    if (redirects > 5) throw AppException("err_redirects")
                    current = URL(URL(current), location).toString()
                    continue
                }
                if (code !in 200..299) {
                    throw AppException("err_http", code)
                }
                val tmp = File(context.filesDir, destination.name + ".tmp")
                conn.inputStream.use { input ->
                    tmp.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
                }
                if (!tmp.renameTo(destination)) {
                    tmp.copyTo(destination, overwrite = true)
                    tmp.delete()
                }
                return
            } finally {
                conn.disconnect()
            }
        }
    }
}
