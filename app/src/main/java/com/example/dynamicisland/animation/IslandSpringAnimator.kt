package com.example.dynamicisland.animation

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Damped harmonic spring interpolator tuned for iOS-style Dynamic Island fluid motion.
 */
class DampedSpringInterpolator(
    private val dampingRatio: Float = 0.78f,
    private val angularFrequency: Float = 13.5f
) : TimeInterpolator {

    private val endValue: Float = evaluateRaw(1f)

    private fun evaluateRaw(t: Float): Float {
        val zeta = dampingRatio.coerceIn(0.25f, 0.99f)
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
 * Coordinates silky GPU-accelerated spring morphing of the Dynamic Island pill container's
 * dimensions, dynamic corner radius, subtle organic stretch, and content crossfade.
 */
class IslandSpringAnimator {

    private var morphAnimator: ValueAnimator? = null
    private var pulseAnimator: ValueAnimator? = null
    private var bannerAnimator: ValueAnimator? = null
    private var compactSizeAnimator: ValueAnimator? = null

    private val easeOutCubic = PathInterpolator(0.22f, 1f, 0.36f, 1f)
    private val easeInCubic = PathInterpolator(0.4f, 0f, 1f, 1f)

    fun animateMorph(
        pillContainer: View,
        pillBackground: GradientDrawable?,
        compactContent: View,
        expandedContent: View,
        targetWidthPx: Int,
        targetHeightPx: Int,
        targetCornerRadiusPx: Float,
        expanding: Boolean,
        durationMs: Long = if (expanding) 440L else 360L,
        onComplete: (() -> Unit)? = null
    ) {
        morphAnimator?.cancel()
        bannerAnimator?.cancel()

        val layoutParams = pillContainer.layoutParams ?: ViewGroup.LayoutParams(targetWidthPx, targetHeightPx)
        val startWidth = if (layoutParams.width > 0) {
            layoutParams.width
        } else {
            pillContainer.width.coerceAtLeast(targetWidthPx)
        }
        val startHeight = if (layoutParams.height > 0) {
            layoutParams.height
        } else {
            pillContainer.height.coerceAtLeast(targetHeightPx)
        }
        val startRadius = pillBackground?.cornerRadius ?: (startHeight / 2f)

        // Enable GPU hardware layers during morph for jitter-free alpha & scale crossfades
        enableHardwareLayer(compactContent, true)
        enableHardwareLayer(expandedContent, true)

        if (expanding) {
            expandedContent.visibility = View.VISIBLE
            expandedContent.alpha = 0f
            expandedContent.scaleX = 0.88f
            expandedContent.scaleY = 0.88f
            expandedContent.translationY = -8f
        } else {
            compactContent.visibility = View.VISIBLE
            compactContent.alpha = 0f
            compactContent.scaleX = 0.90f
            compactContent.scaleY = 0.90f
        }

        val springInterpolator = if (expanding) {
            DampedSpringInterpolator(dampingRatio = 0.76f, angularFrequency = 13.2f)
        } else {
            DampedSpringInterpolator(dampingRatio = 0.88f, angularFrequency = 14.5f)
        }

        morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            this.interpolator = TimeInterpolator { linear -> springInterpolator.getInterpolation(linear) }
            addUpdateListener { anim ->
                val springProgress = anim.animatedValue as Float
                // Fraksi linear asli (0..1) — BUKAN animatedFraction, karena nilai itu sudah
                // dikalikan interpolator spring sehingga crossfade ikut memantul / tersendat.
                val linearProgress = (anim.currentPlayTime.toFloat() / durationMs.toFloat())
                    .coerceIn(0f, 1f)

                val currentW = (startWidth + (targetWidthPx - startWidth) * springProgress)
                    .roundToInt()
                    .coerceAtLeast(32)
                val currentH = (startHeight + (targetHeightPx - startHeight) * springProgress)
                    .roundToInt()
                    .coerceAtLeast(28)
                val currentRadius = (startRadius + (targetCornerRadiusPx - startRadius) * springProgress)
                    .coerceAtLeast(12f)

                if (layoutParams.width != currentW || layoutParams.height != currentH) {
                    layoutParams.width = currentW
                    layoutParams.height = currentH
                    pillContainer.layoutParams = layoutParams
                }
                pillBackground?.cornerRadius = currentRadius

                if (expanding) {
                    val compactFadeOut = 1f - easeInCubic.getInterpolation((linearProgress / 0.34f).coerceIn(0f, 1f))
                    val expandedReveal = easeOutCubic.getInterpolation(((linearProgress - 0.16f) / 0.64f).coerceIn(0f, 1f))

                    compactContent.alpha = compactFadeOut
                    expandedContent.alpha = expandedReveal
                    val scale = 0.88f + 0.12f * expandedReveal
                    expandedContent.scaleX = scale
                    expandedContent.scaleY = scale
                    expandedContent.translationY = -8f * (1f - expandedReveal)
                } else {
                    val expandedFadeOut = 1f - easeInCubic.getInterpolation((linearProgress / 0.42f).coerceIn(0f, 1f))
                    val compactReveal = easeOutCubic.getInterpolation(((linearProgress - 0.28f) / 0.62f).coerceIn(0f, 1f))

                    expandedContent.alpha = expandedFadeOut
                    val expScale = 0.88f + 0.12f * expandedFadeOut
                    expandedContent.scaleX = expScale
                    expandedContent.scaleY = expScale

                    compactContent.alpha = compactReveal
                    val compScale = 0.90f + 0.10f * compactReveal
                    compactContent.scaleX = compScale
                    compactContent.scaleY = compScale
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                    enableHardwareLayer(compactContent, false)
                    enableHardwareLayer(expandedContent, false)
                }

                override fun onAnimationEnd(animation: Animator) {
                    enableHardwareLayer(compactContent, false)
                    enableHardwareLayer(expandedContent, false)
                    if (cancelled) return

                    layoutParams.width = targetWidthPx
                    layoutParams.height = targetHeightPx
                    pillContainer.layoutParams = layoutParams
                    pillBackground?.cornerRadius = targetCornerRadiusPx
                    pillContainer.scaleX = 1f
                    pillContainer.scaleY = 1f

                    if (expanding) {
                        compactContent.visibility = View.GONE
                        compactContent.alpha = 0f
                        compactContent.scaleX = 1f
                        compactContent.scaleY = 1f
                        expandedContent.visibility = View.VISIBLE
                        expandedContent.alpha = 1f
                        expandedContent.scaleX = 1f
                        expandedContent.scaleY = 1f
                        expandedContent.translationY = 0f
                    } else {
                        expandedContent.visibility = View.GONE
                        expandedContent.alpha = 0f
                        expandedContent.scaleX = 1f
                        expandedContent.scaleY = 1f
                        expandedContent.translationY = 0f
                        compactContent.visibility = View.VISIBLE
                        compactContent.alpha = 1f
                        compactContent.scaleX = 1f
                        compactContent.scaleY = 1f
                    }
                    onComplete?.invoke()
                }
            })
            start()
        }
    }

    /**
     * Smooth floating drop-in animation for landscape regular notification banners
     * anchored at top-center of the screen (detached from the side Dynamic Island pill).
     */
    fun animateFloatingBannerIn(
        pillContainer: View,
        pillBackground: GradientDrawable?,
        compactContent: View,
        expandedContent: View,
        targetWidthPx: Int,
        targetHeightPx: Int,
        targetCornerRadiusPx: Float
    ) {
        morphAnimator?.cancel()
        bannerAnimator?.cancel()

        val layoutParams = pillContainer.layoutParams ?: ViewGroup.LayoutParams(targetWidthPx, targetHeightPx)
        layoutParams.width = targetWidthPx
        layoutParams.height = targetHeightPx
        pillContainer.layoutParams = layoutParams
        pillBackground?.cornerRadius = targetCornerRadiusPx

        compactContent.visibility = View.GONE
        compactContent.alpha = 0f
        expandedContent.visibility = View.VISIBLE
        expandedContent.alpha = 1f
        expandedContent.scaleX = 1f
        expandedContent.scaleY = 1f
        expandedContent.translationY = 0f

        enableHardwareLayer(pillContainer, true)
        pillContainer.alpha = 0f
        pillContainer.scaleX = 0.92f
        pillContainer.scaleY = 0.92f
        pillContainer.translationY = -36f

        val spring = DampedSpringInterpolator(dampingRatio = 0.78f, angularFrequency = 14.0f)
        bannerAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 380L
            addUpdateListener { anim ->
                val raw = anim.animatedFraction
                val springVal = spring.getInterpolation(raw)
                val alphaVal = easeOutCubic.getInterpolation((raw / 0.55f).coerceIn(0f, 1f))
                pillContainer.alpha = alphaVal
                pillContainer.scaleX = 0.92f + 0.08f * springVal
                pillContainer.scaleY = 0.92f + 0.08f * springVal
                pillContainer.translationY = -36f * (1f - springVal)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) {
                    enableHardwareLayer(pillContainer, false)
                }

                override fun onAnimationEnd(animation: Animator) {
                    enableHardwareLayer(pillContainer, false)
                    pillContainer.alpha = 1f
                    pillContainer.scaleX = 1f
                    pillContainer.scaleY = 1f
                    pillContainer.translationY = 0f
                }
            })
            start()
        }
    }

    /**
     * Plays a subtle tactile spring pulse when a new notification, accessory, or charger event arrives.
     */
    fun animatePulseBounce(targetView: View) {
        pulseAnimator?.cancel()
        val spring = DampedSpringInterpolator(dampingRatio = 0.62f, angularFrequency = 16.0f)
        pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 360L
            addUpdateListener { anim ->
                val t = anim.animatedFraction
                val wave = if (t < 0.45f) {
                    1f + 0.065f * easeOutCubic.getInterpolation(t / 0.45f)
                } else {
                    1.065f - 0.065f * spring.getInterpolation((t - 0.45f) / 0.55f)
                }
                targetView.scaleX = wave
                targetView.scaleY = wave
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    targetView.scaleX = 1f
                    targetView.scaleY = 1f
                }
            })
            start()
        }
    }

    /**
     * Smoothly resizes the compact capsule width/height (e.g., expanding gently when the robot speaks).
     */
    fun animateCompactSize(
        pillContainer: View,
        pillBackground: GradientDrawable?,
        targetWidthPx: Int,
        targetHeightPx: Int,
        durationMs: Long = 280L,
        onComplete: (() -> Unit)? = null
    ) {
        if (morphAnimator?.isRunning == true || bannerAnimator?.isRunning == true) return
        compactSizeAnimator?.cancel()

        val layoutParams = pillContainer.layoutParams ?: ViewGroup.LayoutParams(targetWidthPx, targetHeightPx)
        val startW = if (layoutParams.width > 0) layoutParams.width else pillContainer.width.coerceAtLeast(targetWidthPx)
        val startH = if (layoutParams.height > 0) layoutParams.height else pillContainer.height.coerceAtLeast(targetHeightPx)
        if (startW == targetWidthPx && startH == targetHeightPx) return

        val spring = DampedSpringInterpolator(dampingRatio = 0.82f, angularFrequency = 14.0f)
        compactSizeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            this.interpolator = TimeInterpolator { linear -> spring.getInterpolation(linear) }
            addUpdateListener { anim ->
                val p = anim.animatedValue as Float
                val curW = (startW + (targetWidthPx - startW) * p).roundToInt().coerceAtLeast(32)
                val curH = (startH + (targetHeightPx - startH) * p).roundToInt().coerceAtLeast(28)
                if (layoutParams.width != curW || layoutParams.height != curH) {
                    layoutParams.width = curW
                    layoutParams.height = curH
                    pillContainer.layoutParams = layoutParams
                }
                pillBackground?.cornerRadius = minOf(curW, curH) / 2f
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    layoutParams.width = targetWidthPx
                    layoutParams.height = targetHeightPx
                    pillContainer.layoutParams = layoutParams
                    pillBackground?.cornerRadius = minOf(targetWidthPx, targetHeightPx) / 2f
                    onComplete?.invoke()
                }
            })
            start()
        }
    }

    private fun enableHardwareLayer(view: View, enabled: Boolean) {
        val targetType = if (enabled) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE
        if (view.layerType != targetType) {
            view.setLayerType(targetType, null)
        }
    }

    fun cancelAll() {
        morphAnimator?.cancel()
        pulseAnimator?.cancel()
        bannerAnimator?.cancel()
        compactSizeAnimator?.cancel()
        morphAnimator = null
        pulseAnimator = null
        bannerAnimator = null
        compactSizeAnimator = null
    }
}
