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
import com.example.dynamicisland.model.RobotMood
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated OLED robot face rendered on the left side of the front punch-hole camera
 * (and enlarged inside the expanded assistant hub). Expresses live monitoring gaze,
 * natural blinking, talking mouth waveforms, hearts, and contextual moods.
 */
class RobotFaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var currentMood: RobotMood = RobotMood.WATCHING
    private var isSpeaking: Boolean = false
    private var animPhase: Float = 0f
    private var lastFrameUptimeMs: Long = 0L
    private var customAccentColor: Int = Color.parseColor("#FF38BDF8")

    private val visorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FF0B1626")
    }
    private val visorStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#6638BDF8")
    }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FF38BDF8")
    }
    private val eyeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#FF38BDF8")
    }
    private val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#E6FFFFFF")
    }
    private val cheekPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#55FB7185")
    }
    private val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#FF38BDF8")
    }

    private val visorRect = RectF()
    private val leftEyeRect = RectF()
    private val rightEyeRect = RectF()
    private val mouthRect = RectF()
    private val arcPath = Path()
    private val heartPath = Path()

    private val animator: ValueAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
        duration = 4200L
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

    fun setMood(mood: RobotMood, speaking: Boolean = isSpeaking) {
        if (currentMood == mood && isSpeaking == speaking) return
        currentMood = mood
        isSpeaking = speaking
        invalidate()
    }

    fun setSpeaking(speaking: Boolean) {
        if (isSpeaking == speaking) return
        isSpeaking = speaking
        invalidate()
    }

    fun setAccentColor(color: Int) {
        if (customAccentColor == color) return
        customAccentColor = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val pad = minOf(w, h) * 0.04f
        val bobOffset = sin(animPhase * 2f) * (h * 0.03f)
        visorRect.set(pad, pad + bobOffset * 0.5f, w - pad, h - pad + bobOffset * 0.5f)
        val visorCorner = h * 0.36f

        val primaryColor = resolveMoodColor(currentMood)
        visorStrokePaint.strokeWidth = (minOf(w, h) * 0.055f).coerceAtLeast(1.4f)
        visorStrokePaint.color = adjustAlpha(primaryColor, 0.48f)
        canvas.drawRoundRect(visorRect, visorCorner, visorCorner, visorPaint)
        canvas.drawRoundRect(visorRect, visorCorner, visorCorner, visorStrokePaint)

        eyePaint.color = primaryColor
        eyeStrokePaint.color = primaryColor
        eyeStrokePaint.strokeWidth = (minOf(w, h) * 0.11f).coerceAtLeast(2.2f)
        mouthPaint.color = primaryColor
        mouthPaint.strokeWidth = (minOf(w, h) * 0.085f).coerceAtLeast(1.8f)

        val centerX = w / 2f
        val eyeCenterY = h * 0.44f + bobOffset
        val eyeSpacing = w * 0.21f
        val eyeW = w * 0.19f
        val eyeH = h * 0.28f

        // Smooth periodic blink near the end of each 4.2s cycle
        val normalizedCycle = animPhase / (2.0 * PI).toFloat()
        val blinkFactor = when {
            normalizedCycle in 0.88f..0.93f -> {
                val p = (normalizedCycle - 0.88f) / 0.05f
                1f - 0.88f * sin(p * PI.toFloat())
            }
            else -> 1f
        }

        // Subtle monitoring gaze shift left -> center -> right
        val gazeX = when (currentMood) {
            RobotMood.WATCHING -> sin(animPhase) * (w * 0.055f)
            RobotMood.THINKING -> cos(animPhase * 2.5f) * (w * 0.06f)
            else -> 0f
        }
        val gazeY = when (currentMood) {
            RobotMood.WATCHING -> cos(animPhase * 2f) * (h * 0.02f)
            RobotMood.THINKING -> -h * 0.04f
            else -> 0f
        }

        val leftX = centerX - eyeSpacing + gazeX
        val rightX = centerX + eyeSpacing + gazeX
        val effY = eyeCenterY + gazeY

        when (currentMood) {
            RobotMood.HAPPY, RobotMood.WAVE -> {
                drawCheeks(canvas, centerX, h * 0.62f + bobOffset, w)
                drawHappyArchEye(canvas, leftX, effY, eyeW * 1.05f, eyeH * 0.65f)
                drawHappyArchEye(canvas, rightX, effY, eyeW * 1.05f, eyeH * 0.65f)
            }

            RobotMood.LOVE -> {
                drawCheeks(canvas, centerX, h * 0.62f + bobOffset, w)
                val pulse = 1f + 0.1f * abs(sin(animPhase * 3f))
                drawHeartEye(canvas, leftX, effY, eyeW * 0.72f * pulse)
                drawHeartEye(canvas, rightX, effY, eyeW * 0.72f * pulse)
            }

            RobotMood.SLEEPY -> {
                drawSleepyEye(canvas, leftX, effY, eyeW, eyeH)
                drawSleepyEye(canvas, rightX, effY, eyeW, eyeH)
            }

            RobotMood.ALERT -> {
                val alertH = eyeH * 1.18f * blinkFactor
                drawPillEye(canvas, leftX, effY, eyeW * 1.05f, alertH, w)
                drawPillEye(canvas, rightX, effY, eyeW * 1.05f, alertH, w)
            }

            RobotMood.MUSIC -> {
                val beatL = 0.75f + 0.42f * abs(sin(animPhase * 4f))
                val beatR = 0.75f + 0.42f * abs(cos(animPhase * 4f))
                drawPillEye(canvas, leftX, effY, eyeW, eyeH * beatL * blinkFactor, w)
                drawPillEye(canvas, rightX, effY, eyeW, eyeH * beatR * blinkFactor, w)
            }

            else -> {
                val scaledH = (eyeH * blinkFactor).coerceAtLeast(eyeStrokePaint.strokeWidth)
                drawPillEye(canvas, leftX, effY, eyeW, scaledH, w)
                drawPillEye(canvas, rightX, effY, eyeW, scaledH, w)
            }
        }

        drawMouth(canvas, centerX, h * 0.75f + bobOffset, w, h)
    }

    private fun drawPillEye(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        eyeW: Float,
        eyeH: Float,
        totalW: Float
    ) {
        val halfW = eyeW / 2f
        val halfH = eyeH / 2f
        leftEyeRect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
        val radius = minOf(halfW, halfH)
        canvas.drawRoundRect(leftEyeRect, radius, radius, eyePaint)
        if (eyeH > totalW * 0.11f) {
            val glintR = (eyeW * 0.17f).coerceAtLeast(1.1f)
            canvas.drawCircle(cx - halfW * 0.22f, cy - halfH * 0.28f, glintR, glintPaint)
        }
    }

    private fun drawHappyArchEye(canvas: Canvas, cx: Float, cy: Float, eyeW: Float, archH: Float) {
        arcPath.reset()
        arcPath.moveTo(cx - eyeW * 0.55f, cy + archH * 0.22f)
        arcPath.quadTo(cx, cy - archH * 0.75f, cx + eyeW * 0.55f, cy + archH * 0.22f)
        canvas.drawPath(arcPath, eyeStrokePaint)
    }

    private fun drawSleepyEye(canvas: Canvas, cx: Float, cy: Float, eyeW: Float, eyeH: Float) {
        rightEyeRect.set(cx - eyeW * 0.52f, cy - eyeH * 0.1f, cx + eyeW * 0.52f, cy + eyeH * 0.2f)
        canvas.drawRoundRect(rightEyeRect, eyeH * 0.15f, eyeH * 0.15f, eyePaint)
    }

    private fun drawHeartEye(canvas: Canvas, cx: Float, cy: Float, size: Float) {
        heartPath.reset()
        heartPath.moveTo(cx, cy + size * 0.62f)
        heartPath.cubicTo(
            cx - size * 1.15f, cy + size * 0.05f,
            cx - size * 0.65f, cy - size * 0.85f,
            cx, cy - size * 0.25f
        )
        heartPath.cubicTo(
            cx + size * 0.65f, cy - size * 0.85f,
            cx + size * 1.15f, cy + size * 0.05f,
            cx, cy + size * 0.62f
        )
        heartPath.close()
        canvas.drawPath(heartPath, eyePaint)
    }

    private fun drawCheeks(canvas: Canvas, centerX: Float, cy: Float, totalW: Float) {
        val cheekOffset = totalW * 0.30f
        val cheekR = totalW * 0.065f
        canvas.drawCircle(centerX - cheekOffset, cy, cheekR, cheekPaint)
        canvas.drawCircle(centerX + cheekOffset, cy, cheekR, cheekPaint)
    }

    private fun drawMouth(canvas: Canvas, cx: Float, cy: Float, totalW: Float, totalH: Float) {
        val mouthW = totalW * 0.24f
        if (isSpeaking || currentMood == RobotMood.SPEAKING) {
            val openH = (totalH * (0.04f + 0.09f * abs(sin(animPhase * 6f)))).coerceAtLeast(2f)
            mouthRect.set(cx - mouthW * 0.55f, cy - openH, cx + mouthW * 0.55f, cy + openH)
            canvas.drawRoundRect(mouthRect, openH, openH, eyePaint)
        } else if (currentMood == RobotMood.THINKING) {
            val dotX = cx + sin(animPhase * 3f) * (mouthW * 0.35f)
            canvas.drawCircle(dotX, cy, (totalW * 0.045f).coerceAtLeast(1.5f), eyePaint)
        } else if (currentMood == RobotMood.HAPPY || currentMood == RobotMood.WAVE || currentMood == RobotMood.LOVE) {
            arcPath.reset()
            arcPath.moveTo(cx - mouthW * 0.55f, cy - totalH * 0.02f)
            arcPath.quadTo(cx, cy + totalH * 0.11f, cx + mouthW * 0.55f, cy - totalH * 0.02f)
            canvas.drawPath(arcPath, mouthPaint)
        } else {
            arcPath.reset()
            arcPath.moveTo(cx - mouthW * 0.42f, cy)
            arcPath.quadTo(cx, cy + totalH * 0.045f, cx + mouthW * 0.42f, cy)
            canvas.drawPath(arcPath, mouthPaint)
        }
    }

    private fun resolveMoodColor(mood: RobotMood): Int = when (mood) {
        RobotMood.LOVE -> Color.parseColor("#FFFB7185")
        RobotMood.CHARGING, RobotMood.MUSIC -> Color.parseColor("#FF34D399")
        RobotMood.ALERT -> Color.parseColor("#FFFBBF24")
        RobotMood.SLEEPY -> Color.parseColor("#FF94A3B8")
        else -> customAccentColor
    }

    private fun adjustAlpha(color: Int, factor: Float): Int {
        val alpha = (Color.alpha(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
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
        val shouldRun = isAttachedToWindow && visibility == VISIBLE
        if (shouldRun) {
            if (!animator.isStarted) animator.start()
        } else {
            if (animator.isRunning) animator.cancel()
        }
    }
}
