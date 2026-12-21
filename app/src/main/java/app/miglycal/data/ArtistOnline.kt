package app.miglycal.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ArtistInfo(
    val name: String,
    val imageUrl: String?,
)

/** Optional artist photo lookup. No biography or Last.fm API calls are made. */
object ArtistOnline {
    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.setRequestProperty("User-Agent", "Miglycal/1.2.9 (Android local music player)")
        connection.setRequestProperty("Accept", "application/json")
        connection.connectTimeout = 8_000
        connection.readTimeout = 10_000
        try {
            if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun info(name: String): ArtistInfo? = withContext(Dispatchers.IO) {
        if (name.isBlank()) return@withContext null
        val artist = runCatching {
            val root = JSONObject(get("https://api.deezer.com/search/artist?q=${enc(name)}"))
            val data = root.optJSONArray("data") ?: JSONArray()
            (0 until data.length())
                .mapNotNull { data.optJSONObject(it) }
                .firstOrNull { it.optString("name").trim().equals(name.trim(), ignoreCase = true) }
        }.getOrNull() ?: return@withContext null

        val image = artist.optString("picture_xl").takeIf { it.startsWith("https://") }
            ?: artist.optString("picture_big").takeIf { it.startsWith("https://") }
        ArtistInfo(artist.optString("name").ifBlank { name }, image)
    }
}
