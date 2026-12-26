package com.aifu.animewidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object AvatarManager {
    private const val FILE = "avatar.png"
    private const val SRC = "avatar_src.png"
    private const val PREF = "avatar_prefs"
    private var cached: Bitmap? = null
    private var srcCache: Bitmap? = null

    fun getTransform(ctx: Context): Triple<Int, Int, Int> {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return Triple(sp.getInt("x", 50), sp.getInt("y", 50), sp.getInt("zoom", 100))
    }

    fun setTransform(ctx: Context, x: Int, y: Int, zoom: Int) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt("x", x.coerceIn(0, 100))
            .putInt("y", y.coerceIn(0, 100))
            .putInt("zoom", zoom.coerceIn(100, 300))
            .apply()
        cached = null
    }

    fun hasSource(ctx: Context): Boolean = File(ctx.filesDir, SRC).exists()

    fun getSourceBitmap(ctx: Context): Bitmap {
        if (hasSource(ctx)) {
            srcCache?.let { if (!it.isRecycled) return it }
            val b = BitmapFactory.decodeFile(File(ctx.filesDir, SRC).absolutePath)
            if (b != null) {
                srcCache = b
                return b
            }
        }
        return getAvatarBitmap(ctx)
    }

    fun getAvatarBitmap(ctx: Context): Bitmap {
        cached?.let { if (!it.isRecycled) return it }
        val srcFile = File(ctx.filesDir, SRC)
        val raw: Bitmap = if (srcFile.exists()) {
            val src = BitmapFactory.decodeFile(srcFile.absolutePath)
            if (src != null) renderCropped(ctx, src) else AvatarRenderer.drawPreset(0)
        } else {
            val f = File(ctx.filesDir, FILE)
            val existing = if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
            if (existing != null) BitmapUtils.centerCrop(existing, 512, 512)
            else AvatarRenderer.drawPreset(0)
        }
        val out = roundCorners(raw, 68f)
        cached = out
        return out
    }

    fun savePreset(ctx: Context, idx: Int) {
        saveSource(ctx, AvatarRenderer.drawPreset(idx), true)
    }

    fun saveFromUri(ctx: Context, uri: Uri): Boolean {
        val src = decodeSampledUri(ctx, uri) ?: return false
        saveSource(ctx, src, true)
        return true
    }

    fun saveFromUrl(ctx: Context, url: String): Boolean {
        val tmp = File(ctx.cacheDir, "avatar_dl.png")
        return try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 10000
            conn.setRequestProperty("User-Agent", "AnimeWidget/1.1.5")
            conn.inputStream.use { inp -> tmp.outputStream().use { out -> inp.copyTo(out) } }
            val src = decodeSampledFile(tmp) ?: return false
            saveSource(ctx, src, true)
            true
        } catch (_: Exception) { false } finally { tmp.delete() }
    }

    private fun saveSource(ctx: Context, src: Bitmap, resetTransform: Boolean) {
        FileOutputStream(File(ctx.filesDir, SRC)).use { src.compress(Bitmap.CompressFormat.PNG, 100, it) }
        srcCache = src
        if (resetTransform) {
            ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putInt("x", 50).putInt("y", 50).putInt("zoom", 100).apply()
        }
        val rendered = roundCorners(renderCropped(ctx, src), 68f)
        FileOutputStream(File(ctx.filesDir, FILE)).use { rendered.compress(Bitmap.CompressFormat.PNG, 100, it) }
        cached = rendered
    }

    private fun renderCropped(ctx: Context, src: Bitmap): Bitmap {
        val (x, y, zoom) = getTransform(ctx)
        val target = 512
        val ratio = 1f
        val z = (zoom / 100f).coerceIn(1f, 3f)
        var cropW: Float
        var cropH: Float
        if (src.width.toFloat() / src.height > ratio) {
            cropH = src.height / z
            cropW = cropH * ratio
            if (cropW > src.width) { cropW = src.width.toFloat(); cropH = cropW / ratio }
        } else {
            cropW = src.width / z
            cropH = cropW / ratio
            if (cropH > src.height) { cropH = src.height.toFloat(); cropW = cropH * ratio }
        }
        val halfW = cropW / 2f
        val halfH = cropH / 2f
        val minCx = if (src.width > cropW) halfW / src.width else 0.5f
        val maxCx = if (src.width > cropW) 1f - halfW / src.width else 0.5f
        val minCy = if (src.height > cropH) halfH / src.height else 0.5f
        val maxCy = if (src.height > cropH) 1f - halfH / src.height else 0.5f
        val cx = (x / 100f).coerceIn(minCx, maxCx)
        val cy = (y / 100f).coerceIn(minCy, maxCy)
        val left = (cx * src.width - halfW).coerceIn(0f, src.width - cropW)
        val top = (cy * src.height - halfH).coerceIn(0f, src.height - cropH)

        val out = Bitmap.createBitmap(target, target, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(
            src,
            Rect(left.toInt(), top.toInt(), (left + cropW).toInt().coerceAtMost(src.width), (top + cropH).toInt().coerceAtMost(src.height)),
            Rect(0, 0, target, target),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        )
        return out
    }

    private fun roundCorners(src: Bitmap, radiusPx: Float): Bitmap {
        val w = src.width.toFloat()
        val h = src.height.toFloat()
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.drawARGB(0, 0, 0, 0)
        p.color = Color.WHITE
        c.drawRoundRect(RectF(0f, 0f, w, h), radiusPx, radiusPx, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        c.drawBitmap(src, 0f, 0f, p)
        return out
    }

    private fun decodeSampledUri(ctx: Context, uri: Uri): Bitmap? {
        return try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var sample = 1
            while (o.outWidth / sample > 1024 || o.outHeight / sample > 1024) sample *= 2
            val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
        } catch (_: Exception) { null }
    }

    private fun decodeSampledFile(f: File): Bitmap? {
        return try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, o)
            var sample = 1
            while (o.outWidth / sample > 1024 || o.outHeight / sample > 1024) sample *= 2
            val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(f.absolutePath, o2)
        } catch (_: Exception) { null }
    }
}
