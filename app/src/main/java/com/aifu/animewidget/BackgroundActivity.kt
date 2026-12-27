package com.aifu.animewidget

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BackgroundActivity : ComponentActivity(), CropTouchView.Listener {
    private lateinit var cropView: CropTouchView

    private val pickImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runIo({ HudBgManager.saveFromUri(this, uri) }) {
                refreshPreview()
                toast(LangManager.t(this, "bg_saved"))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_background)

        cropView = findViewById(R.id.hudBgPreview)
        val ratio = 2.5f
        cropView.setAspectRatio(ratio)
        cropView.listener = this

        findViewById<View>(R.id.btnBack)?.setOnClickListener { finish() }
        findViewById<View>(R.id.btnHudBg)?.setOnClickListener {
            pickImage.launch(arrayOf("image/*"))
        }
        findViewById<View>(R.id.btnHudBgClear)?.setOnClickListener {
            HudBgManager.clear(this)
            refreshPreview()
            WidgetUpdater.updateAllAsync(this, false)
            toast(LangManager.t(this, "bg_cleared"))
        }
        findViewById<Button>(R.id.btnApplyBg)?.setOnClickListener {
            val (cx, cy, z) = cropView.getTransform()
            HudBgManager.setTransform(this, cx, cy, z)
            WidgetUpdater.updateAllAsync(this, false)
            toast(LangManager.t(this, "bg_applied"))
        }

        applyTranslations()
        refreshPreview()
    }

    override fun onResume() {
        super.onResume()
        applyTranslations()
        refreshPreview()
    }

    private fun applyTranslations() {
        findViewById<TextView>(R.id.tvBgHeader)?.text = LangManager.t(this, "bg_title")
        findViewById<TextView>(R.id.tvBgHint)?.text = LangManager.t(this, "bg_hint")
        findViewById<Button>(R.id.btnHudBg)?.text = LangManager.t(this, "btn_upload_bg")
        findViewById<Button>(R.id.btnHudBgClear)?.text = LangManager.t(this, "btn_clear_bg")
        findViewById<Button>(R.id.btnApplyBg)?.text = LangManager.t(this, "btn_apply_bg")
    }

    override fun onTransformChanged(cx: Int, cy: Int, zoom: Int) {
        HudBgManager.setTransform(this, cx, cy, zoom)
    }

    override fun onTransformFinished(cx: Int, cy: Int, zoom: Int) {
        HudBgManager.setTransform(this, cx, cy, zoom)
    }

    private fun refreshPreview() {
        val bmp = HudBgManager.getSourceBitmap(this)
        val (x, y, z) = HudBgManager.getTransform(this)
        try {
            if (bmp != null) cropView.setBitmap(bmp, x, y, z)
            else cropView.setBitmap(null, x, y, z)
        } catch (_: Throwable) {}
    }

    private fun runIo(work: () -> Unit, then: () -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            work()
            runOnUiThread { then() }
        }
    }

    private fun toast(s: String) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    }
}
