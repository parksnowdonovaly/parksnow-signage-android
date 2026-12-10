package sk.parksnow.signage.maintenance

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaCodecList
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import sk.parksnow.signage.media.LocalMediaStore

/** Read-only platform diagnostics. No scanning, pings or external network requests. */
internal class DeviceHealth(private val context: Context) {
    fun snapshot() = JSONObject().put("network", network()).put("decoders", decoders())
        .put("storage", LocalMediaStore(context).storageStatus())
        .put("playback", PlaybackHealth.snapshot())
        .put("generatedAt", System.currentTimeMillis())

    private fun network(): JSONObject = try {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val active = manager.activeNetwork
        val capabilities = active?.let(manager::getNetworkCapabilities)
        val links = active?.let(manager::getLinkProperties)
        val transports = listOf("wifi" to NetworkCapabilities.TRANSPORT_WIFI,
            "ethernet" to NetworkCapabilities.TRANSPORT_ETHERNET,
            "vpn" to NetworkCapabilities.TRANSPORT_VPN,
            "cellular" to NetworkCapabilities.TRANSPORT_CELLULAR)
            .filter { capabilities?.hasTransport(it.second) == true }.map { it.first }
        JSONObject().put("available", true).put("connected", active != null)
            .put("transports", JSONArray(transports))
            .put("validated", capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true)
            .put("internetCapability", capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true)
            .put("captivePortal", capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true)
            .put("metered", if (active == null) JSONObject.NULL else manager.isActiveNetworkMetered)
            .put("interface", links?.interfaceName ?: JSONObject.NULL)
            .put("addresses", JSONArray(links?.linkAddresses.orEmpty().map { "${it.address.hostAddress}/${it.prefixLength}" }))
            .put("dns", JSONArray(links?.dnsServers.orEmpty().map { it.hostAddress }))
            .put("gateways", JSONArray(links?.routes.orEmpty().filter { it.isDefaultRoute }.mapNotNull { it.gateway?.hostAddress }.distinct()))
            .put("networkPermission", context.checkSelfPermission(Manifest.permission.ACCESS_NETWORK_STATE) == PackageManager.PERMISSION_GRANTED)
    } catch (_: RuntimeException) {
        JSONObject().put("available", false).put("error", "network_state_unavailable")
    }

    private fun decoders(): JSONObject {
        val rows = JSONArray()
        return try {
            for (info in MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.take(128)) {
                if (info.isEncoder || (Build.VERSION.SDK_INT >= 29 && info.isAlias)) continue
                for (mime in info.supportedTypes.filter { it in listOf("video/avc", "video/hevc") }) {
                    val row = JSONObject().put("name", info.name).put("mime", mime)
                        .put("hardwareAccelerated", if (Build.VERSION.SDK_INT >= 29) info.isHardwareAccelerated else JSONObject.NULL)
                    try {
                        val capabilities = info.getCapabilitiesForType(mime)
                        row.put("maxSupportedInstances", capabilities.maxSupportedInstances)
                        val video = capabilities.videoCapabilities
                        row.put("fullHd60", video?.areSizeAndRateSupported(1920, 1080, 60.0) ?: false)
                            .put("uhd30", video?.areSizeAndRateSupported(3840, 2160, 30.0) ?: false)
                            .put("uhd60", video?.areSizeAndRateSupported(3840, 2160, 60.0) ?: false)
                    } catch (_: RuntimeException) { row.put("error", "capabilities_unavailable") }
                    rows.put(row)
                }
            }
            JSONObject().put("available", true).put("items", rows).put("basis", "device_reported")
        } catch (_: RuntimeException) {
            JSONObject().put("available", false).put("items", rows).put("error", "codecs_unavailable")
        }
    }
}
