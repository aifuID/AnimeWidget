package com.aifu.animewidget

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException

data class MirrorCandidate(val label: String, val url: String)

data class OtaReleaseInfo(
    val tag: String,
    val version: String,
    val channel: String,
    val sizeBytes: Long,
    val sha256: String,
    val githubUrl: String,
    val gdriveUrl: String,
    val publishedAt: String
)

data class MirrorProbeResult(
    val candidate: MirrorCandidate,
    val bytesPerSec: Long,
    val elapsedMs: Long
)

data class MirrorDownloadResult(
    val file: File,
    val mirrorUsed: String,
    val avgBytesPerSec: Long,
    val probeSummary: String
)

object OtaMirrorDownloader {
    private const val PROBE_BYTES = 256 * 1024
    private const val MIN_VALID_PROBE = 16 * 1024
    private const val LOW_SPEED_BPS = 25L * 1024L
    private const val LOW_SPEED_GRACE_MS = 6000L

    fun gdriveDownloadUrl(fileId: String): String =
        "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"

    private fun parseReleaseObj(obj: JSONObject?, fallbackChannel: String): OtaReleaseInfo? {
        obj ?: return null
        val tag = obj.optString("tag").trim()
        if (tag.isBlank()) return null
        val gid = obj.optString("gdrive_id").trim()
        val gurl = obj.optString("gdrive_url").trim().ifBlank {
            if (gid.isNotBlank()) gdriveDownloadUrl(gid) else ""
        }
        return OtaReleaseInfo(
            tag = tag,
            version = obj.optString("version").ifBlank { tag.trimStart('v', 'V') },
            channel = obj.optString("channel", fallbackChannel),
            sizeBytes = obj.optLong("size_bytes", 0L),
            sha256 = obj.optString("sha256").trim(),
            githubUrl = obj.optString("github_url").trim(),
            gdriveUrl = gurl,
            publishedAt = obj.optString("published_at").trim()
        )
    }

    suspend fun fetchAllFromDrive(manifestFileId: String): Pair<OtaReleaseInfo?, OtaReleaseInfo?> =
        withContext(Dispatchers.IO) {
            if (manifestFileId.isBlank()) return@withContext null to null
            var conn: HttpURLConnection? = null
            try {
                conn = openWithRedirects(
                    gdriveDownloadUrl(manifestFileId),
                    rangeHeader = null,
                    connectTimeoutMs = 6000,
                    readTimeoutMs = 8000
                )
                if (conn.responseCode !in 200..299) return@withContext null to null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(body)
                val stable = parseReleaseObj(root.optJSONObject("stable"), "stable")
                val pre = parseReleaseObj(root.optJSONObject("prerelease"), "prerelease")
                stable to pre
            } catch (_: Exception) {
                null to null
            } finally {
                conn?.disconnect()
            }
        }

    suspend fun fetchManifestFromDrive(manifestFileId: String, channel: String): OtaReleaseInfo? {
        val (stable, pre) = fetchAllFromDrive(manifestFileId)
        return if (channel == "prerelease") pre else stable
    }

    suspend fun pickFastestMirrors(candidates: List<MirrorCandidate>): Pair<List<MirrorCandidate>, String> =
        coroutineScope {
            val valid = candidates.filter { it.url.isNotBlank() }
            if (valid.size <= 1) return@coroutineScope valid to (valid.firstOrNull()?.label ?: "-")

            val probes = valid.map { c ->
                async(Dispatchers.IO) { probeMirror(c) }
            }.awaitAll()

            val ok = probes.filterNotNull().sortedByDescending { it.bytesPerSec }
            val summary = if (ok.isEmpty()) {
                "Fallback order"
            } else {
                ok.joinToString(" | ") { "${it.candidate.label}: ${formatSpeed(it.bytesPerSec)}" }
            }

            val ordered = ok.map { it.candidate } + valid.filter { c -> ok.none { it.candidate.url == c.url } }
            ordered to summary
        }

