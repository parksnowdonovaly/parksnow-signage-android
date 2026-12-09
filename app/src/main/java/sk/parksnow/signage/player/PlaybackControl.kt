package sk.parksnow.signage.player

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Own resumed activity or explicitly started overlay only. Commands never start an activity or change the display source. */
internal object PlaybackControl {
    // Access exclusively on the main thread; never retain a stopped or paused playback engine.
    var handler: ((String) -> Boolean)? = null
    fun execute(command: String): Boolean = runBlocking {
        withTimeoutOrNull(2000) { withContext(Dispatchers.Main) { handler?.invoke(command) ?: false } } ?: false
    }
}
