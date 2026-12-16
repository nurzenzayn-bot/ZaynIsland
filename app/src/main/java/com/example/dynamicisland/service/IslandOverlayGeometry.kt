package com.example.dynamicisland.service

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.Surface
import android.view.WindowInsets
import android.view.WindowManager
import com.example.dynamicisland.model.IslandDisplayMode
import com.example.dynamicisland.model.IslandNotification
import com.example.dynamicisland.model.IslandSettings

/**
 * Computes responsive portrait, landscape floating banner, and landscape vertical side-edge
 * dimensions, DisplayCutout punch-hole side detection, and WindowManager placement coordinates.
 */
class IslandOverlayGeometry(
    private val context: Context,
    private val windowManager: WindowManager
) {

    fun isLandscapeMode(): Boolean {
        return context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    fun isFloatingBannerNotification(
        mode: IslandDisplayMode,
        notification: IslandNotification?
    ): Boolean {
        return isLandscapeMode() &&
            mode == IslandDisplayMode.NOTIFICATION &&
            notification?.isSystemOrLiveActivity != true
    }

    fun isCutoutOnRightSide(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cutout = windowManager.currentWindowMetrics.windowInsets.displayCutout
            if (cutout != null) {
                if (cutout.safeInsetRight > cutout.safeInsetLeft) return true
                if (cutout.safeInsetLeft > cutout.safeInsetRight) return false
                val rect = cutout.boundingRects.firstOrNull()
                if (rect != null) {
                    val width = windowManager.currentWindowMetrics.bounds.width()
                    if (width > 0) return rect.centerX() > width / 2
                }
            }
        }

        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val cutout = display?.cutout
            if (cutout != null) {
                if (cutout.safeInsetRight > cutout.safeInsetLeft) return true
                if (cutout.safeInsetLeft > cutout.safeInsetRight) return false
            }
        }

        return when (display?.rotation) {
            Surface.ROTATION_270 -> true
            Surface.ROTATION_90 -> false
            else -> false
        }
    }

    fun computeCompactWidthPx(
        settings: IslandSettings,
        isRobotSpeaking: Boolean = false,
        hasSecondaryBadge: Boolean = false
    ): Int {
        return if (isLandscapeMode()) {
            dpToPx(settings.compactHeightDp)
        } else {
            val baseDp = when {
                isRobotSpeaking -> maxOf(settings.compactWidthDp, 204)
                hasSecondaryBadge -> maxOf(settings.compactWidthDp, 152)
                else -> settings.compactWidthDp
            }
            dpToPx(baseDp)
        }
    }

    fun computeCompactHeightPx(
        settings: IslandSettings,
        hasSecondaryBadge: Boolean = false
    ): Int {
        return if (isLandscapeMode()) {
            val baseDp = if (hasSecondaryBadge) maxOf(settings.compactWidthDp, 152) else settings.compactWidthDp
            dpToPx(baseDp)
        } else {
            dpToPx(settings.compactHeightDp)
        }
    }

    fun computeExpandedWidthPx(
        mode: IslandDisplayMode,
        isFloatingBanner: Boolean,
        isUsingAccessibilityLayer: Boolean,
        settings: IslandSettings
    ): Int {
        val screenW = context.resources.displayMetrics.widthPixels
        return when {
            isFloatingBanner -> {
                (screenW * 0.58f).toInt().coerceIn(dpToPx(308), dpToPx(420))
            }
            isLandscapeMode() -> {
                val baseDp = when (mode) {
                    IslandDisplayMode.NOTIFICATION -> 212
                    IslandDisplayMode.MEDIA -> 204
                    IslandDisplayMode.CALL -> 204
                    IslandDisplayMode.NAVIGATION -> 208
                    IslandDisplayMode.DOWNLOAD -> 204
                    IslandDisplayMode.CHARGING -> 184
                    IslandDisplayMode.ACCESSORY -> 192
                    IslandDisplayMode.TIMER -> 196
                    IslandDisplayMode.QUICK_ACTIONS -> 204
                    IslandDisplayMode.ROBOT -> 208
                    IslandDisplayMode.IDLE -> 188
                }
                val maxAllowed = (screenW * 0.44f).toInt().coerceAtLeast(dpToPx(176))
                (dpToPx(baseDp) + computeLandscapeCutoutSidePaddingPx(isUsingAccessibilityLayer, settings))
                    .coerceAtMost(maxAllowed)
            }
            else -> {
                val marginPx = dpToPx(24)
                val maxPillWidth = dpToPx(360)
                (screenW - marginPx).coerceIn(dpToPx(284), maxPillWidth)
            }
        }
    }

    fun computeExpandedHeightPx(
        mode: IslandDisplayMode,
        hasQuickReplies: Boolean,
        isFloatingBanner: Boolean,
        isUsingAccessibilityLayer: Boolean,
        settings: IslandSettings,
        hasSwitcherStrip: Boolean = false,
        hasMediaSeekbar: Boolean = false
    ): Int {
        val screenH = context.resources.displayMetrics.heightPixels
        val switcherExtraDp = if (hasSwitcherStrip) 32 else 0
        return when {
            isFloatingBanner -> {
                dpToPx((if (hasQuickReplies) 208 else 134) + switcherExtraDp)
            }
            isLandscapeMode() -> {
                val baseDp = when (mode) {
                    IslandDisplayMode.NOTIFICATION -> 228
                    IslandDisplayMode.MEDIA -> 276
                    IslandDisplayMode.CALL -> 226
                    IslandDisplayMode.NAVIGATION -> 218
                    IslandDisplayMode.DOWNLOAD -> 220
                    IslandDisplayMode.CHARGING -> 192
                    IslandDisplayMode.ACCESSORY -> 216
                    IslandDisplayMode.TIMER -> 246
                    IslandDisplayMode.QUICK_ACTIONS -> 250
                    IslandDisplayMode.ROBOT -> 248
                    IslandDisplayMode.IDLE -> 212
                }
                val maxAllowed = (screenH - dpToPx(24)).coerceAtLeast(dpToPx(176))
                dpToPx(baseDp + switcherExtraDp).coerceAtMost(maxAllowed)
            }
            else -> {
                val baseDp = when (mode) {
                    IslandDisplayMode.NOTIFICATION -> if (hasQuickReplies) 216 else 142
                    IslandDisplayMode.MEDIA -> if (hasMediaSeekbar) 174 else 144
                    IslandDisplayMode.CALL -> 132
                    IslandDisplayMode.NAVIGATION -> 130
                    IslandDisplayMode.DOWNLOAD -> 144
                    IslandDisplayMode.CHARGING -> 98
                    IslandDisplayMode.ACCESSORY -> 96
                    IslandDisplayMode.TIMER -> 144
                    IslandDisplayMode.QUICK_ACTIONS -> 162
                    IslandDisplayMode.ROBOT -> 230
                    IslandDisplayMode.IDLE -> 76
                }
                dpToPx(baseDp + switcherExtraDp) + computePortraitPunchHoleTopPaddingPx(isUsingAccessibilityLayer, settings)
            }
        }
    }

    fun computeExpandedCornerRadiusPx(isFloatingBanner: Boolean): Float {
        return dpToPx(if (isFloatingBanner) 24 else 28).toFloat()
    }

    fun applyWindowPlacement(
        params: WindowManager.LayoutParams,
        settings: IslandSettings,
        expanded: Boolean,
        isFloatingBanner: Boolean,
        isUsingAccessibilityLayer: Boolean
    ) {
        if (isLandscapeMode()) {
            if (isFloatingBanner) {
                params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                params.x = 0
                params.y = if (isUsingAccessibilityLayer) {
                    dpToPx(12)
                } else {
                    maxOf(dpToPx(12), getStatusBarHeightPx(defaultZero = true) + dpToPx(6))
                }
            } else {
                val rightSide = isCutoutOnRightSide()
                params.gravity = (if (rightSide) Gravity.RIGHT else Gravity.LEFT) or Gravity.CENTER_VERTICAL
                val edgeOffset = computeLandscapeEdgeOffsetPx(settings, expanded, isUsingAccessibilityLayer)
                params.x = edgeOffset
                // In landscape, offsetXDp acts as subtle vertical fine-tuning along the side edge
                params.y = dpToPx(settings.offsetXDp.coerceIn(-100, 100))
            }
        } else {
            params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            params.x = if (expanded) 0 else dpToPx(settings.offsetXDp)
            params.y = computePortraitWindowY(settings, expanded, isUsingAccessibilityLayer)
        }
    }

    fun computePortraitWindowY(
        settings: IslandSettings,
        expanded: Boolean,
        isUsingAccessibilityLayer: Boolean
    ): Int {
        val userY = dpToPx(settings.offsetYDp)
        if (!expanded || isUsingAccessibilityLayer) return userY
        return maxOf(userY, getStatusBarHeightPx(defaultZero = false) + dpToPx(6))
    }

    fun computePortraitPunchHoleTopPaddingPx(
        isUsingAccessibilityLayer: Boolean,
        settings: IslandSettings
    ): Int {
        if (!isUsingAccessibilityLayer || isLandscapeMode()) return 0
        if (settings.offsetYDp >= 18) return 0
        val extraDp = ((18 - settings.offsetYDp) * 0.6f).toInt().coerceIn(0, 10)
        return dpToPx(extraDp)
    }

    fun computeLandscapeCutoutSidePaddingPx(
        isUsingAccessibilityLayer: Boolean,
        settings: IslandSettings
    ): Int {
        if (!isUsingAccessibilityLayer || !isLandscapeMode()) return 0
        if (settings.offsetYDp >= 18) return 0
        val extraDp = ((18 - settings.offsetYDp) * 0.6f).toInt().coerceIn(0, 10)
        return dpToPx(extraDp)
    }

    private fun computeLandscapeEdgeOffsetPx(
        settings: IslandSettings,
        expanded: Boolean,
        isUsingAccessibilityLayer: Boolean
    ): Int {
        val userEdge = dpToPx(settings.offsetYDp)
        if (isUsingAccessibilityLayer) return userEdge
        val sideCutoutInset = getLandscapeCutoutEdgeInsetPx()
        val clearance = if (expanded) sideCutoutInset + dpToPx(6) else sideCutoutInset
        return maxOf(userEdge, clearance)
    }

    private fun getLandscapeCutoutEdgeInsetPx(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cutout = windowManager.currentWindowMetrics.windowInsets.displayCutout
            if (cutout != null) {
                val sideInset = if (isCutoutOnRightSide()) cutout.safeInsetRight else cutout.safeInsetLeft
                if (sideInset > 0) return sideInset
            }
        }
        return dpToPx(8)
    }

    fun getStatusBarHeightPx(defaultZero: Boolean): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val top = windowManager.currentWindowMetrics.windowInsets
                .getInsets(WindowInsets.Type.statusBars()).top
            if (top > 0) return top
            if (defaultZero) return 0
        }
        val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        if (resId > 0) {
            val dimenPx = context.resources.getDimensionPixelSize(resId)
            if (dimenPx > 0) return dimenPx
        }
        return if (defaultZero) 0 else dpToPx(36)
    }

    fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    fun dpToPxF(dp: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            context.resources.displayMetrics
        )
    }

    fun pxToDp(px: Int): Int {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        return (px / density).toInt()
    }
}
