package com.aifu.animewidget

import android.os.Bundle
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.*

class AvatarActivity : ComponentActivity() {
    private lateinit var avatarCrop: CropTouchView
    private lateinit var urlInput: EditText
    private val profile = AvatarProfileStore.PROFILE_HUD

    private val pickImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runIo({ AvatarProfileStore.saveFromUri(this, uri) }) {
            refreshPreview(); WidgetUpdater.updateAllAsync(this, false); toast("Avatar saved")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_avatar)

        AvatarProfileStore.setActiveProfile(this, profile)

        avatarCrop = findViewById(R.id.avatarCrop)
        urlInput = findViewById(R.id.urlInput)
        avatarCrop.setAspectRatio(1f)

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

    private fun refreshPreview() {
        val b = AvatarProfileStore.loadSourceBitmap(this, profile)
        avatarCrop.setBitmap(b, 0, 0, 100)
    }

    private fun <T> runIo(work: () -> T, then: (T?) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            val r: T? = try { work() } catch (_: Exception) { null }
            runOnUiThread { then(r) }
        }
    }

    private fun toast(s: String) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }
}
