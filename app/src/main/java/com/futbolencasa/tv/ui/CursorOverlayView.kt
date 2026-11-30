package com.futbolencasa.tv.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View

class CursorOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6111827")
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        strokeJoin = Paint.Join.ROUND
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#16A34A")
        style = Paint.Style.FILL
    }

    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#AA16A34A")
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
    }

    private val arrowPath = Path()
    private val hideClickRunnable = Runnable {
        isClickFeedbackVisible = false
        invalidate()
    }

    private var cursorX: Float = 0f
    private var cursorY: Float = 0f
    private var isClickFeedbackVisible: Boolean = false

    var onSizeChangedCallback: ((Int, Int) -> Unit)? = null

    init {
        isFocusable = false
        isClickable = false
        setBackgroundColor(Color.TRANSPARENT)
    }

    fun setCursorPosition(x: Float, y: Float) {
        cursorX = x
        cursorY = y
        invalidate()
    }

    fun showClickFeedback() {
        removeCallbacks(hideClickRunnable)
        isClickFeedbackVisible = true
        invalidate()
        postDelayed(hideClickRunnable, CLICK_FEEDBACK_DURATION_MS)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        onSizeChangedCallback?.invoke(w, h)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(hideClickRunnable)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (isClickFeedbackVisible) {
            canvas.drawCircle(cursorX, cursorY, 18f * density, ripplePaint)
        }

        val scale = density
        arrowPath.reset()
        arrowPath.moveTo(cursorX, cursorY)
        arrowPath.lineTo(cursorX, cursorY + 26f * scale)
        arrowPath.lineTo(cursorX + 6.5f * scale, cursorY + 20f * scale)
        arrowPath.lineTo(cursorX + 12f * scale, cursorY + 30f * scale)
        arrowPath.lineTo(cursorX + 16f * scale, cursorY + 28f * scale)
        arrowPath.lineTo(cursorX + 10.5f * scale, cursorY + 18f * scale)
        arrowPath.lineTo(cursorX + 19f * scale, cursorY + 18f * scale)
        arrowPath.close()

        canvas.drawPath(arrowPath, borderPaint)
        canvas.drawPath(arrowPath, fillPaint)
        canvas.drawCircle(cursorX + 6.5f * scale, cursorY + 14.5f * scale, 3f * scale, dotPaint)
    }

    companion object {
        private const val CLICK_FEEDBACK_DURATION_MS = 180L
    }
}
