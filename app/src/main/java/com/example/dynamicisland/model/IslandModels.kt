package com.example.dynamicisland.model

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap
import android.graphics.drawable.Drawable

/**
 * Persistent user customization settings for the floating Dynamic Island capsule.
 */
data class IslandSettings(
    val isOverlayEnabled: Boolean = false,
    val offsetXDp: Int = 0,
    val offsetYDp: Int = 8,
    val compactWidthDp: Int = 136,
    val compactHeightDp: Int = 36,
    val showNotifications: Boolean = true,
    val showMediaControls: Boolean = true,
    val showChargingIndicator: Boolean = true,
    val autoHideWhenIdle: Boolean = false,
    val gestureControlsEnabled: Boolean = true,
    val dragToRepositionEnabled: Boolean = false,
    val amoledAntiBurnInEnabled: Boolean = true,
    val robotCompanionEnabled: Boolean = true
) {
    companion object {
        const val MIN_OFFSET_X = -160
        const val MAX_OFFSET_X = 160
        const val MIN_OFFSET_Y = 0
        const val MAX_OFFSET_Y = 64
        const val MIN_WIDTH_DP = 104
        const val MAX_WIDTH_DP = 240
        const val MIN_HEIGHT_DP = 28
        const val MAX_HEIGHT_DP = 54
    }
}

/**
 * Facial expressions rendered on the left-of-camera animated robot visor.
 */
enum class RobotMood {
    WATCHING,
    HAPPY,
    WAVE,
    THINKING,
    SPEAKING,
    MUSIC,
    CHARGING,
    LOVE,
    SLEEPY,
    ALERT
}

/**
 * Articulated hand gestures rendered on the right-of-camera robot arm during interactions.
 */
enum class RobotGesture {
    IDLE,
    WAVE,
    PEACE,
    HEART_FINGER,
    SALUTE,
    THUMBS_UP,
    CHEER,
    THINK_CHIN,
    POINT_UP
}

/**
 * Live state for the interactive Dynamic Island robot companion & AI assistant.
 */
data class RobotCompanionState(
    val mood: RobotMood = RobotMood.WATCHING,
    val gesture: RobotGesture = RobotGesture.IDLE,
    val compactSpeech: String = "Halo! Aku siap bantu",
    val isSpeaking: Boolean = false,
    val fullReply: String = "Halo! Aku asisten robotmu di Dynamic Island. Ketuk wajahku atau tanyakan apa saja!",
    val lastUserPrompt: String = "",
    val isAiThinking: Boolean = false,
    val aiError: String? = null,
    val petCount: Int = 0,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Active incoming notification captured by IslandNotificationListenerService,
 * including optional RemoteInput action for one-tap/inline Replies and whether
 * it represents a system/call activity (for smart landscape orientation behavior).
 */
data class IslandNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMillis: Long,
    val appIcon: Drawable? = null,
    val contentIntent: PendingIntent? = null,
    val replyAction: Notification.Action? = null,
    val remoteInput: RemoteInput? = null,
    val isSystemOrLiveActivity: Boolean = false
) {
    val supportsQuickReply: Boolean
        get() = replyAction != null && remoteInput != null
}

/**
 * Live active media playback state captured via MediaSessionManager.
 */
data class IslandMediaState(
    val packageName: String,
    val appName: String,
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val albumArt: Bitmap? = null,
    val appIcon: Drawable? = null,
    val sessionActivity: PendingIntent? = null
)

/**
 * Live power connection & battery telemetry state.
 */
data class IslandBatteryState(
    val level: Int = 100,
    val isCharging: Boolean = false,
    val chargeSource: String = "Baterai",
    val isTransientBannerActive: Boolean = false,
    val lastEventTimestamp: Long = 0L
)

/**
 * Transient Bluetooth/AirPods/wired audio accessory connection state.
 */
data class IslandAccessoryState(
    val deviceName: String = "",
    val deviceTypeLabel: String = "Audio Terhubung",
    val isTransientBannerActive: Boolean = false,
    val lastEventTimestamp: Long = 0L
)

/**
 * Live countdown / Pomodoro timer activity displayed directly inside the Dynamic Island.
 */
data class IslandTimerState(
    val isActive: Boolean = false,
    val isRunning: Boolean = false,
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val label: String = "Timer",
    val isFinished: Boolean = false
) {
    val formattedRemaining: String
        get() {
            val safe = remainingSeconds.coerceAtLeast(0)
            val mins = safe / 60
            val secs = safe % 60
            return String.format("%02d:%02d", mins, secs)
        }

    val progressPercent: Int
        get() = if (totalSeconds <= 0) 0 else ((remainingSeconds * 100f) / totalSeconds).toInt().coerceIn(0, 100)
}

/**
 * Priority mode rendered inside the Dynamic Island overlay.
 */
enum class IslandDisplayMode {
    IDLE,
    ROBOT,
    NOTIFICATION,
    MEDIA,
    CHARGING,
    ACCESSORY,
    TIMER,
    QUICK_ACTIONS
}

/**
 * Transport control commands dispatched from the overlay to the active MediaController.
 */
enum class MediaCommand {
    PLAY_PAUSE,
    NEXT,
    PREVIOUS
}

/**
 * Interactive commands dispatched from the Settings UI or Quick Actions to the running Overlay Service.
 */
sealed class IslandCommand {
    data object ToggleExpand : IslandCommand()
    data object SimulateChargingBanner : IslandCommand()
    data object Collapse : IslandCommand()
    data object OpenQuickActions : IslandCommand()
    data object OpenRobotAssistant : IslandCommand()
    data object PatRobot : IslandCommand()
    data class AskRobot(val prompt: String) : IslandCommand()
    data object ToggleTorch : IslandCommand()
    data class StartTimer(val durationSeconds: Int, val label: String) : IslandCommand()
    data object ToggleTimerPause : IslandCommand()
    data object AddTimerMinute : IslandCommand()
    data object StopTimer : IslandCommand()
    data class AdjustVolume(val direction: Int) : IslandCommand()
}
