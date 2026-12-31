package com.aifu.animewidget

import android.Manifest
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.activity.ComponentActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

class OtaActivity : ComponentActivity(), OtaDownloadState.Listener {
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
    private var progressWrap: LinearLayout? = null
    private var progressBar: ProgressBar? = null
    private var progressText: TextView? = null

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
        progressWrap = findViewById(R.id.otaProgressWrap)
        progressBar = findViewById(R.id.otaProgressBar)
        progressText = findViewById(R.id.otaProgressText)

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
        btnCheck.setOnClickListener { checkOta(allowDownload = false, showNotif = true) }
        btnDownload.setOnClickListener { onDownloadOrInstallTap() }

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }

        applyTranslations()
        renderChannelUi()
        updateDownloadButton(null)
    }

    override fun onStart() {
        super.onStart()
        OtaDownloadState.addListener(this)
    }

    override fun onStop() {
        OtaDownloadState.removeListener(this)
        super.onStop()
    }

    override fun onOtaStateChanged(state: OtaDownloadState.Snapshot) {
        runOnUiThread {
            if (state.active) {
                progressWrap?.visibility = View.VISIBLE
                progressBar?.isIndeterminate = state.totalBytes <= 0L
                progressBar?.progress = state.percent
                val info = if (state.totalBytes > 0L) {
                    "${state.percent}% • ${state.mirror} • ${OtaNotifier.formatBytesMb(state.downloadedBytes)}/${OtaNotifier.formatBytesMb(state.totalBytes)} MB • ${OtaMirrorDownloader.formatSpeed(state.bytesPerSec)}"
                } else {
                    state.statusText
                }
                progressText?.text = info
                btnDownload.isEnabled = true
                btnDownload.alpha = 1f
                btnDownload.setBackgroundResource(R.drawable.bg_btn_muted_pill)
                btnDownload.setTextColor(Color.WHITE)
                btnDownload.text = OtaStrings.t(this, "btn_cancel")
             } else if (
                state.completed &&
                state.apkPath.isNotBlank() &&
                File(state.apkPath).exists() &&
                (lastResult == null || state.tag.equals(lastResult?.latestTag, ignoreCase = true)) &&
                OtaUpdater.isNewer(state.tag, OtaUpdater.currentVersion(this))
            ) {
                progressWrap?.visibility = View.VISIBLE
                progressBar?.isIndeterminate = false
                progressBar?.progress = 100
                progressText?.text = "100% • ${state.statusText}"
                btnDownload.isEnabled = true
                btnDownload.alpha = 1f
                btnDownload.setBackgroundResource(R.drawable.bg_seg_active)
                btnDownload.setTextColor(Color.parseColor("#0B1D38"))
                btnDownload.text = OtaStrings.t(this, "btn_install")
            } else {
                progressWrap?.visibility = if (state.failed) View.VISIBLE else View.GONE
                if (state.failed) {
                    progressBar?.isIndeterminate = false
                    progressText?.text = state.statusText
                }
                updateDownloadButton(lastResult)
            }
        }
    }

    private fun onDownloadOrInstallTap() {
        val st = OtaDownloadState.current
        if (st.active) {
            OtaDownloadService.cancel(this)
            return
        }
        val r = lastResult
        if (st.completed && st.apkPath.isNotBlank() && File(st.apkPath).exists() && (r == null || st.tag.equals(r.latestTag, ignoreCase = true)) && OtaUpdater.isNewer(st.tag, OtaUpdater.currentVersion(this))) {
            OtaDownloadService.installApk(this, st.apkPath)
            return
        }
        if (r != null && r.hasUpdate && (!r.apkUrl.isNullOrBlank() || r.gdriveUrl.isNotBlank())) {
            OtaDownloadService.start(
                ctx = this,
                tag = r.latestTag,
                githubUrl = r.apkUrl.orEmpty(),
                gdriveUrl = r.gdriveUrl,
                sizeBytes = r.sizeBytes,
                sha256 = r.sha256
            )
            Toast.makeText(this, LangManager.t(this, "ota_downloading", r.latestTag), Toast.LENGTH_LONG).show()
        } else {
            checkOta(allowDownload = false, showNotif = true)
        }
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
        val isInstalledPre = OtaUpdater.isPreReleaseTag(OtaUpdater.currentVersion(this))
        tvReleaseBadge.text = if (isInstalledPre) {
            LangManager.t(this, "ota_badge_pre")
        } else {
            LangManager.t(this, "ota_badge_stable")
        }

        val isTargetPre = OtaUpdater.isPrereleaseChannel(this)
        tvChannelHint.text = if (isTargetPre) {
            LangManager.t(this, "ota_hint_pre")
        } else {
            LangManager.t(this, "ota_hint_stable")
        }
        if (isTargetPre) {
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
        val ready = res != null && res.hasUpdate && (!res.apkUrl.isNullOrBlank() || res.gdriveUrl.isNotBlank())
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

    private fun checkOta(allowDownload: Boolean, showNotif: Boolean = false) {
        otaStatus.text = LangManager.t(this, "ota_checking")
        CoroutineScope(Dispatchers.IO).launch {
            val res = OtaUpdater.check(this@OtaActivity)
            lastResult = res
            if (showNotif) {
                val st = res.status ?: OtaUpdater.ChannelStatus(
                    currentVersion = OtaUpdater.currentVersion(this@OtaActivity),
                    isCurrentPre = OtaUpdater.isPreReleaseTag(OtaUpdater.currentVersion(this@OtaActivity)),
                    latestStable = null,
                    latestPre = null,
                    errorCode = "network error"
                )
                OtaNotifier.showChannelStatus(this@OtaActivity, st, isManual = true)
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                otaStatus.text = res.message
                onOtaStateChanged(OtaDownloadState.current)
                if (allowDownload && res.hasUpdate && (!res.apkUrl.isNullOrBlank() || res.gdriveUrl.isNotBlank())) {
                    OtaDownloadService.start(
                        ctx = this@OtaActivity,
                        tag = res.latestTag,
                        githubUrl = res.apkUrl.orEmpty(),
                        gdriveUrl = res.gdriveUrl,
                        sizeBytes = res.sizeBytes,
                        sha256 = res.sha256
                    )
                }
            }
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun showChangelogDialog() {
        val rawNotes = lastResult?.releaseNotes?.takeIf { it.isNotBlank() }
            ?: LangManager.t(this, "ota_changelog_empty", "v${BuildConfig.VERSION_NAME} « ${BuildConfig.APP_CODENAME} »")
        val isPre = lastResult?.isPrerelease ?: OtaUpdater.isPreReleaseTag(BuildConfig.VERSION_NAME)
        val contentView = buildReleaseNotesView(rawNotes, isPre)

        AlertDialog.Builder(this)
            .setTitle(LangManager.t(this, "ota_changelog_title"))
            .setView(contentView)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun buildReleaseNotesView(markdown: String, isPreDefault: Boolean): View {
        val accentColor = if (isPreDefault) Color.parseColor("#C7B0FF") else Color.parseColor("#8CC8FF")
        val codeColor = Color.parseColor("#BFD8FF")
        val codeBg = Color.argb(46, 140, 180, 255)

        val scroll = ScrollView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            isFillViewport = false
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(6))
        }
        scroll.addView(root)

        val lines = markdown.replace("\r\n", "\n").lines()
        val labelColonRegex = Regex("""^\*\*([^*:]+):?\*\*\s*:?\s*(.*)$""")

        for (rawLine in lines) {
            val line = rawLine.trim()
            when {
                line.isBlank() -> {
                    val sp = View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4))
                    }
                    root.addView(sp)
                }
                line == "---" || line == "***" -> {
                    val div = View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
                            topMargin = dp(8)
                            bottomMargin = dp(8)
                        }
                        setBackgroundColor(Color.argb(30, 255, 255, 255))
                    }
                    root.addView(div)
                }
                line.startsWith("## ") -> {
                    val titleText = line.removePrefix("## ").trim()
                    val tv = TextView(this).apply {
                        text = parseInlineMarkdown(titleText, codeColor, codeBg)
                        setTextColor(Color.WHITE)
                        textSize = 15.5f
                        setTypeface(typeface, Typeface.BOLD)
                        setLineSpacing(0f, 1.15f)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(6) }
                    }
                    root.addView(tv)
                }
                line.startsWith("### ") -> {
                    val secText = line.removePrefix("### ").trim()
                    val tv = TextView(this).apply {
                        text = parseInlineMarkdown(secText, codeColor, codeBg)
                        setTextColor(accentColor)
                        textSize = 12.5f
                        setTypeface(typeface, Typeface.BOLD)
                        letterSpacing = 0.03f
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            topMargin = dp(10)
                            bottomMargin = dp(4)
                        }
                    }
                    root.addView(tv)
                }
                line.startsWith(">") -> {
                    val quoteBody = line.removePrefix(">").trim()
                    if (quoteBody.isNotBlank()) {
                        root.addView(createQuoteCard(null, quoteBody, accentColor, codeColor, codeBg, italicBody = true))
                    }
                }
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ") -> {
                    val item = line.removePrefix("- ").removePrefix("* ").removePrefix("• ").trim()
                    val m = labelColonRegex.find(item)
                    if (m != null) {
                        val label = m.groupValues[1].trim()
                        val body = m.groupValues[2].trim()
                        if (label.equals("Channel", ignoreCase = true) && body.isNotBlank()) {
                            val chVal = body.replace("`", "").trim()
                            root.addView(createChannelBadge(chVal))
                        } else {
                            root.addView(createQuoteCard(label, body, accentColor, codeColor, codeBg, italicBody = false))
                        }
                    } else {
                        root.addView(createQuoteCard(null, item, accentColor, codeColor, codeBg, italicBody = false))
                    }
                }
                else -> {
                    val tv = TextView(this).apply {
                        text = parseInlineMarkdown(line, codeColor, codeBg)
                        setTextColor(Color.parseColor("#D0CBD8"))
                        textSize = 12.5f
                        setLineSpacing(0f, 1.2f)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            topMargin = dp(3)
                            bottomMargin = dp(3)
                        }
                    }
                    root.addView(tv)
                }
            }
        }
        return scroll
    }

    private fun createChannelBadge(channelName: String): View {
        val isPre = channelName.contains("pre", ignoreCase = true)
        val fg = if (isPre) Color.parseColor("#DFCFFF") else Color.parseColor("#A5F0C5")
        val bg = if (isPre) Color.argb(48, 175, 130, 255) else Color.argb(42, 95, 220, 155)
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(2)
                bottomMargin = dp(6)
            }
        }
        val pill = TextView(this).apply {
            text = "CHANNEL • ${channelName.uppercase()}"
            setTextColor(fg)
            textSize = 10.5f
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.05f
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(99).toFloat()
                setColor(bg)
            }
        }
        wrap.addView(pill)
        return wrap
    }

    private fun createQuoteCard(
        label: String?,
        body: String,
        barColor: Int,
        codeColor: Int,
        codeBg: Int,
        italicBody: Boolean
    ): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.argb(20, 255, 255, 255))
                setStroke(dp(1), Color.argb(22, 255, 255, 255))
            }
            setPadding(dp(10), dp(9), dp(12), dp(9))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
                bottomMargin = dp(4)
            }
        }

        val bar = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(3), ViewGroup.LayoutParams.MATCH_PARENT).apply {
                marginEnd = dp(10)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(2).toFloat()
                setColor(barColor)
            }
        }
        card.addView(bar)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        card.addView(col)

        if (!label.isNullOrBlank()) {
            val tvLabel = TextView(this).apply {
                text = parseInlineMarkdown(label, codeColor, codeBg)
                setTextColor(Color.WHITE)
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = if (body.isNotBlank()) dp(2) else 0 }
            }
            col.addView(tvLabel)
        }

        if (body.isNotBlank()) {
            val tvBody = TextView(this).apply {
                text = parseInlineMarkdown(body, codeColor, codeBg)
                setTextColor(if (italicBody) Color.parseColor("#E8E3F2") else Color.parseColor("#CEC9D8"))
                textSize = 12.2f
                if (italicBody) setTypeface(typeface, Typeface.ITALIC)
                setLineSpacing(0f, 1.2f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            col.addView(tvBody)
        }
        return card
    }

    private fun parseInlineMarkdown(raw: String, codeColor: Int, codeBg: Int): SpannableStringBuilder {
        val sb = SpannableStringBuilder()
        var i = 0
        val n = raw.length
        while (i < n) {
            when {
                raw.startsWith("**", i) -> {
                    val end = raw.indexOf("**", i + 2)
                    if (end > i + 2) {
                        val start = sb.length
                        sb.append(raw.substring(i + 2, end))
                        sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        sb.setSpan(ForegroundColorSpan(Color.WHITE), start, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        i = end + 2
                    } else {
                        sb.append(raw[i])
                        i++
                    }
                }
                raw[i] == '`' -> {
                    val end = raw.indexOf('`', i + 1)
                    if (end > i + 1) {
                        val start = sb.length
                        sb.append(" ")
                        sb.append(raw.substring(i + 1, end))
                        sb.append(" ")
                        sb.setSpan(TypefaceSpan("monospace"), start, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        sb.setSpan(ForegroundColorSpan(codeColor), start, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        sb.setSpan(BackgroundColorSpan(codeBg), start, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        i = end + 1
                    } else {
                        sb.append(raw[i])
                        i++
                    }
                }
                raw[i] == '*' && i + 1 < n && raw[i + 1] != ' ' -> {
                    val end = raw.indexOf('*', i + 1)
                    if (end > i + 1) {
                        val start = sb.length
                        sb.append(raw.substring(i + 1, end))
                        sb.setSpan(StyleSpan(Typeface.ITALIC), start, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                        i = end + 1
                    } else {
                        sb.append(raw[i])
                        i++
                    }
                }
                else -> {
                    sb.append(raw[i])
                    i++
                }
            }
        }
        return sb
    }
}
