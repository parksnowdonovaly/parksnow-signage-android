package sk.parksnow.signage.updates

import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

internal data class Release(val code: Long, val name: String, val notes: String, val url: String, val sha256: String, val bytes: Long) {
    fun json() = JSONObject().put("code", code).put("name", name).put("notes", notes).put("url", url).put("sha256", sha256).put("bytes", bytes)
    companion object {
        fun read(row: JSONObject) = Release(row.getLong("code"), row.getString("name"), row.getString("notes"),
            row.getString("url"), row.getString("sha256"), row.getLong("bytes"))
    }
}

internal object ReleaseSource {
    const val MAX_APK = 300L * 1024 * 1024
    fun select(rows: JSONArray, beta: Boolean, currentCode: Long): Release? {
        val results = mutableListOf<Release>()
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            if (row.optBoolean("draft") || (!beta && row.optBoolean("prerelease"))) continue
            val assets = row.getJSONArray("assets")
            for (j in 0 until assets.length()) {
                val asset = assets.getJSONObject(j)
                val match = Regex("parksnow-([1-9][0-9]{0,8})\\.apk").matchEntire(asset.getString("name")) ?: continue
                val code = match.groupValues[1].toLong()
                if (code <= currentCode) continue
                val digest = asset.optString("digest")
                require(Regex("sha256:[0-9a-f]{64}").matches(digest)) { "release_missing_digest" }
                val bytes = asset.getLong("size")
                require(bytes in 1..MAX_APK)
                results += Release(code, row.getString("tag_name").take(100), row.optString("body").take(20000),
                    asset.getString("browser_download_url"), digest.removePrefix("sha256:"), bytes)
            }
        }
        return results.maxByOrNull { it.code }
    }

    /** Fixed GitHub HTTPS hosts, with bounded redirects and no credentials. */
    fun <T> read(url: String, block: (InputStream) -> T): T {
        var target = URL(url)
        repeat(5) {
            require(target.protocol == "https" && target.userInfo == null && (target.port == -1 || target.port == 443))
            require(target.host in setOf("api.github.com", "github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com"))
            val connection = target.openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.setRequestProperty("User-Agent", "ParkSnow-Signage")
            connection.setRequestProperty("Accept", if (target.host == "api.github.com") "application/vnd.github+json" else "application/octet-stream")
            try {
                if (connection.responseCode in listOf(301, 302, 303, 307, 308)) {
                    target = URL(target, connection.getHeaderField("Location") ?: error("invalid_redirect"))
                } else {
                    check(connection.responseCode == 200) { "github_http_${connection.responseCode}" }
                    return connection.inputStream.use(block)
                }
            } finally { connection.disconnect() }
        }
        error("too_many_redirects")
    }

    fun releases(repository: String): JSONArray = read("https://api.github.com/repos/$repository/releases?per_page=100") {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16384)
        var total = 0
        while (true) {
            val count = it.read(buffer)
            if (count < 0) break
            total += count
            require(total <= 4 * 1024 * 1024) { "release_response_too_large" }
            output.write(buffer, 0, count)
        }
        JSONArray(output.toString("UTF-8"))
    }
}
