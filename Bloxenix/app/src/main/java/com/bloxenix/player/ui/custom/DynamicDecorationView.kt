package com.bloxenix.player.ui.custom

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.bloxenix.player.util.SessionTracker
import com.bloxenix.player.util.ThemeManager
import java.util.Random
import kotlin.math.*

class DynamicDecorationView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2.5f
    }
    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    
    private val random = Random()
    private val elements = mutableListOf<DecorationElement>()
    private val maxElements = 160
    
    private var lastUpdate = System.currentTimeMillis()
    private var elapsedTime = 0f
    private var isAnimationPaused = false

    init {
        isClickable = true
        isFocusable = true
        for (i in 0 until maxElements) {
            elements.add(DecorationElement(
                random.nextFloat(), random.nextFloat(), 
                random.nextFloat() * 2f - 1f, random.nextFloat() * 2f - 1f,
                random.nextInt(11), // 11 visual types
                random.nextInt(7),  // 7 movement modes
                i.toFloat() / maxElements
            ))
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        if (event.action == android.view.MotionEvent.ACTION_DOWN) {
            performClick()
        }
        return super.onTouchEvent(event)
    }

    fun pauseAnimation() {
        isAnimationPaused = true
    }

    fun resumeAnimation() {
        isAnimationPaused = false
        lastUpdate = System.currentTimeMillis()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (isAnimationPaused) return

        val intensity = SessionTracker.getIntensity()
        val now = System.currentTimeMillis()
        val dt = ((now - lastUpdate) / 1000f).coerceIn(0.001f, 0.1f)
        lastUpdate = now
        elapsedTime += dt

        // 15 minutes = 900 seconds
        val targetDuration = 15 * 60f
        val progress = (elapsedTime / targetDuration).coerceIn(0f, 1f)

        // Speed factor: very slow at start (0.1f), reaches 1.0f at 15 minutes, stops accelerating after 15 mins.
        val speedFactor = 0.1f + 0.9f * progress
        val effectiveDt = dt * speedFactor

        // Active objects count: starts with few (15), grows to maxElements (160) at 15 minutes, caps after 15 mins.
        val activeCount = (15 + (maxElements - 15) * progress).toInt().coerceIn(15, maxElements)

        val brandColor = ThemeManager.getCachedAccentColor(context)
        val useGradient = ThemeManager.isGradientEnabled(context)
        val w = width.toFloat().coerceAtLeast(1f)
        val h = height.toFloat().coerceAtLeast(1f)
        
        for (i in 0 until activeCount) {
            val el = elements[i]
            el.update(effectiveDt, elapsedTime)
            
            val elementLife = (intensity - el.threshold * 0.8f) / 0.2f
            if (elementLife <= 0) continue
            val globalAlphaMult = elementLife.coerceIn(0f, 1f)
            
            val x = el.x * width
            val y = el.y * height
            
            val dynamicScale = el.getCurrentScale(elapsedTime)
            val dynamicAlpha = el.getCurrentAlpha(elapsedTime)

            val elementColor = if (useGradient) {
                ThemeManager.getGradientColorAtLocation(context, x, y, w, h)
            } else {
                brandColor
            }
            
            when (el.type) {
                0 -> { // Pulsing Glow
                    val pulse = 1f + sin(elapsedTime * 2.5f + el.phase).toFloat() * 0.25f
                    val radius = (150f + el.size * 300f) * intensity * pulse * dynamicScale
                    val alpha = (40 + (dynamicAlpha * 100 * intensity)).toInt().coerceIn(0, 255)
                    
                    val gradient = RadialGradient(
                        x, y, radius.coerceAtLeast(1f),
                        elementColor and 0x00FFFFFF or ((alpha * globalAlphaMult).toInt() shl 24),
                        0x00000000,
                        Shader.TileMode.CLAMP
                    )
                    glowPaint.shader = gradient
                    canvas.drawCircle(x, y, radius, glowPaint)
                }
                1 -> { // Line
                    val alpha = (25 + (dynamicAlpha * 60 * intensity)).toInt().coerceIn(0, 255)
                    linePaint.color = if (el.size > 0.5f) Color.WHITE else elementColor
                    linePaint.alpha = (alpha * globalAlphaMult).toInt()
                    linePaint.style = Paint.Style.STROKE
                    
                    val len = (80f + el.size * 220f) * dynamicScale
                    val dx = cos(el.angle.toDouble()).toFloat() * len
                    val dy = sin(el.angle.toDouble()).toFloat() * len
                    canvas.drawLine(x - dx, y - dy, x + dx, y + dy, linePaint)
                }
                2 -> { // Triangle
                    val alpha = (20 + (dynamicAlpha * 50 * intensity)).toInt().coerceIn(0, 255)
                    shapePaint.color = elementColor
                    shapePaint.alpha = (alpha * globalAlphaMult).toInt()
                    shapePaint.style = Paint.Style.FILL
                    
                    val size = (25f + el.size * 50f) * intensity * dynamicScale
                    drawPolygon(canvas, x, y, size, 3, el.angle, shapePaint)
                }
                3 -> { // Particle
                    val alpha = (40 + (dynamicAlpha * 80 * intensity)).toInt().coerceIn(0, 255)
                    shapePaint.color = if (el.size > 0.5f) Color.WHITE else elementColor
                    shapePaint.alpha = (alpha * globalAlphaMult).toInt()
                    shapePaint.style = Paint.Style.FILL
                    val size = (3f + el.size * 6f) * intensity * dynamicScale
                    canvas.drawCircle(x, y, size, shapePaint)
                }
                4 -> { // Cross
                    val alpha = (30 + (dynamicAlpha * 40 * intensity)).toInt().coerceIn(0, 255)
                    linePaint.color = elementColor
                    linePaint.alpha = (alpha * globalAlphaMult).toInt()
                    linePaint.style = Paint.Style.STROKE
                    val size = (15f + el.size * 30f) * intensity * dynamicScale
                    
                    val matrix = Matrix()
                    matrix.postRotate(el.angle * 57.3f, x, y)
                    canvas.save()
                    canvas.concat(matrix)
                    canvas.drawLine(x - size, y, x + size, y, linePaint)
                    canvas.drawLine(x, y - size, x, y + size, linePaint)
                    canvas.restore()
                }
                5 -> { // Ring or Square
                    val alpha = (20 + (dynamicAlpha * 40 * intensity)).toInt().coerceIn(0, 255)
                    linePaint.color = if (el.size > 0.5) Color.WHITE else elementColor
                    linePaint.alpha = (alpha * globalAlphaMult).toInt()
                    linePaint.style = Paint.Style.STROKE
                    val size = (20f + el.size * 40f) * intensity * dynamicScale
                    
                    if (el.size > 0.5f) {
                        canvas.drawCircle(x, y, size, linePaint)
                    } else {
                        canvas.save()
                        canvas.rotate(el.angle * 57.3f, x, y)
                        canvas.drawRect(x - size, y - size, x + size, y + size, linePaint)
                        canvas.restore()
                    }
                }
                6 -> { // Letter X shape
                    val alpha = (35 + (dynamicAlpha * 70 * intensity)).toInt().coerceIn(0, 255)
                    linePaint.color = if (el.size > 0.5f) elementColor else Color.WHITE
                    linePaint.alpha = (alpha * globalAlphaMult).toInt()
                    linePaint.strokeWidth = 4.0f
                    val size = (22f + el.size * 45f) * intensity * dynamicScale
                    
                    canvas.save()
                    canvas.rotate(el.angle * 57.3f, x, y)
                    canvas.drawLine(x - size, y - size, x + size, y + size, linePaint)
                    canvas.drawLine(x - size, y + size, x + size, y - size, linePaint)
                    canvas.restore()
                }
                7 -> { // Hexagon / Diamond
                    val alpha = (25 + (dynamicAlpha * 55 * intensity)).toInt().coerceIn(0, 255)
                    shapePaint.color = if (el.size > 0.5f) Color.WHITE else elementColor
                    shapePaint.alpha = (alpha * globalAlphaMult).toInt()
                    shapePaint.style = Paint.Style.STROKE
                    val size = (18f + el.size * 36f) * intensity * dynamicScale
                    drawPolygon(canvas, x, y, size, 6, el.angle, shapePaint)
                }
                8 -> { // Arc Ring / Orbit Ring
                    val alpha = (30 + (dynamicAlpha * 50 * intensity)).toInt().coerceIn(0, 255)
                    linePaint.color = elementColor
                    linePaint.alpha = (alpha * globalAlphaMult).toInt()
                    linePaint.style = Paint.Style.STROKE
                    linePaint.strokeWidth = 3f
                    val size = (24f + el.size * 40f) * intensity * dynamicScale
                    val rect = RectF(x - size, y - size, x + size, y + size)
                    val sweep = 120f + sin(elapsedTime * 3f + el.phase).toFloat() * 60f
                    canvas.drawArc(rect, el.angle * 57.3f, sweep, false, linePaint)
                }
                9 -> { // Sparkle Star (4-point)
                    val alpha = (35 + (dynamicAlpha * 65 * intensity)).toInt().coerceIn(0, 255)
                    shapePaint.color = Color.WHITE
                    shapePaint.alpha = (alpha * globalAlphaMult).toInt()
                    shapePaint.style = Paint.Style.FILL
                    val size = (16f + el.size * 32f) * intensity * dynamicScale
                    drawStar(canvas, x, y, size, el.angle, shapePaint)
                }
                10 -> { // Swirling Energy Particle
                    val alpha = (45 + (dynamicAlpha * 75 * intensity)).toInt().coerceIn(0, 255)
                    shapePaint.color = elementColor
                    shapePaint.alpha = (alpha * globalAlphaMult).toInt()
                    shapePaint.style = Paint.Style.FILL
                    val radius = (4f + el.size * 8f) * intensity * dynamicScale
                    canvas.drawCircle(x, y, radius, shapePaint)
                    
                    // Outer faint glow
                    shapePaint.alpha = (alpha * 0.4f * globalAlphaMult).toInt()
                    canvas.drawCircle(x, y, radius * 2.2f, shapePaint)
                }
            }
        }

        invalidate()
    }

    private fun drawPolygon(canvas: Canvas, cx: Float, cy: Float, radius: Float, sides: Int, startAngle: Float, paint: Paint) {
        val path = Path()
        for (i in 0 until sides) {
            val angle = startAngle + i * 2 * Math.PI / sides
            val x = cx + (cos(angle) * radius).toFloat()
            val y = cy + (sin(angle) * radius).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun drawStar(canvas: Canvas, cx: Float, cy: Float, radius: Float, startAngle: Float, paint: Paint) {
        val path = Path()
        val innerRadius = radius * 0.35f
        for (i in 0 until 8) {
            val r = if (i % 2 == 0) radius else innerRadius
            val angle = startAngle + i * Math.PI / 4.0
            val x = cx + (cos(angle) * r).toFloat()
            val y = cy + (sin(angle) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, paint)
    }

    private class DecorationElement(
        var x: Float, var y: Float,
        var vx: Float, var vy: Float,
        val type: Int,
        val motionMode: Int,
        val threshold: Float
    ) {
        var size = Random().nextFloat()
        var alpha = Random().nextFloat()
        var angle = Random().nextFloat() * Math.PI.toFloat() * 2f
        var rotSpeed = (Random().nextFloat() * 2f - 1f) * 1.5f
        
        // Motion parameters
        val phase = Random().nextFloat() * Math.PI.toFloat() * 2f
        val freqX = 0.8f + Random().nextFloat() * 1.8f
        val freqY = 0.8f + Random().nextFloat() * 1.8f
        val ampX = 0.03f + Random().nextFloat() * 0.08f
        val ampY = 0.03f + Random().nextFloat() * 0.08f
        
        // Vortex focal point
        var focalX = Random().nextFloat()
        var focalY = Random().nextFloat()
        var orbitRadius = 0.05f + Random().nextFloat() * 0.25f
        var orbitAngle = Random().nextFloat() * Math.PI.toFloat() * 2f
        
        // Dynamic speed burst
        var speedMult = 1f

        fun getCurrentScale(t: Float): Float {
            return 1f + sin(t * freqX + phase).toFloat() * 0.25f
        }

        fun getCurrentAlpha(t: Float): Float {
            return (alpha * (0.75f + cos(t * freqY * 0.8f + phase).toFloat() * 0.25f)).coerceIn(0.1f, 1f)
        }

        fun update(dt: Float, totalTime: Float) {
            when (motionMode) {
                0 -> { // MOTION_WAVE (Sine wave trajectory)
                    val waveOffsetX = cos(totalTime * freqX + phase).toFloat() * ampX * dt
                    val waveOffsetY = sin(totalTime * freqY + phase).toFloat() * ampY * dt
                    x += (vx * 0.05f * dt) + waveOffsetX
                    y += (vy * 0.05f * dt) + waveOffsetY
                }
                1 -> { // MOTION_VORTEX (Orbital swirling around focal center)
                    orbitAngle += (1.2f + size) * dt
                    val currentR = orbitRadius + sin(totalTime * 1.5f + phase).toFloat() * 0.04f
                    focalX += vx * 0.015f * dt
                    focalY += vy * 0.015f * dt
                    if (focalX < 0) focalX = 1f else if (focalX > 1) focalX = 0f
                    if (focalY < 0) focalY = 1f else if (focalY > 1) focalY = 0f
                    
                    x = focalX + cos(orbitAngle.toDouble()).toFloat() * currentR
                    y = focalY + sin(orbitAngle.toDouble()).toFloat() * currentR
                }
                2 -> { // MOTION_TURBULENT (Smooth direction steering)
                    val steering = sin(totalTime * freqX + phase).toFloat() * 1.5f
                    val angleDir = atan2(vy.toDouble(), vx.toDouble()).toFloat() + steering * dt
                    val speed = sqrt(vx * vx + vy * vy).coerceAtLeast(0.2f) * 0.06f
                    x += cos(angleDir.toDouble()).toFloat() * speed * dt
                    y += sin(angleDir.toDouble()).toFloat() * speed * dt
                }
                3 -> { // MOTION_FLOAT_BOUNCE (Buoyancy floating with sway)
                    val sway = sin(totalTime * freqX * 1.2f + phase).toFloat() * 0.02f * dt
                    x += sway
                    y -= (0.025f + size * 0.04f) * dt // Floating upward
                    if (y < -0.05f) {
                        y = 1.05f
                        x = Random().nextFloat()
                    }
                }
                4 -> { // MOTION_PULSE_BURST (Acceleration glides and bursts)
                    val burstPulse = (sin(totalTime * 2f + phase) + 1f) * 0.5f
                    speedMult = 0.4f + burstPulse.toFloat() * 1.8f
                    x += vx * 0.04f * speedMult * dt
                    y += vy * 0.04f * speedMult * dt
                }
                5 -> { // MOTION_LISSAJOUS (Figure-8 / parametric Lissajous trajectories)
                    val lissX = sin(totalTime * freqX + phase).toFloat() * ampX * 1.5f
                    val lissY = sin(totalTime * freqY * 2f + phase).toFloat() * ampY * 1.5f
                    x += (vx * 0.02f * dt) + lissX * dt
                    y += (vy * 0.02f * dt) + lissY * dt
                }
                6 -> { // MOTION_SPIRAL (Outward/inward spiral expansion)
                    val spiralPhase = totalTime * 1.2f + phase
                    val radiusPulse = 0.03f + sin(spiralPhase * 0.8f).toFloat() * 0.025f
                    x += (cos(spiralPhase.toDouble()).toFloat() * radiusPulse * dt) + (vx * 0.02f * dt)
                    y += (sin(spiralPhase.toDouble()).toFloat() * radiusPulse * dt) + (vy * 0.02f * dt)
                }
            }

            // Screen boundary wrapping
            if (x < -0.08f) x = 1.08f else if (x > 1.08f) x = -0.08f
            if (y < -0.08f) y = 1.08f else if (y > 1.08f) y = -0.08f
            
            // Dynamic rotation wobble
            angle += rotSpeed * dt + sin(totalTime * 2f + phase).toFloat() * 0.3f * dt
        }
    }
}
