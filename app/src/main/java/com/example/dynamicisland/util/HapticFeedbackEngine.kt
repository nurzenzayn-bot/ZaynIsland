package com.example.dynamicisland.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import com.example.dynamicisland.data.IslandPreferencesRepository

/**
 * Distinct tactile feedback profiles for Robit Island interactions and alerts.
 */
enum class HapticPulse {
    TICK,
    EXPAND,
    LONG_PRESS,
    SUCCESS,
    ALERT
}

/**
 * Centralized tactile engine honoring the user's haptic preference across View touches and background events.
 */
object HapticFeedbackEngine {

    fun performViewPulse(view: View?, pulse: HapticPulse = HapticPulse.TICK) {
        val ctx = view?.context ?: return
        if (!isEnabled(ctx)) return

        val performedViaView = if (view.isAttachedToWindow) {
            val constant = when (pulse) {
                HapticPulse.TICK -> HapticFeedbackConstants.KEYBOARD_TAP
                HapticPulse.EXPAND -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                }
                HapticPulse.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
                HapticPulse.SUCCESS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.CONTEXT_CLICK
                }
                HapticPulse.ALERT -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.REJECT
                } else {
                    HapticFeedbackConstants.LONG_PRESS
                }
            }
            view.performHapticFeedback(constant)
        } else {
            false
        }

        if (!performedViaView || pulse == HapticPulse.SUCCESS || pulse == HapticPulse.ALERT) {
            performSystemPulse(ctx, pulse)
        }
    }

    fun performSystemPulse(context: Context, pulse: HapticPulse) {
        if (!isEnabled(context)) return
        val vibrator = resolveVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return

        try {
            val effect = when (pulse) {
                HapticPulse.TICK -> VibrationEffect.createOneShot(14L, 90)
                HapticPulse.EXPAND -> VibrationEffect.createOneShot(22L, 130)
                HapticPulse.LONG_PRESS -> VibrationEffect.createOneShot(32L, 175)
                HapticPulse.SUCCESS -> VibrationEffect.createWaveform(
                    longArrayOf(0L, 45L, 55L, 70L),
                    intArrayOf(0, 140, 0, 200),
                    -1
                )
                HapticPulse.ALERT -> VibrationEffect.createWaveform(
                    longArrayOf(0L, 90L, 70L, 120L, 70L, 90L),
                    intArrayOf(0, 180, 0, 220, 0, 180),
                    -1
                )
            }
            vibrator.vibrate(effect)
        } catch (_: Exception) {
            // Safe fallback on emulators or devices restricting vibration.
        }
    }

    private fun isEnabled(context: Context): Boolean {
        return IslandPreferencesRepository.getInstance(context).settings.value.hapticFeedbackEnabled
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
