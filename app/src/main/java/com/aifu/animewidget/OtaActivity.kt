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
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.1.5"
        } catch (_: Exception) { "1.1.5" }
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
            if (mode.isAuto) {
                checkOta(allowDownload = true)
            } else {
                otaStatus.text = LangManager.t(this@OtaActivity, "ota_manual_mode")
            }
        }

        // Tombol kiri: cek doang, nggak download
        findViewById<Button>(R.id.btnOtaCheck).setOnClickListener {
            checkOta(allowDownload = false)
        }

        // Tombol kanan: cek + download
        findViewById<Button>(R.id.btnOtaDownload).setOnClickListener {
            checkOta(allowDownload = true)
        }
    }

    private fun applyTranslations() {
        findViewById<TextView>(R.id.tvOtaHeader)?.text = LangManager.t(this@OtaActivity, "ota_title")
        findViewById<TextView>(R.id.tvOtaCurrentLabel)?.text = LangManager.t(this@OtaActivity, "ota_current")
        findViewById<TextView>(R.id.tvUpdateModeTitle)?.text = LangManager.t(this@OtaActivity, "ota_mode_title")
        findViewById<TextView>(R.id.tvUpdateModeSub)?.text = LangManager.t(this@OtaActivity, "ota_mode_sub")
        rbManualStable.text = LangManager.t(this@OtaActivity, "ota_mode_manual_stable")
        rbManualPrerelease.text = LangManager.t(this@OtaActivity, "ota_mode_manual_prerelease")
        rbAutoRelease.text = LangManager.t(this@OtaActivity, "ota_mode_auto_release")
        rbAutoPrerelease.text = LangManager.t(this@OtaActivity, "ota_mode_auto_prerelease")
        findViewById<Button>(R.id.btnOtaCheck)?.text = LangManager.t(this@OtaActivity, "ota_btn_check")
        findViewById<Button>(R.id.btnOtaDownload)?.text = LangManager.t(this@OtaActivity, "ota_btn_download")
        otaStatus.text = LangManager.t(this@OtaActivity, "ota_idle")
    }

    private fun checkOta(allowDownload: Boolean) {
        otaStatus.text = LangManager.t(this@OtaActivity, "ota_checking")
        CoroutineScope(Dispatchers.IO).launch {
            val res = OtaUpdater.check(this@OtaActivity)
            runOnUiThread {
                if (res.hasUpdate && res.apkUrl != null) {
                    otaStatus.text = res.message
                    if (allowDownload) {
                        try {
                            OtaUpdater.download(this@OtaActivity, res.apkUrl, res.latestTag)
                            Toast.makeText(
                                this@OtaActivity,
                                LangManager.t(this@OtaActivity, "ota_downloading", res.latestTag),
                                Toast.LENGTH_LONG
                            ).show()
                        } catch (_: Exception) {
                            Toast.makeText(this@OtaActivity, "Download failed", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    val ver = try {
                        packageManager.getPackageInfo(packageName, 0).versionName ?: "1.1.5"
                    } catch (_: Exception) { "1.1.5" }
                    otaStatus.text = LangManager.t(this@OtaActivity, "ota_no_update_download", ver)
                }
            }
        }
    }
}
