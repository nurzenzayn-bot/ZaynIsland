package com.example.dynamicisland.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.example.dynamicisland.model.RobotGesture
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Animated articulated robotic hand & arm rendered on the right side of the camera punch-hole.
 * Smoothly waves hello, cheers, gives thumbs-up, salutes, or sways gently while watching.
 */
class RobotArmView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var currentGesture: RobotGesture = RobotGesture.WAVE
    private var animPhase: Float = 0f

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
    private val waveArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#AA38BDF8")
    }

    private val rect = RectF()
    private val arcRect = RectF()
    private val path = Path()

    private val animator: ValueAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
        duration = 1500L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
        addUpdateListener { anim ->
            animPhase = anim.animatedValue as Float
            invalidate()
        }
    }

    fun setGesture(gesture: RobotGesture) {
        if (currentGesture == gesture) return
        currentGesture = gesture
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val accentColor = when (currentGesture) {
            RobotGesture.THUMBS_UP, RobotGesture.CHEER -> Color.parseColor("#FF34D399")
            RobotGesture.SALUTE -> Color.parseColor("#FF7DD3FC")
            else -> Color.parseColor("#FF38BDF8")
        }
        armPaint.color = accentColor
        waveArcPaint.color = Color.argb(
            175,
            Color.red(accentColor),
            Color.green(accentColor),
            Color.blue(accentColor)
        )
        waveArcPaint.strokeWidth = (minOf(w, h) * 0.075f).coerceAtLeast(1.4f)

        val pivotX = w * 0.44f
        val pivotY = h * 0.78f

        val angleDeg = when (currentGesture) {
            RobotGesture.WAVE -> sin(animPhase * 2f) * 24f
            RobotGesture.CHEER -> -10f + sin(animPhase * 3f) * 20f
            RobotGesture.THUMBS_UP -> -12f + sin(animPhase) * 6f
            RobotGesture.SALUTE -> -24f + sin(animPhase) * 4f
            RobotGesture.THINK_CHIN -> 14f + sin(animPhase) * 6f
            RobotGesture.IDLE -> sin(animPhase) * 7f
        }

        // Motion ripple arcs when actively waving or cheering
        if (currentGesture == RobotGesture.WAVE || currentGesture == RobotGesture.CHEER) {
            val arcAlpha = (90 + 130 * abs(sin(animPhase * 2f))).toInt().coerceIn(60, 220)
            waveArcPaint.alpha = arcAlpha
            arcRect.set(w * 0.14f, h * 0.10f, w * 0.86f, h * 0.66f)
            canvas.drawArc(arcRect, -135f, 34f, false, waveArcPaint)
            canvas.drawArc(arcRect, -58f, 34f, false, waveArcPaint)
        }

        canvas.save()
        canvas.rotate(angleDeg, pivotX, pivotY)

        // Robotic forearm
        val armW = w * 0.22f
        val armTop = h * 0.46f
        val armBottom = pivotY + h * 0.06f
        rect.set(pivotX - armW / 2f, armTop, pivotX + armW / 2f, armBottom)
        canvas.drawRoundRect(rect, armW / 2f, armW / 2f, armPaint)

        // Shoulder / wrist joint circle
        canvas.drawCircle(pivotX, pivotY, armW * 0.56f, armPaint)
        canvas.drawCircle(pivotX, pivotY, armW * 0.25f, jointPaint)

        if (currentGesture == RobotGesture.THUMBS_UP) {
            // Fist palm + raised thumb
            val fistW = w * 0.34f
            val fistH = h * 0.22f
            val palmCenterY = h * 0.39f
            rect.set(
                pivotX - fistW * 0.46f,
                palmCenterY - fistH / 2f,
                pivotX + fistW * 0.54f,
                palmCenterY + fistH / 2f
            )
            canvas.drawRoundRect(rect, fistH * 0.4f, fistH * 0.4f, armPaint)

            // Raised thumb pointing upward
            val thumbW = w * 0.13f
            rect.set(
                pivotX - thumbW * 0.9f,
                h * 0.15f,
                pivotX + thumbW * 0.1f,
                palmCenterY
            )
            canvas.drawRoundRect(rect, thumbW / 2f, thumbW / 2f, armPaint)
            canvas.drawCircle(pivotX, palmCenterY, w * 0.055f, highlightPaint)
        } else {
            // Cute rounded robot palm + 3 fingers
            val palmW = w * 0.36f
            val palmH = h * 0.24f
            val palmCy = h * 0.39f
            rect.set(
                pivotX - palmW / 2f,
                palmCy - palmH / 2f,
                pivotX + palmW / 2f,
                palmCy + palmH / 2f
            )
            canvas.drawRoundRect(rect, palmH * 0.45f, palmH * 0.45f, armPaint)
            canvas.drawCircle(pivotX, palmCy, palmW * 0.18f, highlightPaint)

            // Fingers
            val fingerW = w * 0.085f
            val fingerTop = h * 0.17f
            val fingerBottom = palmCy - palmH * 0.18f
            for (i in -1..1) {
                val fx = pivotX + i * (fingerW * 1.32f)
                val heightOffset = if (i == 0) 0f else h * 0.035f
                rect.set(
                    fx - fingerW / 2f,
                    fingerTop + heightOffset,
                    fx + fingerW / 2f,
                    fingerBottom
                )
                canvas.drawRoundRect(rect, fingerW / 2f, fingerW / 2f, armPaint)
            }

            // Little side thumb
            path.reset()
            rect.set(
                pivotX - palmW * 0.72f,
                palmCy - h * 0.06f,
                pivotX - palmW * 0.32f,
                palmCy + h * 0.05f
            )
            canvas.drawRoundRect(rect, fingerW / 2f, fingerW / 2f, armPaint)
        }

        canvas.restore()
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
