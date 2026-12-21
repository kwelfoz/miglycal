package app.miglycal.player

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.miglycal.R
import app.miglycal.data.ListeningStatsStore

/** Background playback service, notification controls, equalizer and listening stats. */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private var statsStore: ListeningStatsStore? = null
    private val statsHandler = Handler(Looper.getMainLooper())
    private var previousTick = 0L
    private var previousFlush = 0L

    private val statsTicker = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            val delta = if (previousTick == 0L) 0L
                else (now - previousTick).coerceIn(0L, 3_000L)
            val player = session?.player

            if (delta > 0L && player?.isPlaying == true) {
                player.currentMediaItem?.let { statsStore?.record(it, delta) }
            }
            if (now - previousFlush >= 5_000L) {
                statsStore?.flush()
                previousFlush = now
            }

            previousTick = now
            statsHandler.postDelayed(this, 1_000L)
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        val notificationProvider = DefaultMediaNotificationProvider(this).apply {
            setSmallIcon(R.drawable.ic_stat_miglycal)
        }
        setMediaNotificationProvider(notificationProvider)

        // Generate the session through Android's AudioManager. Media3 1.4.1
        // does not expose Util.generateAudioSessionId().
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val audioSessionId = audioManager.generateAudioSessionId()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        // AudioManager returns ERROR (-1) if generation fails. In that case,
        // let ExoPlayer obtain its own session; playback must still work without EQ.
        if (audioSessionId > 0) {
            player.setAudioSessionId(audioSessionId)
            EqualizerController.attach(this, audioSessionId)
        }

        session = MediaSession.Builder(this, player).build()
        statsStore = ListeningStatsStore(this)
        previousTick = SystemClock.elapsedRealtime()
        previousFlush = previousTick
        statsHandler.postDelayed(statsTicker, 1_000L)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        statsHandler.removeCallbacks(statsTicker)
        statsStore?.flush()
        statsStore = null
        EqualizerController.release()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}
