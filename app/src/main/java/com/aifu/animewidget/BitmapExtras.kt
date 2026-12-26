package com.aifu.animewidget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect

object BitmapExtras {
    fun black(w: Int, h: Int): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        b.eraseColor(Color.BLACK)
        return b
    }

    fun blurStrong(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val sw = maxOf(16, w / 22)
        val sh = maxOf(8, h / 22)
        val s1 = Bitmap.createScaledBitmap(src, sw, sh, true)
        val s2 = Bitmap.createScaledBitmap(s1, maxOf(8, sw / 2), maxOf(4, sh / 2), true)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        c.drawBitmap(s2, null, Rect(0, 0, w, h), p)
        return out
    }

    fun applyDim(src: Bitmap, color: Int): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        c.drawColor(color)
        return out
    }

    fun cropFraction(src: Bitmap, l: Float, t: Float, r: Float, b: Float): Bitmap {
        val x0 = (src.width * l).toInt().coerceIn(0, src.width - 1)
        val y0 = (src.height * t).toInt().coerceIn(0, src.height - 1)
        val x1 = (src.width * r).toInt().coerceIn(x0 + 1, src.width)
        val y1 = (src.height * b).toInt().coerceIn(y0 + 1, src.height)
        return Bitmap.createBitmap(src, x0, y0, x1 - x0, y1 - y0)
    }
}
