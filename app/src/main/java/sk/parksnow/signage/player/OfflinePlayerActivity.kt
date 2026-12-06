package sk.parksnow.signage.player

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.webkit.WebView
import android.widget.FrameLayout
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
import java.io.IOException
import java.time.ZonedDateTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import sk.parksnow.signage.R
import sk.parksnow.signage.content.ContentRepository
import sk.parksnow.signage.display.DisplayActions
import sk.parksnow.signage.content.PlaybackEntry

@OptIn(UnstableApi::class)
class OfflinePlayerActivity : ComponentActivity() {
    private lateinit var playerView: PlayerView
    private var clockView: WebView? = null
    private lateinit var emptyView: TextView
    private var player: ExoPlayer? = null
    private var loading: Job? = null
    private var resumed = false
    private var resumeId: String? = null
    private var resumePositionMs = 0L
    private var applied: List<PlaybackEntry>? = null
    private var desired: List<PlaybackEntry> = emptyList()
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
        if (intent.getBooleanExtra(SHOW_CLOCK, false)) {
            showClock()
            return
        }
        loading = lifecycleScope.launch {
            val repository = ContentRepository(applicationContext)
            val seconds = intent.getIntExtra(IMAGE_DURATION_SECONDS, 8).coerceIn(1, 300)
            while (isActive) {
                val entries = try {
                    repository.playback(ZonedDateTime.now(), seconds)
                } catch (error: IOException) {
                    Log.w(TAG, "Cannot read playback program", error)
                    delay(PROGRAM_POLL_MS)
                    continue
                }
                desired = entries
                if (desired != applied && (player == null || player?.mediaItemCount == 0)) {
                    applyProgram(restorePosition = applied == null)
                }
                delay(PROGRAM_POLL_MS)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        player?.play()
        clockView?.onResume()
        val insets = WindowCompat.getInsetsController(window, window.decorView)
        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        DisplayActions.onFocus(this, hasFocus)
    }

    override fun onPause() {
        resumed = false
        player?.pause()
        clockView?.onPause()
        super.onPause()
    }

    override fun onStop() {
        loading?.cancel()
        loading = null
        capturePosition()
        playerView.player = null
        player?.release()
        player = null
        applied = null
        hideClock()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        capturePosition()
        outState.putString(STATE_MEDIA_ID, resumeId)
        outState.putLong(STATE_POSITION_MS, resumePositionMs)
        super.onSaveInstanceState(outState)
    }

    private fun applyProgram(restorePosition: Boolean = false) {
        applied = desired
        val available = desired.filterNot { it.media.file.name in failedIds }
        if (available.isEmpty()) {
            player?.clearMediaItems()
            if (desired.isEmpty()) showClock() else showMessage(R.string.media_playback_failed)
            return
        }
        hideClock()
        emptyView.visibility = View.GONE
        val items = available.map { entry ->
            val media = entry.media
            MediaItem.Builder()
                .setMediaId(media.file.name)
                .setUri(Uri.fromFile(media.file))
                .setMimeType(media.mimeType)
                .apply { if (media.isImage) setImageDurationMs(entry.seconds * 1000L) }
                .build()
        }
        val resumeIndex = if (restorePosition) items.indexOfFirst { it.mediaId == resumeId } else -1
        val exo = player ?: createPlayer()
        exo.setMediaItems(items, resumeIndex.coerceAtLeast(0), if (resumeIndex < 0) 0L else resumePositionMs)
        exo.playWhenReady = resumed
        exo.prepare()
    }

    private fun createPlayer(): ExoPlayer {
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
                if (desired != applied && (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                        reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
                ) {
                    playerView.post {
                        if (player === exo && desired != applied) applyProgram()
                    }
                }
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
        return exo
    }

    private fun capturePosition() {
        val active = player ?: return
        resumeId = active.currentMediaItem?.mediaId
        resumePositionMs = active.currentPosition
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun showClock() {
        if (clockView != null) return
        emptyView.visibility = View.GONE
        playerView.visibility = View.GONE
        val root = findViewById<FrameLayout>(R.id.offline_root)
        val view = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.blockNetworkLoads = true
            setBackgroundColor(0xff071b2b.toInt())
            loadUrl("file:///android_asset/clock/index.html")
        }
        root.addView(view, FrameLayout.LayoutParams(-1, -1))
        clockView = view
    }

    private fun hideClock() {
        val view = clockView ?: return
        findViewById<FrameLayout>(R.id.offline_root).removeView(view)
        view.destroy()
        clockView = null
        playerView.visibility = View.VISIBLE
    }

    private fun showMessage(message: Int) {
        emptyView.setText(message)
        emptyView.visibility = View.VISIBLE
    }

    internal companion object {
        const val SHOW_CLOCK = "sk.parksnow.signage.extra.SHOW_CLOCK"
        const val IMAGE_DURATION_SECONDS = "sk.parksnow.signage.extra.IMAGE_DURATION_SECONDS"
        private const val STATE_MEDIA_ID = "mediaId"
        private const val STATE_POSITION_MS = "mediaPositionMs"
        private const val PROGRAM_POLL_MS = 2_000L
        private const val TAG = "ParkSnowPlayback"
    }
}
