package com.aifu.animewidget

import android.content.Context
import android.graphics.*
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
        val (x, y, zoom) = getTransform(ctx)
        val z = (zoom / 100f).coerceIn(1f, 4f)
        val baseCover = maxOf(tw.toFloat() / src.width, th.toFloat() / src.height) * z
        val scaledW = src.width * baseCover
        val scaledH = src.height * baseCover
        val px = ((x - 50) / 50f).coerceIn(-1f, 1f)
        val py = ((y - 50) / 50f).coerceIn(-1f, 1f)
        val dx = (tw - scaledW) / 2f + px * ((scaledW - tw) / 2f)
        val dy = (th - scaledH) / 2f + py * ((scaledH - th) / 2f)
        val out = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val matrix = Matrix()
        matrix.setScale(baseCover, baseCover)
        matrix.postTranslate(dx, dy)
        canvas.drawBitmap(src, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

        val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        dimPaint.color = 0x4D000000
        canvas.drawRect(0f, 0f, tw.toFloat(), th.toFloat(), dimPaint)

        val radius = minOf(tw, th) * 0.16f
        val rounded = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        val c2 = Canvas(rounded)
        val p2 = Paint(Paint.ANTI_ALIAS_FLAG)
        p2.shader = BitmapShader(out, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        c2.drawRoundRect(RectF(0f, 0f, tw.toFloat(), th.toFloat()), radius, radius, p2)
        return rounded
    }
}
