package com.aifu.animewidget

import android.content.Context
import android.graphics.*
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object BitmapUtils {
    fun centerCrop(src: Bitmap, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val scale = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val dw = src.width * scale
        val dh = src.height * scale
        val left = (w - dw) / 2f
        val top = (h - dh) / 2f
        val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        c.drawBitmap(src, null, RectF(left, top, left + dw, top + dh), p)
        return out
    }
}

object WaveformRenderer {
    fun render(progress: Float, playing: Boolean, timeMs: Long): Bitmap {
        val w = 640; val h = 56
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val n = 44; val gap = 4.5f
        val barW = (w - gap * (n - 1)) / n
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until n) {
            val frac = if (n > 1) i.toFloat() / (n - 1) else 0f
            val height = if (playing) {
                val s = Math.sin((i + 1) * 12.9898) * 43758.5453
                val rand = (s - Math.floor(s)).toFloat()
                val osc = 0.5f + 0.5f * Math.sin(timeMs * 0.012 + i * 0.85).toFloat()
                val osc2 = 0.5f + 0.5f * Math.sin(timeMs * 0.007 - i * 0.5).toFloat()
                val env = 0.55f + 0.45f * Math.sin(Math.PI * frac).toFloat()
                val hh = 2.5f + (h - 6f) * (0.25f + 0.75f * rand) * (0.45f + 0.55f * osc * osc2) * env
                hh.coerceIn(2.5f, h - 5f)
            } else 2.5f
            paint.color = if (frac <= progress) 0xFFFFFFFF.toInt() else 0x52E6E1E5.toInt()
            val x = i * (barW + gap)
            val top = (h - height) / 2f
            c.drawRoundRect(RectF(x, top, x + barW, top + height), barW / 2f, barW / 2f, paint)
        }
        return bmp
    }
}

object AvatarRenderer {
    private data class Preset(
        val bg: String, val hair: String, val eye: String, val ribbon: String,
        val jacket: String, val collar: String, val tear: Boolean, val eyepatch: Boolean,
        val highlight: String?
    )
    fun drawPreset(index: Int): Bitmap {
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cfg = when (index) {
            1 -> Preset("#15354D", "#1E698C", "#80CBC4", "#80CBC4", "#12324A", "#E6F7FF", true, false, "#E0A84B")
            2 -> Preset("#183B2E", "#F26B21", "#3B9EFF", "#FFB4AB", "#D92B2B", "#111015", false, true, "#FF8C2E")
            else -> Preset("#2B2930", "#111015", "#FF5449", "#FF897D", "#26232B", "#E6E1E5", false, false, null)
        }
        c.drawColor(Color.parseColor(cfg.bg))
        p.color = Color.parseColor(cfg.bg); p.alpha = 90
        c.drawCircle(128f, 128f, 96f, p); p.alpha = 255

        val hair = Path().apply {
            moveTo(34f, 130f); cubicTo(34f, 40f, 88f, 18f, 128f, 18f)
            cubicTo(168f, 18f, 222f, 40f, 222f, 130f)
            lineTo(234f, 256f); lineTo(22f, 256f); close()
        }
        p.color = Color.parseColor(cfg.hair); c.drawPath(hair, p)

        val jacket = Path().apply {
            moveTo(22f, 256f); cubicTo(60f, 180f, 96f, 174f, 128f, 174f)
            cubicTo(160f, 174f, 196f, 180f, 234f, 256f); close()
        }
        p.color = Color.parseColor(cfg.jacket); c.drawPath(jacket, p)

        val collar = Path().apply {
            moveTo(96f, 180f); lineTo(128f, 214f); lineTo(160f, 180f)
            lineTo(146f, 174f); lineTo(128f, 196f); lineTo(110f, 174f); close()
        }
        p.color = Color.parseColor(cfg.collar); c.drawPath(collar, p)

        val ribbon = Path().apply {
            moveTo(128f, 204f); lineTo(106f, 236f); lineTo(128f, 246f); lineTo(150f, 236f); close()
        }
        p.color = Color.parseColor(cfg.ribbon); c.drawPath(ribbon, p)

        p.color = Color.parseColor("#F5DAD2"); c.drawRect(118f, 158f, 138f, 182f, p)
        p.color = Color.parseColor("#FCE4DC"); c.drawOval(RectF(82f, 68f, 174f, 172f), p)

        val bangs = Path().apply {
            moveTo(82f, 112f); cubicTo(82f, 46f, 104f, 30f, 128f, 30f)
            cubicTo(152f, 30f, 174f, 46f, 174f, 112f)
            cubicTo(164f, 76f, 150f, 68f, 128f, 68f)
            cubicTo(106f, 68f, 92f, 76f, 82f, 112f); close()
        }
        p.color = Color.parseColor(cfg.hair); c.drawPath(bangs, p)
        c.drawRoundRect(RectF(78f, 96f, 94f, 172f), 8f, 8f, p)
        c.drawRoundRect(RectF(162f, 96f, 178f, 172f), 8f, 8f, p)

        if (!cfg.eyepatch) {
            val rb = Path().apply { moveTo(78f, 82f); lineTo(58f, 70f); lineTo(64f, 98f); close() }
            p.color = Color.parseColor(cfg.ribbon); c.drawPath(rb, p)
        }
        if (cfg.highlight != null) {
            p.color = Color.parseColor(cfg.highlight); p.alpha = 180
            val hl = Path().apply {
                moveTo(170f, 44f); cubicTo(200f, 54f, 216f, 82f, 220f, 112f)
                lineTo(196f, 104f); cubicTo(190f, 80f, 178f, 62f, 156f, 54f); close()
            }
            c.drawPath(hl, p); p.alpha = 255
        }

        fun eye(cx: Float, cy: Float) {
            p.color = Color.WHITE; c.drawOval(RectF(cx - 16f, cy - 12f, cx + 16f, cy + 12f), p)
            p.color = Color.parseColor(cfg.eye); c.drawOval(RectF(cx - 11f, cy - 10f, cx + 11f, cy + 10f), p)
            p.color = Color.parseColor("#0D2638"); c.drawCircle(cx, cy, 5.5f, p)
            p.color = Color.WHITE; c.drawCircle(cx - 4f, cy - 4f, 3f, p)
            p.color = Color.parseColor("#80CBC4"); c.drawCircle(cx + 4f, cy + 4f, 1.5f, p)
            if (cfg.tear) {
                p.color = Color.parseColor("#B3F0FF")
                val t = Path().apply {
                    moveTo(cx - 4f, cy + 10f)
                    cubicTo(cx - 8f, cy + 20f, cx - 2f, cy + 28f, cx + 2f, cy + 34f)
                    cubicTo(cx + 6f, cy + 28f, cx + 10f, cy + 20f, cx + 4f, cy + 10f); close()
                }
                c.drawPath(t, p)
            }
        }
        eye(108f, 122f); eye(148f, 122f)
        if (cfg.eyepatch) {
            p.color = Color.parseColor("#151515")
            c.drawRoundRect(RectF(88f, 104f, 130f, 136f), 8f, 8f, p)
            p.strokeWidth = 6f; p.style = Paint.Style.STROKE
            c.drawLine(90f, 108f, 64f, 86f, p); p.style = Paint.Style.FILL
        }
        p.color = Color.parseColor("#C96B6B")
        c.drawOval(RectF(122f, 146f, 134f, 152f), p)
        return bmp
    }
}

