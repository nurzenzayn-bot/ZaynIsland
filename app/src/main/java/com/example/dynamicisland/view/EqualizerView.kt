package com.example.dynamicisland.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Lightweight 4-bar audio equalizer waveform view powered purely by Android Canvas + ValueAnimator.
 * Automatically pauses when detached or hidden to preserve battery life.
 */
class EqualizerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val barCount = 4
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val barRect = RectF()
    private val phaseOffsets = floatArrayOf(0f, 1.3f, 2.5f, 3.8f)
    private val speedMultipliers = floatArrayOf(1.0f, 1.35f, 0.85f, 1.2f)

    private var animationPhase = 0f
    private var isPlaying = false

    private val animator: ValueAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
        duration = 1100L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
        addUpdateListener { anim ->
            animationPhase = anim.animatedValue as Float
            invalidate()
        }
    }

    fun setPlaying(playing: Boolean) {
        if (isPlaying == playing) return
        isPlaying = playing
        updateAnimationState()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            barPaint.shader = LinearGradient(
                0f,
                h.toFloat(),
                w.toFloat(),
                0f,
                intArrayOf(
                    Color.parseColor("#38BDF8"),
                    Color.parseColor("#34D399")
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val totalWidth = width.toFloat()
        val totalHeight = height.toFloat()
        if (totalWidth <= 0f || totalHeight <= 0f) return

        val gap = totalWidth * 0.12f
        val barWidth = (totalWidth - gap * (barCount - 1)) / barCount
        val cornerRadius = barWidth / 2f
        val centerY = totalHeight / 2f

        for (i in 0 until barCount) {
            val fraction = if (isPlaying) {
                val wave = abs(sin(animationPhase * speedMultipliers[i] + phaseOffsets[i]))
                0.24f + 0.72f * wave
            } else {
                0.26f + (i % 2) * 0.14f
            }

            val barHeight = (totalHeight * fraction).coerceAtLeast(barWidth)
            val left = i * (barWidth + gap)
            val top = centerY - barHeight / 2f
            val bottom = centerY + barHeight / 2f

            barRect.set(left, top, left + barWidth, bottom)
            canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, barPaint)
        }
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
        val shouldRun = isPlaying && isAttachedToWindow && visibility == VISIBLE
        if (shouldRun) {
            if (!animator.isStarted) {
                animator.start()
            }
        } else {
            if (animator.isRunning) {
                animator.cancel()
            }
        }
    }
}
