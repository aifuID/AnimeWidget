package com.aifu.animewidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.roundToInt

class CropTouchView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface Listener {
        fun onTransformChanged(cx: Int, cy: Int, zoom: Int)
        fun onTransformFinished(cx: Int, cy: Int, zoom: Int)
    }

    var listener: Listener? = null
    private var aspectRatio: Float = 2.5f

    private var src: Bitmap? = null
    private var cx = 0.5f
    private var cy = 0.5f
    private var zoomPercent = 100f
    private var activeTouch = false

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#80FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#40FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    fun setAspectRatio(ratio: Float) {
        aspectRatio = ratio.coerceIn(0.40f, 4f)
        requestLayout()
        invalidate()
    }

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val bmp = src ?: return false
            zoomPercent = (zoomPercent * detector.scaleFactor).coerceIn(100f, 450f)
            clampCenter(bmp)
            invalidate()
            notifyChanged()
            return true
        }
        override fun onScaleEnd(detector: ScaleGestureDetector) {
            notifyFinished()
        }
    })

    private var lastX = 0f
    private var lastY = 0f

    fun setBitmap(bmp: Bitmap?, xPercent: Int, yPercent: Int, zoom: Int) {
        src = bmp
        cx = (xPercent / 100f).coerceIn(0f, 1f)
        cy = (yPercent / 100f).coerceIn(0f, 1f)
        zoomPercent = zoom.coerceIn(100, 450).toFloat()
        bmp?.let { clampCenter(it) }
        invalidate()
    }

    fun getTransform(): Triple<Int, Int, Int> =
        Triple((cx * 100f).roundToInt(), (cy * 100f).roundToInt(), zoomPercent.roundToInt())

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = (w / aspectRatio).toInt().coerceAtLeast(1)
        setMeasuredDimension(w, h)
    }

    private fun cropRect(bmp: Bitmap): Rect {
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()
        val ratio = aspectRatio
        val z = (zoomPercent / 100f).coerceIn(1f, 4.5f)
        var cropW: Float
        var cropH: Float
        if (w / h > ratio) {
            cropH = h / z
            cropW = cropH * ratio
            if (cropW > w) { cropW = w; cropH = cropW / ratio }
        } else {
            cropW = w / z
            cropH = cropW / ratio
            if (cropH > h) { cropH = h; cropW = cropH * ratio }
        }
        val halfW = cropW / 2f
        val halfH = cropH / 2f
        val minCx = if (w > cropW) halfW / w else 0.5f
        val maxCx = if (w > cropW) 1f - halfW / w else 0.5f
        val minCy = if (h > cropH) halfH / h else 0.5f
        val maxCy = if (h > cropH) 1f - halfH / h else 0.5f
        cx = cx.coerceIn(minCx, maxCx)
        cy = cy.coerceIn(minCy, maxCy)
        val left = (cx * w - halfW).coerceIn(0f, w - cropW)
        val top = (cy * h - halfH).coerceIn(0f, h - cropH)
        val l = left.toInt().coerceIn(0, maxOf(0, bmp.width - 1))
        val t = top.toInt().coerceIn(0, maxOf(0, bmp.height - 1))
        val r = (left + cropW).toInt().coerceIn(l + 1, bmp.width)
        val b = (top + cropH).toInt().coerceIn(t + 1, bmp.height)
        return Rect(l, t, r, b)
    }

    private fun clampCenter(bmp: Bitmap) {
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()
        val ratio = aspectRatio
        val z = (zoomPercent / 100f).coerceIn(1f, 4.5f)
        var cropW: Float
        var cropH: Float
        if (w / h > ratio) {
            cropH = h / z
            cropW = cropH * ratio
            if (cropW > w) { cropW = w; cropH = cropW / ratio }
        } else {
            cropW = w / z
            cropH = cropW / ratio
            if (cropH > h) { cropH = h; cropW = cropH * ratio }
        }
        val halfW = cropW / 2f
        val halfH = cropH / 2f
        val minCx = if (w > cropW) halfW / w else 0.5f
        val maxCx = if (w > cropW) 1f - halfW / w else 0.5f
        val minCy = if (h > cropH) halfH / h else 0.5f
        val maxCy = if (h > cropH) 1f - halfH / h else 0.5f
        cx = cx.coerceIn(minCx, maxCx)
        cy = cy.coerceIn(minCy, maxCy)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bmp = src
        if (bmp == null) {
            canvas.drawColor(Color.parseColor("#1D1B20"))
            return
        }
        val crop = cropRect(bmp)
        val dst = Rect(0, 0, width, height)
        canvas.drawBitmap(bmp, crop, dst, paint)

        if (activeTouch) {
            val stepX = width / 3f
            val stepY = height / 3f
            canvas.drawLine(stepX, 0f, stepX, height.toFloat(), gridPaint)
            canvas.drawLine(stepX * 2, 0f, stepX * 2, height.toFloat(), gridPaint)
            canvas.drawLine(0f, stepY, width.toFloat(), stepY, gridPaint)
            canvas.drawLine(0f, stepY * 2, width.toFloat(), stepY * 2, gridPaint)
        }
        canvas.drawRect(1.5f, 1.5f, width - 1.5f, height - 1.5f, borderPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val bmp = src ?: return false
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x; lastY = event.y
                activeTouch = true; invalidate()
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                activeTouch = true; invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && event.pointerCount == 1) {
                    val dxView = event.x - lastX
                    val dyView = event.y - lastY
                    val crop = cropRect(bmp)
                    val cropW = crop.width().coerceAtLeast(1)
                    val cropH = crop.height().coerceAtLeast(1)
                    val dxSrc = -dxView * (cropW / width.toFloat())
                    val dySrc = -dyView * (cropH / height.toFloat())
                    cx += dxSrc / bmp.width
                    cy += dySrc / bmp.height
                    clampCenter(bmp)
                    lastX = event.x; lastY = event.y
                    invalidate(); notifyChanged()
                } else {
                    lastX = event.x; lastY = event.y
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_UP -> {
                if (event.pointerCount <= 1) {
                    activeTouch = false
                    invalidate(); notifyFinished()
                }
            }
        }
        return true
    }

    private fun notifyChanged() {
        val (x, y, z) = getTransform()
        listener?.onTransformChanged(x, y, z)
    }
    private fun notifyFinished() {
        val (x, y, z) = getTransform()
        listener?.onTransformFinished(x, y, z)
    }

    fun saveCurrentTransform() {
        // Implementasi simpan matrix/zoom ke SharedPreferences
        // ... (logika ini sudah ada di AvatarProfileStore)
    }

    fun applySavedTransform() {
        // Implementasi muat matrix/zoom dari SharedPreferences
        // ...
    }
}
