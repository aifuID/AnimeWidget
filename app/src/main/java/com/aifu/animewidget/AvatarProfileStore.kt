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
    const val PROFILE_ONLY = "only" // masih ada untuk kompatibilitas data lama
    private const val PREFS = "avatar_profiles_v17"
    private const val KEY_ACTIVE = "active_profile"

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
        try {
            (AvatarManager.getSourceBitmap(ctx) ?: AvatarManager.getAvatarBitmap(ctx))?.let { return it }
        } catch (_: Throwable) {}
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

    private fun roundBitmap(src: Bitmap, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), radius, radius, paint)
        return out
    }

    // Selalu cover + center, tanpa pan/zoom user, output rounded square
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

        val baseCover = max(w.toFloat() / src.width, h.toFloat() / src.height)
        val scaledW = src.width * baseCover
        val scaledH = src.height * baseCover
        val dx = (w - scaledW) / 2f
        val dy = (h - scaledH) / 2f

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val matrix = Matrix()
        matrix.setScale(baseCover, baseCover)
        matrix.postTranslate(dx, dy)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, matrix, paint)

        val r = if (roundRadius > 0f) maxOf(roundRadius, minOf(w, h) * 0.18f) else 0f
        return if (r > 0f) roundBitmap(out, r) else out
    }
}
