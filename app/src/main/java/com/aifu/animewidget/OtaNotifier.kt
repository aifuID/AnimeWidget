package com.aifu.animewidget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Locale

object OtaNotifier {
    const val CH_STATUS = "app_update_status"
    const val CH_DOWNLOAD = "app_update_download"
    const val ID_STATUS = 4101
    const val ID_DOWNLOAD = 4102

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try { nm.deleteNotificationChannel("ota_status") } catch (_: Exception) {}
        try { nm.deleteNotificationChannel("ota_download") } catch (_: Exception) {}
        nm.createNotificationChannel(
            NotificationChannel(CH_STATUS, OtaStrings.t(ctx, "ch_status_name"), NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_DOWNLOAD, OtaStrings.t(ctx, "ch_dl_name"), NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun openOtaIntent(ctx: Context): PendingIntent {
        val i = Intent(ctx, OtaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(ctx, 10, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun startDownloadIntent(ctx: Context, target: OtaUpdater.ReleaseTarget, reqCode: Int): PendingIntent {
        val i = Intent(ctx, OtaActionReceiver::class.java).apply {
            action = OtaActionReceiver.ACTION_START
            putExtra(OtaActionReceiver.EXTRA_TAG, target.tag)
            putExtra(OtaActionReceiver.EXTRA_GH_URL, target.githubUrl)
            putExtra(OtaActionReceiver.EXTRA_GD_URL, target.gdriveUrl)
            putExtra(OtaActionReceiver.EXTRA_SIZE, target.sizeBytes)
            putExtra(OtaActionReceiver.EXTRA_SHA, target.sha256)
        }
        return PendingIntent.getBroadcast(ctx, reqCode, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun cancelIntent(ctx: Context): PendingIntent {
        val i = Intent(ctx, OtaActionReceiver::class.java).setAction(OtaActionReceiver.ACTION_CANCEL)
        return PendingIntent.getBroadcast(ctx, 12, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun installIntent(ctx: Context, apkPath: String): PendingIntent {
        val i = Intent(ctx, OtaActionReceiver::class.java).apply {
            action = OtaActionReceiver.ACTION_INSTALL
            putExtra(OtaActionReceiver.EXTRA_APK_PATH, apkPath)
        }
        return PendingIntent.getBroadcast(ctx, 13, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun showChannelStatus(ctx: Context, status: OtaUpdater.ChannelStatus) {
        ensureChannels(ctx)
        val cur = "v${status.currentVersion}"
        val builder = NotificationCompat.Builder(ctx, CH_STATUS)
            .setSmallIcon(R.drawable.ic_set_ota)
            .setContentIntent(openOtaIntent(ctx))
            .setAutoCancel(true)

        if (status.isCurrentPre) {
            val stable = status.latestStable
            val canUpgrade = stable != null && OtaUpdater.isNewer(stable.tag, status.currentVersion)
            val body = if (canUpgrade && stable != null) {
                OtaStrings.t(ctx, "pre_body_update", cur, stable.tag)
            } else {
                OtaStrings.t(ctx, "pre_body_wait", cur)
            }
            builder.setContentTitle(OtaStrings.t(ctx, "pre_title", cur))
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            if (canUpgrade && stable != null) {
                builder.addAction(0, OtaStrings.t(ctx, "btn_update_now"), startDownloadIntent(ctx, stable, 21))
            }
        } else {
            val pre = status.latestPre
            val canGetPre = pre != null && OtaUpdater.isNewer(pre.tag, status.currentVersion)
            val body = if (canGetPre && pre != null) {
                OtaStrings.t(ctx, "rel_body_pre", cur, pre.tag)
            } else {
                OtaStrings.t(ctx, "rel_body_wait", cur)
            }
            builder.setContentTitle(OtaStrings.t(ctx, "rel_title", cur))
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            if (canGetPre && pre != null) {
                builder.addAction(0, OtaStrings.t(ctx, "btn_get_pre"), startDownloadIntent(ctx, pre, 22))
            }
        }

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try { nm.notify(ID_STATUS, builder.build()) } catch (_: SecurityException) {}
    }

    fun buildProgressNotification(
        ctx: Context,
        tag: String,
        percent: Int,
        detail: String,
        indeterminate: Boolean
    ): Notification {
        ensureChannels(ctx)
        val title = if (indeterminate) {
            OtaStrings.t(ctx, "dl_title_wait", tag)
        } else {
            OtaStrings.t(ctx, "dl_title", tag, percent.coerceIn(0, 100))
        }
        return NotificationCompat.Builder(ctx, CH_DOWNLOAD)
            .setSmallIcon(R.drawable.ic_set_ota)
            .setContentTitle(title)
            .setContentText(detail)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, percent.coerceIn(0, 100), indeterminate)
            .setContentIntent(openOtaIntent(ctx))
            .addAction(0, OtaStrings.t(ctx, "btn_cancel"), cancelIntent(ctx))
            .build()
    }

    fun showCompleted(ctx: Context, tag: String, mirrorUsed: String, apkPath: String, sizeBytes: Long, target: OtaUpdater.ReleaseTarget) {
        ensureChannels(ctx)
        val mb = sizeBytes / (1024f * 1024f)
        val body = OtaStrings.t(ctx, "dl_done_body", mirrorUsed, mb)
        val n = NotificationCompat.Builder(ctx, CH_STATUS)
            .setSmallIcon(R.drawable.ic_set_ota)
            .setContentTitle(OtaStrings.t(ctx, "dl_done_title", tag))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(installIntent(ctx, apkPath))
            .addAction(0, OtaStrings.t(ctx, "btn_install"), installIntent(ctx, apkPath))
            .build()
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try { nm.notify(ID_DOWNLOAD, n) } catch (_: SecurityException) {}
    }

    fun showFailed(ctx: Context, tag: String, reason: String, target: OtaUpdater.ReleaseTarget) {
        ensureChannels(ctx)
        val n = NotificationCompat.Builder(ctx, CH_STATUS)
            .setSmallIcon(R.drawable.ic_set_ota)
            .setContentTitle(OtaStrings.t(ctx, "dl_fail_title", tag))
            .setContentText(reason)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
            .setAutoCancel(true)
            .setContentIntent(openOtaIntent(ctx))
            .addAction(0, OtaStrings.t(ctx, "btn_retry"), startDownloadIntent(ctx, target, 24))
            .build()
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try { nm.notify(ID_DOWNLOAD, n) } catch (_: SecurityException) {}
    }

    fun formatBytesMb(bytes: Long): String = String.format(Locale.US, "%.2f", bytes / (1024f * 1024f))
}
