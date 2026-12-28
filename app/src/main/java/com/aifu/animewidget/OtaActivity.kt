package com.aifu.animewidget

import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class OtaActivity : ComponentActivity() {
    private lateinit var otaStatus: TextView
    private lateinit var tvReleaseBadge: TextView
    private lateinit var tvChannelHint: TextView
    private lateinit var segStable: TextView
    private lateinit var segPrerelease: TextView
    private lateinit var swAutoUpdate: Switch
    private lateinit var swWifiOnly: Switch
    private lateinit var rowWifiOnly: LinearLayout
    private lateinit var btnCheck: TextView
    private lateinit var btnDownload: TextView

    private var lastResult: OtaUpdater.Result? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ota)

        otaStatus = findViewById(R.id.otaStatus)
        tvReleaseBadge = findViewById(R.id.tvReleaseBadge)
        tvChannelHint = findViewById(R.id.tvChannelHint)
        segStable = findViewById(R.id.segStable)
        segPrerelease = findViewById(R.id.segPrerelease)
        swAutoUpdate = findViewById(R.id.swAutoUpdate)
        swWifiOnly = findViewById(R.id.swWifiOnly)
        rowWifiOnly = findViewById(R.id.rowWifiOnly)
        btnCheck = findViewById(R.id.btnOtaCheck)
        btnDownload = findViewById(R.id.btnOtaDownload)

        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }

        swAutoUpdate.isChecked = OtaUpdater.isAutoEnabled(this)
        swWifiOnly.isChecked = OtaUpdater.isWifiOnly(this)
        rowWifiOnly.visibility = if (swAutoUpdate.isChecked) View.VISIBLE else View.GONE

        swAutoUpdate.setOnCheckedChangeListener { _, checked ->
            OtaUpdater.setAutoEnabled(this, checked)
            rowWifiOnly.visibility = if (checked) View.VISIBLE else View.GONE
            if (checked) checkOta(allowDownload = false)
        }
        swWifiOnly.setOnCheckedChangeListener { _, checked ->
            OtaUpdater.setWifiOnly(this, checked)
        }

        segStable.setOnClickListener {
            if (OtaUpdater.isPrereleaseChannel(this)) {
                OtaUpdater.setPrereleaseChannel(this, false)
                renderChannelUi()
                checkOta(allowDownload = false)
            }
        }
        segPrerelease.setOnClickListener {
            if (!OtaUpdater.isPrereleaseChannel(this)) {
                OtaUpdater.setPrereleaseChannel(this, true)
                renderChannelUi()
                checkOta(allowDownload = false)
            }
        }

        findViewById<LinearLayout>(R.id.rowChangelog).setOnClickListener { showChangelogDialog() }

        btnCheck.setOnClickListener { checkOta(allowDownload = false) }
        btnDownload.setOnClickListener {
            val r = lastResult
            if (r != null && r.hasUpdate && r.apkUrl != null) {
                try {
                    OtaUpdater.download(this, r.apkUrl, r.latestTag)
                    Toast.makeText(this, LangManager.t(this, "ota_downloading", r.latestTag), Toast.LENGTH_LONG).show()
                } catch (_: Exception) {
                    Toast.makeText(this, "Download failed", Toast.LENGTH_SHORT).show()
                }
            } else {
                checkOta(allowDownload = false)
            }
        }

        applyTranslations()
        renderChannelUi()
        updateDownloadButton(null)
    }

    private fun applyTranslations() {
        findViewById<TextView>(R.id.tvOtaHeader)?.text = LangManager.t(this, "ota_title")
        findViewById<TextView>(R.id.currentVersion)?.text = LangManager.t(this, "ota_version_fmt", BuildConfig.VERSION_NAME)
        findViewById<TextView>(R.id.tvAutoTitle)?.text = LangManager.t(this, "ota_auto_title")
        findViewById<TextView>(R.id.tvAutoSub)?.text = LangManager.t(this, "ota_auto_sub")
        findViewById<TextView>(R.id.tvWifiOnly)?.text = LangManager.t(this, "ota_wifi_only")
        findViewById<TextView>(R.id.tvChannelTitle)?.text = LangManager.t(this, "ota_channel_title")
        segStable.text = LangManager.t(this, "ota_channel_stable")
        segPrerelease.text = LangManager.t(this, "ota_channel_pre")
        findViewById<TextView>(R.id.tvChangelogRow)?.text = LangManager.t(this, "ota_changelog_row")
        btnCheck.text = LangManager.t(this, "ota_btn_check")
        btnDownload.text = LangManager.t(this, "ota_btn_download")
        otaStatus.text = LangManager.t(this, "ota_idle")
    }

    private fun renderChannelUi() {
        val isPre = OtaUpdater.isPrereleaseChannel(this)
        tvReleaseBadge.text = if (isPre) LangManager.t(this, "ota_badge_pre") else LangManager.t(this, "ota_badge_stable")
        tvChannelHint.text = if (isPre) LangManager.t(this, "ota_hint_pre") else LangManager.t(this, "ota_hint_stable")
        if (isPre) {
            segPrerelease.setBackgroundResource(R.drawable.bg_seg_active)
            segPrerelease.setTextColor(Color.parseColor("#0B1D38"))
            segStable.background = null
            segStable.setTextColor(Color.parseColor("#CAC4D0"))
        } else {
            segStable.setBackgroundResource(R.drawable.bg_seg_active)
            segStable.setTextColor(Color.parseColor("#0B1D38"))
            segPrerelease.background = null
            segPrerelease.setTextColor(Color.parseColor("#CAC4D0"))
        }
    }

    private fun updateDownloadButton(res: OtaUpdater.Result?) {
        val ready = res != null && res.hasUpdate && !res.apkUrl.isNullOrBlank()
        btnDownload.isEnabled = ready
        btnDownload.alpha = if (ready) 1f else 0.45f
        if (ready && res != null) {
            btnDownload.setBackgroundResource(R.drawable.bg_seg_active)
            btnDownload.setTextColor(Color.parseColor("#0B1D38"))
            btnDownload.text = LangManager.t(this, "ota_download_ver", res.latestTag)
        } else {
            btnDownload.setBackgroundResource(R.drawable.bg_btn_muted_pill)
            btnDownload.setTextColor(Color.WHITE)
            btnDownload.text = LangManager.t(this, "ota_btn_download")
        }
    }

    private fun checkOta(allowDownload: Boolean) {
        otaStatus.text = LangManager.t(this, "ota_checking")
        CoroutineScope(Dispatchers.IO).launch {
            val res = OtaUpdater.check(this@OtaActivity)
            lastResult = res
            runOnUiThread {
                otaStatus.text = res.message
                updateDownloadButton(res)
                if (allowDownload && res.hasUpdate && res.apkUrl != null) {
                    try {
                        OtaUpdater.download(this@OtaActivity, res.apkUrl, res.latestTag)
                        Toast.makeText(this@OtaActivity, LangManager.t(this@OtaActivity, "ota_downloading", res.latestTag), Toast.LENGTH_LONG).show()
                    } catch (_: Exception) {
                        Toast.makeText(this@OtaActivity, "Download failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun showChangelogDialog() {
        val notes = lastResult?.releaseNotes?.takeIf { it.isNotBlank() }
            ?: LangManager.t(this, "ota_changelog_empty", "v${BuildConfig.VERSION_NAME} « ${BuildConfig.APP_CODENAME} »")
        AlertDialog.Builder(this)
            .setTitle(LangManager.t(this, "ota_changelog_title"))
            .setMessage(notes)
            .setPositiveButton("OK", null)
            .show()
    }
}
