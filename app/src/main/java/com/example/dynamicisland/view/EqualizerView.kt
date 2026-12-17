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
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dynamic multi-band audio spectrum equalizer view powered by Android Canvas + ValueAnimator.
 * Supports 5-band compact pill mode and 12-band expanded studio visualizer mode with album-tinted gradients.
 */
class EqualizerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var barCount = 5
    private var primaryColor = Color.parseColor("#38BDF8")
    private var secondaryColor = Color.parseColor("#34D399")

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val barRect = RectF()
    private val phaseOffsets = FloatArray(16) { idx -> idx * 0.72f }
    private val speedMultipliers = FloatArray(16) { idx -> 0.85f + ((idx * 37) % 10) * 0.08f }

    private var animationPhase = 0f
    private var isPlaying = false

    private val animator: ValueAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
        duration = 1050L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
        addUpdateListener { anim ->
            animationPhase = anim.animatedValue as Float
            invalidate()
        }
    }

    fun setBarCount(count: Int) {
        val safe = count.coerceIn(4, 16)
        if (barCount == safe) return
        barCount = safe
        invalidate()
    }

    fun setAccentColors(primary: Int, secondary: Int = ColorUtils.blendARGB(primary, Color.WHITE, 0.35f)) {
        if (primaryColor == primary && secondaryColor == secondary) return
        primaryColor = primary
        secondaryColor = secondary
        rebuildShader(width, height)
        invalidate()
    }

    fun setPlaying(playing: Boolean) {
        if (isPlaying == playing) return
        isPlaying = playing
        updateAnimationState()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShader(w, h)
    }

    private fun rebuildShader(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        barPaint.shader = LinearGradient(
            0f,
            h.toFloat(),
            w.toFloat(),
            0f,
            intArrayOf(primaryColor, secondaryColor),
            null,
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val totalWidth = width.toFloat()
        val totalHeight = height.toFloat()
        if (totalWidth <= 0f || totalHeight <= 0f) return

        val gapRatio = if (barCount >= 10) 0.38f else 0.28f
        val barWidth = (totalWidth / (barCount + (barCount - 1) * gapRatio)).coerceAtLeast(2f)
        val gap = barWidth * gapRatio
        val cornerRadius = barWidth / 2f
        val centerY = totalHeight / 2f

        for (i in 0 until barCount) {
            val bellWeight = 1f - abs((i - (barCount - 1) / 2f) / ((barCount + 1) / 2f)) * 0.28f
            val fraction = if (isPlaying) {
                val fundamental = abs(sin(animationPhase * speedMultipliers[i] + phaseOffsets[i]))
                val harmonic = abs(cos(animationPhase * 1.45f - phaseOffsets[i] * 0.65f))
                val combined = (fundamental * 0.68f + harmonic * 0.32f) * bellWeight
                (0.20f + 0.78f * combined).coerceIn(0.18f, 0.98f)
            } else {
                (0.22f + ((i % 3) * 0.08f)) * bellWeight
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
