package com.aifu.animewidget

import android.app.AlertDialog
import android.os.Bundle
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.*

class AvatarActivity : ComponentActivity(), CropTouchView.Listener {
    private lateinit var avatarCrop: CropTouchView
    private lateinit var urlInput: EditText
    private val profile = AvatarProfileStore.PROFILE_HUD

    private val pickImage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runIo({ AvatarProfileStore.saveFromUri(this, uri) }) {
            refreshPreview()
            toast(LangManager.t(this, "avatar_saved"))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_avatar)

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
            if (!u.startsWith("http")) {
                toast(LangManager.t(this, "avatar_url_invalid"))
                return@setOnClickListener
            }
            runIo({ AvatarProfileStore.saveFromUrl(this, u) }) {
                refreshPreview()
                toast(LangManager.t(this, "avatar_url_saved"))
            }
        }
        findViewById<Button>(R.id.btnApplyAvatar).setOnClickListener {
            val (cx, cy, z) = avatarCrop.getTransform()
            AvatarProfileStore.setTransform(this, profile, cx, cy, z)
            WidgetUpdater.updateAllAsync(this, false)
            toast(LangManager.t(this, "avatar_applied"))
        }

        findViewById<Button>(R.id.btnClearAvatar).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(LangManager.t(this, "avatar_clear_title"))
                .setMessage(LangManager.t(this, "avatar_clear_msg"))
                .setPositiveButton(LangManager.t(this, "btn_delete")) { _, _ ->
                    runIo({ AvatarProfileStore.clearAvatar(this, profile) }) {
                        refreshPreview()
                        WidgetUpdater.updateAllAsync(this, false)
                        toast(LangManager.t(this, "avatar_cleared"))
                    }
                }
                .setNegativeButton(LangManager.t(this, "btn_cancel"), null)
                .show()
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
        findViewById<TextView>(R.id.tvAvatarHeader)?.text = LangManager.t(this, "avatar_title")
        findViewById<Button>(R.id.btnGallery)?.text = LangManager.t(this, "btn_gallery")
        urlInput.hint = LangManager.t(this, "avatar_url_hint")
        findViewById<Button>(R.id.btnUrl)?.text = LangManager.t(this, "btn_url")
        findViewById<Button>(R.id.btnApplyAvatar)?.text = LangManager.t(this, "btn_apply_avatar")
        findViewById<Button>(R.id.btnClearAvatar)?.text = LangManager.t(this, "btn_clear_avatar")
    }

    override fun onTransformChanged(cx: Int, cy: Int, zoom: Int) {
        AvatarProfileStore.setTransform(this, profile, cx, cy, zoom)
    }

    override fun onTransformFinished(cx: Int, cy: Int, zoom: Int) {
        AvatarProfileStore.setTransform(this, profile, cx, cy, zoom)
    }

    private fun refreshPreview() {
        val b = AvatarProfileStore.loadSourceBitmap(this, profile)
        val (x, y, z) = AvatarProfileStore.getTransform(this, profile)
        avatarCrop.setBitmap(b, x, y, z)
        val hasCustom = AvatarProfileStore.hasCustomAvatar(this, profile)
        findViewById<Button>(R.id.btnClearAvatar)?.apply {
            isEnabled = hasCustom
            alpha = if (hasCustom) 1f else 0.45f
        }
    }

    private fun <T> runIo(work: () -> T, then: (T?) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            val r: T? = try { work() } catch (_: Exception) { null }
            runOnUiThread { then(r) }
        }
    }

    private fun toast(s: String) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show() }
}
