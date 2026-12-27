package com.aifu.animewidget

import android.os.Bundle
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.*

class AvatarActivity : ComponentActivity(), CropTouchView.Listener {
    private lateinit var avatarCrop: CropTouchView
    private lateinit var urlInput: EditText
    private var profile: String = AvatarProfileStore.PROFILE_HUD

    private val pickImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runIo({ AvatarProfileStore.saveFromUri(this, uri) }) {
            refreshPreview(); WidgetUpdater.updateAllAsync(this, false); toast("Avatar saved")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_avatar)

        profile = intent.getStringExtra("profile") ?: AvatarProfileStore.PROFILE_HUD
        AvatarProfileStore.setActiveProfile(this, profile)

        avatarCrop = findViewById(R.id.avatarCrop)
        urlInput = findViewById(R.id.urlInput)
        avatarCrop.setAspectRatio(1f)
        avatarCrop.listener = this

        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnGallery).setOnClickListener {
            pickImage.launch(arrayOf("image/*"))
        }
        findViewById<Button>(R.id.btnUrl).setOnClickListener {
            val u = urlInput.text.toString().trim()
            if (!u.startsWith("http")) { toast("URL tidak valid"); return@setOnClickListener }
            runIo({ AvatarProfileStore.saveFromUrl(this, u) }) {
                refreshPreview(); WidgetUpdater.updateAllAsync(this, false); toast("Avatar URL saved")
            }
        }
        refreshPreview()
    }

    override fun onResume() { super.onResume(); refreshPreview() }

    override fun onTransformChanged(cx: Int, cy: Int, zoom: Int) {
        AvatarProfileStore.setTransform(this, profile, cx, cy, zoom)
    }

    override fun onTransformFinished(cx: Int, cy: Int, zoom: Int) {
        AvatarProfileStore.setTransform(this, profile, cx, cy, zoom)
        WidgetUpdater.updateAllAsync(this, false)
    }

    private fun refreshPreview() {
        val b = AvatarProfileStore.loadSourceBitmap(this, profile)
        val (x, y, z) = AvatarProfileStore.getTransform(this, profile)
        avatarCrop.setBitmap(b, x, y, z)
    }

    private fun <T> runIo(work: () -> T, then: (T?) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            val r: T? = try { work() } catch (_: Exception) { null }
            runOnUiThread { then(r) }
        }
    }

    private fun toast(s: String) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }
}