object ArtworkRenderer {
    private var cached: Bitmap? = null
    fun getDefault(ctx: Context): Bitmap {
        cached?.let { if (!it.isRecycled) return it }
        val w = 720; val h = 200
        val art = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(art)
        val bg = Paint().apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.parseColor("#102A43"), Color.parseColor("#1D4E6B"), Color.parseColor("#0D1B2A")),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(370f, 100f, 190f,
                Color.parseColor("#8C80CBC4"), Color.parseColor("#00102A43"), Shader.TileMode.CLAMP)
        }
        c.drawCircle(370f, 100f, 190f, glow)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.color = Color.parseColor("#1A5C7A")
        val hairBack = Path().apply {
            moveTo(160f, 200f)
            cubicTo(150f, 80f, 240f, 0f, 380f, -10f)
            cubicTo(520f, -10f, 620f, 60f, 660f, 160f)
            lineTo(680f, 200f); close()
        }
        c.drawPath(hairBack, p)
        p.color = Color.parseColor("#2D8FB3")
        val hairMid = Path().apply {
            moveTo(250f, 200f)
            cubicTo(240f, 120f, 290f, 30f, 390f, 20f)
            cubicTo(480f, 20f, 560f, 80f, 590f, 160f)
            lineTo(600f, 200f); close()
        }
        c.drawPath(hairMid, p)

        p.color = Color.parseColor("#E0A84B"); p.alpha = 220
        val hl = Path().apply {
            moveTo(480f, 20f)
            cubicTo(560f, 30f, 650f, 80f, 700f, 170f)
            lineTo(620f, 180f)
            cubicTo(590f, 110f, 540f, 70f, 470f, 64f)
            close()
        }
        c.drawPath(hl, p); p.alpha = 255

        c.save(); c.rotate(-10f, 390f, 100f)
        p.color = Color.parseColor("#FCE4DC")
        c.drawOval(RectF(290f, 20f, 490f, 190f), p)

        p.color = Color.parseColor("#1A5C7A")
        val bangs = Path().apply {
            moveTo(290f, 90f)
            cubicTo(300f, 30f, 350f, 10f, 395f, 12f)
            cubicTo(445f, 14f, 490f, 40f, 492f, 100f)
            cubicTo(470f, 60f, 430f, 48f, 390f, 48f)
            cubicTo(345f, 48f, 315f, 60f, 290f, 90f)
            close()
        }
        c.drawPath(bangs, p)
        p.color = Color.parseColor("#3BB0D6")
        val bangs2 = Path().apply {
            moveTo(300f, 90f)
            cubicTo(320f, 60f, 355f, 45f, 395f, 45f)
            cubicTo(430f, 45f, 460f, 60f, 482f, 90f)
            cubicTo(455f, 68f, 425f, 60f, 390f, 60f)
            cubicTo(350f, 60f, 325f, 70f, 300f, 90f)
            close()
        }
        c.drawPath(bangs2, p)

        fun eye(cx: Float, cy: Float) {
            p.color = Color.WHITE; c.drawOval(RectF(cx - 24f, cy - 18f, cx + 24f, cy + 18f), p)
            p.color = Color.parseColor("#194B6B"); c.drawOval(RectF(cx - 17f, cy - 15f, cx + 17f, cy + 15f), p)
            p.color = Color.parseColor("#0D2638"); c.drawCircle(cx, cy, 9f, p)
            p.color = Color.WHITE; c.drawCircle(cx - 6f, cy - 6f, 4.5f, p)
            p.color = Color.parseColor("#80CBC4"); c.drawCircle(cx + 6f, cy + 5f, 2.5f, p)
        }
        eye(348f, 100f); eye(440f, 90f)

        p.color = Color.parseColor("#B3F0FF"); p.alpha = 220
        val tear = Path().apply {
            moveTo(336f, 112f)
            cubicTo(330f, 130f, 338f, 150f, 346f, 164f)
            cubicTo(354f, 150f, 360f, 130f, 354f, 112f)
            close()
        }
        c.drawPath(tear, p); p.alpha = 255

        p.color = Color.parseColor("#C96B6B")
        c.drawOval(RectF(378f, 146f, 402f, 154f), p)
        c.restore()

        p.color = Color.parseColor("#F5DAD2"); p.alpha = 235
        val hand = Path().apply {
            moveTo(250f, 200f)
            cubicTo(260f, 160f, 320f, 145f, 370f, 155f)
            cubicTo(390f, 160f, 395f, 180f, 375f, 190f)
            lineTo(340f, 200f); close()
        }
        c.drawPath(hand, p); p.alpha = 255
        p.color = Color.parseColor("#40FFB4AB")
        c.drawCircle(160f, 60f, 28f, p)
        c.drawCircle(620f, 160f, 36f, p)
        val out = BitmapUtils.centerCrop(art, 800, 320)
        cached = out
        return out
    }
}

