package sk.parksnow.signage.maintenance

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.IdentityHashMap

/** Immutable serialized samples cross the main-thread / HTTP-thread boundary. No disk writes per frame. */
internal object PlaybackHealth {
    @Volatile private var sample = JSONObject().put("available", false).toString()
    fun publish(value: JSONObject) { sample = value.toString() }
    fun snapshot() = JSONObject(sample)
}

@OptIn(UnstableApi::class)
internal class PlaybackMeasurements(private val player: ExoPlayer) : AnalyticsListener {
    private val began = SystemClock.elapsedRealtime()
    private val counters = IdentityHashMap<DecoderCounters, Boolean>()
    private val decoders = linkedMapOf<String, Int>()
    private var retiredRendered = 0L
    private var retiredDropped = 0L
    private var retiredSkipped = 0L
    private var retiredMaxDropped = 0
    private var bufferingMs = 0L
    private var sampledAt = began
    private var wasBuffering = false
    var recoveries = 0
    var stalls = 0
    var transitions = 0L

    override fun onVideoEnabled(eventTime: AnalyticsListener.EventTime, decoderCounters: DecoderCounters) {
        counters[decoderCounters] = true
    }
    override fun onVideoDisabled(eventTime: AnalyticsListener.EventTime, decoderCounters: DecoderCounters) {
        if (counters.remove(decoderCounters) == null) return
        decoderCounters.ensureUpdated()
        retiredRendered += decoderCounters.renderedOutputBufferCount
        retiredDropped += decoderCounters.droppedBufferCount
        retiredSkipped += decoderCounters.skippedOutputBufferCount
        retiredMaxDropped = maxOf(retiredMaxDropped, decoderCounters.maxConsecutiveDroppedBufferCount)
    }
    override fun onVideoDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String,
        initializedTimestampMs: Long, initializationDurationMs: Long) {
        decoders[decoderName] = (decoders[decoderName] ?: 0) + 1
    }
    override fun onVideoDecoderReleased(eventTime: AnalyticsListener.EventTime, decoderName: String) {
        val count = (decoders[decoderName] ?: 0) - 1
        if (count <= 0) decoders.remove(decoderName) else decoders[decoderName] = count
    }

    fun snapshot(active: Boolean, mode: String, kind: String, paused: Boolean): JSONObject {
        val now = SystemClock.elapsedRealtime()
        if (wasBuffering) bufferingMs += (now - sampledAt).coerceIn(0, 5_000)
        sampledAt = now
        wasBuffering = active && !paused && kind == "media" && player.playWhenReady && player.playbackState == Player.STATE_BUFFERING
        var rendered = retiredRendered; var dropped = retiredDropped; var skipped = retiredSkipped; var maxDropped = retiredMaxDropped
        for (counter in counters.keys) {
            counter.ensureUpdated()
            rendered += counter.renderedOutputBufferCount
            dropped += counter.droppedBufferCount
            skipped += counter.skippedOutputBufferCount
            maxDropped = maxOf(maxDropped, counter.maxConsecutiveDroppedBufferCount)
        }
        val state = when {
            !active -> "suspended"
            paused -> "paused"
            kind == "notice" -> "notice"
            kind == "clock" -> "clock"
            else -> when (player.playbackState) {
                Player.STATE_READY -> if (player.isPlaying) "playing" else "ready"
                Player.STATE_BUFFERING -> "buffering"
                Player.STATE_ENDED -> "ended"
                else -> "idle"
            }
        }
        val format = player.videoFormat
        return JSONObject().put("available", true).put("sampledAt", System.currentTimeMillis())
            .put("active", active).put("state", state).put("mode", mode).put("kind", kind)
            .put("sessionSeconds", (now - began) / 1000).put("positionMs", player.currentPosition)
            .put("mediaId", player.currentMediaItem?.mediaId ?: JSONObject.NULL)
            .put("videoFormat", if (kind == "media" && format != null) JSONObject()
                .put("mime", format.sampleMimeType).put("width", format.width).put("height", format.height)
                .put("frameRate", if (format.frameRate > 0) format.frameRate else JSONObject.NULL) else JSONObject.NULL)
            .put("decoders", JSONArray(decoders.map { (name, count) -> JSONObject().put("name", name).put("instances", count) }))
            .put("renderedFrames", rendered).put("droppedFrames", dropped).put("skippedFrames", skipped)
            .put("maxConsecutiveDroppedFrames", maxDropped)
            .put("droppedPercent", if (rendered + dropped > 0) dropped * 100.0 / (rendered + dropped) else JSONObject.NULL)
            .put("bufferingMs", bufferingMs).put("transitions", transitions)
            .put("stalls", stalls).put("recoveries", recoveries).put("watchdogSeconds", 30)
            .put("evidence", "renderer_diagnostics_not_proof_of_display")
    }
}
