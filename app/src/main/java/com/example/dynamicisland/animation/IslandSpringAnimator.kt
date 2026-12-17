package com.example.dynamicisland.animation

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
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
 * Coordinates fluid spring morphing of the Dynamic Island pill container's dimensions,
 * dynamic corner radius, and glitch-free content crossfades.
 */
class IslandSpringAnimator {

    private var morphAnimator: ValueAnimator? = null
    private var pulseAnimator: ValueAnimator? = null
    private var bannerAnimator: ValueAnimator? = null
    private var compactSizeAnimator: ValueAnimator? = null

    private var cleanupTrackedViews: (() -> Unit)? = null

    private val easeOutCubic = PathInterpolator(0.22f, 1f, 0.36f, 1f)
    private val easeInCubic = PathInterpolator(0.4f, 0f, 1f, 1f)

    val isMorphRunning: Boolean
        get() = morphAnimator?.isRunning == true || bannerAnimator?.isRunning == true

    fun animateMorph(
        pillContainer: View,
        pillBackground: GradientDrawable?,
        compactContent: View,
        expandedContent: View,
        targetWidthPx: Int,
        targetHeightPx: Int,
        targetCornerRadiusPx: Float,
        expanding: Boolean,
        centerContent: Boolean = false,
        durationMs: Long = if (expanding) 420L else 340L,
        onComplete: (() -> Unit)? = null
    ) {
        // Cancel any conflicting animations (including compact resize & pulse bounce) cleanly
        morphAnimator?.cancel()
        bannerAnimator?.cancel()
        compactSizeAnimator?.cancel()
        pulseAnimator?.cancel()
        pillContainer.scaleX = 1f
        pillContainer.scaleY = 1f

        val safeDuration = durationMs.coerceAtLeast(1L)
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
        val startRadius = pillBackground?.cornerRadius ?: (minOf(startWidth, startHeight) / 2f)

        // Pin child content bounds during morph so text & buttons never re-wrap or squish
        // while the outer rounded capsule resizes frame-by-frame with clipToOutline="true".
        val contentGravity = if (centerContent) Gravity.CENTER else (Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        val pinnedExpandedW = if (expanding) targetWidthPx else maxOf(startWidth, expandedContent.width)
        val pinnedExpandedH = if (expanding) targetHeightPx else maxOf(startHeight, expandedContent.height)
        val pinnedCompactW = if (expanding) startWidth else targetWidthPx
        val pinnedCompactH = if (expanding) startHeight else targetHeightPx

        pinFrameChildSize(expandedContent, pinnedExpandedW, pinnedExpandedH, contentGravity)
        pinFrameChildSize(compactContent, pinnedCompactW, pinnedCompactH, contentGravity)

        // Ensure layer types stay NONE during size morphs to prevent per-frame FBO reallocation stutter
        enableHardwareLayer(compactContent, false)
        enableHardwareLayer(expandedContent, false)
        enableHardwareLayer(pillContainer, false)

        val restorePinnedChildren = {
            restoreFrameChildMatchParent(compactContent)
            restoreFrameChildMatchParent(expandedContent)
        }
        cleanupTrackedViews = restorePinnedChildren

        if (expanding) {
            compactContent.visibility = View.VISIBLE
            compactContent.alpha = 1f
            compactContent.scaleX = 1f
            compactContent.scaleY = 1f

            expandedContent.visibility = View.VISIBLE
            expandedContent.alpha = 0f
            expandedContent.scaleX = 0.90f
            expandedContent.scaleY = 0.90f
            expandedContent.translationY = -6f
        } else {
            expandedContent.visibility = View.VISIBLE
            expandedContent.alpha = 1f
            expandedContent.scaleX = 1f
            expandedContent.scaleY = 1f
            expandedContent.translationY = 0f

            compactContent.visibility = View.VISIBLE
            compactContent.alpha = 0f
            compactContent.scaleX = 0.92f
            compactContent.scaleY = 0.92f
        }

        val springInterpolator = if (expanding) {
            DampedSpringInterpolator(dampingRatio = 0.78f, angularFrequency = 13.5f)
        } else {
            DampedSpringInterpolator(dampingRatio = 0.95f, angularFrequency = 15.0f)
        }

        morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = safeDuration
            this.interpolator = TimeInterpolator { linear -> springInterpolator.getInterpolation(linear) }
            addUpdateListener { anim ->
                val springProgress = anim.animatedValue as Float
                val linearProgress = (anim.currentPlayTime.toFloat() / safeDuration.toFloat())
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
                    val compactFadeOut = 1f - easeInCubic.getInterpolation((linearProgress / 0.30f).coerceIn(0f, 1f))
                    val expandedReveal = easeOutCubic.getInterpolation(((linearProgress - 0.14f) / 0.60f).coerceIn(0f, 1f))

                    compactContent.alpha = compactFadeOut
                    expandedContent.alpha = expandedReveal
                    val scale = 0.90f + 0.10f * expandedReveal
                    expandedContent.scaleX = scale
                    expandedContent.scaleY = scale
                    expandedContent.translationY = -6f * (1f - expandedReveal)
                } else {
                    val expandedFadeOut = 1f - easeInCubic.getInterpolation((linearProgress / 0.38f).coerceIn(0f, 1f))
                    val compactReveal = easeOutCubic.getInterpolation(((linearProgress - 0.25f) / 0.58f).coerceIn(0f, 1f))

                    expandedContent.alpha = expandedFadeOut
                    val expScale = 0.90f + 0.10f * expandedFadeOut
                    expandedContent.scaleX = expScale
                    expandedContent.scaleY = expScale

                    compactContent.alpha = compactReveal
                    val compScale = 0.92f + 0.08f * compactReveal
                    compactContent.scaleX = compScale
                    compactContent.scaleY = compScale
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                    restorePinnedChildren()
                    cleanupTrackedViews = null
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled) return
                    restorePinnedChildren()
                    cleanupTrackedViews = null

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
     * Smoothly resizes an already-expanded capsule when switching live activities or modes
     * without fading the entire expanded card out to alpha=0 and blinking.
     */
    fun animateResizeExpanded(
        pillContainer: View,
        pillBackground: GradientDrawable?,
        compactContent: View,
        expandedContent: View,
        targetWidthPx: Int,
        targetHeightPx: Int,
        targetCornerRadiusPx: Float,
        centerContent: Boolean = false,
        durationMs: Long = 320L,
        onComplete: (() -> Unit)? = null
    ) {
        morphAnimator?.cancel()
        bannerAnimator?.cancel()
        compactSizeAnimator?.cancel()
        pulseAnimator?.cancel()
        pillContainer.scaleX = 1f
        pillContainer.scaleY = 1f

        val safeDuration = durationMs.coerceAtLeast(1L)
        val layoutParams = pillContainer.layoutParams ?: ViewGroup.LayoutParams(targetWidthPx, targetHeightPx)
        val startWidth = if (layoutParams.width > 0) layoutParams.width else pillContainer.width.coerceAtLeast(targetWidthPx)
        val startHeight = if (layoutParams.height > 0) layoutParams.height else pillContainer.height.coerceAtLeast(targetHeightPx)
        val startRadius = pillBackground?.cornerRadius ?: targetCornerRadiusPx

        compactContent.visibility = View.GONE
        compactContent.alpha = 0f
        expandedContent.visibility = View.VISIBLE
        expandedContent.alpha = 1f
        expandedContent.scaleX = 1f
        expandedContent.scaleY = 1f
        expandedContent.translationY = 0f

        if (startWidth == targetWidthPx && startHeight == targetHeightPx) {
            pillBackground?.cornerRadius = targetCornerRadiusPx
            onComplete?.invoke()
            return
        }

        val contentGravity = if (centerContent) Gravity.CENTER else (Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        pinFrameChildSize(expandedContent, targetWidthPx, targetHeightPx, contentGravity)
        val restorePinned = { restoreFrameChildMatchParent(expandedContent) }
        cleanupTrackedViews = restorePinned

        val spring = DampedSpringInterpolator(dampingRatio = 0.82f, angularFrequency = 14.0f)
        morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = safeDuration
            this.interpolator = TimeInterpolator { linear -> spring.getInterpolation(linear) }
            addUpdateListener { anim ->
                val p = anim.animatedValue as Float
                val curW = (startWidth + (targetWidthPx - startWidth) * p).roundToInt().coerceAtLeast(32)
                val curH = (startHeight + (targetHeightPx - startHeight) * p).roundToInt().coerceAtLeast(28)
                val curR = (startRadius + (targetCornerRadiusPx - startRadius) * p).coerceAtLeast(12f)
                if (layoutParams.width != curW || layoutParams.height != curH) {
                    layoutParams.width = curW
                    layoutParams.height = curH
                    pillContainer.layoutParams = layoutParams
                }
                pillBackground?.cornerRadius = curR
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                    restorePinned()
                    cleanupTrackedViews = null
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled) return
                    restorePinned()
                    cleanupTrackedViews = null
                    layoutParams.width = targetWidthPx
                    layoutParams.height = targetHeightPx
                    pillContainer.layoutParams = layoutParams
                    pillBackground?.cornerRadius = targetCornerRadiusPx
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
        compactSizeAnimator?.cancel()
        pulseAnimator?.cancel()

        val layoutParams = pillContainer.layoutParams ?: ViewGroup.LayoutParams(targetWidthPx, targetHeightPx)
        layoutParams.width = targetWidthPx
        layoutParams.height = targetHeightPx
        pillContainer.layoutParams = layoutParams
        pillBackground?.cornerRadius = targetCornerRadiusPx

        compactContent.visibility = View.GONE
        compactContent.alpha = 0f
        restoreFrameChildMatchParent(expandedContent)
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
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                    enableHardwareLayer(pillContainer, false)
                }

                override fun onAnimationEnd(animation: Animator) {
                    enableHardwareLayer(pillContainer, false)
                    if (cancelled) return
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
     * Plays a subtle tactile spring pulse on compact pill updates without colliding with active morphs.
     */
    fun animatePulseBounce(targetView: View) {
        if (isMorphRunning) return
        pulseAnimator?.cancel()
        val spring = DampedSpringInterpolator(dampingRatio = 0.65f, angularFrequency = 16.0f)
        pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 340L
            addUpdateListener { anim ->
                val t = anim.animatedFraction
                val wave = if (t < 0.45f) {
                    1f + 0.055f * easeOutCubic.getInterpolation(t / 0.45f)
                } else {
                    1.055f - 0.055f * spring.getInterpolation((t - 0.45f) / 0.55f)
                }
                targetView.scaleX = wave
                targetView.scaleY = wave
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                    targetView.scaleX = 1f
                    targetView.scaleY = 1f
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled) return
                    targetView.scaleX = 1f
                    targetView.scaleY = 1f
                }
            })
            start()
        }
    }

