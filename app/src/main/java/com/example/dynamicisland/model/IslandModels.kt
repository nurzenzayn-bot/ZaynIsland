package com.example.dynamicisland.model

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Drawable

/**
 * Accent color presets for ROBIT's animated visor eyes and Neon capsule borders.
 */
enum class RobotThemeColor(
    val colorInt: Int,
    val label: String
) {
    CYAN(Color.parseColor("#FF38BDF8"), "Cyan"),
    EMERALD(Color.parseColor("#FF34D399"), "Emerald"),
    ROSE(Color.parseColor("#FFFB7185"), "Rose"),
    GOLD(Color.parseColor("#FFFBBF24"), "Gold"),
    VIOLET(Color.parseColor("#FFA78BFA"), "Violet")
}

/**
 * Outer rim border aesthetic for the pitch-black AMOLED capsule.
 */
enum class CapsuleBorderStyle(val label: String) {
    SUBTLE_WHITE("Klasik"),
    NEON_ACCENT("Neon"),
    PURE_STEALTH("Stealth")
}

/**
 * Persistent user customization settings for the floating Robit Island capsule.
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
    val robotCompanionEnabled: Boolean = true,
    val robotThemeColor: RobotThemeColor = RobotThemeColor.CYAN,
    val capsuleBorderStyle: CapsuleBorderStyle = CapsuleBorderStyle.SUBTLE_WHITE,
    val albumGlowEnabled: Boolean = true,
    val autoHideFullscreenEnabled: Boolean = true,
    val robitVoiceEnabled: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val pomodoroAutoContinueEnabled: Boolean = false,
    val batteryAlertsEnabled: Boolean = true,
    val lowBatteryThresholdPercent: Int = 20,
    val fullBatteryAlertEnabled: Boolean = true,
    val autoCheckUpdatesEnabled: Boolean = true,
    val githubRepoOverride: String = "",
    val dismissedUpdateVersionCode: Int = 0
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
 * Facial expressions rendered on the left-of-camera animated ROBIT visor.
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
 * Articulated hand gestures rendered on the right-of-camera ROBIT arm during interactions.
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
 * Live state for the interactive Robit Island AI companion ("ROBIT").
 */
data class RobotCompanionState(
    val mood: RobotMood = RobotMood.WATCHING,
    val gesture: RobotGesture = RobotGesture.IDLE,
    val compactSpeech: String = "Halo! ROBIT siap",
    val isSpeaking: Boolean = false,
    val fullReply: String = "Halo! Aku ROBIT, asisten robotmu di Robit Island. Ketuk wajahku atau tanyakan apa saja!",
    val lastUserPrompt: String = "",
    val isAiThinking: Boolean = false,
    val aiError: String? = null,
    val petCount: Int = 0,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Active incoming notification captured by IslandNotificationListenerService,
 * including optional RemoteInput action for one-tap/inline replies and AI Smart Reply drafts.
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
    val isSystemOrLiveActivity: Boolean = false,
    val aiReplies: List<String> = emptyList(),
    val isGeneratingAiReplies: Boolean = false,
    val aiReplyError: String? = null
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
    val sessionActivity: PendingIntent? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val accentColor: Int = Color.parseColor("#FF38BDF8"),
    val albumName: String = "",
    val playbackSpeed: Float = 1f
)

/**
 * Live incoming or ongoing phone/VoIP call captured via CATEGORY_CALL notifications.
 */
data class IslandCallState(
    val key: String = "",
    val packageName: String = "",
    val appName: String = "",
    val callerName: String = "",
    val callStatus: String = "",
    val isIncoming: Boolean = false,
    val answerAction: Notification.Action? = null,
    val declineAction: Notification.Action? = null,
    val contentIntent: PendingIntent? = null,
    val callerIcon: Drawable? = null,
    val startedAtMillis: Long = 0L
) {
    val isActive: Boolean
        get() = key.isNotBlank()
}

/**
 * Live turn-by-turn navigation state extracted from Google Maps / navigation notifications.
 */
data class IslandNavigationState(
    val key: String = "",
    val packageName: String = "",
    val instruction: String = "",
    val distanceOrEta: String = "",
    val maneuverHint: String = "STRAIGHT",
    val contentIntent: PendingIntent? = null,
    val navIcon: Drawable? = null
) {
    val isActive: Boolean
        get() = key.isNotBlank()
}

