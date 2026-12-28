package com.aifu.animewidget

import android.content.Context
import android.graphics.*
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import android.graphics.Rect
import kotlin.math.max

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
            .putInt("zoom", zoom.coerceIn(100, 400))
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

    fun getBitmap(ctx: Context): Bitmap? = getRoundedBitmap(ctx)

    fun getRoundedBitmap(ctx: Context): Bitmap? {
        val src = getSourceBitmap(ctx) ?: return null
        return render(ctx, src, 1024, 1024)
    }

    fun getRoundedBitmapForSize(ctx: Context, w: Int, h: Int): Bitmap? {
        val src = getSourceBitmap(ctx) ?: return null
        return render(ctx, src, w, h)
    }

    private fun render(ctx: Context, src: Bitmap, w: Int, h: Int): Bitmap? {
        val tw = maxOf(1, w)
        val th = maxOf(1, h)
        val ratio = tw.toFloat() / th.toFloat()
        val (x, y, zoom) = getTransform(ctx)
        val z = (zoom / 100f).coerceIn(1f, 4f)
        val sw = src.width.toFloat()
        val sh = src.height.toFloat()
        var cropW: Float
        var cropH: Float
        if (sw / sh > ratio) {
            cropH = sh / z
            cropW = cropH * ratio
            if (cropW > sw) { cropW = sw; cropH = cropW / ratio }
        } else {
            cropW = sw / z
            cropH = cropW / ratio
            if (cropH > sh) { cropH = sh; cropW = cropH * ratio }
        }
        val halfW = cropW / 2f
        val halfH = cropH / 2f
        val cx = (x / 100f).coerceIn(0f, 1f)
        val cy = (y / 100f).coerceIn(0f, 1f)
        val left = (cx * sw - halfW).coerceIn(0f, (sw - cropW).coerceAtLeast(0f))
        val top = (cy * sh - halfH).coerceIn(0f, (sh - cropH).coerceAtLeast(0f))
        val l = left.toInt().coerceIn(0, max(0, src.width - 1))
        val t = top.toInt().coerceIn(0, max(0, src.height - 1))
        val r = (left + cropW).toInt().coerceIn(l + 1, src.width)
        val b = (top + cropH).toInt().coerceIn(t + 1, src.height)
        val srcRect = Rect(l, t, r, b)
        val out = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(src, srcRect, Rect(0, 0, tw, th), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

        val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        dimPaint.color = 0x4D000000
        canvas.drawRect(0f, 0f, tw.toFloat(), th.toFloat(), dimPaint)

        val density = ctx.resources.displayMetrics.density
        val radius = (24f * density).coerceAtMost(minOf(tw, th) * 0.5f)
        val rounded = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        val c2 = Canvas(rounded)
        val p2 = Paint(Paint.ANTI_ALIAS_FLAG)
        p2.shader = BitmapShader(out, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val strokeW = 1f * density
        val inset = strokeW / 2f
        val rect = RectF(inset, inset, tw - inset, th - inset)
        val safeRadius = (radius - inset).coerceAtLeast(0f)
        c2.drawRoundRect(rect, safeRadius, safeRadius, p2)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            color = 0x33FFFFFF
        }
        c2.drawRoundRect(rect, safeRadius, safeRadius, borderPaint)
        return rounded
    }
}
