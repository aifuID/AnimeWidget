package com.aifu.animewidget

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<LinearLayout>(R.id.rowDisplay).setOnClickListener {
            startActivity(Intent(this, DisplayActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.rowAvatar).setOnClickListener {
            AvatarProfileStore.setActiveProfile(this, AvatarProfileStore.PROFILE_HUD)
            startActivity(Intent(this, AvatarActivity::class.java).putExtra("profile", AvatarProfileStore.PROFILE_HUD))
        }
        findViewById<LinearLayout>(R.id.rowAvatarOnly)?.setOnClickListener {
            AvatarProfileStore.setActiveProfile(this, AvatarProfileStore.PROFILE_ONLY)
            startActivity(Intent(this, AvatarActivity::class.java).putExtra("profile", AvatarProfileStore.PROFILE_ONLY))
        }
        findViewById<LinearLayout>(R.id.rowBackground).setOnClickListener {
            startActivity(Intent(this, BackgroundActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.rowLanguage).setOnClickListener {
            showLanguageDialog()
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
    }

    override fun onResume() {
        super.onResume()
        applyTranslations()
        WidgetUpdater.updateAllAsync(this, false)
        CoroutineScope(Dispatchers.IO).launch {
            OtaUpdater.autoCheckAndDownload(this@MainActivity)
        }
    }

    private fun applyTranslations() {
        fun setTv(id: Int, key: String) {
            findViewById<TextView>(id)?.text = LangManager.t(this, key)
        }
        setTv(R.id.tvSettingsTitle, "settings")
        setTv(R.id.tvSecGeneral, "sec_general")
        setTv(R.id.tvDisplayTitle, "row_display")
        setTv(R.id.tvDisplaySub, "row_display_sub")
        setTv(R.id.tvAvatarTitle, "row_avatar")
        setTv(R.id.tvAvatarSub, "row_avatar_sub")
        setTv(R.id.tvSecAppearance, "sec_appearance")
        setTv(R.id.tvBgTitle, "row_bg")
        setTv(R.id.tvBgSub, "row_bg_sub")
        setTv(R.id.tvLangTitle, "row_lang")
        setTv(R.id.tvLangSub, "row_lang_sub")
        setTv(R.id.tvSecAccess, "sec_access")
        setTv(R.id.tvAccessTitle, "row_access")
        setTv(R.id.tvAccessSub, "row_access_sub")
        setTv(R.id.tvSecUpdate, "sec_update")
        setTv(R.id.tvOtaTitle, "row_ota")
        setTv(R.id.tvOtaSub, "row_ota_sub")
        setTv(R.id.tvSecAbout, "sec_about")
        findViewById<TextView>(R.id.tvAboutTitle)?.text = "Anime HUD Widget"

        val ver = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.1.6"
        } catch (_: Exception) { "1.1.6" }
        findViewById<TextView>(R.id.aboutSub).text = LangManager.t(this, "row_about_sub", ver)
    }

    private fun showLanguageDialog() {
        val current = LangManager.getLang(this)
        val checkedItem = LangManager.codes.indexOf(current).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(LangManager.t(this, "lang_title"))
            .setSingleChoiceItems(LangManager.labels, checkedItem) { dialog, which ->
                val code = LangManager.codes[which]
                LangManager.setLang(this, code)
                dialog.dismiss()
                Toast.makeText(this, LangManager.t(this, "lang_changed"), Toast.LENGTH_SHORT).show()
                applyTranslations()
                WidgetUpdater.updateAllAsync(this, false)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