    /**
     * Smoothly resizes the compact capsule width/height (e.g., expanding gently when ROBIT speaks).
     */
    fun animateCompactSize(
        pillContainer: View,
        pillBackground: GradientDrawable?,
        targetWidthPx: Int,
        targetHeightPx: Int,
        durationMs: Long = 280L,
        onComplete: (() -> Unit)? = null
    ) {
        if (isMorphRunning) return
        compactSizeAnimator?.cancel()

        val safeDuration = durationMs.coerceAtLeast(1L)
        val layoutParams = pillContainer.layoutParams ?: ViewGroup.LayoutParams(targetWidthPx, targetHeightPx)
        val startW = if (layoutParams.width > 0) layoutParams.width else pillContainer.width.coerceAtLeast(targetWidthPx)
        val startH = if (layoutParams.height > 0) layoutParams.height else pillContainer.height.coerceAtLeast(targetHeightPx)
        if (startW == targetWidthPx && startH == targetHeightPx) {
            onComplete?.invoke()
            return
        }

        val spring = DampedSpringInterpolator(dampingRatio = 0.85f, angularFrequency = 14.0f)
        compactSizeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = safeDuration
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
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled) return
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

    private fun pinFrameChildSize(view: View, widthPx: Int, heightPx: Int, gravity: Int) {
        val lp = view.layoutParams as? FrameLayout.LayoutParams ?: return
        if (lp.width != widthPx || lp.height != heightPx || lp.gravity != gravity) {
            lp.width = widthPx
            lp.height = heightPx
            lp.gravity = gravity
            view.layoutParams = lp
        }
    }

    private fun restoreFrameChildMatchParent(view: View) {
        val lp = view.layoutParams as? FrameLayout.LayoutParams ?: return
        if (lp.width != ViewGroup.LayoutParams.MATCH_PARENT ||
            lp.height != ViewGroup.LayoutParams.MATCH_PARENT ||
            lp.gravity != FrameLayout.LayoutParams.UNSPECIFIED_GRAVITY
        ) {
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT
            lp.gravity = FrameLayout.LayoutParams.UNSPECIFIED_GRAVITY
            view.layoutParams = lp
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
        cleanupTrackedViews?.invoke()
        cleanupTrackedViews = null
    }
}
