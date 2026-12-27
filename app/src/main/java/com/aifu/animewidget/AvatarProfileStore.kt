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

object AvatarProfileStore {
    const val PROFILE_HUD = "hud"
    const val PROFILE_ONLY = "only"
    private const val PREFS = "avatar_profiles_v17"
    private const val KEY_ACTIVE = "active_profile"

    const val MIN_ZOOM = 1.0f
    const val MAX_ZOOM = 4.50f

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun normalizeProfile(p: String?): String =
        if (p == PROFILE_ONLY) PROFILE_ONLY else PROFILE_HUD

    fun getActiveProfile(ctx: Context): String =
        normalizeProfile(prefs(ctx).getString(KEY_ACTIVE, PROFILE_HUD))

    fun setActiveProfile(ctx: Context, profile: String) {
        prefs(ctx).edit().putString(KEY_ACTIVE, normalizeProfile(profile)).apply()
    }

    private fun srcFile(ctx: Context, profile: String): File =
        File(ctx.filesDir, "avatar_src_${normalizeProfile(profile)}.png")

    fun saveSourceBitmap(ctx: Context, profile: String, bmp: Bitmap) {
        val p = normalizeProfile(profile)
        try {
            FileOutputStream(srcFile(ctx, p)).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val scaled = if (max(bmp.width, bmp.height) > 1024) {
                val r = 1024f / max(bmp.width, bmp.height)
                Bitmap.createScaledBitmap(bmp, (bmp.width * r).toInt(), (bmp.height * r).toInt(), true)
            } else bmp
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 100, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            prefs(ctx).edit().putString("bmp_$p", b64).apply()
        } catch (_: Throwable) {}
    }

    fun loadSourceBitmap(ctx: Context, profile: String): Bitmap? {
        val p = normalizeProfile(profile)
        val f = srcFile(ctx, p)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.let { return it }
        prefs(ctx).getString("bmp_$p", null)?.let { b64 ->
            try {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { return it }
            } catch (_: Throwable) {}
        }
        if (p == PROFILE_HUD) {
            try {
                (AvatarManager.getSourceBitmap(ctx) ?: AvatarManager.getAvatarBitmap(ctx))?.let { return it }
            } catch (_: Throwable) {}
        } else {
            try {
                (AvatarManager.getSourceBitmap(ctx) ?: AvatarManager.getAvatarBitmap(ctx))?.let { return it }
            } catch (_: Throwable) {}
        }
        return null
    }

    fun saveFromUri(ctx: Context, uri: Uri): Boolean {
        return try {
            val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
            } ?: return false
            saveSourceBitmap(ctx, getActiveProfile(ctx), bmp)
            true
        } catch (_: Throwable) { false }
    }

    fun saveFromUrl(ctx: Context, urlStr: String): Boolean {
        return try {
            val bmp = URL(urlStr).openStream().use {
                BitmapFactory.decodeStream(it)
            } ?: return false
            saveSourceBitmap(ctx, getActiveProfile(ctx), bmp)
            true
        } catch (_: Throwable) { false }
    }

    fun getTransform(ctx: Context, profile: String): Triple<Int, Int, Int> {
        val p = normalizeProfile(profile)
        val pr = prefs(ctx)
        val cx = pr.getInt("cx_$p", 0).coerceIn(-100, 100)
        val cy = pr.getInt("cy_$p", 0).coerceIn(-100, 100)
        val z = pr.getInt("z_$p", 100).coerceIn(100, 450)
        return Triple(cx, cy, z)
    }

    fun setTransform(ctx: Context, profile: String, cx: Int, cy: Int, zoom: Int) {
        val p = normalizeProfile(profile)
        val z = zoom.coerceIn(100, 450)
        val px = (cx / 100f).coerceIn(-1f, 1f)
        val py = (cy / 100f).coerceIn(-1f, 1f)
        prefs(ctx).edit()
            .putInt("cx_$p", cx.coerceIn(-100, 100))
            .putInt("cy_$p", cy.coerceIn(-100, 100))
            .putInt("z_$p", z)
            .putFloat("zoom_$p", z / 100f)
            .putFloat("panx_$p", px)
            .putFloat("pany_$p", py)
            .apply()
    }

    fun getZoom(ctx: Context, profile: String): Float =
        prefs(ctx).getFloat("zoom_${normalizeProfile(profile)}", 1.0f)
            .coerceIn(MIN_ZOOM, MAX_ZOOM)

    fun getPanX(ctx: Context, profile: String): Float =
        prefs(ctx).getFloat("panx_${normalizeProfile(profile)}", 0f).coerceIn(-1f, 1f)

    fun getPanY(ctx: Context, profile: String): Float =
        prefs(ctx).getFloat("pany_${normalizeProfile(profile)}", 0f).coerceIn(-1f, 1f)

    private fun roundBitmap(src: Bitmap, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), radius, radius, paint)
        return out
    }

    fun renderAvatar(
        ctx: Context,
        profile: String,
        targetW: Int,
        targetH: Int,
        roundRadius: Float = 0f
    ): Bitmap? {
        val src = loadSourceBitmap(ctx, profile) ?: return null
        val w = max(1, targetW)
        val h = max(1, targetH)
        val p = normalizeProfile(profile)

        val (cx, cy, z) = getTransform(ctx, p)
        val baseCover = max(w.toFloat() / src.width, h.toFloat() / src.height)
        val userZoom = (z / 100f).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val scale = baseCover * userZoom

        val scaledW = src.width * scale
        val scaledH = src.height * scale

        val px = (cx / 100f).coerceIn(-1f, 1f)
        val py = (cy / 100f).coerceIn(-1f, 1f)

        val maxShiftX = (scaledW - w) / 2f
        val maxShiftY = (scaledH - h) / 2f
        val dx = (w - scaledW) / 2f + px * maxShiftX
        val dy = (h - scaledH) / 2f + py * maxShiftY

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val matrix = Matrix()
        matrix.setScale(scale, scale)
        matrix.postTranslate(dx, dy)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, matrix, paint)

        return if (roundRadius > 0f) roundBitmap(out, roundRadius) else out
    }
}
