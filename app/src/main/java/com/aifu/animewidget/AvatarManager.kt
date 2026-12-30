package com.aifu.animewidget

import android.content.Context
import android.graphics.*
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

    fun getTransform(ctx: Context): Triple<Int,Int,Int> {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return Triple(sp.getInt("x",50), sp.getInt("y",50), sp.getInt("zoom",100))
    }
    fun setTransform(ctx: Context, x: Int, y: Int, zoom: Int) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt("x", x.coerceIn(0,100)).putInt("y", y.coerceIn(0,100))
            .putInt("zoom", zoom.coerceIn(100,300)).apply()
        cached = null
    }
    fun hasSource(ctx: Context) = File(ctx.filesDir, SRC).exists()

    fun getSourceBitmap(ctx: Context): Bitmap {
        if (hasSource(ctx)) {
            srcCache?.let { if (!it.isRecycled) return it }
            val b = BitmapFactory.decodeFile(File(ctx.filesDir, SRC).absolutePath)
            if (b != null) { srcCache = b; return b }
        }
        return getAvatarBitmap(ctx)
    }

    fun getAvatarBitmap(ctx: Context): Bitmap {
        cached?.let { if (!it.isRecycled) return it }
        val sf = File(ctx.filesDir, SRC)
        val raw = if (sf.exists()) {
            val s = BitmapFactory.decodeFile(sf.absolutePath)
            if (s != null) renderCropped(ctx, s) else AvatarRenderer.drawPreset(0)
        } else {
            val f = File(ctx.filesDir, FILE)
            val e = if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
            if (e != null) BitmapUtils.centerCrop(e, 512, 512) else AvatarRenderer.drawPreset(0)
        }
        val out = roundCorners(raw, 96f)
        cached = out
        return out
    }

    fun savePreset(ctx: Context, idx: Int) { saveSource(ctx, AvatarRenderer.drawPreset(idx), true) }

    fun saveFromUri(ctx: Context, uri: Uri): Boolean {
        val s = decodeUri(ctx, uri) ?: return false
        saveSource(ctx, s, true); return true
    }

    fun saveFromUrl(ctx: Context, url: String): Boolean {
        val tmp = File(ctx.cacheDir, "avatar_dl.png")
        var c: HttpURLConnection? = null
        return try {
            c = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 10000
                setRequestProperty("User-Agent", "AnimeHUDWidget/${BuildConfig.VERSION_NAME}")
            }
            if (c.responseCode !in 200..299) return false
            c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            val s = decodeFile(tmp) ?: return false
            saveSource(ctx, s, true)
            true
        } catch (_: Exception) { false } finally {
            c?.disconnect()
            tmp.delete()
        }
    }

    private fun saveSource(ctx: Context, src: Bitmap, reset: Boolean) {
        FileOutputStream(File(ctx.filesDir, SRC)).use { src.compress(Bitmap.CompressFormat.PNG, 100, it) }
        srcCache = src
        if (reset) ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putInt("x",50).putInt("y",50).putInt("zoom",100).apply()
        val out = roundCorners(renderCropped(ctx, src), 96f)
        FileOutputStream(File(ctx.filesDir, FILE)).use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        cached = out
    }

    private fun renderCropped(ctx: Context, src: Bitmap): Bitmap {
        val (x,y,zoom) = getTransform(ctx)
        val target = 512; val ratio = 1f; val z = (zoom/100f).coerceIn(1f,3f)
        var cw: Float; var ch: Float
        if (src.width.toFloat()/src.height > ratio) {
            ch = src.height / z; cw = ch * ratio
            if (cw > src.width) { cw = src.width.toFloat(); ch = cw/ratio }
        } else {
            cw = src.width / z; ch = cw / ratio
            if (ch > src.height) { ch = src.height.toFloat(); cw = ch*ratio }
        }
        val hw = cw/2f; val hh = ch/2f
        val minCx = if (src.width > cw) hw/src.width else 0.5f
        val maxCx = if (src.width > cw) 1f-hw/src.width else 0.5f
        val minCy = if (src.height > ch) hh/src.height else 0.5f
        val maxCy = if (src.height > ch) 1f-hh/src.height else 0.5f
        val cx = (x/100f).coerceIn(minCx,maxCx); val cy = (y/100f).coerceIn(minCy,maxCy)
        val left = (cx*src.width - hw).coerceIn(0f, src.width-cw)
        val top = (cy*src.height - hh).coerceIn(0f, src.height-ch)
        val out = Bitmap.createBitmap(target, target, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val l = left.toInt().coerceIn(0, maxOf(0, src.width - 1))
        val t = top.toInt().coerceIn(0, maxOf(0, src.height - 1))
        val rr = (left + cw).toInt().coerceIn(l + 1, src.width)
        val bb = (top + ch).toInt().coerceIn(t + 1, src.height)
        c.drawBitmap(src, Rect(l, t, rr, bb),
            Rect(0,0,target,target), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    private fun roundCorners(src: Bitmap, r: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out); val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.drawARGB(0,0,0,0); p.color = Color.WHITE
        c.drawRoundRect(RectF(0f,0f,src.width.toFloat(),src.height.toFloat()), r, r, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        c.drawBitmap(src, 0f, 0f, p)
        return out
    }

    private fun decodeUri(ctx: Context, uri: Uri): Bitmap? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,o) }
        var s = 1; while (o.outWidth/s > 1024 || o.outHeight/s > 1024) s *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = s }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,o2) }
    } catch (_: Exception) { null }

    private fun decodeFile(f: File): Bitmap? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, o)
        var s = 1; while (o.outWidth/s > 1024 || o.outHeight/s > 1024) s *= 2
        BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })
    } catch (_: Exception) { null }

    fun clear(ctx: Context) {
        try { File(ctx.filesDir, SRC).delete() } catch (_: Exception) {}
        try { File(ctx.filesDir, FILE).delete() } catch (_: Exception) {}
        try { ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply() } catch (_: Exception) {}
        cached = null
        srcCache = null
    }
}
