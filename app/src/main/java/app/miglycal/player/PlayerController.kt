package app.miglycal.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.miglycal.data.ListeningStatsStore
import app.miglycal.data.Rep
import app.miglycal.data.Track
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class QueueTrack(
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
)

data class PlayerState(
    val path: String? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val playing: Boolean = false,
    val shuffle: Boolean = false,
    val repeat: Int = Rep.OFF,
    val durationMs: Long = 0,
    val queue: List<QueueTrack> = emptyList(),
    val queueIndex: Int = -1,
)

/** Bridge between the UI and the background playback service. */
class PlayerController(private val ctx: Context) {
    private var future: ListenableFuture<MediaController>? = null
    private var mc: MediaController? = null
    private var pending: (() -> Unit)? = null

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = push()
    }

    fun connect() {
        if (future != null) return
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(ctx, token).buildAsync()
        future = controllerFuture
        controllerFuture.addListener({
            val controller = runCatching { controllerFuture.get() }.getOrNull()
                ?: return@addListener
            mc = controller
            controller.addListener(listener)
            push()
            pending?.invoke()
            pending = null
        }, ContextCompat.getMainExecutor(ctx))
    }

    private fun push() {
        val player = mc ?: return
        val current = player.currentMediaItem
        val queue = (0 until player.mediaItemCount).mapNotNull { index ->
            val item = runCatching { player.getMediaItemAt(index) }.getOrNull()
                ?: return@mapNotNull null
            val path = item.mediaId
            if (path.isBlank()) return@mapNotNull null
            QueueTrack(
                path = path,
                title = item.mediaMetadata.title?.toString().orEmpty(),
                artist = item.mediaMetadata.artist?.toString().orEmpty(),
                album = item.mediaMetadata.albumTitle?.toString().orEmpty(),
            )
        }
        _state.value = PlayerState(
            path = current?.mediaId?.takeIf { it.isNotEmpty() },
            title = current?.mediaMetadata?.title?.toString().orEmpty(),
            artist = current?.mediaMetadata?.artist?.toString().orEmpty(),
            album = current?.mediaMetadata?.albumTitle?.toString().orEmpty(),
            playing = player.isPlaying,
            shuffle = player.shuffleModeEnabled,
            repeat = player.repeatMode,
            durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L,
            queue = queue,
            queueIndex = player.currentMediaItemIndex,
        )
    }

    private fun withController(block: (MediaController) -> Unit) {
        val controller = mc
        if (controller != null) block(controller)
        else pending = { mc?.let(block) }
    }

    private fun mediaItem(track: Track, playlistName: String? = null) =
        MediaItem.Builder()
            .setMediaId(track.path)
            .setUri(Uri.parse(track.uri))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    .setExtras(Bundle().apply {
                        if (!playlistName.isNullOrBlank()) {
                            putString(ListeningStatsStore.EXTRA_PLAYLIST_NAME, playlistName)
                        }
                    })
                    .build()
            )
            .build()

    fun play(
        list: List<Track>,
        start: Int,
        shuffle: Boolean,
        repeat: Int,
        playlistName: String? = null,
    ) = withController { player ->
        if (list.isEmpty()) return@withController
        player.shuffleModeEnabled = shuffle
        player.repeatMode = repeat
        player.setMediaItems(
            list.map { mediaItem(it, playlistName) },
            start.coerceIn(0, list.lastIndex),
            0L,
        )
        player.prepare()
        player.play()
    }

    /** Adds tracks at the end of the current playback list. */
    fun enqueue(list: List<Track>) = withController { player ->
        if (list.isEmpty()) return@withController
        val items = list.map { mediaItem(it) }
        if (player.mediaItemCount == 0) {
            player.setMediaItems(items, 0, 0L)
            player.prepare()
            player.play()
        } else {
            player.addMediaItems(player.mediaItemCount, items)
        }
    }

    /** Inserts the selected tracks immediately after the current track. */
    fun playNext(list: List<Track>) = withController { player ->
        if (list.isEmpty()) return@withController
        val items = list.map { mediaItem(it) }
        if (player.mediaItemCount == 0 || player.currentMediaItemIndex == C.INDEX_UNSET) {
            player.setMediaItems(items, 0, 0L)
            player.prepare()
            player.play()
        } else {
            val insertionIndex = (player.currentMediaItemIndex + 1)
                .coerceIn(0, player.mediaItemCount)
            player.addMediaItems(insertionIndex, items)
        }
    }

    fun playQueueItem(index: Int) = withController { player ->
        if (index in 0 until player.mediaItemCount) {
            player.seekTo(index, C.TIME_UNSET)
            player.play()
        }
    }

    fun removeQueueItem(index: Int) = withController { player ->
        if (index in 0 until player.mediaItemCount) player.removeMediaItem(index)
    }

    fun moveQueueItem(from: Int, to: Int) = withController { player ->
        if (from in 0 until player.mediaItemCount &&
            to in 0 until player.mediaItemCount &&
            from != to
        ) {
            player.moveMediaItem(from, to)
        }
    }

    fun toggle() = withController { if (it.isPlaying) it.pause() else it.play() }
    fun next() = withController { it.seekToNext() }
    fun prev() = withController { it.seekToPrevious() }
    fun setShuffle(value: Boolean) = withController { it.shuffleModeEnabled = value }
    fun setRepeat(value: Int) = withController { it.repeatMode = value }
    fun seekTo(ms: Long) = withController { it.seekTo(ms.coerceAtLeast(0L)) }

    fun seekFraction(fraction: Float) = withController { player ->
        val duration = player.duration
        if (duration != C.TIME_UNSET && duration > 0) {
            player.seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())
        }
    }

    fun position(): Long = mc?.currentPosition ?: 0L

    fun release() {
        mc?.removeListener(listener)
        future?.let { MediaController.releaseFuture(it) }
        future = null
        mc = null
    }
}
