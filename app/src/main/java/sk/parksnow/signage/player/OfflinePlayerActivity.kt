package sk.parksnow.signage.player

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.FileDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import sk.parksnow.signage.R
import sk.parksnow.signage.media.LocalMedia
import sk.parksnow.signage.media.LocalMediaStore

@OptIn(UnstableApi::class)
class OfflinePlayerActivity : ComponentActivity() {
    private lateinit var playerView: PlayerView
    private lateinit var emptyView: TextView
    private var player: ExoPlayer? = null
    private var loading: Job? = null
    private var resumed = false
    private var resumeId: String? = null
    private var resumePositionMs = 0L
    private val failedIds = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.offline_player)
        playerView = findViewById(R.id.offline_player)
        emptyView = findViewById(R.id.player_message)
        resumeId = savedInstanceState?.getString(STATE_MEDIA_ID)
        resumePositionMs = savedInstanceState?.getLong(STATE_POSITION_MS) ?: 0L
    }

    override fun onStart() {
        super.onStart()
        loading = lifecycleScope.launch {
            val media = LocalMediaStore(applicationContext).list()
            val available = media.filterNot { it.file.name in failedIds }
            when {
                media.isEmpty() -> showMessage(R.string.media_empty)
                available.isEmpty() -> showMessage(R.string.media_playback_failed)
                else -> startPlayer(available)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        player?.play()
        val insets = WindowCompat.getInsetsController(window, window.decorView)
        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onPause() {
        resumed = false
        player?.pause()
        super.onPause()
    }

    override fun onStop() {
        loading?.cancel()
        loading = null
        capturePosition()
        playerView.player = null
        player?.release()
        player = null
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        capturePosition()
        outState.putString(STATE_MEDIA_ID, resumeId)
        outState.putLong(STATE_POSITION_MS, resumePositionMs)
        super.onSaveInstanceState(outState)
    }

    private fun startPlayer(media: List<LocalMedia>) {
        emptyView.visibility = View.GONE
        val imageDurationMs = intent.getIntExtra(IMAGE_DURATION_SECONDS, 8).coerceIn(1, 300) * 1000L
        val items = media.map { entry ->
            MediaItem.Builder()
                .setMediaId(entry.file.name)
                .setUri(Uri.fromFile(entry.file))
                .setMimeType(entry.mimeType)
                .apply { if (entry.isImage) setImageDurationMs(imageDurationMs) }
                .build()
        }
        val resumeIndex = items.indexOfFirst { it.mediaId == resumeId }
        val renderers = DefaultRenderersFactory(this).setEnableDecoderFallback(true)
        val localSource = DefaultMediaSourceFactory(DataSource.Factory { FileDataSource() })
        val exo = ExoPlayer.Builder(this, renderers, localSource).build()
        player = exo
        exo.repeatMode = Player.REPEAT_MODE_ALL
        exo.preloadConfiguration = ExoPlayer.PreloadConfiguration(2_000_000L)
        exo.setAudioAttributes(AudioAttributes.DEFAULT, true)
        exo.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                mediaItem?.localConfiguration?.mimeType?.let { Log.d(TAG, "item=$it reason=$reason") }
            }

            override fun onRenderedFirstFrame() {
                Log.d(TAG, "rendered first video frame")
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.w(TAG, "Media playback failed: ${error.errorCodeName}", error)
                val failedItem = exo.currentMediaItem ?: run {
                    showMessage(R.string.media_playback_failed)
                    return
                }
                failedIds.add(failedItem.mediaId)
                exo.removeMediaItem(exo.currentMediaItemIndex)
                if (exo.mediaItemCount == 0) {
                    showMessage(R.string.media_playback_failed)
                } else {
                    exo.prepare()
                }
            }
        })
        playerView.player = exo
        exo.setMediaItems(items, resumeIndex.coerceAtLeast(0), if (resumeIndex < 0) 0L else resumePositionMs)
        exo.playWhenReady = resumed
        exo.prepare()
    }

    private fun capturePosition() {
        val active = player ?: return
        resumeId = active.currentMediaItem?.mediaId
        resumePositionMs = active.currentPosition
    }

    private fun showMessage(message: Int) {
        emptyView.setText(message)
        emptyView.visibility = View.VISIBLE
    }

    internal companion object {
        const val IMAGE_DURATION_SECONDS = "sk.parksnow.signage.extra.IMAGE_DURATION_SECONDS"
        private const val STATE_MEDIA_ID = "mediaId"
        private const val STATE_POSITION_MS = "mediaPositionMs"
        private const val TAG = "ParkSnowPlayback"
    }
}
