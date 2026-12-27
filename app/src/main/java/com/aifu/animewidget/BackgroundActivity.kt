package com.aifu.animewidget

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.widget.Button

class BackgroundActivity : ComponentActivity(), CropTouchView.Listener {
    private lateinit var cropView: CropTouchView

    private val pickImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runIo({ HudBgManager.saveFromUri(this, uri) }) {
                findViewById<Button>(R.id.btnApplyBg)?.apply {
            text = LangManager.t(this@BackgroundActivity, "btn_apply_bg").let {
                if (it == "btn_apply_bg") "Terapkan Wallpaper" else it
            }
            setOnClickListener {
                val (cx, cy, z) = cropView.getTransform()
                HudBgManager.setTransform(this@BackgroundActivity, cx, cy, z)
                WidgetUpdater.updateAllAsync(this@BackgroundActivity, false)
                toast(LangManager.t(this@BackgroundActivity, "bg_applied").let {
                    if (it == "bg_applied") "Wallpaper diterapkan ke widget" else it
                })
            }
        }
        refreshPreview()
                WidgetUpdater.updateAllAsync(this, false)
                toast("Background saved")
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
            toast("Background cleared")
        }

        refreshPreview()
    }

    override fun onResume() {
        super.onResume()
        refreshPreview()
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
