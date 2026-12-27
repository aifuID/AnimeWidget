package com.aifu.animewidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object HudBgManager {
    private const val SRC = "hud_bg_src.png"
    private const val P = "hud_bg_prefs"
    private var srcCache: Bitmap? = null
    private var renderCache: Bitmap? = null

    fun hasImage(ctx: Context): Boolean = File(ctx.filesDir, SRC).exists()

    fun getTransform(ctx: Context): Triple<Int, Int, Int> {
        val sp = ctx.getSharedPreferences(P, Context.MODE_PRIVATE)
        return Triple(sp.getInt("x", 50), sp.getInt("y", 50), sp.getInt("zoom", 100))
    }

    fun setTransform(ctx: Context, x: Int, y: Int, zoom: Int) {
        ctx.getSharedPreferences(P, Context.MODE_PRIVATE).edit()
            .putInt("x", x.coerceIn(0, 100))
            .putInt("y", y.coerceIn(0, 100))
            .putInt("zoom", zoom.coerceIn(100, 300))
            .apply()
        renderCache = null
    }

    fun saveFromUri(ctx: Context, uri: Uri): Boolean {
        val src = decodeSampledUri(ctx, uri) ?: return false
        FileOutputStream(File(ctx.filesDir, SRC)).use { src.compress(Bitmap.CompressFormat.PNG, 100, it) }
        srcCache = src
        renderCache = null
        return true
    }

    fun clear(ctx: Context) {
        File(ctx.filesDir, SRC).delete()
        srcCache = null
        renderCache = null
    }

    fun getSourceBitmap(ctx: Context): Bitmap? {
        if (!hasImage(ctx)) return null
        srcCache?.let { if (!it.isRecycled) return it }
        val b = BitmapFactory.decodeFile(File(ctx.filesDir, SRC).absolutePath)
        srcCache = b
        return b
    }

    fun getBitmap(ctx: Context): Bitmap? {
        val src = getSourceBitmap(ctx) ?: return null
        renderCache?.let { if (!it.isRecycled) return it }
        val (x, y, zoom) = getTransform(ctx)
        val targetW = 1200
        val targetH = 480
        val targetRatio = targetW.toFloat() / targetH
        val z = (zoom / 100f).coerceIn(1f, 3f)

        var cropW: Float
        var cropH: Float
        if (src.width.toFloat() / src.height > targetRatio) {
            cropH = src.height / z
            cropW = cropH * targetRatio
            if (cropW > src.width) { cropW = src.width.toFloat(); cropH = cropW / targetRatio }
        } else {
            cropW = src.width / z
            cropH = cropW / targetRatio
            if (cropH > src.height) { cropH = src.height.toFloat(); cropW = cropH * targetRatio }
        }
        val halfW = cropW / 2f
        val halfH = cropH / 2f
        val minCx = if (src.width > cropW) halfW / src.width else 0.5f
        val maxCx = if (src.width > cropW) 1f - halfW / src.width else 0.5f
        val minCy = if (src.height > cropH) halfH / src.height else 0.5f
        val maxCy = if (src.height > cropH) 1f - halfH / src.height else 0.5f
        val clampedCx = (x / 100f).coerceIn(minCx, maxCx)
        val clampedCy = (y / 100f).coerceIn(minCy, maxCy)
        val left = (clampedCx * src.width - halfW).coerceIn(0f, src.width - cropW)
        val top = (clampedCy * src.height - halfH).coerceIn(0f, src.height - cropH)

        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(
            src,
            Rect(left.toInt(), top.toInt(), (left + cropW).toInt().coerceAtMost(src.width), (top + cropH).toInt().coerceAtMost(src.height)),
            Rect(0, 0, targetW, targetH),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        )
        renderCache = out
        return out
    }

    private fun decodeSampledUri(ctx: Context, uri: Uri): Bitmap? {
        return try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var sample = 1
            while (o.outWidth / sample > 1600 || o.outHeight / sample > 1600) sample *= 2
            val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
        } catch (_: Exception) { null }
    }

    fun getRoundedBitmap(ctx: Context): Bitmap? {
        val src = getBitmap(ctx) ?: return null
        val w = src.width
        val h = src.height
        val radius = minOf(w, h) * 0.12f
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.shader = android.graphics.BitmapShader(src, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRoundRect(android.graphics.RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, paint)
        return out
    }

    fun getRoundedBitmapForSize(ctx: Context, w: Int, h: Int): Bitmap? {
        // Pakai bitmap asli 1200x480 (cover 2.5:1) lalu bungkus rounded; widget akan fitXY/fitCenter
        return getRoundedBitmap(ctx)
    }
}
