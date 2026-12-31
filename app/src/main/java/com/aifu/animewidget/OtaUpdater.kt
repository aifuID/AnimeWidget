package com.aifu.animewidget

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

object OtaUpdater {
    private const val PREF = "app_prefs"
    private const val KEY_MODE = "ota_mode"
    private const val KEY_WIFI_ONLY = "ota_wifi_only"
    private const val KEY_LAST_NOTIFY_MS = "ota_last_notify_ms"
    private const val KEY_LAST_NOTIFY_VER = "ota_last_notify_ver"
    private const val KEY_LAST_NOTIFY_TAG = "ota_last_notify_tag"
    private const val KEY_LAST_CHECK_MS = "ota_last_check_ms"
    private const val FETCH_COOLDOWN_MS = 5L * 60L * 1000L
    private const val NOTIFY_COOLDOWN_MS = 15L * 60L * 1000L

    private const val REPO_API_ALL = "https://api.github.com/repos/aifuID/AnimeWidget/releases?per_page=20"
    private const val MANIFEST_FILE_ID = "1iRnEec43GB4QlRsCyG3sKvdKDAYhea7y"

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

    data class ReleaseTarget(
        val tag: String,
        val githubUrl: String,
        val gdriveUrl: String = "",
        val sizeBytes: Long = 0L,
        val sha256: String = "",
        val isPrerelease: Boolean = false,
        val notes: String = ""
    ) {
        fun toReleaseInfo(): OtaReleaseInfo = OtaReleaseInfo(
            tag = tag,
            version = tag.trimStart('v', 'V'),
            channel = if (isPrerelease) "prerelease" else "stable",
            sizeBytes = sizeBytes,
            sha256 = sha256,
            githubUrl = githubUrl,
            gdriveUrl = gdriveUrl,
            publishedAt = ""
        )
    }

    data class ChannelStatus(
        val currentVersion: String,
        val isCurrentPre: Boolean,
        val latestStable: ReleaseTarget?,
        val latestPre: ReleaseTarget?,
        val errorCode: String? = null
    )

