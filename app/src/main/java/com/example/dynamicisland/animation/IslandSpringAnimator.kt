package com.example.dynamicisland.animation

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real damped harmonic spring interpolator built purely on Android SDK physics math.
 * Produces organic iOS-style Dynamic Island bounce without third-party animation libraries.
 */
class DampedSpringInterpolator(
    private val dampingRatio: Float = 0.72f,
    private val angularFrequency: Float = 14.5f
) : TimeInterpolator {

    private val endValue: Float = evaluateRaw(1f)

    private fun evaluateRaw(t: Float): Float {
        val zeta = dampingRatio.coerceIn(0.2f, 0.99f)
        val omega = angularFrequency
        val omegaD = omega * sqrt(1f - zeta * zeta)
        val decay = exp((-zeta * omega * t).toDouble()).toFloat()
        val oscillation = cos((omegaD * t).toDouble()).toFloat() +
            (zeta / sqrt(1f - zeta * zeta)) * sin((omegaD * t).toDouble()).toFloat()
        return 1f - decay * oscillation
    }

    override fun getInterpolation(input: Float): Float {
        if (input <= 0f) return 0f
        if (input >= 1f) return 1f
        val raw = evaluateRaw(input)
        return if (endValue != 0f) raw / endValue else raw
    }
}

/**
 * Coordinates smooth spring morphing of the Dynamic Island pill container's dimensions,
 * dynamic corner radius, and content crossfade using ValueAnimator.
 */
class IslandSpringAnimator {

    private var morphAnimator: ValueAnimator? = null
    private var pulseAnimator: ValueAnimator? = null

    fun animateMorph(
        pillContainer: View,
        pillBackground: GradientDrawable?,
        compactContent: View,
        expandedContent: View,
        targetWidthPx: Int,
        targetHeightPx: Int,
        targetCornerRadiusPx: Float,
        expanding: Boolean,
        durationMs: Long = if (expanding) 460L else 360L,
        onFrameUpdate: (() -> Unit)? = null,
        onComplete: (() -> Unit)? = null
    ) {
        morphAnimator?.cancel()

        val layoutParams = pillContainer.layoutParams ?: ViewGroup.LayoutParams(targetWidthPx, targetHeightPx)
        val startWidth = if (layoutParams.width > 0) layoutParams.width else pillContainer.width.coerceAtLeast(targetWidthPx)
        val startHeight = if (layoutParams.height > 0) layoutParams.height else pillContainer.height.coerceAtLeast(targetHeightPx)
        val startRadius = pillBackground?.cornerRadius ?: (startHeight / 2f)

        if (expanding) {
            expandedContent.visibility = View.VISIBLE
            expandedContent.alpha = 0f
            expandedContent.scaleX = 0.92f
            expandedContent.scaleY = 0.92f
        } else {
            compactContent.visibility = View.VISIBLE
        }

        val interpolator = if (expanding) {
            DampedSpringInterpolator(dampingRatio = 0.70f, angularFrequency = 14.0f)
        } else {
            DampedSpringInterpolator(dampingRatio = 0.82f, angularFrequency = 16.0f)
        }

        morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            this.interpolator = interpolator
            addUpdateListener { anim ->
                val springProgress = anim.animatedValue as Float
                val linearProgress = anim.animatedFraction

                val currentW = (startWidth + (targetWidthPx - startWidth) * springProgress).toInt().coerceAtLeast(40)
                val currentH = (startHeight + (targetHeightPx - startHeight) * springProgress).toInt().coerceAtLeast(24)
                val currentRadius = (startRadius + (targetCornerRadiusPx - startRadius) * springProgress).coerceAtLeast(12f)

                layoutParams.width = currentW
                layoutParams.height = currentH
                pillContainer.layoutParams = layoutParams
                pillBackground?.cornerRadius = currentRadius

                if (expanding) {
                    val compactAlpha = (1f - linearProgress * 2.6f).coerceIn(0f, 1f)
                    val expandedAlpha = ((linearProgress - 0.25f) * 1.6f).coerceIn(0f, 1f)
                    compactContent.alpha = compactAlpha
                    expandedContent.alpha = expandedAlpha
                    val scale = 0.92f + 0.08f * expandedAlpha
                    expandedContent.scaleX = scale
                    expandedContent.scaleY = scale
                } else {
                    val expandedAlpha = (1f - linearProgress * 2.8f).coerceIn(0f, 1f)
                    val compactAlpha = ((linearProgress - 0.3f) * 1.7f).coerceIn(0f, 1f)
                    expandedContent.alpha = expandedAlpha
                    compactContent.alpha = compactAlpha
                }

                onFrameUpdate?.invoke()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    layoutParams.width = targetWidthPx
                    layoutParams.height = targetHeightPx
                    pillContainer.layoutParams = layoutParams
                    pillBackground?.cornerRadius = targetCornerRadiusPx

                    if (expanding) {
                        compactContent.visibility = View.GONE
                        compactContent.alpha = 0f
                        expandedContent.visibility = View.VISIBLE
                        expandedContent.alpha = 1f
                        expandedContent.scaleX = 1f
                        expandedContent.scaleY = 1f
                    } else {
                        expandedContent.visibility = View.GONE
                        expandedContent.alpha = 0f
                        compactContent.visibility = View.VISIBLE
                        compactContent.alpha = 1f
                    }
                    onFrameUpdate?.invoke()
                    onComplete?.invoke()
                }
            })
            start()
        }
    }

    /**
     * Plays a subtle tactile spring pulse when a new notification or charger event arrives.
     */
    fun animatePulseBounce(targetView: View) {
        pulseAnimator?.cancel()
        pulseAnimator = ValueAnimator.ofFloat(1f, 1.07f, 0.98f, 1f).apply {
            duration = 380L
            addUpdateListener { anim ->
                val scale = anim.animatedValue as Float
                targetView.scaleX = scale
                targetView.scaleY = scale
            }
            start()
        }
    }

    fun cancelAll() {
        morphAnimator?.cancel()
        pulseAnimator?.cancel()
        morphAnimator = null
        pulseAnimator = null
    }
}
