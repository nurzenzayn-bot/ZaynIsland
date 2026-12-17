package com.example.dynamicisland.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.example.dynamicisland.model.RobotGesture
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated articulated robotic hand & arm rendered on the right side of the camera punch-hole
 * strictly during active interactions, featuring distinct expressive gestures:
 * WAVE, PEACE (V-sign), HEART_FINGER (mini heart), THUMBS_UP, CHEER (sparkles),
 * SALUTE, THINK_CHIN (thinking dots), and POINT_UP (pulse ring).
 */
class RobotArmView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var currentGesture: RobotGesture = RobotGesture.IDLE
    private var animPhase: Float = 0f
    private var lastFrameUptimeMs: Long = 0L
    private var customAccentColor: Int = Color.parseColor("#FF38BDF8")

    private val armPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FF38BDF8")
    }
    private val jointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FF0B1626")
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FFE0F2FE")
    }
    private val effectPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#AA38BDF8")
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FFFB7185")
    }

    private val rect = RectF()
    private val arcRect = RectF()
    private val heartPath = Path()

    private val animator: ValueAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
        duration = 1400L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
        addUpdateListener { anim ->
            val now = SystemClock.uptimeMillis()
            if (now - lastFrameUptimeMs < 33L) return@addUpdateListener
            lastFrameUptimeMs = now
            animPhase = anim.animatedValue as Float
            invalidate()
        }
    }

    fun setGesture(gesture: RobotGesture) {
        if (currentGesture == gesture) return
        currentGesture = gesture
        updateAnimationState()
        invalidate()
    }

    fun setAccentColor(color: Int) {
        if (customAccentColor == color) return
        customAccentColor = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (currentGesture == RobotGesture.IDLE) return

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val accentColor = when (currentGesture) {
            RobotGesture.HEART_FINGER -> Color.parseColor("#FFFB7185")
            RobotGesture.THUMBS_UP, RobotGesture.CHEER -> Color.parseColor("#FF34D399")
            RobotGesture.THINK_CHIN -> Color.parseColor("#FFFBBF24")
            else -> customAccentColor
        }
        armPaint.color = accentColor
        effectPaint.color = Color.argb(
            190,
            Color.red(accentColor),
            Color.green(accentColor),
            Color.blue(accentColor)
        )
        effectPaint.strokeWidth = (minOf(w, h) * 0.07f).coerceAtLeast(1.3f)

        val pivotX = w * 0.44f
        val pivotY = h * 0.80f

        val angleDeg = when (currentGesture) {
            RobotGesture.WAVE -> sin(animPhase * 2f) * 24f
            RobotGesture.PEACE -> -6f + sin(animPhase * 2f) * 10f
            RobotGesture.HEART_FINGER -> sin(animPhase) * 6f
            RobotGesture.CHEER -> -8f + sin(animPhase * 3f) * 18f
            RobotGesture.THUMBS_UP -> -10f + sin(animPhase * 2f) * 7f
            RobotGesture.SALUTE -> -24f + sin(animPhase) * 3f
            RobotGesture.THINK_CHIN -> 12f + sin(animPhase * 1.5f) * 5f
            RobotGesture.POINT_UP -> -4f + sin(animPhase * 2f) * 5f
            RobotGesture.IDLE -> 0f
        }

        val verticalBounce = when (currentGesture) {
            RobotGesture.CHEER, RobotGesture.PEACE -> -abs(sin(animPhase * 2f)) * (h * 0.08f)
            RobotGesture.THUMBS_UP -> -abs(sin(animPhase)) * (h * 0.05f)
            else -> 0f
        }

        // Gesture-specific ambient particle effects around the hand
        drawGestureEffects(canvas, w, h, accentColor)

        canvas.save()
        canvas.translate(0f, verticalBounce)
        canvas.rotate(angleDeg, pivotX, pivotY)

        // Robotic forearm + wrist joint
        val armW = w * 0.21f
        val armTop = h * 0.48f
        val armBottom = pivotY + h * 0.05f
        rect.set(pivotX - armW / 2f, armTop, pivotX + armW / 2f, armBottom)
        canvas.drawRoundRect(rect, armW / 2f, armW / 2f, armPaint)

        canvas.drawCircle(pivotX, pivotY, armW * 0.54f, armPaint)
        canvas.drawCircle(pivotX, pivotY, armW * 0.24f, jointPaint)

        when (currentGesture) {
            RobotGesture.THUMBS_UP -> drawThumbsUpHand(canvas, w, h, pivotX)
            RobotGesture.PEACE -> drawPeaceSignHand(canvas, w, h, pivotX)
            RobotGesture.HEART_FINGER -> drawFingerHeartHand(canvas, w, h, pivotX)
            RobotGesture.POINT_UP -> drawPointUpHand(canvas, w, h, pivotX)
            RobotGesture.THINK_CHIN -> drawThinkHand(canvas, w, h, pivotX)
            RobotGesture.SALUTE -> drawSaluteHand(canvas, w, h, pivotX)
            RobotGesture.CHEER -> drawCheerFistHand(canvas, w, h, pivotX)
            else -> drawWaveOpenHand(canvas, w, h, pivotX)
        }

        canvas.restore()
    }

    private fun drawGestureEffects(canvas: Canvas, w: Float, h: Float, accentColor: Int) {
        when (currentGesture) {
            RobotGesture.WAVE -> {
                val arcAlpha = (90 + 130 * abs(sin(animPhase * 2f))).toInt().coerceIn(60, 220)
                effectPaint.alpha = arcAlpha
                arcRect.set(w * 0.14f, h * 0.10f, w * 0.86f, h * 0.64f)
                canvas.drawArc(arcRect, -135f, 34f, false, effectPaint)
                canvas.drawArc(arcRect, -58f, 34f, false, effectPaint)
            }

            RobotGesture.CHEER, RobotGesture.THUMBS_UP -> {
                particlePaint.color = accentColor
                val angles = floatArrayOf(-2.4f, -1.6f, -0.7f)
                for (idx in angles.indices) {
                    val pulse = ((animPhase / (2f * PI.toFloat())) + idx * 0.33f) % 1f
                    val radius = w * (0.24f + 0.20f * pulse)
                    val px = w * 0.48f + cos(angles[idx]) * radius
                    val py = h * 0.34f + sin(angles[idx]) * radius
                    particlePaint.alpha = ((1f - pulse) * 230).toInt().coerceIn(20, 230)
                    canvas.drawCircle(px, py, (w * 0.055f).coerceAtLeast(1.4f), particlePaint)
                }
            }

            RobotGesture.HEART_FINGER -> {
                val lift = (animPhase / (2f * PI.toFloat())) * (h * 0.16f)
                val pulse = 1f + 0.14f * abs(sin(animPhase * 2f))
                particlePaint.color = Color.parseColor("#FFFB7185")
                particlePaint.alpha = (255 - (lift / (h * 0.16f)) * 110).toInt().coerceIn(110, 255)
                drawMiniHeart(canvas, w * 0.50f, h * 0.24f - lift * 0.45f, w * 0.13f * pulse)
            }

            RobotGesture.THINK_CHIN -> {
                particlePaint.color = Color.parseColor("#FFFBBF24")
                for (i in 0..2) {
                    val wave = abs(sin(animPhase * 2f - i * 0.8f))
                    particlePaint.alpha = (90 + 160 * wave).toInt().coerceIn(80, 250)
                    canvas.drawCircle(
                        w * (0.62f + i * 0.12f),
                        h * (0.28f - i * 0.05f - wave * 0.03f),
                        (w * (0.035f + i * 0.012f)).coerceAtLeast(1.2f),
                        particlePaint
                    )
                }
            }

            RobotGesture.POINT_UP -> {
                val pulse = (animPhase / (2f * PI.toFloat())) % 1f
                effectPaint.alpha = ((1f - pulse) * 210).toInt().coerceIn(20, 210)
                canvas.drawCircle(w * 0.44f, h * 0.16f, w * (0.08f + 0.18f * pulse), effectPaint)
            }

            else -> Unit
        }
    }

    private fun drawWaveOpenHand(canvas: Canvas, w: Float, h: Float, pivotX: Float) {
        val palmW = w * 0.36f
        val palmH = h * 0.23f
        val palmCy = h * 0.41f
        rect.set(pivotX - palmW / 2f, palmCy - palmH / 2f, pivotX + palmW / 2f, palmCy + palmH / 2f)
        canvas.drawRoundRect(rect, palmH * 0.45f, palmH * 0.45f, armPaint)
        canvas.drawCircle(pivotX, palmCy, palmW * 0.18f, highlightPaint)

        val fingerW = w * 0.082f
        val fingerTop = h * 0.18f
        val fingerBottom = palmCy - palmH * 0.18f
        for (i in -1..1) {
            val fx = pivotX + i * (fingerW * 1.32f)
            val heightOffset = if (i == 0) 0f else h * 0.035f
            rect.set(fx - fingerW / 2f, fingerTop + heightOffset, fx + fingerW / 2f, fingerBottom)
            canvas.drawRoundRect(rect, fingerW / 2f, fingerW / 2f, armPaint)
        }
        rect.set(pivotX - palmW * 0.72f, palmCy - h * 0.06f, pivotX - palmW * 0.32f, palmCy + h * 0.05f)
        canvas.drawRoundRect(rect, fingerW / 2f, fingerW / 2f, armPaint)
    }

    private fun drawPeaceSignHand(canvas: Canvas, w: Float, h: Float, pivotX: Float) {
        val palmW = w * 0.34f
        val palmH = h * 0.22f
        val palmCy = h * 0.43f
        rect.set(pivotX - palmW / 2f, palmCy - palmH / 2f, pivotX + palmW / 2f, palmCy + palmH / 2f)
        canvas.drawRoundRect(rect, palmH * 0.45f, palmH * 0.45f, armPaint)
        canvas.drawCircle(pivotX, palmCy, palmW * 0.16f, highlightPaint)

        val fingerW = w * 0.09f
        // Left V finger
        canvas.save()
        canvas.rotate(-16f, pivotX - fingerW * 0.6f, palmCy - palmH * 0.2f)
        rect.set(pivotX - fingerW * 1.15f, h * 0.15f, pivotX - fingerW * 0.15f, palmCy - palmH * 0.1f)
        canvas.drawRoundRect(rect, fingerW / 2f, fingerW / 2f, armPaint)
        canvas.restore()

        // Right V finger
        canvas.save()
        canvas.rotate(16f, pivotX + fingerW * 0.6f, palmCy - palmH * 0.2f)
        rect.set(pivotX + fingerW * 0.15f, h * 0.15f, pivotX + fingerW * 1.15f, palmCy - palmH * 0.1f)
        canvas.drawRoundRect(rect, fingerW / 2f, fingerW / 2f, armPaint)
        canvas.restore()
    }

    private fun drawFingerHeartHand(canvas: Canvas, w: Float, h: Float, pivotX: Float) {
        val fistW = w * 0.32f
        val fistH = h * 0.22f
        val palmCy = h * 0.44f
        rect.set(pivotX - fistW / 2f, palmCy - fistH / 2f, pivotX + fistW / 2f, palmCy + fistH / 2f)
        canvas.drawRoundRect(rect, fistH * 0.42f, fistH * 0.42f, armPaint)

        // Crossed thumb + index tip forming finger-heart gesture
        val fingerW = w * 0.085f
        canvas.save()
        canvas.rotate(-22f, pivotX, palmCy - fistH * 0.25f)
        rect.set(pivotX - fingerW * 0.5f, h * 0.25f, pivotX + fingerW * 0.5f, palmCy)
        canvas.drawRoundRect(rect, fingerW / 2f, fingerW / 2f, armPaint)
        canvas.restore()

        canvas.save()
        canvas.rotate(26f, pivotX, palmCy - fistH * 0.25f)
        rect.set(pivotX - fingerW * 0.45f, h * 0.27f, pivotX + fingerW * 0.55f, palmCy)
        canvas.drawRoundRect(rect, fingerW / 2f, fingerW / 2f, armPaint)
        canvas.restore()
    }

    private fun drawThumbsUpHand(canvas: Canvas, w: Float, h: Float, pivotX: Float) {
        val fistW = w * 0.34f
        val fistH = h * 0.22f
        val palmCenterY = h * 0.41f
        rect.set(
            pivotX - fistW * 0.46f,
            palmCenterY - fistH / 2f,
            pivotX + fistW * 0.54f,
            palmCenterY + fistH / 2f
        )
        canvas.drawRoundRect(rect, fistH * 0.4f, fistH * 0.4f, armPaint)

        val thumbW = w * 0.13f
        rect.set(pivotX - thumbW * 0.9f, h * 0.16f, pivotX + thumbW * 0.1f, palmCenterY)
        canvas.drawRoundRect(rect, thumbW / 2f, thumbW / 2f, armPaint)
        canvas.drawCircle(pivotX, palmCenterY, w * 0.055f, highlightPaint)
    }

    private fun drawPointUpHand(canvas: Canvas, w: Float, h: Float, pivotX: Float) {
        val fistW = w * 0.33f
        val fistH = h * 0.21f
        val palmCy = h * 0.44f
        rect.set(pivotX - fistW / 2f, palmCy - fistH / 2f, pivotX + fistW / 2f, palmCy + fistH / 2f)
        canvas.drawRoundRect(rect, fistH * 0.45f, fistH * 0.45f, armPaint)

        val indexW = w * 0.105f
        rect.set(pivotX - indexW / 2f, h * 0.14f, pivotX + indexW / 2f, palmCy - fistH * 0.12f)
        canvas.drawRoundRect(rect, indexW / 2f, indexW / 2f, armPaint)
        canvas.drawCircle(pivotX, palmCy, w * 0.055f, highlightPaint)
    }

    private fun drawThinkHand(canvas: Canvas, w: Float, h: Float, pivotX: Float) {
        val fistW = w * 0.32f
        val fistH = h * 0.21f
        val palmCy = h * 0.44f
        rect.set(pivotX - fistW / 2f, palmCy - fistH / 2f, pivotX + fistW / 2f, palmCy + fistH / 2f)
        canvas.drawRoundRect(rect, fistH * 0.42f, fistH * 0.42f, armPaint)

        // Curled curious finger toward temple/chin
        val fingerW = w * 0.095f
        canvas.save()
        canvas.rotate(-14f, pivotX - fingerW, palmCy)
        rect.set(pivotX - fingerW * 1.1f, h * 0.20f, pivotX - fingerW * 0.1f, palmCy)
        canvas.drawRoundRect(rect, fingerW / 2f, fingerW / 2f, armPaint)
        canvas.restore()
    }

    private fun drawSaluteHand(canvas: Canvas, w: Float, h: Float, pivotX: Float) {
        val bladeW = w * 0.32f
        val bladeH = h * 0.30f
        val bladeCy = h * 0.34f
        rect.set(pivotX - bladeW * 0.42f, bladeCy - bladeH / 2f, pivotX + bladeW * 0.58f, bladeCy + bladeH / 2f)
        canvas.drawRoundRect(rect, bladeW * 0.36f, bladeW * 0.36f, armPaint)
        canvas.drawCircle(pivotX + bladeW * 0.08f, bladeCy, bladeW * 0.14f, highlightPaint)
    }

    private fun drawCheerFistHand(canvas: Canvas, w: Float, h: Float, pivotX: Float) {
        val fistW = w * 0.38f
        val fistH = h * 0.26f
        val palmCy = h * 0.39f
        rect.set(pivotX - fistW / 2f, palmCy - fistH / 2f, pivotX + fistW / 2f, palmCy + fistH / 2f)
        canvas.drawRoundRect(rect, fistH * 0.45f, fistH * 0.45f, armPaint)
        canvas.drawCircle(pivotX, palmCy, fistW * 0.17f, highlightPaint)
    }

    private fun drawMiniHeart(canvas: Canvas, cx: Float, cy: Float, size: Float) {
        heartPath.reset()
        heartPath.moveTo(cx, cy + size * 0.65f)
        heartPath.cubicTo(
            cx - size * 1.15f, cy + size * 0.05f,
            cx - size * 0.65f, cy - size * 0.85f,
            cx, cy - size * 0.25f
        )
        heartPath.cubicTo(
            cx + size * 0.65f, cy - size * 0.85f,
            cx + size * 1.15f, cy + size * 0.05f,
            cx, cy + size * 0.65f
        )
        heartPath.close()
        canvas.drawPath(heartPath, particlePaint)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateAnimationState()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateAnimationState()
    }

    private fun updateAnimationState() {
        val shouldRun = isAttachedToWindow && visibility == VISIBLE && currentGesture != RobotGesture.IDLE
        if (shouldRun) {
            if (!animator.isStarted) animator.start()
        } else {
            if (animator.isRunning) animator.cancel()
        }
    }
}
