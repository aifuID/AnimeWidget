package com.aifu.animewidget

import android.net.Uri
import android.os.Bundle
import android.widget.Button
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
                WidgetUpdater.updateAllAsync(this, false)
                toast("Background saved")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_background)

        cropView = findViewById(R.id.hudBgPreview)
        cropView.setAspectRatio(2.5f)
        cropView.listener = this

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<Button>(R.id.btnHudBg).setOnClickListener {
            pickImage.launch(arrayOf("image/*"))
        }

        findViewById<Button>(R.id.btnHudBgClear).setOnClickListener {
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
        WidgetUpdater.updateAllAsync(this, false)
    }

    private fun refreshPreview() {
        val bmp = HudBgManager.getSourceBitmap(this)
        val (x, y, z) = HudBgManager.getTransform(this)
        cropView.setBitmap(bmp, x, y, z)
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
