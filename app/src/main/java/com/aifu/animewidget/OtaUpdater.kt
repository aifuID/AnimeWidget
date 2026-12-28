package com.aifu.animewidget

import android.app.DownloadManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object OtaUpdater {
    private const val PREF = "app_prefs"
    private const val KEY_MODE = "ota_mode"
    private const val KEY_WIFI_ONLY = "ota_wifi_only"
    private const val REPO_API_LATEST = "https://api.github.com/repos/aifuID/AnimeWidget/releases/latest"
    private const val REPO_API_ALL = "https://api.github.com/repos/aifuID/AnimeWidget/releases?per_page=15"

    enum class UpdateMode(val prefVal: String, val includePrerelease: Boolean, val isAuto: Boolean) {
        MANUAL_STABLE("manual_stable", false, false),
        MANUAL_PRERELEASE("manual_prerelease", true, false),
        AUTO_RELEASE("auto_release", false, true),
        AUTO_PRERELEASE("auto_prerelease", true, true);

        companion object {
            fun fromPref(v: String?): UpdateMode = when (v) {
                "manual" -> MANUAL_STABLE
                "auto_release" -> AUTO_RELEASE
                "auto_prerelease" -> AUTO_PRERELEASE
                else -> values().firstOrNull { it.prefVal == v } ?: MANUAL_STABLE
            }
            fun fromFlags(auto: Boolean, prerelease: Boolean): UpdateMode = when {
                auto && prerelease -> AUTO_PRERELEASE
                auto && !prerelease -> AUTO_RELEASE
                !auto && prerelease -> MANUAL_PRERELEASE
                else -> MANUAL_STABLE
            }
        }
    }

    data class Result(
        val hasUpdate: Boolean,
        val latestTag: String,
        val apkUrl: String?,
        val message: String,
        val isPrerelease: Boolean = false,
        val releaseNotes: String = ""
    )

    fun getMode(ctx: Context): UpdateMode {
        val v = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_MODE, UpdateMode.MANUAL_STABLE.prefVal)
        return UpdateMode.fromPref(v)
    }

    fun setMode(ctx: Context, mode: UpdateMode) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(KEY_MODE, mode.prefVal).apply()
    }

    fun isAutoEnabled(ctx: Context): Boolean = getMode(ctx).isAuto
    fun setAutoEnabled(ctx: Context, auto: Boolean) =
        setMode(ctx, UpdateMode.fromFlags(auto, isPrereleaseChannel(ctx)))

    fun isPrereleaseChannel(ctx: Context): Boolean = getMode(ctx).includePrerelease
    fun setPrereleaseChannel(ctx: Context, pre: Boolean) =
        setMode(ctx, UpdateMode.fromFlags(isAutoEnabled(ctx), pre))

    fun isWifiOnly(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY_WIFI_ONLY, false)

    fun setWifiOnly(ctx: Context, wifiOnly: Boolean) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_WIFI_ONLY, wifiOnly).apply()
    }

    private fun isOnWifi(ctx: Context): Boolean {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun check(ctx: Context): Result = withContext(Dispatchers.IO) {
        val mode = getMode(ctx)
        val includePrerelease = mode.includePrerelease
        val current = try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: BuildConfig.VERSION_NAME
        } catch (_: Exception) { BuildConfig.VERSION_NAME }

        try {
            val url = if (includePrerelease) REPO_API_ALL else REPO_API_LATEST
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 10000
            conn.setRequestProperty("User-Agent", "AnimeHUDWidget/$current")
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            val code = conn.responseCode
            if (code != 200) {
                return@withContext Result(false, current, null, LangManager.t(ctx, "ota_no_release", code.toString()))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            var tag = ""
            var apkUrl: String? = null
            var isPre = false
            var notes = ""

            if (includePrerelease) {
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val rel = arr.getJSONObject(i)
                    val t = rel.optString("tag_name", "").trim()
                    if (t.isBlank()) continue
                    val assets = rel.optJSONArray("assets")
                    var foundApk: String? = null
                    if (assets != null) {
                        for (j in 0 until assets.length()) {
                            val a = assets.getJSONObject(j)
                            if (a.optString("name", "").endsWith(".apk", ignoreCase = true)) {
                                foundApk = a.optString("browser_download_url", null)
                                break
                            }
                        }
                    }
                    if (foundApk != null) {
                        tag = t
                        apkUrl = foundApk
                        isPre = rel.optBoolean("prerelease", false) || isPreReleaseTag(t)
                        notes = rel.optString("body", "").trim()
                        break
                    }
                }
            } else {
                val json = JSONObject(body)
                tag = json.optString("tag_name", "").trim()
                isPre = json.optBoolean("prerelease", false) || isPreReleaseTag(tag)
                notes = json.optString("body", "").trim()
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name", "").endsWith(".apk", ignoreCase = true)) {
                            apkUrl = a.optString("browser_download_url", null)
                            break
                        }
                    }
                }
            }

            if (tag.isBlank()) return@withContext Result(false, current, null, LangManager.t(ctx, "ota_no_apk"))

            val hasUpdate = isNewer(tag, current)
            val currentAheadOfStable = !includePrerelease && compareVer(current, tag) > 0

            if (currentAheadOfStable) {
                Result(true, tag, apkUrl, LangManager.t(ctx, "ota_stable_suggest", tag, current), false, notes)
            } else if (hasUpdate && apkUrl != null) {
                val msg = if (isPre) LangManager.t(ctx, "ota_available_pre", tag, current)
                else LangManager.t(ctx, "ota_available", tag, current)
                Result(true, tag, apkUrl, msg, isPre, notes)
            } else if (hasUpdate) {
                Result(true, tag, null, LangManager.t(ctx, "ota_no_apk"), isPre, notes)
            } else {
                Result(false, tag.ifBlank { "v$current" }, null, LangManager.t(ctx, "ota_latest", current), isPre, notes)
            }
        } catch (e: Exception) {
            Result(false, current, null, LangManager.t(ctx, "ota_error", e.message ?: "network error"))
        }
    }

    suspend fun autoCheckAndDownload(ctx: Context): Result? {
        if (!isAutoEnabled(ctx)) return null
        if (isWifiOnly(ctx) && !isOnWifi(ctx)) return null
        val res = check(ctx)
        if (res.hasUpdate && res.apkUrl != null) download(ctx, res.apkUrl, res.latestTag)
        return res
    }

    private data class SemVer(val major: Int, val minor: Int, val patch: Int, val pre: String)

    private fun parseVer(raw: String): SemVer {
        val clean = raw.trim().trimStart('v', 'V')
        val parts = clean.split("-", limit = 2)
        val nums = parts[0].split(".")
        return SemVer(
            nums.getOrNull(0)?.toIntOrNull() ?: 0,
            nums.getOrNull(1)?.toIntOrNull() ?: 0,
            nums.getOrNull(2)?.toIntOrNull() ?: 0,
            parts.getOrNull(1) ?: ""
        )
    }

    private fun compareVer(a: String, b: String): Int {
        val pa = parseVer(a)
        val pb = parseVer(b)
        if (pa.major != pb.major) return pa.major.compareTo(pb.major)
        if (pa.minor != pb.minor) return pa.minor.compareTo(pb.minor)
        if (pa.patch != pb.patch) return pa.patch.compareTo(pb.patch)
        return pa.pre.compareTo(pb.pre)
    }

    private fun isNewer(latestTag: String, currentVer: String): Boolean {
        val l = parseVer(latestTag); val c = parseVer(currentVer)
        if (l.major != c.major) return l.major > c.major
        if (l.minor != c.minor) return l.minor > c.minor
        if (l.patch != c.patch) return l.patch > c.patch
        if (l.pre.isNotBlank() && c.pre.isBlank()) return false
        if (l.pre.isNotBlank() && c.pre.isNotBlank()) return l.pre != c.pre
        return false
    }

    fun download(ctx: Context, url: String, tag: String) {
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val req = DownloadManager.Request(Uri.parse(url))
            .setTitle("Anime HUD Widget $tag")
            .setDescription("Downloading update APK...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Anime-HUD-Widget-$tag.apk")
            .setMimeType("application/vnd.android.package-archive")
        dm.enqueue(req)
    }

    fun isPreReleaseTag(tag: String?): Boolean {
        val t = (tag ?: "").lowercase().trim()
        if (t.contains("-pre") || t.contains("pre-release") || t.contains("beta") || t.contains("alpha") || t.contains("rc")) return true
        return Regex("^v?\\d+\\.\\d+\\.\\d+").containsMatchIn(t)
    }
}
