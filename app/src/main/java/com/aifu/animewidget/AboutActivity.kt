package com.aifu.animewidget

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity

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
    }

    private fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
    }
}
