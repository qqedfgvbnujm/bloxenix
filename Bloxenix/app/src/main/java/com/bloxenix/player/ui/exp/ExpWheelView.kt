package com.bloxenix.player.ui.exp

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class PrizeOption(val label: String, val sweepAngle: Float) {
    EXP_100("100 Exp", 45.0f),
    BLOXYS_25("25 Bloxys", 22.5f),
    SUBSCRIPTION_1M("1 Month of X+", 11.25f)
}

class ExpWheelView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val sectorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeWidth = 5f
        style = Paint.Style.STROKE
    }

    private var currentComboIndex = Random.nextInt(1440)
    private var yellowSectorStartAngle = (currentComboIndex * 0.25f) % 360f
    var currentPrizeOption: PrizeOption = PrizeOption.EXP_100
        private set
    private var winningSectorColor = Color.parseColor("#FFD700") // Fixed yellow by default
    private var currentPointerAngle = Random.nextFloat() * 360f
    private var isSpinning = false

    fun setPrizeOption(option: PrizeOption) {
        currentPrizeOption = option
        resetWheel()
    }

    fun resetWheel() {
        winningSectorColor = Color.parseColor("#FFD700") // Reset to fixed yellow
        currentComboIndex = Random.nextInt(1440)
        yellowSectorStartAngle = (currentComboIndex * 0.25f) % 360f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = (width.coerceAtMost(height) / 2f) - 20f
        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

        val sweep = currentPrizeOption.sweepAngle

        // Dark background circle
        sectorPaint.color = Color.parseColor("#2A2A2A")
        canvas.drawArc(rect, yellowSectorStartAngle + sweep, 360f - sweep, true, sectorPaint)

        // Winning sector (Yellow -> Green if won, Red if lost)
        sectorPaint.color = winningSectorColor
        canvas.drawArc(rect, yellowSectorStartAngle, sweep, true, sectorPaint)

        // Pointer line / arrow
        val rad = (currentPointerAngle * PI / 180f).toFloat()
        val px = cx + cos(rad) * (radius * 0.95f)
        val py = cy + sin(rad) * (radius * 0.95f)
        canvas.drawLine(cx, cy, px, py, linePaint)
        canvas.drawCircle(cx, cy, 12f, sectorPaint.apply { color = Color.WHITE })
    }

    fun spinWheel(durationMs: Long = 5500L, onFinish: (Boolean) -> Unit) {
        if (isSpinning) return
        isSpinning = true

        // Pick 1 of 1440 distinct combinations
        val comboIndex = Random.nextInt(1440)
        currentComboIndex = comboIndex

        // Sector start position from discrete 1440 steps (0.25 degrees step)
        yellowSectorStartAngle = (comboIndex * 0.25f) % 360f

        // Target pointer angle from discrete 1440 combinations
        val randomTargetAngle = ((comboIndex * 7 + 101) % 1440) * 0.25f

        winningSectorColor = Color.parseColor("#FFD700")

        val startAngle = currentPointerAngle
        val extraRotations = 360f * (10 + Random.nextInt(5))
        val delta = ((randomTargetAngle - (startAngle % 360f)) + 360f) % 360f
        val totalRotation = extraRotations + delta

        val animator = ValueAnimator.ofFloat(startAngle, startAngle + totalRotation).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator(2.5f)
            addUpdateListener { anim ->
                currentPointerAngle = (anim.animatedValue as Float) % 360f
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    isSpinning = false
                    val finalAngle = (currentPointerAngle % 360f + 360f) % 360f
                    val won = isAngleInSector(finalAngle, yellowSectorStartAngle, currentPrizeOption.sweepAngle)

                    winningSectorColor = if (won) Color.parseColor("#4CAF50") else Color.parseColor("#FF5252")
                    invalidate()

                    onFinish(won)
                }
            })
        }
        animator.start()
    }

    private fun isAngleInSector(angle: Float, start: Float, sweep: Float): Boolean {
        val normAngle = (angle % 360f + 360f) % 360f
        val normStart = (start % 360f + 360f) % 360f
        val normEnd = (normStart + sweep) % 360f
        return if (normStart <= normEnd) {
            normAngle in normStart..normEnd
        } else {
            normAngle >= normStart || normAngle <= normEnd
        }
    }
}
