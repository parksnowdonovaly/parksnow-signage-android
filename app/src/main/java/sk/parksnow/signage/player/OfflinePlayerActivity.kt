package sk.parksnow.signage.player

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import sk.parksnow.signage.R
import sk.parksnow.signage.display.DisplayActions

class OfflinePlayerActivity : ComponentActivity() {
    private lateinit var playback: PlaybackEngine
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.offline_player)
        playback = PlaybackEngine(this, findViewById(R.id.offline_root), lifecycleScope, { hasWindowFocus() })
        playback.initialize(savedInstanceState)
    }
    override fun onStart() {
        super.onStart()
        OverlayPlayback.stop("local_player")
        playback.start(intent.getBooleanExtra(SHOW_CLOCK, false))
    }
    override fun onResume() {
        super.onResume()
        OverlayPlayback.stop("local_player")
        playback.resume()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        DisplayActions.onFocus(this, hasFocus)
        if (::playback.isInitialized) playback.focusChanged(hasFocus)
    }
    override fun onPause() { playback.pause(); super.onPause() }
    override fun onStop() { playback.stop(); super.onStop() }
    override fun onSaveInstanceState(outState: Bundle) {
        playback.saveState(outState)
        super.onSaveInstanceState(outState)
    }
    internal companion object {
        const val SHOW_CLOCK = "sk.parksnow.signage.extra.SHOW_CLOCK"
        const val IMAGE_DURATION_SECONDS = "sk.parksnow.signage.extra.IMAGE_DURATION_SECONDS"
    }
}
