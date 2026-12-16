package com.example.dynamicisland.service

import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import com.example.R
import com.example.dynamicisland.data.IslandStateBus
import com.example.dynamicisland.model.IslandNotification
import com.example.dynamicisland.model.IslandTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Handles hardware & interactive Live Activity actions for Dynamic Island:
 * - Camera2 Torch (Flashlight) without requiring CAMERA runtime permission
 * - Media Volume adjustments via AudioManager
 * - Live Countdown / Pomodoro Timer coroutine ticker with haptic finish alert
 * - Direct RemoteInput Quick Replies for messaging notifications (WhatsApp, Telegram, etc.)
 */
class IslandInteractiveController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onTimerFinishedCallback: () -> Unit
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var rearFlashCameraId: String? = null
    private var timerJob: Job? = null

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (rearFlashCameraId == null || cameraId == rearFlashCameraId) {
                IslandStateBus.setTorchOn(enabled)
            }
        }
    }

    fun initialize() {
        rearFlashCameraId = findBackFlashCameraId()
        try {
            cameraManager?.registerTorchCallback(torchCallback, mainHandler)
        } catch (_: Exception) {
            // Device may not expose a torch-capable camera (e.g. certain emulators).
        }
        syncMediaVolume()
    }

    fun release() {
        timerJob?.cancel()
        timerJob = null
        try {
            cameraManager?.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {
            // Ignore cleanup exception.
        }
    }

    fun toggleTorch(): Boolean {
        val manager = cameraManager ?: return false
        val camId = rearFlashCameraId ?: findBackFlashCameraId().also { rearFlashCameraId = it }
            ?: return false
        val nextState = !IslandStateBus.isTorchOn.value
        return try {
            manager.setTorchMode(camId, nextState)
            IslandStateBus.setTorchOn(nextState)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun adjustMediaVolume(direction: Int): Int {
        val manager = audioManager ?: return IslandStateBus.mediaVolumePercent.value
        val step = when {
            direction > 0 -> AudioManager.ADJUST_RAISE
            direction < 0 -> AudioManager.ADJUST_LOWER
            else -> AudioManager.ADJUST_SAME
        }
        try {
            manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
        } catch (_: SecurityException) {
            // Do-Not-Disturb policy may block volume adjustments in rare cases.
        }
        return syncMediaVolume()
    }

    fun syncMediaVolume(): Int {
        val manager = audioManager ?: return 50
        val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val percent = ((current * 100f) / max).toInt().coerceIn(0, 100)
        IslandStateBus.updateMediaVolumePercent(percent)
        return percent
    }

    fun startTimer(durationSeconds: Int, label: String) {
        val safeSeconds = durationSeconds.coerceAtLeast(10)
        timerJob?.cancel()
        IslandStateBus.updateTimer(
            IslandTimerState(
                isActive = true,
                isRunning = true,
                totalSeconds = safeSeconds,
                remainingSeconds = safeSeconds,
                label = label.ifBlank { context.getString(R.string.island_timer_title) },
                isFinished = false
            )
        )
        launchTimerLoop()
    }

    fun toggleTimerPause() {
        val current = IslandStateBus.timerState.value
        if (!current.isActive) return
        if (current.isFinished) {
            stopTimer()
            return
        }
        val nextRunning = !current.isRunning
        IslandStateBus.updateTimer(current.copy(isRunning = nextRunning))
        if (nextRunning) {
            launchTimerLoop()
        } else {
            timerJob?.cancel()
        }
    }

    fun addOneMinuteToTimer() {
        val current = IslandStateBus.timerState.value
        if (!current.isActive) {
            startTimer(60, context.getString(R.string.island_timer_title))
            return
        }
        val updatedRemaining = current.remainingSeconds + 60
        val updatedTotal = maxOf(current.totalSeconds, updatedRemaining)
        IslandStateBus.updateTimer(
            current.copy(
                totalSeconds = updatedTotal,
                remainingSeconds = updatedRemaining,
                isFinished = false,
                isRunning = true
            )
        )
        launchTimerLoop()
    }

    fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
        IslandStateBus.updateTimer(IslandTimerState())
    }

    fun sendQuickReply(notification: IslandNotification, replyText: String): Boolean {
        val trimmedReply = replyText.trim()
        if (trimmedReply.isEmpty()) return false
        val action = notification.replyAction ?: return false
        val remoteInput = notification.remoteInput ?: return false
        val intent = Intent()
        val results = Bundle().apply {
            putCharSequence(remoteInput.resultKey, trimmedReply)
        }
        RemoteInput.addResultsToIntent(arrayOf(remoteInput), intent, results)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)
        }
        return try {
            action.actionIntent.send(context, 0, intent)
            Toast.makeText(
                context,
                context.getString(R.string.toast_quick_reply_sent),
                Toast.LENGTH_SHORT
            ).show()
            IslandStateBus.clearNotification(notification.key)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun triggerNotificationAction(action: android.app.Notification.Action?): Boolean {
        val pendingIntent = action?.actionIntent ?: return false
        return try {
            pendingIntent.send()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openPendingIntent(pendingIntent: android.app.PendingIntent?): Boolean {
        pendingIntent ?: return false
        return try {
            pendingIntent.send()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun launchTimerLoop() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (true) {
                delay(1000L)
                val current = IslandStateBus.timerState.value
                if (!current.isActive || !current.isRunning) break
                val nextRemaining = (current.remainingSeconds - 1).coerceAtLeast(0)
                if (nextRemaining == 0) {
                    IslandStateBus.updateTimer(
                        current.copy(
                            remainingSeconds = 0,
                            isRunning = false,
                            isFinished = true
                        )
                    )
                    vibrateTimerFinished()
                    onTimerFinishedCallback()
                    break
                } else {
                    IslandStateBus.updateTimer(current.copy(remainingSeconds = nextRemaining))
                }
            }
        }
    }

    private fun vibrateTimerFinished() {
        try {
            val pattern = longArrayOf(0L, 140L, 90L, 180L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            }
        } catch (_: Exception) {
            // Safe fallback on devices without a vibrator motor.
        }
    }

    private fun findBackFlashCameraId(): String? {
        val manager = cameraManager ?: return null
        return try {
            manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }
}
