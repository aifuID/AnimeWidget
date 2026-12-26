package com.aifu.animewidget

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BackgroundActivity : ComponentActivity(), CropTouchView.Listener {
    private lateinit var hudBgPreview: CropTouchView

    private val pickHudBg = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runIo({ HudBgManager.saveFromUri(this, uri) }) {
                refreshHudPreview(); WidgetUpdater.updateAllAsync(this, false); toast("Background tersimpan")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_background)
        hudBgPreview = findViewById(R.id.hudBgPreview)
        hudBgPreview.listener = this

        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnHudBg).setOnClickListener { pickHudBg.launch(arrayOf("image/*")) }
        findViewById<Button>(R.id.btnHudBgClear).setOnClickListener {
            runIo({ HudBgManager.clear(this) }) {
                refreshHudPreview(); WidgetUpdater.updateAllAsync(this, false); toast("Background dihapus")
            }
        }
        refreshHudPreview()
    }

    override fun onTransformChanged(cx: Int, cy: Int, zoom: Int) { HudBgManager.setTransform(this, cx, cy, zoom) }
    override fun onTransformFinished(cx: Int, cy: Int, zoom: Int) {
        HudBgManager.setTransform(this, cx, cy, zoom)
        WidgetUpdater.updateAllAsync(this, false)
    }

    private fun refreshHudPreview() {
        val bmp = HudBgManager.getSourceBitmap(this)
        if (bmp != null) {
            val (x, y, z) = HudBgManager.getTransform(this)
            hudBgPreview.setBitmap(bmp, x, y, z)
        } else {
            hudBgPreview.setBitmap(null, 50, 50, 100)
        }
    }

    override fun onResume() { super.onResume(); refreshHudPreview() }

    private fun <T> runIo(work: () -> T, then: (T?) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            val res: T? = try { work() } catch (_: Exception) { null }
            runOnUiThread { then(res) }
        }
    }
    private fun toast(s: String) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }
}
