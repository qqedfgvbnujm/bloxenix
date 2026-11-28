package com.bloxenix.player.ui.custom

import android.content.Context
import android.graphics.Color
import android.os.CountDownTimer
import android.util.AttributeSet
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.bloxenix.player.R
import com.bloxenix.player.util.HapticUtils

class HoldToDeleteButtonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val progressView = View(context)
    private val textView = TextView(context)

    private var initialTimerSeconds: Int = 5
    private var holdDurationMs: Long = 5000L
    private var drainDurationMs: Long = 1000L

    private var normalText: String = "Delete"
    private var holdText: String = "Hold to Delete (5s)"
    private var completedText: String = "Deleting..."

    private var onConfirmListener: (() -> Unit)? = null

    private var timerRemaining: Int = 5
    private var isTimerActive: Boolean = true
    private var isPressedState: Boolean = false
    private var isCompleted: Boolean = false
    private var progress: Float = 0f // 0f to 1f

    private var countDownTimer: CountDownTimer? = null
    private var lastFrameTimeNanos: Long = 0

    private val choreographer = Choreographer.getInstance()
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (isCompleted) return

            if (lastFrameTimeNanos > 0) {
                val deltaMs = (frameTimeNanos - lastFrameTimeNanos) / 1_000_000f

                if (isPressedState && !isTimerActive) {
                    progress += deltaMs / holdDurationMs.toFloat()
                    if (progress >= 1f) {
                        progress = 1f
                        isCompleted = true
                        updateProgressUI()
                        textView.text = completedText
                        HapticUtils.vibrate(this@HoldToDeleteButtonView)
                        onConfirmListener?.invoke()
                        return
                    }
                } else if (!isPressedState && progress > 0f) {
                    progress -= deltaMs / drainDurationMs.toFloat()
                    if (progress < 0f) progress = 0f
                }
                updateProgressUI()
            }

            lastFrameTimeNanos = frameTimeNanos

            if (!isCompleted && (isPressedState || progress > 0f)) {
                choreographer.postFrameCallback(this)
            } else {
                lastFrameTimeNanos = 0
            }
        }
    }

    init {
        val radiusPx = (8 * context.resources.displayMetrics.density).toInt()
        val shape = android.graphics.drawable.GradientDrawable().apply {
            setColor(ContextCompat.getColor(context, R.color.bloxenix_red))
            alpha = 76 // ~30%
            cornerRadius = radiusPx.toFloat()
        }
        background = shape

        val progressShape = android.graphics.drawable.GradientDrawable().apply {
            setColor(ContextCompat.getColor(context, R.color.bloxenix_red))
            cornerRadius = radiusPx.toFloat()
        }
        progressView.background = progressShape
        val progressParams = LayoutParams(0, LayoutParams.MATCH_PARENT)
        addView(progressView, progressParams)

        textView.apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        val textParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        addView(textView, textParams)

        minimumHeight = (48 * context.resources.displayMetrics.density).toInt()
    }

    fun setup(
        initialTimerSeconds: Int = 5,
        holdDurationMs: Long = 5000L,
        drainDurationMs: Long = 1000L,
        normalText: String = "Delete",
        holdText: String = "Hold to Delete (5s)",
        completedText: String = "Deleting...",
        onConfirm: () -> Unit
    ) {
        this.initialTimerSeconds = initialTimerSeconds
        this.holdDurationMs = holdDurationMs
        this.drainDurationMs = drainDurationMs
        this.normalText = normalText
        this.holdText = holdText
        this.completedText = completedText
        this.onConfirmListener = onConfirm

        startTimer()
    }

    private fun startTimer() {
        countDownTimer?.cancel()
        timerRemaining = initialTimerSeconds
        if (initialTimerSeconds <= 0) {
            isTimerActive = false
            textView.text = holdText
            return
        }

        isTimerActive = true
        textView.text = "$normalText (${timerRemaining}s)"
        countDownTimer = object : CountDownTimer((initialTimerSeconds * 1000).toLong(), 1000) {
            override fun onTick(millisUntilFinished: Long) {
                timerRemaining = (millisUntilFinished / 1000).toInt() + 1
                textView.text = "$normalText (${timerRemaining}s)"
            }

            override fun onFinish() {
                isTimerActive = false
                timerRemaining = 0
                textView.text = holdText
            }
        }.start()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isTimerActive || isCompleted) return false

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                isPressedState = true
                startLoopIfNeeded()
                return true
            }
            MotionEvent.ACTION_UP -> {
                performClick()
                isPressedState = false
                startLoopIfNeeded()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isPressedState = false
                startLoopIfNeeded()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun startLoopIfNeeded() {
        if (lastFrameTimeNanos == 0L) {
            lastFrameTimeNanos = 0L
            choreographer.postFrameCallback(frameCallback)
        }
    }

    private fun updateProgressUI() {
        val totalWidth = width
        val progressWidth = (totalWidth * progress).toInt()
        val params = progressView.layoutParams
        params.width = progressWidth
        progressView.layoutParams = params
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        countDownTimer?.cancel()
        choreographer.removeFrameCallback(frameCallback)
    }
}