object AvatarManager {
    private const val FILE = "avatar.png"
    private var cached: Bitmap? = null

    fun getAvatarBitmap(ctx: Context): Bitmap {
        cached?.let { if (!it.isRecycled) return it }
        val f = File(ctx.filesDir, FILE)
        val bmp = if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.let { BitmapUtils.centerCrop(it, 512, 512) } else null
        val out = bmp ?: AvatarRenderer.drawPreset(0)
        cached = out
        return out
    }

    fun savePreset(ctx: Context, idx: Int) { save(ctx, AvatarRenderer.drawPreset(idx)) }

    fun saveFromUri(ctx: Context, uri: Uri): Boolean {
        val src = decodeSampledUri(ctx, uri) ?: return false
        save(ctx, src); return true
    }

    fun saveFromUrl(ctx: Context, url: String): Boolean {
        val tmp = File(ctx.cacheDir, "avatar_dl.png")
        return try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000; conn.readTimeout = 10000
            conn.setRequestProperty("User-Agent", "AnimeWidget/1.0")
            conn.inputStream.use { inp -> tmp.outputStream().use { out -> inp.copyTo(out) } }
            val src = decodeSampledFile(tmp) ?: return false
            save(ctx, src); true
        } catch (_: Exception) { false } finally { tmp.delete() }
    }

    private fun save(ctx: Context, src: Bitmap) {
        val sq = BitmapUtils.centerCrop(src, 512, 512)
        FileOutputStream(File(ctx.filesDir, FILE)).use { sq.compress(Bitmap.CompressFormat.PNG, 100, it) }
        cached = sq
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
