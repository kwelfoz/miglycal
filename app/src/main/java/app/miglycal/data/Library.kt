package app.miglycal.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import java.io.File

object Library {
    /**
     * MediaStore indexes audio independently of its container. This deliberately avoids
     * an MP3/FLAC-only filter; playback support still depends on Android's installed codecs.
     */
    fun scan(ctx: Context): List<Track> {
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE,
        )
        val result = ArrayList<Track>()

        fun clean(value: String?): String? =
            value?.takeIf { it.isNotBlank() && it != "<unknown>" }

        ctx.contentResolver.query(
            uri,
            projection,
            null,
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val pathColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val mimeColumn = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)

            while (cursor.moveToNext()) {
                val path = cursor.getString(pathColumn) ?: continue
                val displayName = cursor.getString(nameColumn) ?: continue
                val mime = if (mimeColumn >= 0) cursor.getString(mimeColumn).orEmpty().lowercase() else ""
                val extension = displayName.substringAfterLast('.', "").lowercase()
                val knownAudioExtension = extension in AUDIO_EXTENSIONS

                // Audio.Media normally contains audio only. The extra check protects against
                // non-standard vendor MediaStore providers without rejecting unknown audio MIME.
                if (!mime.startsWith("audio/") && !knownAudioExtension) continue

                val id = cursor.getLong(idColumn)
                result += Track(
                    id = id,
                    uri = ContentUris.withAppendedId(uri, id).toString(),
                    path = path,
                    folder = File(path).parent ?: "",
                    title = clean(cursor.getString(titleColumn)) ?: File(path).nameWithoutExtension,
                    artist = clean(cursor.getString(artistColumn)) ?: "desconhecido",
                    album = clean(cursor.getString(albumColumn)) ?: "desconhecido",
                    durationMs = cursor.getLong(durationColumn),
                )
            }
        }
        return result
    }

    /** Converts a folder chosen with Android's system picker into its MediaStore path. */
    fun pathFromTreeUri(uri: Uri): String? = runCatching {
        val documentId = DocumentsContract.getTreeDocumentId(uri)
        val split = documentId.indexOf(':')
        if (split < 0) return@runCatching null
        val volume = documentId.substring(0, split)
        val relative = documentId.substring(split + 1).trim('/')
        val root = if (volume.equals("primary", ignoreCase = true)) {
            "/storage/emulated/0"
        } else {
            "/storage/$volume"
        }
        if (relative.isBlank()) root else "$root/$relative"
    }.getOrNull()

    fun shortPath(folder: String): String =
        folder.removePrefix("/storage/emulated/0/").removePrefix("/storage/emulated/0")
            .ifBlank { "/" }

    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "flac", "m4a", "m4b", "mp4", "aac", "wav", "wave",
        "ogg", "oga", "opus", "amr", "3gp", "3gpp", "ac3", "ec3",
        "eac3", "ac4", "mka", "aif", "aiff", "aifc", "mid", "midi",
    )
}
