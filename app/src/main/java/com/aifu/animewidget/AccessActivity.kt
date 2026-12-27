package com.aifu.animewidget

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AccessActivity : ComponentActivity() {
    private lateinit var notifStatus: TextView
    private lateinit var btnBluetooth: Button

    private val btPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            runIo({ TwsBatteryReader.tryReadBondedBattery(this) }) {
                updateBtButton()
                WidgetUpdater.updateAllAsync(this, false)
                toast(LangManager.t(this, "bt_allowed_toast"))
            }
        } else {
            toast(LangManager.t(this, "bt_denied_toast"))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_access)
        notifStatus = findViewById(R.id.notifStatus)
        btnBluetooth = findViewById(R.id.btnBluetooth)

        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnNotif).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        btnBluetooth.setOnClickListener { requestBt() }
        applyTranslations()
    }

    override fun onResume() {
        super.onResume()
        applyTranslations()
    }

    private fun applyTranslations() {
        findViewById<TextView>(R.id.tvAccessHeader)?.text = LangManager.t(this, "access_title")
        findViewById<Button>(R.id.btnNotif)?.text = LangManager.t(this, "btn_notif")
        updateNotifStatus()
        updateBtButton()
    }

    private fun updateNotifStatus() {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(packageName) == true
        notifStatus.text = if (enabled) LangManager.t(this, "notif_active") else LangManager.t(this, "notif_inactive")
        notifStatus.setTextColor(if (enabled) 0xFF6DD58C.toInt() else 0xFFFFB4AB.toInt())
    }

    private fun hasBtPerm(): Boolean =
        if (Build.VERSION.SDK_INT >= 31)
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        else true

    private fun updateBtButton() {
        btnBluetooth.text = if (hasBtPerm()) LangManager.t(this, "btn_bt_ok") else LangManager.t(this, "btn_bt")
    }

    private fun requestBt() {
        if (Build.VERSION.SDK_INT >= 31 && !hasBtPerm()) btPerm.launch(Manifest.permission.BLUETOOTH_CONNECT)
        else runIo({ TwsBatteryReader.tryReadBondedBattery(this) }) {
            WidgetUpdater.updateAllAsync(this, false)
            toast(LangManager.t(this, "tws_check_toast"))
        }
    }

    private fun <T> runIo(work: () -> T, then: (T?) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            val res: T? = try { work() } catch (_: Exception) { null }
            runOnUiThread { then(res) }
        }
    }

    private fun toast(s: String) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }
}
