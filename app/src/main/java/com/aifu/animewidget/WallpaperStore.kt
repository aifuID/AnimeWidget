package com.aifu.animewidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object WallpaperStore {
    private const val PREFS = "wallpaper_prefs"
    private const val KEY_WALLPAPER = "wallpaper_bmp"

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun file(ctx: Context): File =
        File(ctx.filesDir, "custom_wallpaper.png")

    fun saveWallpaper(ctx: Context, bmp: Bitmap) {
        try {
            FileOutputStream(file(ctx)).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        } catch (_: Throwable) {}
    }

    fun loadWallpaper(ctx: Context): Bitmap? {
        val f = file(ctx)
        if (f.exists()) {
            return BitmapFactory.decodeFile(f.absolutePath)
        }
        return null
    }

    fun clearWallpaper(ctx: Context) {
        file(ctx).delete()
        prefs(ctx).edit().remove(KEY_WALLPAPER).apply()
    }

    fun hasWallpaper(ctx: Context): Boolean = file(ctx).exists()

    fun renderRoundedCrop(ctx: Context, src: Bitmap, targetW: Int, targetH: Int, radiusDp: Float = 22f): Bitmap {
        val w = max(1, targetW)
        val h = max(1, targetH)
        val d = ctx.resources.displayMetrics.density
        val radius = radiusDp * d
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = max(w.toFloat() / src.width, h.toFloat() / src.height)
        val dx = (w - src.width * scale) / 2f
        val dy = (h - src.height * scale) / 2f
        val matrix = Matrix()
        matrix.setScale(scale, scale)
        matrix.postTranslate(dx, dy)
        shader.setLocalMatrix(matrix)
        paint.shader = shader
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, paint)
        return out
    }
}
