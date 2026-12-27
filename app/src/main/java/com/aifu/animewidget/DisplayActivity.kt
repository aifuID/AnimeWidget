package com.aifu.animewidget

import android.os.Bundle
import android.widget.Button
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity

class DisplayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_display)

        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }

        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val sw = findViewById<Switch>(R.id.switchShowMedia)
        sw.isChecked = prefs.getBoolean("show_media", true)
        sw.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("show_media", checked).apply()
            WidgetUpdater.updateAllAsync(this, false)
        }

        findViewById<Button>(R.id.btnUpdate).setOnClickListener {
            WidgetUpdater.updateAllAsync(this, true)
            Toast.makeText(this, LangManager.t(this, "display_updating"), Toast.LENGTH_SHORT).show()
        }

        applyTranslations()
    }

    override fun onResume() {
        super.onResume()
        applyTranslations()
    }

    private fun applyTranslations() {
        findViewById<TextView>(R.id.tvDisplayHeader)?.text = LangManager.t(this, "display_title")
        findViewById<Switch>(R.id.switchShowMedia)?.text = LangManager.t(this, "switch_media")
        findViewById<TextView>(R.id.tvDisplayHint)?.text = LangManager.t(this, "display_hint")
        findViewById<Button>(R.id.btnUpdate)?.text = LangManager.t(this, "btn_update_widget")
    }
}
