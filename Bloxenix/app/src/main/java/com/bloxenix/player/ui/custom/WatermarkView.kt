package com.bloxenix.player.ui.custom

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

class WatermarkView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val textUnit = "BLOXENIX BETA    "
    private var currentScroll = 0f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        // 1% opacity: alpha = 255 * 0.01 = ~3 out of 255
        alpha = (255 * 0.01f).roundToInt().coerceIn(2, 255)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.LEFT
    }

    private var animator: ValueAnimator? = null

    init {
        isClickable = false
        isFocusable = false
        isFocusableInTouchMode = false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startAnimation()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopAnimation()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) {
            startAnimation()
        } else {
            stopAnimation()
        }
    }

    private fun startAnimation() {
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                currentScroll += 1.2f
                invalidate()
            }
            start()
        }
    }

    private fun stopAnimation() {
        animator?.cancel()
        animator = null
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean {
        // Pass all touch events through to underlying views
        return false
    }

    override fun dispatchTouchEvent(event: MotionEvent?): Boolean {
        return false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val adminPrefs = context.getSharedPreferences("bloxenix_admin_prefs", Context.MODE_PRIVATE)
        val isEnabled = adminPrefs.getBoolean("wm_enabled", true)
        if (!isEnabled) return

        val customText = adminPrefs.getString("wm_text", "BLOXENIX BETA")?.ifEmpty { "BLOXENIX BETA" } ?: "BLOXENIX BETA"
        val activeTextUnit = "$customText    "

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Calculate diagonal length and angle from top-left (0,0) to bottom-right (w,h)
        val diagonalLength = hypot(w.toDouble(), h.toDouble()).toFloat()
        val angleRad = atan2(h.toDouble(), w.toDouble())
        val angleDeg = Math.toDegrees(angleRad).toFloat()

        // Calculate text size so a single text string is large
        paint.textSize = 100f
        val singleTextWidth = paint.measureText(customText)
        if (singleTextWidth > 0f) {
            val desiredTextSize = 100f * (diagonalLength * 0.65f / singleTextWidth)
            paint.textSize = desiredTextSize
        }

        val unitWidth = paint.measureText(activeTextUnit)
        if (unitWidth <= 0f) return

        val fontMetrics = paint.fontMetrics
        val textHeightOffset = (fontMetrics.bottom + fontMetrics.top) / 2f
        val lineSpacing = (fontMetrics.bottom - fontMetrics.top) * 2.2f

        val offset = currentScroll % unitWidth

        canvas.save()
        // Translate to center of screen
        canvas.translate(w / 2f, h / 2f)
        // Rotate along diagonal
        canvas.rotate(angleDeg)

        // Draw 3 parallel lines of text repeating across the diagonal
        var startX = -diagonalLength - unitWidth * 2f + offset
        val endX = diagonalLength + unitWidth * 2f

        while (startX < endX) {
            // Center line
            canvas.drawText(activeTextUnit, startX, -textHeightOffset, paint)
            // Top/Left parallel line (equal distance)
            canvas.drawText(activeTextUnit, startX, -lineSpacing - textHeightOffset, paint)
            // Bottom/Right parallel line (equal distance)
            canvas.drawText(activeTextUnit, startX, lineSpacing - textHeightOffset, paint)

            startX += unitWidth
        }

        canvas.restore()
    }
}