    private fun probeMirror(candidate: MirrorCandidate): MirrorProbeResult? {
        var conn: HttpURLConnection? = null
        return try {
            val startNs = System.nanoTime()
            conn = openWithRedirects(
                candidate.url,
                rangeHeader = "bytes=0-${PROBE_BYTES - 1}",
                connectTimeoutMs = 5000,
                readTimeoutMs = 6000
            )
            if (conn.responseCode != 200 && conn.responseCode != 206) return null
            val ct = conn.contentType?.lowercase(Locale.ROOT).orEmpty()
            if (ct.contains("text/html")) return null

            val buf = ByteArray(16 * 1024)
            var total = 0L
            var b0 = -1
            var b1 = -1
            conn.inputStream.use { input ->
                while (total < PROBE_BYTES) {
                    val toRead = minOf(buf.size.toLong(), PROBE_BYTES - total).toInt()
                    val r = input.read(buf, 0, toRead)
                    if (r <= 0) break
                    if (total == 0L) {
                        b0 = buf[0].toInt() and 0xFF
                        if (r > 1) b1 = buf[1].toInt() and 0xFF
                    } else if (total == 1L) {
                        b1 = buf[0].toInt() and 0xFF
                    }
                    total += r
                }
            }
            if (b0 != 0x50 || b1 != 0x4B) return null
            if (total < MIN_VALID_PROBE) return null

            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val bps = (total * 1000L) / elapsedMs
            MirrorProbeResult(candidate, bps, elapsedMs)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadFastestApk(
        info: OtaReleaseInfo,
        outFile: File,
        onStatus: (String) -> Unit = {},
        onProgress: (mirror: String, downloaded: Long, total: Long, bytesPerSec: Long) -> Unit = { _, _, _, _ -> }
    ): MirrorDownloadResult = withContext(Dispatchers.IO) {
        val candidates = listOf(
            MirrorCandidate("Google Drive", info.gdriveUrl),
            MirrorCandidate("GitHub", info.githubUrl)
        ).filter { it.url.isNotBlank() }

        if (candidates.isEmpty()) throw IOException("No OTA download URL available.")

        onStatus("GitHub vs Google Drive...")
        val (ordered, summary) = pickFastestMirrors(candidates)
        var lastError: Exception? = null

        for (idx in ordered.indices) {
            val mirror = ordered[idx]
            val hasBackup = idx < ordered.lastIndex
            val tmp = File(outFile.parentFile, "${outFile.name}.part")
            if (tmp.exists()) tmp.delete()
            try {
                onStatus("${mirror.label} ($summary)")
                val avgBps = downloadSingle(
                    mirror = mirror,
                    dest = tmp,
                    expectedSize = info.sizeBytes,
                    expectedSha256 = info.sha256,
                    allowSlowSwitch = hasBackup,
                    onProgress = onProgress
                )
                if (outFile.exists()) outFile.delete()
                if (!tmp.renameTo(outFile)) {
                    tmp.copyTo(outFile, overwrite = true)
                    tmp.delete()
                }
                return@withContext MirrorDownloadResult(outFile, mirror.label, avgBps, summary)
            } catch (e: CancellationException) {
                tmp.delete()
                throw e
            } catch (e: Exception) {
                tmp.delete()
                if (!coroutineContext.isActive) throw e
                lastError = e
                if (hasBackup) {
                    val nextLabel = ordered[idx + 1].label
                    onStatus("${mirror.label} (${e.message}) → $nextLabel")
                }
            }
        }
        throw lastError ?: IOException("All download mirrors failed.")
    }

    private suspend fun downloadSingle(
        mirror: MirrorCandidate,
        dest: File,
        expectedSize: Long,
        expectedSha256: String,
        allowSlowSwitch: Boolean,
        onProgress: (String, Long, Long, Long) -> Unit
    ): Long {
        var conn: HttpURLConnection? = null
        try {
            conn = openWithRedirects(
                mirror.url,
                rangeHeader = null,
                connectTimeoutMs = 7000,
                readTimeoutMs = 10000
            )
            if (conn.responseCode !in 200..299) {
                throw IOException("HTTP ${conn.responseCode}")
            }
            val ct = conn.contentType?.lowercase(Locale.ROOT).orEmpty()
            if (ct.contains("text/html")) {
                throw IOException("HTML response")
            }

            val total = conn.contentLengthLong.takeIf { it > 0 } ?: expectedSize
            val digest = MessageDigest.getInstance("SHA-256")
            val startNs = System.nanoTime()
            var lastTickMs = 0L
            var lastWindowBytes = 0L
            var lastWindowMs = 0L
            var slowSinceMs = -1L
            var downloaded = 0L
            var b0 = -1
            var b1 = -1
            val buf = ByteArray(32 * 1024)

            conn.inputStream.use { input ->
                FileOutputStream(dest).use { out ->
                    while (true) {
                        if (!coroutineContext.isActive) throw CancellationException("Cancelled")
                        val r = input.read(buf)
                        if (r <= 0) break
                        if (downloaded == 0L) {
                            b0 = buf[0].toInt() and 0xFF
                            if (r > 1) b1 = buf[1].toInt() and 0xFF
                        } else if (downloaded == 1L) {
                            b1 = buf[0].toInt() and 0xFF
                        }
                        if (downloaded + r >= 2 && (b0 != 0x50 || b1 != 0x4B)) {
                            throw IOException("Invalid APK header")
                        }
                        out.write(buf, 0, r)
                        digest.update(buf, 0, r)
                        downloaded += r

                        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                        if (elapsedMs - lastTickMs >= 250L) {
                            lastTickMs = elapsedMs
                            val bps = (downloaded * 1000L) / elapsedMs
                            onProgress(mirror.label, downloaded, total, bps)
                        }

                        if (allowSlowSwitch && elapsedMs - lastWindowMs >= 1500L) {
                            val dt = (elapsedMs - lastWindowMs).coerceAtLeast(1L)
                            val winBps = ((downloaded - lastWindowBytes) * 1000L) / dt
                            lastWindowBytes = downloaded
                            lastWindowMs = elapsedMs
                            val notAlmostDone = total <= 0L || downloaded < (total * 85L) / 100L
                            if (winBps < LOW_SPEED_BPS && notAlmostDone) {
                                if (slowSinceMs < 0L) slowSinceMs = elapsedMs
                                if (elapsedMs - slowSinceMs >= LOW_SPEED_GRACE_MS) {
                                    throw IOException("Slow speed (${formatSpeed(winBps)})")
                                }
                            } else {
                                slowSinceMs = -1L
                            }
                        }
                    }
                }
            }

            if (expectedSize > 0L && downloaded != expectedSize) {
                throw IOException("Size mismatch ($downloaded vs $expectedSize)")
            }
            if (expectedSha256.isNotBlank()) {
                val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualHex.equals(expectedSha256, ignoreCase = true)) {
                    throw IOException("SHA-256 mismatch")
                }
            }

            val totalElapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val avgBps = (downloaded * 1000L) / totalElapsedMs
            onProgress(mirror.label, downloaded, downloaded, avgBps)
            return avgBps
        } finally {
            conn?.disconnect()
        }
    }

    private fun openWithRedirects(
        urlStr: String,
        rangeHeader: String?,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        maxRedirects: Int = 6
    ): HttpURLConnection {
        var current = urlStr
        repeat(maxRedirects) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                requestMethod = "GET"
                setRequestProperty("User-Agent", "AnimeHudWidget-OTA/1.0")
                if (rangeHeader != null) setRequestProperty("Range", rangeHeader)
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IOException("Redirect without Location ($code)")
                current = URL(URL(current), loc).toString()
            } else {
                return conn
            }
        }
        throw IOException("Too many redirects")
    }

    fun formatSpeed(bytesPerSec: Long): String = when {
        bytesPerSec >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / (1024f * 1024f))
        bytesPerSec >= 1024 -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024f)
        else -> "$bytesPerSec B/s"
    }
}
