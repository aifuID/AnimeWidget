package com.aifu.animewidget

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<LinearLayout>(R.id.rowDisplay).setOnClickListener {
            startActivity(Intent(this, DisplayActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.rowAvatar).setOnClickListener {
            startActivity(Intent(this, AvatarActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.rowBackground).setOnClickListener {
            startActivity(Intent(this, BackgroundActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.rowAccess).setOnClickListener {
            startActivity(Intent(this, AccessActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.rowOta).setOnClickListener {
            startActivity(Intent(this, OtaActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.rowAbout).setOnClickListener {
            startActivity(Intent(this, AboutActivity::class.java))
        }

        val ver = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) { "1.0" }
        findViewById<TextView>(R.id.aboutSub).text = "Versi $ver • Kredit & tautan"
    }

    override fun onResume() {
        super.onResume()
        WidgetUpdater.updateAllAsync(this, false)
    }
}
