package com.aifu.animewidget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PackageReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_BOOT_COMPLETED) {
            try {
                WidgetUpdater.updateAllAsync(context, false)
            } catch (_: Throwable) {}
        }
    }
}
