package com.aifu.animewidget

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import kotlin.math.max
import android.graphics.Rect
import java.net.HttpURLConnection
import android.os.Build

object AvatarProfileStore {
    const val PROFILE_HUD = "hud"
    const val PROFILE_ONLY = "only"
    private const val PREFS = "avatar_profiles_v17"
    private const val KEY_ACTIVE = "active_profile"
    const val MIN_ZOOM = 1.0f
    const val MAX_ZOOM = 4.50f

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun normalizeProfile(p: String?): String = if (p == PROFILE_ONLY) PROFILE_ONLY else PROFILE_HUD
    fun getActiveProfile(ctx: Context): String = normalizeProfile(prefs(ctx).getString(KEY_ACTIVE, PROFILE_HUD))
    fun setActiveProfile(ctx: Context, profile: String) { prefs(ctx).edit().putString(KEY_ACTIVE, normalizeProfile(profile)).apply() }

    private fun srcFile(ctx: Context, profile: String): File = File(ctx.filesDir, "avatar_src_${normalizeProfile(profile)}.png")

    fun saveSourceBitmap(ctx: Context, profile: String, bmp: Bitmap) {
        val p = normalizeProfile(profile)
        var savedDisk = false
        try {
            FileOutputStream(srcFile(ctx, p)).use { out ->
                savedDisk = bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        } catch (_: Throwable) {}
        try {
            if (savedDisk) {
                prefs(ctx).edit().remove("bmp_$p").apply()
            } else {
                val scaled = if (max(bmp.width, bmp.height) > 512) {
                    val r = 512f / max(bmp.width, bmp.height)
                    Bitmap.createScaledBitmap(bmp, (bmp.width * r).toInt().coerceAtLeast(1), (bmp.height * r).toInt().coerceAtLeast(1), true)
                } else bmp
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.PNG, 100, baos)
                prefs(ctx).edit().putString("bmp_$p", Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)).apply()
            }
        } catch (_: Throwable) {}
    }

    fun loadSourceBitmap(ctx: Context, profile: String): Bitmap? {
        val p = normalizeProfile(profile)
        val f = srcFile(ctx, p)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.let { return it }
        prefs(ctx).getString("bmp_$p", null)?.let { b64 ->
            try {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { saveSourceBitmap(ctx, p, it); return it }
            } catch (_: Throwable) {}
        }
        try { AvatarManager.getSourceBitmap(ctx)?.let { return it } } catch (_: Throwable) {}
        return null
    }

    private fun decodeSampled(open: () -> java.io.InputStream?, maxDim: Int = 1600): Bitmap? = try {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) sample *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
        open()?.use { BitmapFactory.decodeStream(it, null, o2) }
    } catch (_: Throwable) { null }

    fun saveFromUri(ctx: Context, uri: Uri): Boolean {
        val bmp = decodeSampled({ ctx.contentResolver.openInputStream(uri) }) ?: return false
        saveSourceBitmap(ctx, getActiveProfile(ctx), bmp)
        return true
    }

    fun saveFromUrl(ctx: Context, urlStr: String): Boolean {
        val tmp = File(ctx.cacheDir, "avatar_profile_dl.tmp")
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 10000
                setRequestProperty("User-Agent", "AnimeHUDWidget/${BuildConfig.VERSION_NAME}")
            }
            if (conn.responseCode !in 200..299) return false
            conn.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            val bmp = decodeSampled({ tmp.inputStream() }) ?: return false
            saveSourceBitmap(ctx, getActiveProfile(ctx), bmp)
            true
        } catch (_: Throwable) { false } finally {
            conn?.disconnect()
            tmp.delete()
        }
    }

    fun getTransform(ctx: Context, profile: String): Triple<Int, Int, Int> {
        val p = normalizeProfile(profile)
        val pr = prefs(ctx)
        val cx = pr.getInt("cx_$p", 50).coerceIn(0, 100)
        val cy = pr.getInt("cy_$p", 50).coerceIn(0, 100)
        val z = pr.getInt("z_$p", 100).coerceIn(100, 450)
        return Triple(cx, cy, z)
    }

    fun setTransform(ctx: Context, profile: String, cx: Int, cy: Int, zoom: Int) {
        val p = normalizeProfile(profile)
        prefs(ctx).edit()
            .putInt("cx_$p", cx.coerceIn(0, 100))
            .putInt("cy_$p", cy.coerceIn(0, 100))
            .putInt("z_$p", zoom.coerceIn(100, 450))
            .apply()
    }

    private fun roundBitmap(src: Bitmap, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), radius, radius, paint)
        return out
    }

    fun renderAvatar(ctx: Context, profile: String, targetW: Int, targetH: Int, roundRadius: Float = 0f): Bitmap? {
        val src = loadSourceBitmap(ctx, profile) ?: return null
        val w = max(1, targetW); val h = max(1, targetH)
        val p = normalizeProfile(profile)
        val (cxPct, cyPct, zPct) = getTransform(ctx, p)
        val ratio = w.toFloat() / h.toFloat()
        val z = (zPct / 100f).coerceIn(1f, MAX_ZOOM)
        val sw = src.width.toFloat(); val sh = src.height.toFloat()
        var cropW: Float; var cropH: Float
        if (sw / sh > ratio) {
            cropH = sh / z; cropW = cropH * ratio
            if (cropW > sw) { cropW = sw; cropH = cropW / ratio }
        } else {
            cropW = sw / z; cropH = cropW / ratio
            if (cropH > sh) { cropH = sh; cropW = cropH * ratio }
        }
        val halfW = cropW / 2f; val halfH = cropH / 2f
        val cx = (cxPct / 100f).coerceIn(0f, 1f); val cy = (cyPct / 100f).coerceIn(0f, 1f)
        val left = (cx * sw - halfW).coerceIn(0f, max(0f, sw - cropW))
        val top = (cy * sh - halfH).coerceIn(0f, max(0f, sh - cropH))
        val l = left.toInt().coerceIn(0, max(0, src.width - 1))
        val t = top.toInt().coerceIn(0, max(0, src.height - 1))
        val rct = (left + cropW).toInt().coerceIn(l + 1, src.width)
        val btm = (top + cropH).toInt().coerceIn(t + 1, src.height)
        val srcRect = Rect(l, t, rct, btm)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(src, srcRect, Rect(0, 0, w, h), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        val r = if (roundRadius > 0f) max(roundRadius, minOf(w, h) * 0.18f) else 0f
        return if (r > 0f) roundBitmap(out, r) else out
    }

    fun hasCustomAvatar(ctx: Context, profile: String): Boolean {
        val p = normalizeProfile(profile)
        return srcFile(ctx, p).exists() ||
            prefs(ctx).contains("bmp_$p") ||
            AvatarManager.hasSource(ctx) ||
            File(ctx.filesDir, "avatar.png").exists()
    }

    fun clearAvatar(ctx: Context, profile: String) {
        val p = normalizeProfile(profile)
        try { srcFile(ctx, p).delete() } catch (_: Throwable) {}
        try {
            prefs(ctx).edit()
                .remove("bmp_$p")
                .remove("cx_$p")
                .remove("cy_$p")
                .remove("z_$p")
                .apply()
        } catch (_: Throwable) {}
        try { AvatarManager.clear(ctx) } catch (_: Throwable) {}
    }
}
