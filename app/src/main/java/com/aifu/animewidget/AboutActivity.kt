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

        loadGithubAvatar("https://github.com/aifuID.png?size=256")
    }

    private fun loadGithubAvatar(url: String) {
        val founder = findViewById<ImageView>(R.id.avatarFounder)
        val team = findViewById<ImageView>(R.id.avatarTeam)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = URL(url).openConnection()
                conn.connectTimeout = 8000
                conn.readTimeout = 10000
                conn.setRequestProperty("User-Agent", "AnimeWidget/1.0")
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                }
                val bmp = conn.getInputStream().use { BitmapFactory.decodeStream(it, null, opts) }
                if (bmp != null) {
                    runOnUiThread {
                        founder.setImageBitmap(bmp)
                        team.setImageBitmap(bmp)
                    }
                }
            } catch (_: Exception) {}
        }
    }

    private fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
    }
}
