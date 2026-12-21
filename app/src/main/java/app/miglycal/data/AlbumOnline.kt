package app.miglycal.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class AlbumTrackInfo(
    val name: String,
    val durationSeconds: Int,
    val position: Int,
)

data class AlbumInfo(
    val name: String,
    val artist: String,
    val imageUrl: String?,
    val releasedAt: String?,
    val genres: List<String>,
    val tracks: List<AlbumTrackInfo>,
)

/**
 * Free album metadata from MusicBrainz and artwork from Cover Art Archive.
 * No Last.fm API key, biography or description endpoint is used.
 */
object AlbumOnline {
    private const val USER_AGENT = "Miglycal/1.2.9 (https://github.com/kwelfoz/miglycal)"
    private val requestLock = Any()
    private var lastMusicBrainzRequestAt = 0L

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")
    private fun normalise(value: String) = value.lowercase().filter { it.isLetterOrDigit() }
    private fun escapeLucene(value: String) =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun request(url: String, musicBrainz: Boolean = false): JSONObject {
        if (musicBrainz) {
            synchronized(requestLock) {
                val now = System.currentTimeMillis()
                val wait = 1_100L - (now - lastMusicBrainzRequestAt)
                if (wait > 0) Thread.sleep(wait)
                lastMusicBrainzRequestAt = System.currentTimeMillis()
            }
        }

        val connection = URL(url).openConnection() as HttpURLConnection
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Accept", "application/json")
        connection.connectTimeout = 10_000
        connection.readTimeout = 15_000
        try {
            if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun artistCredit(credits: JSONArray?): String = buildString {
        if (credits == null) return@buildString
        for (index in 0 until credits.length()) {
            val part = credits.optJSONObject(index) ?: continue
            val name = part.optString("name")
                .ifBlank { part.optJSONObject("artist")?.optString("name").orEmpty() }
            append(name)
            append(part.optString("joinphrase"))
        }
    }.trim()

    suspend fun info(artist: String, album: String): AlbumInfo? = withContext(Dispatchers.IO) {
        if (artist.isBlank() || album.isBlank()) return@withContext null

        val query = "release:\"${escapeLucene(album)}\" AND artist:\"${escapeLucene(artist)}\""
        val search = runCatching {
            request(
                "https://musicbrainz.org/ws/2/release/?query=${enc(query)}&fmt=json&limit=8",
                musicBrainz = true,
            )
        }.getOrNull() ?: return@withContext null

        val releases = search.optJSONArray("releases") ?: JSONArray()
        val candidates = (0 until releases.length()).mapNotNull { releases.optJSONObject(it) }
        val candidate = candidates.firstOrNull {
            normalise(it.optString("title")) == normalise(album)
        } ?: candidates.firstOrNull() ?: return@withContext null
        val releaseId = candidate.optString("id").takeIf { it.isNotBlank() }
            ?: return@withContext null

        val release = runCatching {
            request(
                "https://musicbrainz.org/ws/2/release/$releaseId?inc=recordings+artist-credits+genres+release-groups&fmt=json",
                musicBrainz = true,
            )
        }.getOrDefault(candidate)

        val releaseName = release.optString("title")
            .ifBlank { candidate.optString("title").ifBlank { album } }
        val releaseArtist = artistCredit(release.optJSONArray("artist-credit"))
            .ifBlank { artistCredit(candidate.optJSONArray("artist-credit")) }
            .ifBlank { artist }

        val releaseGroup = release.optJSONObject("release-group")
        val genreArray = release.optJSONArray("genres")
            ?: releaseGroup?.optJSONArray("genres")
            ?: JSONArray()
        val genres = (0 until genreArray.length()).mapNotNull { index ->
            genreArray.optJSONObject(index)?.optString("name")
                ?.trim()?.takeIf { it.isNotBlank() }
        }.distinct().take(6)

        val tracks = mutableListOf<AlbumTrackInfo>()
        val media = release.optJSONArray("media") ?: JSONArray()
        var globalPosition = 1
        for (discIndex in 0 until media.length()) {
            val medium = media.optJSONObject(discIndex) ?: continue
            val entries = medium.optJSONArray("tracks") ?: continue
            for (trackIndex in 0 until entries.length()) {
                val item = entries.optJSONObject(trackIndex) ?: continue
                val title = item.optString("title").trim()
                if (title.isBlank()) continue
                val durationSeconds = (item.optLong("length", 0L) / 1_000L).toInt()
                tracks += AlbumTrackInfo(
                    name = title,
                    durationSeconds = durationSeconds,
                    position = globalPosition++,
                )
            }
        }

        val hasFrontCover = runCatching {
            val artwork = request("https://coverartarchive.org/release/$releaseId")
            val images = artwork.optJSONArray("images") ?: JSONArray()
            (0 until images.length()).any { images.optJSONObject(it)?.optBoolean("front") == true }
        }.getOrDefault(false)

        AlbumInfo(
            name = releaseName,
            artist = releaseArtist,
            imageUrl = if (hasFrontCover) "https://coverartarchive.org/release/$releaseId/front-250" else null,
            releasedAt = release.optString("date").takeIf { it.isNotBlank() }
                ?: candidate.optString("date").takeIf { it.isNotBlank() },
            genres = genres,
            tracks = tracks,
        )
    }
}