    data class Result(
        val hasUpdate: Boolean,
        val latestTag: String,
        val apkUrl: String?,
        val message: String,
        val isPrerelease: Boolean = false,
        val releaseNotes: String = "",
        val gdriveUrl: String = "",
        val sizeBytes: Long = 0L,
        val sha256: String = "",
        val status: ChannelStatus? = null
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

    fun currentVersion(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: BuildConfig.VERSION_NAME
    } catch (_: Exception) {
        BuildConfig.VERSION_NAME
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

    private fun mergeDriveInfo(base: ReleaseTarget?, drive: OtaReleaseInfo?, isPre: Boolean): ReleaseTarget? {
        if (drive == null) return base
        if (base == null) {
            return ReleaseTarget(
                tag = drive.tag,
                githubUrl = drive.githubUrl,
                gdriveUrl = drive.gdriveUrl,
                sizeBytes = drive.sizeBytes,
                sha256 = drive.sha256,
                isPrerelease = isPre,
                notes = ""
            )
        }
        return if (base.tag.equals(drive.tag, ignoreCase = true)) {
            base.copy(
                githubUrl = base.githubUrl.ifBlank { drive.githubUrl },
                gdriveUrl = drive.gdriveUrl,
                sizeBytes = if (drive.sizeBytes > 0L) drive.sizeBytes else base.sizeBytes,
                sha256 = drive.sha256
            )
        } else if (isNewer(drive.tag, base.tag)) {
            ReleaseTarget(
                tag = drive.tag,
                githubUrl = drive.githubUrl,
                gdriveUrl = drive.gdriveUrl,
                sizeBytes = drive.sizeBytes,
                sha256 = drive.sha256,
                isPrerelease = isPre,
                notes = ""
            )
        } else {
            base
        }
    }

    suspend fun checkChannelStatus(ctx: Context): ChannelStatus = withContext(Dispatchers.IO) {
        val current = currentVersion(ctx)
        val isCurrentPre = isPreReleaseTag(current)

        var latestStable: ReleaseTarget? = null
        var latestPre: ReleaseTarget? = null
        var ghError: String? = null

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(REPO_API_ALL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 8000
                setRequestProperty("User-Agent", "AnimeHUDWidget/$current")
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val code = conn.responseCode
            if (code == 200) {
                val arr = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
                for (i in 0 until arr.length()) {
                    val rel = arr.getJSONObject(i)
                    if (rel.optBoolean("draft", false)) continue
                    val tag = rel.optString("tag_name", "").trim()
                    if (tag.isBlank()) continue
                    val assets = rel.optJSONArray("assets") ?: continue
                    var apkUrl: String? = null
                    var assetSize = 0L
                    for (j in 0 until assets.length()) {
                        val a = assets.getJSONObject(j)
                        if (a.optString("name", "").endsWith(".apk", ignoreCase = true)) {
                            apkUrl = a.optString("browser_download_url", "")
                            assetSize = a.optLong("size", 0L)
                            break
                        }
                    }
                    if (apkUrl.isNullOrBlank()) continue
                    val isPre = rel.optBoolean("prerelease", false) || isPreReleaseTag(tag)
                    val notes = rel.optString("body", "").trim()
                    val item = ReleaseTarget(tag, apkUrl, "", assetSize, "", isPre, notes)
                    if (isPre) {
                        if (latestPre == null || isNewer(tag, latestPre.tag)) latestPre = item
                    } else {
                        if (latestStable == null || isNewer(tag, latestStable.tag)) latestStable = item
                    }
                }
            } else {
                ghError = code.toString()
            }
        } catch (e: Exception) {
            ghError = e.message ?: "network error"
        } finally {
            conn?.disconnect()
        }

        // Ambil ota_manifest.json dari Google Drive (mirror + fallback jika GitHub diblokir/lambat)
        val (driveStable, drivePre) = OtaMirrorDownloader.fetchAllFromDrive(MANIFEST_FILE_ID)
        latestStable = mergeDriveInfo(latestStable, driveStable, isPre = false)
        latestPre = mergeDriveInfo(latestPre, drivePre, isPre = true)

        val effectiveErr = if (latestStable == null && latestPre == null) ghError else null
        ChannelStatus(current, isCurrentPre, latestStable, latestPre, effectiveErr)
    }

    suspend fun check(ctx: Context): Result = withContext(Dispatchers.IO) {
        val includePrerelease = getMode(ctx).includePrerelease
        val status = checkChannelStatus(ctx)
        val current = status.currentVersion

        if (status.latestStable == null && status.latestPre == null && status.errorCode != null) {
            return@withContext Result(
                hasUpdate = false,
                latestTag = current,
                apkUrl = null,
                message = LangManager.t(ctx, "ota_error", status.errorCode),
                status = status
            )
        }

        val updateTarget = pickTargetUpdate(status, includePrerelease)
        val fallbackTarget = if (includePrerelease) {
            when {
                status.latestStable != null && status.latestPre != null ->
                    if (isNewer(status.latestStable.tag, status.latestPre.tag)) status.latestStable else status.latestPre
                status.latestPre != null -> status.latestPre
                else -> status.latestStable
            }
        } else {
            status.latestStable
        }
        val target = updateTarget ?: fallbackTarget

        if (target == null) {
            return@withContext Result(
                hasUpdate = false,
                latestTag = current,
                apkUrl = null,
                message = LangManager.t(ctx, "ota_no_apk"),
                status = status
            )
        }

        val hasMirror = target.githubUrl.isNotBlank() || target.gdriveUrl.isNotBlank()
        val newer = isNewer(target.tag, current)
        val shouldOffer = hasMirror && newer
        val newerStable = status.latestStable?.takeIf { isNewer(it.tag, current) }
        val newerPre = status.latestPre?.takeIf { isNewer(it.tag, current) }

        val msg = when {
            status.isCurrentPre && newerStable != null ->
                OtaStrings.t(ctx, "pre_body_update", "v$current", newerStable.tag)
            status.isCurrentPre && !includePrerelease ->
                OtaStrings.t(ctx, "pre_body_wait", "v$current")
            shouldOffer && target.isPrerelease ->
                if (status.isCurrentPre) {
                    OtaStrings.t(ctx, "manual_pre_body", target.tag, "v$current")
                } else {
                    OtaStrings.t(ctx, "rel_body_pre", "v$current", target.tag)
                }
            shouldOffer ->
                LangManager.t(ctx, "ota_available", target.tag, current)
            !status.isCurrentPre && newerPre != null ->
                OtaStrings.t(ctx, "rel_body_pre", "v$current", newerPre.tag)
            else ->
                LangManager.t(ctx, "ota_latest", current)
        }

        Result(
            hasUpdate = shouldOffer,
            latestTag = target.tag,
            apkUrl = target.githubUrl.ifBlank { target.gdriveUrl },
            message = msg,
            isPrerelease = target.isPrerelease,
            releaseNotes = target.notes,
            gdriveUrl = target.gdriveUrl,
            sizeBytes = target.sizeBytes,
            sha256 = target.sha256,
            status = status
        )
    }

    fun pickTargetUpdate(status: ChannelStatus, includePre: Boolean): ReleaseTarget? {
        val stable = status.latestStable?.takeIf {
            (it.githubUrl.isNotBlank() || it.gdriveUrl.isNotBlank()) &&
                isNewer(it.tag, status.currentVersion)
        }
        val pre = status.latestPre?.takeIf {
            (it.githubUrl.isNotBlank() || it.gdriveUrl.isNotBlank()) &&
                isNewer(it.tag, status.currentVersion)
        }
        return if (includePre) {
            when {
                stable != null && pre != null -> if (isNewer(stable.tag, pre.tag)) stable else pre
                pre != null -> pre
                else -> stable
            }
        } else {
            stable
        }
    }

    fun checkChannelAndNotifyAsync(ctx: Context, force: Boolean = false) {
        val appCtx = ctx.applicationContext
        if (!force && !isAutoEnabled(appCtx)) return
        val prefs = appCtx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val curVer = currentVersion(appCtx)
        val now = System.currentTimeMillis()
        val lastCheckMs = prefs.getLong(KEY_LAST_CHECK_MS, 0L)
        if (!force && now - lastCheckMs < FETCH_COOLDOWN_MS) return
        prefs.edit().putLong(KEY_LAST_CHECK_MS, now).apply()

        CoroutineScope(Dispatchers.IO).launch {
            val status = checkChannelStatus(appCtx)
            val includePre = getMode(appCtx).includePrerelease
            val target = pickTargetUpdate(status, includePre)
            if (target == null) {
                if (force) {
                    OtaNotifier.showChannelStatus(appCtx, status, isManual = true, includePre = includePre)
                }
                return@launch
            }
            val lastMs = prefs.getLong(KEY_LAST_NOTIFY_MS, 0L)
            val lastVer = prefs.getString(KEY_LAST_NOTIFY_VER, "")
            val lastTag = prefs.getString(KEY_LAST_NOTIFY_TAG, "")
            if (!force && lastVer == curVer && lastTag == target.tag && now - lastMs < NOTIFY_COOLDOWN_MS) {
                return@launch
            }
            prefs.edit()
                .putLong(KEY_LAST_NOTIFY_MS, now)
                .putString(KEY_LAST_NOTIFY_VER, curVer)
                .putString(KEY_LAST_NOTIFY_TAG, target.tag)
                .apply()
            OtaNotifier.showChannelStatus(appCtx, status, isManual = force, includePre = includePre)
            if (isAutoEnabled(appCtx) && (!isWifiOnly(appCtx) || isOnWifi(appCtx))) {
                val curDl = OtaDownloadState.current
                val sameActive = curDl.active && curDl.tag.equals(target.tag, ignoreCase = true)
                if (!sameActive) {
                    OtaDownloadService.start(
                        ctx = appCtx,
                        tag = target.tag,
                        githubUrl = target.githubUrl.ifBlank { target.gdriveUrl },
                        gdriveUrl = target.gdriveUrl,
                        sizeBytes = target.sizeBytes,
                        sha256 = target.sha256
                    )
                }
            }
        }
    }

    suspend fun autoCheckAndDownload(ctx: Context): Result? {
        if (!isAutoEnabled(ctx)) return null
        if (isWifiOnly(ctx) && !isOnWifi(ctx)) return null
        val res = check(ctx)
        val curDl = OtaDownloadState.current
                val sameActive = curDl.active && curDl.tag.equals(res.latestTag, ignoreCase = true)
                if (!sameActive && res.hasUpdate && (!res.apkUrl.isNullOrBlank() || res.gdriveUrl.isNotBlank())) {
            OtaDownloadService.start(
                ctx = ctx,
                tag = res.latestTag,
                githubUrl = res.apkUrl.orEmpty(),
                gdriveUrl = res.gdriveUrl,
                sizeBytes = res.sizeBytes,
                sha256 = res.sha256
            )
        }
        return res
    }

    fun download(ctx: Context, url: String, tag: String) {
        val isGdrive = url.contains("drive.usercontent.google.com") || url.contains("drive.google.com")
        OtaDownloadService.start(
            ctx = ctx,
            tag = tag,
            githubUrl = if (isGdrive) "" else url,
            gdriveUrl = if (isGdrive) url else "",
            sizeBytes = 0L,
            sha256 = ""
        )
    }

    private fun normalizeVer(raw: String): String = raw.trim().trimStart('v', 'V')

    private data class SemVer(val major: Int, val minor: Int, val patch: Int, val pre: String)

    private fun parseVer(raw: String): SemVer {
        val clean = normalizeVer(raw)
        val parts = clean.split("-", limit = 2)
        val nums = parts[0].split(".")
        return SemVer(
            nums.getOrNull(0)?.toIntOrNull() ?: 0,
            nums.getOrNull(1)?.toIntOrNull() ?: 0,
            nums.getOrNull(2)?.toIntOrNull() ?: 0,
            parts.getOrNull(1) ?: ""
        )
    }
    private fun comparePre(a: String, b: String): Int {
        val tok = Regex("([0-9]+|[a-z]+)")
        val pa = tok.findAll(a.lowercase(Locale.ROOT)).map { it.value }.toList()
        val pb = tok.findAll(b.lowercase(Locale.ROOT)).map { it.value }.toList()
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val sa = pa.getOrNull(i) ?: return -1
            val sb = pb.getOrNull(i) ?: return 1
            val na = sa.toIntOrNull()
            val nb = sb.toIntOrNull()
            val cmp = when {
                na != null && nb != null -> na.compareTo(nb)
                na != null -> -1
                nb != null -> 1
                else -> sa.compareTo(sb)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }


    fun isNewer(latestTag: String, currentVer: String): Boolean {
        val l = parseVer(latestTag)
        val c = parseVer(currentVer)
        if (l.major != c.major) return l.major > c.major
        if (l.minor != c.minor) return l.minor > c.minor
        if (l.patch != c.patch) return l.patch > c.patch
        if (l.pre.isBlank() && c.pre.isNotBlank()) return true
        if (l.pre.isNotBlank() && c.pre.isBlank()) return false
        if (l.pre.isNotBlank() && c.pre.isNotBlank()) return comparePre(l.pre, c.pre) > 0
        return false
    }

    // Sama persis dengan aturan build.yml:
    // v1.0, v1.1, v1.2 (1 titik) -> Release (stable)
    // v1.1.20, v1.1.21 (>= 2 titik) atau suffix pre/rc/beta/alpha/dev -> Pre-release
    fun isPreReleaseTag(tag: String?): Boolean {
        val t = (tag ?: "").lowercase(Locale.ROOT).trim()
        if (t.isBlank()) return false
        if (Regex("""(^|[.\-_])(pre|pre-release|beta|alpha|rc|dev)([.\-_0-9]*|$)""").containsMatchIn(t)) return true
        val core = t.trimStart('v').substringBefore('-')
        val dotCount = core.count { it == '.' }
        return dotCount >= 2
    }
}
