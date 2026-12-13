package dev.kartpad.android.updater

import dev.kartpad.android.data.KartPadConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

object RetroRewindVersionService {
    const val PINNED_PACK_VERSION = "6.14.0"
    const val VERSION_MANIFEST_URL = "https://update.rwfc.net/RetroRewind/RetroRewindVersion.txt"
    const val ARCHIVE_BASE_URL = "https://cdn.update.rwfc.net/RetroRewind/zip/"
    const val KARTPAD_GITHUB_LATEST = "https://api.github.com/repos/chrissotraidis/kartpad/releases/latest"

    private const val MAX_MANIFEST_BYTES = 512 * 1024
    private const val MAX_REDIRECTS = 5
    private const val TIMEOUT_MS = 12_000

    sealed class CheckOutcome {
        data class Success(
            val latestVersion: String,
            val updateAvailable: Boolean,
            val checkedAtMs: Long,
            val archiveUrl: String,
        ) : CheckOutcome()

        data class Failure(
            val reason: String,
            val checkedAtMs: Long,
        ) : CheckOutcome()
    }

    data class AppUpdateInfo(
        val version: String,
        val releaseUrl: String,
    )

    suspend fun checkLatestRetroVersion(installedVersion: String): CheckOutcome =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val body = fetchHttpsBounded(VERSION_MANIFEST_URL, accept = "text/plain")
                ?: return@withContext CheckOutcome.Failure(
                    "Could not reach update.rwfc.net (offline or blocked).",
                    now,
                )
            val latest = parseLatestVersion(body)
                ?: return@withContext CheckOutcome.Failure(
                    "Retro Rewind manifest returned an unrecognized version format.",
                    now,
                )
            val updateNeeded = KartPadConfig.compareVersions(latest, installedVersion) > 0
            CheckOutcome.Success(
                latestVersion = latest,
                updateAvailable = updateNeeded,
                checkedAtMs = now,
                archiveUrl = "${ARCHIVE_BASE_URL}${latest}-full.zip",
            )
        }

    suspend fun checkLatestKartPadRelease(currentVersion: String): AppUpdateInfo? =
        withContext(Dispatchers.IO) {
            val raw = fetchHttpsBounded(KARTPAD_GITHUB_LATEST, accept = "application/vnd.github+json")
                ?: return@withContext null
            runCatching {
                val obj = JSONObject(String(raw, StandardCharsets.UTF_8))
                if (obj.optBoolean("draft") || obj.optBoolean("prerelease")) return@runCatching null
                val tag = obj.optString("tag_name").removePrefix("v").trim()
                val htmlUrl = obj.optString("html_url")
                if (tag.isNotEmpty() && KartPadConfig.compareVersions(tag, currentVersion) > 0) {
                    AppUpdateInfo(tag, htmlUrl)
                } else {
                    null
                }
            }.getOrNull()
        }

    internal fun parseLatestVersion(bytes: ByteArray): String? {
        if (bytes.isEmpty() || bytes.size > MAX_MANIFEST_BYTES) return null
        val text = String(bytes, StandardCharsets.UTF_8)
        var latest: String? = null
        for (rawLine in text.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            val token = trimmed.split(Regex("\\s+"), limit = 2).firstOrNull().orEmpty()
            if (!isValidSemver(token)) continue
            if (latest == null || KartPadConfig.compareVersions(token, latest) > 0) {
                latest = token
            }
        }
        return latest
    }

    private fun isValidSemver(version: String): Boolean {
        if (version.length > 32) return false
        val parts = version.split('.')
        if (parts.size !in 2..4) return false
        return parts.all { part -> part.isNotEmpty() && part.all { it in '0'..'9' } }
    }

    private fun fetchHttpsBounded(initialUrl: String, accept: String): ByteArray? {
        var current = runCatching { URL(initialUrl) }.getOrNull() ?: return null
        for (redirect in 0..MAX_REDIRECTS) {
            if (!current.protocol.equals("https", ignoreCase = true)) return null
            var connection: HttpURLConnection? = null
            try {
                connection = (current.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Accept", accept)
                    setRequestProperty("Accept-Encoding", "identity")
                    setRequestProperty("User-Agent", "KartPad-Android/0.9.0")
                }
                val code = connection.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    if (redirect == MAX_REDIRECTS) return null
                    val loc = connection.getHeaderField("Location") ?: return null
                    current = URL(current, loc)
                    continue
                }
                if (code != HttpURLConnection.HTTP_OK) return null
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                connection.inputStream.use { input ->
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        if (out.size() + read > MAX_MANIFEST_BYTES) return null
                        out.write(buf, 0, read)
                    }
                }
                return out.toByteArray()
            } catch (_: Throwable) {
                return null
            } finally {
                connection?.disconnect()
            }
        }
        return null
    }
}
