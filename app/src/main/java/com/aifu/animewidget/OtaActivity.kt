package com.aifu.animewidget

import android.os.Bundle
import android.widget.Button
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class OtaActivity : ComponentActivity() {
    private lateinit var otaStatus: TextView
    private lateinit var rbManualStable: RadioButton
    private lateinit var rbManualPrerelease: RadioButton
    private lateinit var rbAutoRelease: RadioButton
    private lateinit var rbAutoPrerelease: RadioButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ota)

        otaStatus = findViewById(R.id.otaStatus)
        rbManualStable = findViewById(R.id.rbManualStable)
        rbManualPrerelease = findViewById(R.id.rbManualPrerelease)
        rbAutoRelease = findViewById(R.id.rbAutoRelease)
        rbAutoPrerelease = findViewById(R.id.rbAutoPrerelease)
        val rg = findViewById<RadioGroup>(R.id.rgUpdateMode)

        applyTranslations()
        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }

        val cur = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.1.3"
        } catch (_: Exception) { "1.1.3" }
        findViewById<TextView>(R.id.currentVersion).text = "v$cur"

        when (OtaUpdater.getMode(this)) {
            OtaUpdater.UpdateMode.MANUAL_STABLE -> rbManualStable.isChecked = true
            OtaUpdater.UpdateMode.MANUAL_PRERELEASE -> rbManualPrerelease.isChecked = true
            OtaUpdater.UpdateMode.AUTO_RELEASE -> rbAutoRelease.isChecked = true
            OtaUpdater.UpdateMode.AUTO_PRERELEASE -> rbAutoPrerelease.isChecked = true
        }

        rg.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.rbManualPrerelease -> OtaUpdater.UpdateMode.MANUAL_PRERELEASE
                R.id.rbAutoRelease -> OtaUpdater.UpdateMode.AUTO_RELEASE
                R.id.rbAutoPrerelease -> OtaUpdater.UpdateMode.AUTO_PRERELEASE
                else -> OtaUpdater.UpdateMode.MANUAL_STABLE
            }
            OtaUpdater.setMode(this, mode)
            if (mode.isAuto) checkOta(auto = true)
            else otaStatus.text = LangManager.t(this, "ota_manual_mode")
        }

        findViewById<Button>(R.id.btnOtaCheck).setOnClickListener {
            checkOta(auto = OtaUpdater.isAutoEnabled(this))
        }
    }

    private fun applyTranslations() {
        findViewById<TextView>(R.id.tvOtaHeader)?.text = LangManager.t(this, "ota_title")
        findViewById<TextView>(R.id.tvOtaCurrentLabel)?.text = LangManager.t(this, "ota_current")
        findViewById<TextView>(R.id.tvUpdateModeTitle)?.text = LangManager.t(this, "ota_mode_title")
        findViewById<TextView>(R.id.tvUpdateModeSub)?.text = LangManager.t(this, "ota_mode_sub")
        rbManualStable.text = LangManager.t(this, "ota_mode_manual_stable")
        rbManualPrerelease.text = LangManager.t(this, "ota_mode_manual_prerelease")
        rbAutoRelease.text = LangManager.t(this, "ota_mode_auto_release")
        rbAutoPrerelease.text = LangManager.t(this, "ota_mode_auto_prerelease")
        otaStatus.text = LangManager.t(this, "ota_idle")
    }

    private fun checkOta(auto: Boolean) {
        otaStatus.text = LangManager.t(this, "ota_checking")
        CoroutineScope(Dispatchers.IO).launch {
            val res = OtaUpdater.check(this@OtaActivity)
            runOnUiThread {
                otaStatus.text = res.message
                if (res.hasUpdate && res.apkUrl != null) {
                    try {
                        OtaUpdater.download(this@OtaActivity, res.apkUrl, res.latestTag)
                        val msg = if (auto) LangManager.t(this@OtaActivity, "ota_auto_started", res.latestTag)
                                  else "Downloading APK ${res.latestTag}..."
                        Toast.makeText(this@OtaActivity, msg, Toast.LENGTH_LONG).show()
                    } catch (_: Exception) {
                        Toast.makeText(this@OtaActivity, "Download failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}
