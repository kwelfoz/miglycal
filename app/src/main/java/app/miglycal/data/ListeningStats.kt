package app.miglycal.data

import android.content.Context
import androidx.media3.common.MediaItem
import org.json.JSONObject
import java.io.File

data class ListeningStat(
    val id: String,
    val name: String,
    val listenedMs: Long,
)

data class ListeningStatsSnapshot(
    val totalMs: Long = 0L,
    val tracks: List<ListeningStat> = emptyList(),
    val artists: List<ListeningStat> = emptyList(),
    val albums: List<ListeningStat> = emptyList(),
    val folders: List<ListeningStat> = emptyList(),
    val playlists: List<ListeningStat> = emptyList(),
)

/** Compact on-device listening totals. Writes are batched by the playback service. */
class ListeningStatsStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences("miglycal_stats", Context.MODE_PRIVATE)
    private val lock = Any()
    private var data = runCatching {
        JSONObject(preferences.getString("data", "{}") ?: "{}")
    }.getOrElse { JSONObject() }
    private var dirty = false

    fun record(mediaItem: MediaItem, deltaMs: Long) {
        if (deltaMs <= 0L) return
        val path = mediaItem.mediaId
        val metadata = mediaItem.mediaMetadata
        val title = metadata.title?.toString()?.takeIf { it.isNotBlank() }
            ?: File(path).nameWithoutExtension
        val artist = metadata.artist?.toString().orEmpty().ifBlank { "desconhecido" }
        val album = metadata.albumTitle?.toString().orEmpty().ifBlank { "desconhecido" }
        val folder = File(path).parent.orEmpty()
        val playlistName = metadata.extras?.getString(EXTRA_PLAYLIST_NAME).orEmpty()

        synchronized(lock) {
            dirty = true
            data.put("total_ms", data.optLong("total_ms") + deltaMs)
            add("tracks", path, title, deltaMs)
            ArtistNames.split(artist).ifEmpty { listOf(artist) }.forEach { artistName ->
                add("artists", artistName.lowercase(), artistName, deltaMs)
            }
            add("albums", "${artist.lowercase()}|${album.lowercase()}", "$artist — $album", deltaMs)
            if (folder.isNotBlank()) add("folders", folder, Library.shortPath(folder), deltaMs)
            if (playlistName.isNotBlank()) {
                add("playlists", playlistName.lowercase(), playlistName, deltaMs)
            }
        }
    }

    private fun add(category: String, key: String, name: String, deltaMs: Long) {
        if (key.isBlank()) return
        val entries = data.optJSONObject(category)
            ?: JSONObject().also { data.put(category, it) }
        val item = entries.optJSONObject(key) ?: JSONObject()
        item.put("name", name)
        item.put("ms", item.optLong("ms") + deltaMs)
        entries.put(key, item)
    }

    fun flush() {
        synchronized(lock) {
            if (!dirty) return
            preferences.edit().putString("data", data.toString()).apply()
            dirty = false
        }
    }

    fun snapshot(): ListeningStatsSnapshot = synchronized(lock) {
        ListeningStatsSnapshot(
            totalMs = data.optLong("total_ms"),
            tracks = read("tracks"),
            artists = read("artists"),
            albums = read("albums"),
            folders = read("folders"),
            playlists = read("playlists"),
        )
    }

    private fun read(category: String): List<ListeningStat> {
        val entries = data.optJSONObject(category) ?: return emptyList()
        val result = mutableListOf<ListeningStat>()
        val keys = entries.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val item = entries.optJSONObject(key) ?: continue
            result += ListeningStat(key, item.optString("name", key), item.optLong("ms"))
        }
        return result.sortedByDescending { it.listenedMs }.take(10)
    }

    companion object {
        const val EXTRA_PLAYLIST_NAME = "app.miglycal.extra.PLAYLIST_NAME"
    }
}
