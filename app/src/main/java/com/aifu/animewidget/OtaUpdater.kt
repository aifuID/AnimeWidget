package com.aifu.animewidget

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object OtaUpdater {
    private const val REPO_API = "https://api.github.com/repos/aifuID/AnimeWidget/releases/latest"
    data class Result(val hasUpdate: Boolean, val latestTag: String, val apkUrl: String?, val message: String)

    suspend fun check(ctx: Context): Result = withContext(Dispatchers.IO) {
        val current = try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) { "1.0" }

        try {
            val conn = URL(REPO_API).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 10000
            conn.setRequestProperty("User-Agent", "AnimeWidget/1.0")
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            val code = conn.responseCode
            if (code != 200) {
                return@withContext Result(false, current, null, "Belum ada release OTA di GitHub (HTTP $code).")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim()
            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    val name = a.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = a.optString("browser_download_url", null)
                        break
                    }
                }
            }
            val cleanLatest = tag.trimStart('v', 'V')
            val cleanCurrent = current.trimStart('v', 'V')
            val hasUpdate = cleanLatest.isNotBlank() && cleanLatest != cleanCurrent
            if (hasUpdate && apkUrl != null) {
                Result(true, tag, apkUrl, "Update tersedia: $tag (terpasang: v$current)")
            } else if (hasUpdate && apkUrl == null) {
                Result(true, tag, null, "Rilis $tag ada tapi belum ada file APK.")
            } else if (apkUrl != null) {
                Result(false, tag.ifBlank { "v$current" }, apkUrl, "Kamu sudah pakai versi terbaru (v$current). Ketuk tombol lagi untuk unduh ulang APK.")
            } else {
                Result(false, tag.ifBlank { "v$current" }, null, "Kamu sudah pakai versi terbaru (v$current).")
            }
        } catch (e: Exception) {
            Result(false, current, null, "Gagal cek OTA: ${e.message ?: "network error"}")
        }
    }

    fun download(ctx: Context, url: String, tag: String) {
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val uri = Uri.parse(url)
        val req = DownloadManager.Request(uri)
            .setTitle("Anime HUD Widget $tag")
            .setDescription("Mengunduh update APK...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "AnimeWidget-$tag.apk")
            .setMimeType("application/vnd.android.package-archive")
        dm.enqueue(req)
    }
}
