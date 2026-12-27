package com.aifu.animewidget

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

class BackgroundActivity : Activity() {
    private lateinit var cropView: CropTouchView
    private var currentBitmap: Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_crop_touch)

        cropView = findViewById(R.id.crop_touch_view)
        val btnUpload = findViewById<Button>(R.id.btn_pick_image)
        val btnRemove = findViewById<Button>(R.id.btn_reset_crop)

        btnUpload.text = "Upload Wallpaper Custom"
        btnRemove.text = "Hapus Wallpaper Custom"

        // Muat wallpaper yang sudah ada kalau ada
        loadWallpaper()

        btnUpload.setOnClickListener {
            // Intent buat pilih gambar dari galeri
            val intent = android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
            }
            startActivityForResult(intent, 1001)
        }

        btnRemove.setOnClickListener {
            WallpaperStore.clearWallpaper(this)
            Toast.makeText(this, "Wallpaper dihapus", Toast.LENGTH_SHORT).show()
            loadWallpaper()
        }
    }

    private fun loadWallpaper() {
        val bmp = WallpaperStore.loadWallpaper(this)
        currentBitmap = bmp
        cropView.setImageBitmap(bmp)
        // Terapkan state pan/zoom yang tersimpan
        cropView.applySavedTransform()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1001 && resultCode == RESULT_OK && data?.data != null) {
            val uri = data.data!!
            val bmp = loadBitmapFromUri(uri) ?: return
            WallpaperStore.saveWallpaper(this, bmp)
            currentBitmap = bmp
            cropView.setImageBitmap(bmp)
            Toast.makeText(this, "Wallpaper disimpan", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadBitmapFromUri(uri: Uri): Bitmap? {
        return try {
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            null
        }
    }

    override fun onPause() {
        super.onPause()
        // Simpan posisi/zoom terakhir sebelum keluar
        cropView.saveCurrentTransform()
        // Trigger update semua widget
        WidgetUpdater.updateAllWidgets(this)
    }
}
