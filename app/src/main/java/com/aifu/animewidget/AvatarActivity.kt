package com.aifu.animewidget

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AvatarActivity : ComponentActivity() {
    private lateinit var preview: ImageView
    private lateinit var urlInput: EditText

    private val pickImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runIo({ AvatarManager.saveFromUri(this, uri) }) {
                refreshPreview(); WidgetUpdater.updateAllAsync(this, false); toast("Avatar tersimpan")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_avatar)
        preview = findViewById(R.id.preview)
        urlInput = findViewById(R.id.urlInput)

        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnGallery).setOnClickListener { pickImage.launch(arrayOf("image/*")) }
        findViewById<Button>(R.id.btnUrl).setOnClickListener {
            val u = urlInput.text.toString().trim()
            if (!u.startsWith("http")) { toast("URL tidak valid"); return@setOnClickListener }
            runIo({ AvatarManager.saveFromUrl(this, u) }) {
                refreshPreview(); WidgetUpdater.updateAllAsync(this, false); toast("Avatar URL tersimpan")
            }
        }
        refreshPreview()
    }

    override fun onResume() { super.onResume(); refreshPreview() }

    private fun refreshPreview() { preview.setImageBitmap(AvatarManager.getAvatarBitmap(this)) }
    private fun <T> runIo(work: () -> T, then: (T?) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            val res: T? = try { work() } catch (_: Exception) { null }
            runOnUiThread { then(res) }
        }
    }
    private fun toast(s: String) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }
}
