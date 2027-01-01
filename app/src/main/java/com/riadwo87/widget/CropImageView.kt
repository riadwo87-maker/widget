package com.riadwo87.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.sqrt

class CropImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val imageMatrix = Matrix()
    private val frameRect = RectF()
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val overlayPaint = Paint().apply { color = Color.argb(160, 0, 0, 0) }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private var source: Bitmap? = null
    private var initialized = false
    private var minScale = 1f
    private var maxScale = 5f
    private var lastX = 0f
    private var lastY = 0f
    private var lastDistance = 0f
    private var lastMidX = 0f
    private var lastMidY = 0f

    fun setImageBitmap(bitmap: Bitmap) {
        source = bitmap
        initialize()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        initialize()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val source = source ?: return
        if (!initialized) return
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmap(source, imageMatrix, bitmapPaint)
        canvas.drawRect(0f, 0f, width.toFloat(), frameRect.top, overlayPaint)
        canvas.drawRect(0f, frameRect.bottom, width.toFloat(), height.toFloat(), overlayPaint)
        canvas.drawRect(0f, frameRect.top, frameRect.left, frameRect.bottom, overlayPaint)
        canvas.drawRect(frameRect.right, frameRect.top, width.toFloat(), frameRect.bottom, overlayPaint)
        canvas.drawRect(frameRect, borderPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (source == null) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount >= 2) {
                    lastDistance = distance(event)
                    lastMidX = (event.getX(0) + event.getX(1)) / 2f
                    lastMidY = (event.getY(0) + event.getY(1)) / 2f
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount == 1) {
                    imageMatrix.postTranslate(event.x - lastX, event.y - lastY)
                    lastX = event.x
                    lastY = event.y
                } else if (event.pointerCount >= 2) {
                    val newDistance = distance(event)
                    val midX = (event.getX(0) + event.getX(1)) / 2f
                    val midY = (event.getY(0) + event.getY(1)) / 2f
                    if (lastDistance > 0f && newDistance > 0f) {
                        val scaleFactor = newDistance / lastDistance
                        imageMatrix.postScale(scaleFactor, scaleFactor, midX, midY)
                    }
                    imageMatrix.postTranslate(midX - lastMidX, midY - lastMidY)
                    lastDistance = newDistance
                    lastMidX = midX
                    lastMidY = midY
                }
                clampMatrix()
                invalidate()
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.pointerCount == 2) {
                    val remainingIndex = if (event.actionIndex == 0) 1 else 0
                    lastX = event.getX(remainingIndex)
                    lastY = event.getY(remainingIndex)
                }
                lastDistance = 0f
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                lastDistance = 0f
            }
        }
        return true
    }

    fun getCroppedBitmap(): Bitmap? {
        val source = source ?: return null
        if (!initialized) return null
        val output = Bitmap.createBitmap(OUTPUT_SIZE, OUTPUT_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val scale = OUTPUT_SIZE / frameRect.width()
        canvas.save()
        canvas.scale(scale, scale)
        canvas.translate(-frameRect.left, -frameRect.top)
        canvas.drawBitmap(source, imageMatrix, paint)
        canvas.restore()
        return output
    }

    private fun initialize() {
        val source = source ?: return
        if (width <= 0 || height <= 0) return
        val size = minOf(width, height) * 0.9f
        val left = (width - size) / 2f
        val top = (height - size) / 2f
        frameRect.set(left, top, left + size, top + size)
        val scale = max(frameRect.width() / source.width, frameRect.height() / source.height)
        minScale = scale
        maxScale = scale * 5f
        imageMatrix.reset()
        imageMatrix.postScale(scale, scale)
        imageMatrix.postTranslate(
            frameRect.centerX() - source.width * scale / 2f,
            frameRect.centerY() - source.height * scale / 2f
        )
        initialized = true
    }

    private fun clampMatrix() {
        val source = source ?: return
        val values = FloatArray(9)
        imageMatrix.getValues(values)
        val scale = values[Matrix.MSCALE_X]
        when {
            scale < minScale -> {
                val factor = minScale / scale
                imageMatrix.postScale(factor, factor, frameRect.centerX(), frameRect.centerY())
            }
            scale > maxScale -> {
                val factor = maxScale / scale
                imageMatrix.postScale(factor, factor, frameRect.centerX(), frameRect.centerY())
            }
        }
        val mapped = RectF(0f, 0f, source.width.toFloat(), source.height.toFloat())
        imageMatrix.mapRect(mapped)
        val dx = when {
            mapped.left > frameRect.left -> frameRect.left - mapped.left
            mapped.right < frameRect.right -> frameRect.right - mapped.right
            else -> 0f
        }
        val dy = when {
            mapped.top > frameRect.top -> frameRect.top - mapped.top
            mapped.bottom < frameRect.bottom -> frameRect.bottom - mapped.bottom
            else -> 0f
        }
        imageMatrix.postTranslate(dx, dy)
    }

    private fun distance(event: MotionEvent): Float {
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return sqrt(dx * dx + dy * dy)
    }

    private companion object {
        const val OUTPUT_SIZE = 256
    }
}
