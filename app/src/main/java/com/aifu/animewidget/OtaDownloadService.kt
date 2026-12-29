package com.aifu.animewidget

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import kotlinx.coroutines.CancellationException

class OtaDownloadService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            downloadJob?.cancel()
            OtaDownloadState.update {
                it.copy(active = false, failed = false, statusText = OtaStrings.t(this, "dl_cancelled"))
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val tag = intent?.getStringExtra(EXTRA_TAG).orEmpty()
        val ghUrl = intent?.getStringExtra(EXTRA_GH_URL).orEmpty()
        val gdUrl = intent?.getStringExtra(EXTRA_GD_URL).orEmpty()
        val sizeBytes = intent?.getLongExtra(EXTRA_SIZE, 0L) ?: 0L
        val sha256 = intent?.getStringExtra(EXTRA_SHA).orEmpty()


        val existing = OtaDownloadState.current
        if (existing.active && downloadJob?.isActive == true && existing.tag.equals(tag, ignoreCase = true) && tag.isNotBlank()) {
            return START_NOT_STICKY
        }
        val initial = OtaNotifier.buildProgressNotification(
            this, tag, 0, OtaStrings.t(this, "probe_testing"), indeterminate = true
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(OtaNotifier.ID_DOWNLOAD, initial, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(OtaNotifier.ID_DOWNLOAD, initial)
        }

        val target = OtaUpdater.ReleaseTarget(tag, ghUrl, gdUrl, sizeBytes, sha256)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        downloadJob?.cancel()
        var thisJob: Job? = null
        val job = serviceScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            if (ghUrl.isBlank() && gdUrl.isBlank()) {
                val msg = OtaStrings.t(this@OtaDownloadService, "no_mirror_url")
                OtaDownloadState.update { it.copy(active = false, failed = true, statusText = msg) }
                stopForeground(STOP_FOREGROUND_REMOVE)
                OtaNotifier.showFailed(this@OtaDownloadService, tag, msg, target)
                stopSelf()
                return@launch
            }

            OtaDownloadState.update {
                OtaDownloadState.Snapshot(
                    active = true,
                    tag = tag,
                    mirror = "",
                    statusText = OtaStrings.t(this@OtaDownloadService, "probe_testing"),
                    totalBytes = sizeBytes,
                    githubUrl = ghUrl,
                    gdriveUrl = gdUrl,
                    sizeBytes = sizeBytes,
                    sha256 = sha256
                )
            }

            val dir = File(cacheDir, "ota").apply { mkdirs() }
            val outFile = File(dir, "Anime-HUB-Widget-$tag.apk")
            var lastNotifMs = 0L

            try {
                val result = OtaMirrorDownloader.downloadFastestApk(
                    info = target.toReleaseInfo(),
                    outFile = outFile,
                    onStatus = { statusMsg ->
                        OtaDownloadState.update { it.copy(statusText = statusMsg) }
                        nm.notify(
                            OtaNotifier.ID_DOWNLOAD,
                            OtaNotifier.buildProgressNotification(this@OtaDownloadService, tag, OtaDownloadState.current.percent, statusMsg, indeterminate = true)
                        )
                    },
                    onProgress = { mirror, downloaded, total, bps ->
                        val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                        OtaDownloadState.update {
                            it.copy(
                                active = true,
                                mirror = mirror,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                bytesPerSec = bps,
                                percent = pct
                            )
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastNotifMs >= 450L || pct == 100) {
                            lastNotifMs = now
                            val detail = if (total > 0L) {
                                "$mirror • ${OtaNotifier.formatBytesMb(downloaded)} / ${OtaNotifier.formatBytesMb(total)} MB • ${OtaMirrorDownloader.formatSpeed(bps)}"
                            } else {
                                "$mirror • ${OtaNotifier.formatBytesMb(downloaded)} MB • ${OtaMirrorDownloader.formatSpeed(bps)}"
                            }
                            nm.notify(
                                OtaNotifier.ID_DOWNLOAD,
                                OtaNotifier.buildProgressNotification(this@OtaDownloadService, tag, pct, detail, indeterminate = total <= 0L)
                            )
                        }
                    }
                )

                if (downloadJob !== thisJob) return@launch


                val finalSize = result.file.length()
                OtaDownloadState.update {
                    it.copy(
                        active = false,
                        completed = true,
                        failed = false,
                        mirror = result.mirrorUsed,
                        percent = 100,
                        downloadedBytes = finalSize,
                        totalBytes = finalSize,
                        apkPath = result.file.absolutePath,
                        statusText = "${result.mirrorUsed} (${result.probeSummary})"
                    )
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                OtaNotifier.showCompleted(this@OtaDownloadService, tag, result.mirrorUsed, result.file.absolutePath, finalSize, target)
            } catch (_: CancellationException) {
                if (downloadJob === thisJob) {
                    OtaDownloadState.update { it.copy(active = false, failed = false, statusText = OtaStrings.t(this@OtaDownloadService, "dl_cancelled")) }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                }
            } catch (e: Exception) {
                if (downloadJob !== thisJob) return@launch
                val msg = e.message ?: "error"
                OtaDownloadState.update {
                    it.copy(active = false, failed = true, statusText = msg)
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                OtaNotifier.showFailed(this@OtaDownloadService, tag, msg, target)
            } finally {
                if (downloadJob === thisJob) stopSelf()
            }
        }
        thisJob = job
        downloadJob = job
        job.start()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        downloadJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_CANCEL = "cancel"
        private const val EXTRA_TAG = "tag"
        private const val EXTRA_GH_URL = "gh_url"
        private const val EXTRA_GD_URL = "gd_url"
        private const val EXTRA_SIZE = "size_bytes"
        private const val EXTRA_SHA = "sha256"

        fun start(
            ctx: Context,
            tag: String,
            githubUrl: String,
            gdriveUrl: String,
            sizeBytes: Long,
            sha256: String
        ) {
            val i = Intent(ctx, OtaDownloadService::class.java).apply {
                putExtra(EXTRA_TAG, tag)
                putExtra(EXTRA_GH_URL, githubUrl)
                putExtra(EXTRA_GD_URL, gdriveUrl)
                putExtra(EXTRA_SIZE, sizeBytes)
                putExtra(EXTRA_SHA, sha256)
            }
            ContextCompat.startForegroundService(ctx, i)
        }

        fun cancel(ctx: Context) {
            val i = Intent(ctx, OtaDownloadService::class.java).setAction(ACTION_CANCEL)
            ctx.startService(i)
        }

        fun installApk(ctx: Context, apkPath: String) {
            val file = File(apkPath)
            if (!file.exists()) {
                Toast.makeText(ctx, "APK not found", Toast.LENGTH_SHORT).show()
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ctx.packageManager.canRequestPackageInstalls()) {
                Toast.makeText(ctx, OtaStrings.t(ctx, "install_perm"), Toast.LENGTH_LONG).show()
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${ctx.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try { ctx.startActivity(permIntent) } catch (_: Exception) { Toast.makeText(ctx, OtaStrings.t(ctx, "install_perm"), Toast.LENGTH_LONG).show() }
                return
            }
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            val install = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try { ctx.startActivity(install) } catch (e: Exception) { Toast.makeText(ctx, e.message ?: "Install failed", Toast.LENGTH_SHORT).show() }
        }
    }
}
