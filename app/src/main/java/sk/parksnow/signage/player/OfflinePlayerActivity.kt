package sk.parksnow.signage.player

import android.annotation.SuppressLint
import android.net.Uri
import android.os.SystemClock
import android.text.TextUtils
import sk.parksnow.signage.content.Notice
import sk.parksnow.signage.content.Notices
import sk.parksnow.signage.maintenance.PlaybackTelemetry
import sk.parksnow.signage.settings.DeviceSettings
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    private var userPaused = false
    private var lastCheckpoint = 0L
    private var resumeId: String? = null
    private var resumePositionMs = 0L
    private var applied: List<PlaybackEntry>? = null
    private var desired: List<PlaybackEntry> = emptyList()
    private var activeNotice: Notice? = null
    private val noticeRotation = NoticeRotation()
    private var cachedNotices: List<Notice> = emptyList()
    private var pausedAt: Long? = null
    private var skipInterruptedItem = false
    private val failedIds = mutableSetOf<String>()
    private var lastMediaFailure = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.offline_player)
        playerView = findViewById(R.id.offline_player)
        emptyView = findViewById(R.id.player_message)
        val checkpoint = getSharedPreferences("playback-resume", MODE_PRIVATE)
        resumeId = savedInstanceState?.getString(STATE_MEDIA_ID) ?: checkpoint.getString(STATE_MEDIA_ID, null)
        resumePositionMs = (savedInstanceState?.getLong(STATE_POSITION_MS) ?: checkpoint.getLong(STATE_POSITION_MS, 0L)).coerceAtLeast(0L)
    }

    override fun onStart() {
        super.onStart()
        if (intent.getBooleanExtra(SHOW_CLOCK, false)) {
            showClock()
            return
        }
        loading = lifecycleScope.launch {
            val notices = Notices(applicationContext)
            val repository = ContentRepository(applicationContext)
            val settings = DeviceSettings(applicationContext)
            while (isActive) {
                if (!resumed) {
                    delay(PROGRAM_POLL_MS)
                    continue
                }
                if (failedIds.isNotEmpty() && SystemClock.elapsedRealtime() - lastMediaFailure >= 60_000) {
                    failedIds.clear()
                    applied = null
                }
                player?.volume = if (settings.muted) 0f else 1f
                PlaybackTelemetry.positionMs = player?.currentPosition ?: 0
                PlaybackTelemetry.playing = player?.isPlaying == true && activeNotice == null
                if (SystemClock.elapsedRealtime() - lastCheckpoint >= 15_000) checkpoint()
                if (userPaused) { delay(PROGRAM_POLL_MS); continue }
                val seconds = getSharedPreferences("offline-player", MODE_PRIVATE).getInt("image-seconds", 8)
                cachedNotices = withContext(Dispatchers.IO) {
                    try {
                        notices.all()
                    } catch (error: org.json.JSONException) {
                        Log.w(TAG, "Cannot read announcements", error)
                        cachedNotices
                    } catch (error: java.time.DateTimeException) {
                        Log.w(TAG, "Invalid announcement dates", error)
                        cachedNotices
                    } catch (error: IllegalArgumentException) {
                        Log.w(TAG, "Invalid announcements", error)
                        cachedNotices
                    }
                }
                val entries = try {
                    repository.playback(ZonedDateTime.now(), seconds)
                } catch (error: IOException) {
                    Log.w(TAG, "Cannot read playback program", error)
                    updateNotice()
                    delay(PROGRAM_POLL_MS)
                    continue
                }
                desired = entries
                updateNotice()
                if (activeNotice != null) {
                    delay(1_000)
                    continue
                }
                if (desired != applied && (player == null || player?.mediaItemCount == 0)) {
                    applyProgram(restorePosition = applied == null)
                }
                delay(PROGRAM_POLL_MS)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        pausedAt?.let { noticeRotation.postpone(SystemClock.elapsedRealtime() - it) }
        pausedAt = null
        resumed = true
        sk.parksnow.signage.maintenance.PlaybackTelemetry.visible = hasWindowFocus()
        PlaybackControl.handler = ::command
        if (activeNotice == null && !userPaused) player?.play()
        clockView?.onResume()
        val insets = WindowCompat.getInsetsController(window, window.decorView)
        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        DisplayActions.onFocus(this, hasFocus)
        sk.parksnow.signage.maintenance.PlaybackTelemetry.visible = hasFocus && resumed
    }

    override fun onPause() {
        pausedAt = SystemClock.elapsedRealtime()
        resumed = false
        sk.parksnow.signage.maintenance.PlaybackTelemetry.visible = false
        PlaybackControl.handler = null
        PlaybackTelemetry.playing = false
        checkpoint()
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
        activeNotice = null
        noticeRotation.stop()
        skipInterruptedItem = false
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
                .setUri(if (media.isClock) Uri.parse("asset:///clock/timeline.png") else Uri.fromFile(media.file))
                .setMimeType(if (media.isClock) "image/png" else media.mimeType)
                .apply { if (media.isImage || media.isClock) setImageDurationMs(entry.seconds * 1000L) }
                .build()
        }
        val resumeIndex = if (restorePosition) items.indexOfFirst { it.mediaId == resumeId } else -1
        val exo = player ?: createPlayer()
        exo.setMediaItems(items, resumeIndex.coerceAtLeast(0), if (resumeIndex < 0) 0L else resumePositionMs)
        synchronizeClock()
        exo.playWhenReady = resumed && !userPaused
        exo.prepare()
    }

    private fun createPlayer(): ExoPlayer {
        val renderers = DefaultRenderersFactory(this).setEnableDecoderFallback(true)
        val localSource = DefaultMediaSourceFactory(DataSource.Factory { androidx.media3.datasource.DefaultDataSource(this, FileDataSource()) })
        val exo = ExoPlayer.Builder(this, renderers, localSource).build()
        player = exo
        exo.volume = if (DeviceSettings(applicationContext).muted) 0f else 1f
        exo.repeatMode = Player.REPEAT_MODE_ALL
        exo.preloadConfiguration = ExoPlayer.PreloadConfiguration(2_000_000L)
        exo.setAudioAttributes(AudioAttributes.DEFAULT, true)
        exo.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                sk.parksnow.signage.maintenance.PlaybackTelemetry.mediaId = mediaItem?.mediaId
                synchronizeClock()
                mediaItem?.localConfiguration?.mimeType?.let { Log.d(TAG, "item=$it reason=$reason") }
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
                ) {
                    playerView.post {
                        if (player !== exo) return@post
                        updateNotice(itemCompleted = true)
                        if (activeNotice == null && desired != applied) {
                            capturePosition()
                            applyProgram(restorePosition = true)
                        }
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                PlaybackTelemetry.playing = isPlaying && activeNotice == null
            }

            override fun onRenderedFirstFrame() {
                Log.d(TAG, "rendered first video frame")
            }

            override fun onPlayerError(error: PlaybackException) {
                sk.parksnow.signage.maintenance.PlaybackTelemetry.lastError = error.errorCodeName
                sk.parksnow.signage.maintenance.AppLog.event("playback_error", error.errorCodeName)
                Log.w(TAG, "Media playback failed: ${error.errorCodeName}", error)
                val failedItem = exo.currentMediaItem ?: run {
                    showMessage(R.string.media_playback_failed)
                    return
                }
                lastMediaFailure = SystemClock.elapsedRealtime()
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

    private fun checkpoint() {
        capturePosition()
        lastCheckpoint = SystemClock.elapsedRealtime()
        if (resumeId != null) getSharedPreferences("playback-resume", MODE_PRIVATE).edit()
            .putString(STATE_MEDIA_ID, resumeId).putLong(STATE_POSITION_MS, resumePositionMs).apply()
    }

    private fun command(command: String): Boolean {
        val exo = player ?: return false
        if (!resumed || !hasWindowFocus() || activeNotice != null || exo.mediaItemCount == 0) return false
        when (command) {
            "previous" -> exo.seekToPreviousMediaItem()
            "next" -> exo.seekToNextMediaItem()
            "pause" -> { userPaused = true; exo.pause() }
            "resume" -> { userPaused = false; exo.play() }
            else -> return false
        }
        checkpoint()
        return true
    }

    private fun updateNotice(itemCompleted: Boolean = false) {
        if (!resumed || userPaused) return
        val hasMedia = desired.any { it.media.file.name !in failedIds }
        val next = noticeRotation.next(
            cachedNotices, System.currentTimeMillis(), SystemClock.elapsedRealtime(),
            hasMedia, itemCompleted,
        )
        val previous = activeNotice
        if (next != null) {
            if (previous == null && next.mode == "exclusive" && !itemCompleted && player?.currentMediaItem != null) {
                skipInterruptedItem = true
            }
            if (next != previous) {
                Log.d(TAG, "Showing announcement id=${next.id} mode=${next.mode}")
                showNotice(next)
            }
        } else if (previous != null) {
            activeNotice = null
            PlaybackTelemetry.kind = "media"
            hideClock()
            if (skipInterruptedItem) player?.seekToNextMediaItem()
            skipInterruptedItem = false
            if (desired != applied || player == null || !hasMedia) {
                capturePosition()
                applyProgram(restorePosition = true)
            } else if (resumed && !userPaused) {
                synchronizeClock()
                player?.play()
            }
            Log.d(TAG, "Announcement ended; resuming program")
        }
    }

    private fun showNotice(notice: Notice) {
        activeNotice = notice
        PlaybackTelemetry.kind = "notice"
        player?.pause()
        val screen = localScreen()
        fun safe(value: String) = TextUtils.htmlEncode(value)
        val label = when (notice.category) {
            "urgent" -> "Mimoriadny"
            "operation" -> "Prevádzkový"
            else -> "Informačný"
        }
        val bilingual = notice.titleEn.isNotEmpty()
        val kindIcon = if (notice.category == "info") "<circle cx='12' cy='12' r='10'/>"
            else "<path d='M12 2 1 21h22Z'/>"
        val html = """
            <!doctype html><html lang="sk"><meta charset="utf-8">
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src file:; font-src file:; style-src file: 'unsafe-inline'; script-src file:">
            <link rel="stylesheet" href="notice.css"><script src="fit.js" defer></script>
            <body class="notice-screen notice-screen--${notice.category}">
            <main class="notice-board"><header><img src="../admin/parksnow-logo-dark.svg" alt="ParkSnow Donovaly">
            <span class="notice-kind"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 8v5m0 3v.01"/>$kindIcon</svg>$label</span></header>
            <div class="notice-languages ${if (bilingual) "notice-languages--bilingual" else ""}">
            <section class="notice-copy"><div class="notice-titles"><h1 lang="sk">${safe(notice.title)}</h1>
            ${if (bilingual) "<h2 lang='en'>${safe(notice.titleEn)}</h2>" else ""}</div>
            <div class="notice-information">${if (notice.text.isEmpty()) "" else "<p lang='sk'>${safe(notice.text)}</p>"}
            ${if (notice.textEn.isEmpty()) "" else "<p lang='en'>${safe(notice.textEn)}</p>"}</div></section></div>
            <footer>PARK SNOW Donovaly</footer></main></body></html>
        """.trimIndent()
        screen.loadDataWithBaseURL("file:///android_asset/notices/", html, "text/html", "UTF-8", null)
    }

    // Media3 times a tiny bundled image; the live offline clock is drawn above it.
    // Clocks share the same ordered timeline, pause, seek and repeat behavior as media.
    private fun synchronizeClock() {
        if (activeNotice != null) return
        val id = player?.currentMediaItem?.mediaId
        if (id != null && ContentRepository.CLOCK_ID.matches(id)) showClock(id)
        else { hideClock(); PlaybackTelemetry.kind = "media" }
    }

    private fun showClock(id: String? = null) {
        PlaybackTelemetry.kind = "clock"
        PlaybackTelemetry.mediaId = id
        if (clockView != null) return
        localScreen().loadUrl("file:///android_asset/clock/index.html")
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun localScreen(): WebView {
        clockView?.let { return it }
        emptyView.visibility = View.GONE
        playerView.visibility = View.INVISIBLE
        val root = findViewById<FrameLayout>(R.id.offline_root)
        val view = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.blockNetworkLoads = true
            setBackgroundColor(0xff071b2b.toInt())
        }
        root.addView(view, FrameLayout.LayoutParams(-1, -1))
        clockView = view
        return view
    }

    private fun hideClock() {
        val view = clockView ?: return
        findViewById<FrameLayout>(R.id.offline_root).removeView(view)
        view.destroy()
        clockView = null
        playerView.visibility = View.VISIBLE
    }

    private fun showMessage(message: Int) {
        PlaybackTelemetry.kind = "error"
        hideClock()
        emptyView.setText(message)
        emptyView.visibility = View.VISIBLE
    }

    internal companion object {
        const val SHOW_CLOCK = "sk.parksnow.signage.extra.SHOW_CLOCK"
        const val IMAGE_DURATION_SECONDS = "sk.parksnow.signage.extra.IMAGE_DURATION_SECONDS"
        private const val STATE_MEDIA_ID = "mediaId"
        private const val STATE_POSITION_MS = "mediaPositionMs"
        private const val PROGRAM_POLL_MS = 1_000L
        private const val TAG = "ParkSnowPlayback"
    }
}
