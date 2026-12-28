package com.aifu.animewidget

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.URL

class AboutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_about)

        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<LinearLayout>(R.id.linkGithub).setOnClickListener {
            openUrl("https://github.com/aifuID/AnimeWidget")
        }
        findViewById<LinearLayout>(R.id.linkTelegram).setOnClickListener {
            openUrl("https://t.me/FunArAi")
        }

        applyTranslations()
        loadGithubAvatar("https://github.com/aifuID.png?size=256")
    }

    override fun onResume() {
        super.onResume()
        applyTranslations()
    }

    private fun applyTranslations() {
        val ver = BuildConfig.VERSION_NAME
        val code = BuildConfig.APP_CODENAME
        val isPre = OtaUpdater.isPreReleaseTag(ver)

        findViewById<TextView>(R.id.tvAboutHeader)?.text = LangManager.t(this, "about_title")
        findViewById<TextView>(R.id.tvAppVersionCode)?.text = "v$ver « $code »"
        findViewById<TextView>(R.id.tvAppBadge)?.text =
            LangManager.t(this, if (isPre) "ota_badge_pre" else "ota_badge_stable")
        findViewById<TextView>(R.id.tvAppDesc)?.text = LangManager.t(this, "about_desc")
        findViewById<TextView>(R.id.tvAboutTeam)?.text = LangManager.t(this, "about_team_merged")
        findViewById<TextView>(R.id.tvFounderRole)?.text = LangManager.t(this, "about_role_owner")
        findViewById<TextView>(R.id.tvAiRole)?.text = LangManager.t(this, "about_role_ai")
        findViewById<TextView>(R.id.tvAboutLinks)?.text = LangManager.t(this, "about_links")
        findViewById<TextView>(R.id.tvAboutFooter)?.text = LangManager.t(this, "about_footer", ver)
    }

    private fun loadGithubAvatar(url: String) {
        val founder = findViewById<ImageView>(R.id.avatarFounder)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = URL(url).openConnection()
                conn.connectTimeout = 8000
                conn.readTimeout = 10000
                conn.setRequestProperty("User-Agent", "AnimeHUDWidget/${BuildConfig.VERSION_NAME}")
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                }
                val bmp = conn.getInputStream().use { BitmapFactory.decodeStream(it, null, opts) }
                if (bmp != null) {
                    runOnUiThread { founder.setImageBitmap(bmp) }
                }
            } catch (_: Exception) {}
        }
    }

    private fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
    }
}
