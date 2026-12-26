package com.aifu.animewidget

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class OtaActivity : ComponentActivity() {
    private lateinit var otaStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ota)
        otaStatus = findViewById(R.id.otaStatus)

        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }

        val cur = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.1"
        } catch (_: Exception) { "1.1" }
        findViewById<TextView>(R.id.currentVersion).text = "v$cur"

        findViewById<Button>(R.id.btnOtaCheck).setOnClickListener { checkOta() }
    }

    private fun checkOta() {
        otaStatus.text = "Mengecek update ke GitHub..."
        CoroutineScope(Dispatchers.IO).launch {
            val res = OtaUpdater.check(this@OtaActivity)
            runOnUiThread {
                otaStatus.text = res.message
                if (res.apkUrl != null && (res.hasUpdate || res.message.contains("unduh ulang"))) {
                    try {
                        OtaUpdater.download(this@OtaActivity, res.apkUrl, res.latestTag)
                        Toast.makeText(this@OtaActivity, "Mulai mengunduh APK ${res.latestTag}... cek notifikasi Download", Toast.LENGTH_LONG).show()
                    } catch (_: Exception) {
                        Toast.makeText(this@OtaActivity, "Gagal download, buka manual", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}