/**
 * Live file download / transfer progress extracted from CATEGORY_PROGRESS or EXTRA_PROGRESS.
 */
data class IslandDownloadState(
    val key: String = "",
    val title: String = "",
    val progress: Int = 0,
    val max: Int = 100,
    val isIndeterminate: Boolean = false,
    val statusText: String = "",
    val contentIntent: PendingIntent? = null
) {
    val isActive: Boolean
        get() = key.isNotBlank()

    val percent: Int
        get() = if (max <= 0) 0 else ((progress * 100f) / max).toInt().coerceIn(0, 100)
}

/**
 * Automated battery threshold notification state.
 */
enum class BatteryAlertKind {
    NONE,
    LOW,
    FULL
}

/**
 * Live power connection, threshold alert, & battery telemetry state.
 */
data class IslandBatteryState(
    val level: Int = 100,
    val isCharging: Boolean = false,
    val chargeSource: String = "Baterai",
    val isTransientBannerActive: Boolean = false,
    val alertKind: BatteryAlertKind = BatteryAlertKind.NONE,
    val alertMessage: String = "",
    val isThresholdAlertActive: Boolean = false,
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
 * Pomodoro cycle phase for structured Focus & Break sessions inside Robit Island.
 */
enum class PomodoroPhase {
    NONE,
    FOCUS,
    SHORT_BREAK,
    LONG_BREAK
}

/**
 * Live countdown / Pomodoro cycle timer activity displayed directly inside Robit Island.
 */
data class IslandTimerState(
    val isActive: Boolean = false,
    val isRunning: Boolean = false,
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val label: String = "Timer",
    val isFinished: Boolean = false,
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.NONE,
    val pomodoroCycle: Int = 1,
    val totalPomodoroCycles: Int = 4,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5
) {
    val isPomodoro: Boolean
        get() = pomodoroPhase != PomodoroPhase.NONE

    val phaseLabel: String
        get() = when (pomodoroPhase) {
            PomodoroPhase.FOCUS -> "Fokus $pomodoroCycle/$totalPomodoroCycles"
            PomodoroPhase.SHORT_BREAK -> "Istirahat 5m"
            PomodoroPhase.LONG_BREAK -> "Istirahat Panjang"
            PomodoroPhase.NONE -> label
        }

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
 * Priority mode rendered inside the Robit Island overlay.
 */
enum class IslandDisplayMode {
    IDLE,
    ROBOT,
    CALL,
    NAVIGATION,
    DOWNLOAD,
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
sealed class MediaCommand {
    data object PLAY_PAUSE : MediaCommand()
    data object NEXT : MediaCommand()
    data object PREVIOUS : MediaCommand()
    data class SEEK_TO(val positionMs: Long) : MediaCommand()
}

/**
 * Interactive commands dispatched from the Settings UI or Quick Actions to the running Overlay Service.
 */
sealed class IslandCommand {
    data object ToggleExpand : IslandCommand()
    data object SimulateChargingBanner : IslandCommand()
    data class SimulateBatteryAlert(val isLow: Boolean) : IslandCommand()
    data object Collapse : IslandCommand()
    data object OpenQuickActions : IslandCommand()
    data object OpenRobotAssistant : IslandCommand()
    data object PatRobot : IslandCommand()
    data class AskRobot(val prompt: String) : IslandCommand()
    data object RequestVoiceToRobit : IslandCommand()
    data object CycleActiveActivity : IslandCommand()
    data class SelectActivityMode(val mode: IslandDisplayMode) : IslandCommand()
    data object SimulateIncomingCall : IslandCommand()
    data object SimulateNavigation : IslandCommand()
    data object SimulateDownload : IslandCommand()
    data object ToggleTorch : IslandCommand()
    data class StartTimer(val durationSeconds: Int, val label: String) : IslandCommand()
    data class StartPomodoro(val focusMinutes: Int = 25, val breakMinutes: Int = 5) : IslandCommand()
    data object NextPomodoroPhase : IslandCommand()
    data object ToggleTimerPause : IslandCommand()
    data object AddTimerMinute : IslandCommand()
    data object StopTimer : IslandCommand()
    data class AdjustVolume(val direction: Int) : IslandCommand()
}
