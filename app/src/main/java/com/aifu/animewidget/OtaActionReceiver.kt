package com.aifu.animewidget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class OtaActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_START -> {
                OtaDownloadService.start(
                    ctx = context,
                    tag = intent.getStringExtra(EXTRA_TAG).orEmpty(),
                    githubUrl = intent.getStringExtra(EXTRA_GH_URL).orEmpty(),
                    gdriveUrl = intent.getStringExtra(EXTRA_GD_URL).orEmpty(),
                    sizeBytes = intent.getLongExtra(EXTRA_SIZE, 0L),
                    sha256 = intent.getStringExtra(EXTRA_SHA).orEmpty()
                )
            }
            ACTION_CANCEL -> OtaDownloadService.cancel(context)
            ACTION_INSTALL -> {
                val path = intent.getStringExtra(EXTRA_APK_PATH).orEmpty()
                if (path.isNotBlank()) OtaDownloadService.installApk(context, path)
            }
        }
    }

    companion object {
        const val ACTION_START = "com.aifu.animewidget.OTA_ACTION_START"
        const val ACTION_CANCEL = "com.aifu.animewidget.OTA_ACTION_CANCEL"
        const val ACTION_INSTALL = "com.aifu.animewidget.OTA_ACTION_INSTALL"
        const val EXTRA_TAG = "tag"
        const val EXTRA_GH_URL = "gh_url"
        const val EXTRA_GD_URL = "gd_url"
        const val EXTRA_SIZE = "size_bytes"
        const val EXTRA_SHA = "sha256"
        const val EXTRA_APK_PATH = "apk_path"
    }
}
