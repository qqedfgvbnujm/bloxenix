package com.bloxenix.player.ui.gameplay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

class JoystickView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    var onMoveListener: ((x: Float, z: Float) -> Unit)? = null

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(100, 180, 180, 180) }
    private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 255, 255, 255) }

    private var centerX = 0f
    private var centerY = 0f
    private var knobX = 0f
    private var knobY = 0f
    private var maxRadius = 120f
    private var active = false

    init {
        visibility = INVISIBLE
    }

    override fun onDraw(canvas: Canvas) {
        if (!active) return
        canvas.drawCircle(centerX, centerY, maxRadius, basePaint)
        canvas.drawCircle(knobX, knobY, maxRadius * 0.45f, knobPaint)
    }

    fun handleZoneTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                active = true
                visibility = VISIBLE
                centerX = event.x.coerceIn(maxRadius, width.toFloat() - maxRadius)
                centerY = event.y.coerceIn(maxRadius, height.toFloat() - maxRadius)
                knobX = centerX
                knobY = centerY
                invalidate()
                onMoveListener?.invoke(0f, 0f)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!active) return true
                var dx = event.x - centerX
                var dy = event.y - centerY
                val dist = hypot(dx, dy)
                if (dist > maxRadius) {
                    dx = dx / dist * maxRadius
                    dy = dy / dist * maxRadius
                }
                knobX = centerX + dx
                knobY = centerY + dy
                invalidate()
                onMoveListener?.invoke(dx / maxRadius, -dy / maxRadius)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                active = false
                visibility = INVISIBLE
                knobX = centerX
                knobY = centerY
                invalidate()
                onMoveListener?.invoke(0f, 0f)
            }
        }
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return handleZoneTouchEvent(event)
    }
}
