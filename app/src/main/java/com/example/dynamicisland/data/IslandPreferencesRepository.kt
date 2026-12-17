package com.example.dynamicisland.data

import android.content.Context
import android.content.SharedPreferences
import com.example.dynamicisland.model.CapsuleBorderStyle
import com.example.dynamicisland.model.IslandSettings
import com.example.dynamicisland.model.RobotThemeColor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight, synchronous SharedPreferences repository with reactive StateFlow synchronization
 * shared across MainActivity and DynamicIslandOverlayService.
 */
class IslandPreferencesRepository private constructor(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _settings = MutableStateFlow(readFromPrefs())
    val settings: StateFlow<IslandSettings> = _settings.asStateFlow()

    fun updateSettings(transform: (IslandSettings) -> IslandSettings) {
        val updated = transform(_settings.value).sanitized()
        _settings.value = updated
        writeToPrefs(updated)
    }

    fun resetGeometry() {
        updateSettings { current ->
            current.copy(
                offsetXDp = 0,
                offsetYDp = 8,
                compactWidthDp = 136,
                compactHeightDp = 36
            )
        }
    }

    fun applyCenterPunchHolePreset() {
        updateSettings { current ->
            current.copy(
                offsetXDp = 0,
                offsetYDp = 8,
                compactWidthDp = 136,
                compactHeightDp = 36
            )
        }
    }

    fun applyLeftPunchHolePreset() {
        updateSettings { current ->
            current.copy(
                offsetXDp = -112,
                offsetYDp = 8,
                compactWidthDp = 128,
                compactHeightDp = 34
            )
        }
    }

    fun applyCompactMiniPreset() {
        updateSettings { current ->
            current.copy(
                offsetXDp = 0,
                offsetYDp = 6,
                compactWidthDp = 112,
                compactHeightDp = 30
            )
        }
    }

    fun applyBelowStatusBarPreset() {
        updateSettings { current ->
            current.copy(
                offsetXDp = 0,
                offsetYDp = 42,
                compactWidthDp = 148,
                compactHeightDp = 36
            )
        }
    }

    private fun readFromPrefs(): IslandSettings {
        val themeName = prefs.getString(KEY_ROBOT_THEME_COLOR, RobotThemeColor.CYAN.name)
        val borderName = prefs.getString(KEY_CAPSULE_BORDER_STYLE, CapsuleBorderStyle.SUBTLE_WHITE.name)
        val themeColor = RobotThemeColor.entries.firstOrNull { it.name == themeName }
            ?: RobotThemeColor.CYAN
        val borderStyle = CapsuleBorderStyle.entries.firstOrNull { it.name == borderName }
            ?: CapsuleBorderStyle.SUBTLE_WHITE

        return IslandSettings(
            isOverlayEnabled = prefs.getBoolean(KEY_ENABLED, false),
            offsetXDp = prefs.getInt(KEY_OFFSET_X, 0),
            offsetYDp = prefs.getInt(KEY_OFFSET_Y, 8),
            compactWidthDp = prefs.getInt(KEY_WIDTH, 136),
            compactHeightDp = prefs.getInt(KEY_HEIGHT, 36),
            showNotifications = prefs.getBoolean(KEY_SHOW_NOTIFICATIONS, true),
            showMediaControls = prefs.getBoolean(KEY_SHOW_MEDIA, true),
            showChargingIndicator = prefs.getBoolean(KEY_SHOW_CHARGING, true),
            autoHideWhenIdle = prefs.getBoolean(KEY_AUTO_HIDE_IDLE, false),
            gestureControlsEnabled = prefs.getBoolean(KEY_GESTURES_ENABLED, true),
            dragToRepositionEnabled = prefs.getBoolean(KEY_DRAG_MODE_ENABLED, false),
            amoledAntiBurnInEnabled = prefs.getBoolean(KEY_AMOLED_ANTI_BURN_IN, true),
            robotCompanionEnabled = prefs.getBoolean(KEY_ROBOT_COMPANION, true),
            robotThemeColor = themeColor,
            capsuleBorderStyle = borderStyle,
            albumGlowEnabled = prefs.getBoolean(KEY_ALBUM_GLOW, true),
            autoHideFullscreenEnabled = prefs.getBoolean(KEY_AUTO_HIDE_FULLSCREEN, true),
            robitVoiceEnabled = prefs.getBoolean(KEY_ROBIT_VOICE_ENABLED, false),
            hapticFeedbackEnabled = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true),
            pomodoroAutoContinueEnabled = prefs.getBoolean(KEY_POMODORO_AUTO_CONTINUE, false),
            batteryAlertsEnabled = prefs.getBoolean(KEY_BATTERY_ALERTS_ENABLED, true),
            lowBatteryThresholdPercent = prefs.getInt(KEY_LOW_BATTERY_THRESHOLD, 20),
            fullBatteryAlertEnabled = prefs.getBoolean(KEY_FULL_BATTERY_ALERT, true),
            autoCheckUpdatesEnabled = prefs.getBoolean(KEY_AUTO_CHECK_UPDATES, true),
            githubRepoOverride = prefs.getString(KEY_GITHUB_REPO_OVERRIDE, "").orEmpty(),
            dismissedUpdateVersionCode = prefs.getInt(KEY_DISMISSED_UPDATE_CODE, 0)
        ).sanitized()
    }

    private fun writeToPrefs(settings: IslandSettings) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, settings.isOverlayEnabled)
            .putInt(KEY_OFFSET_X, settings.offsetXDp)
            .putInt(KEY_OFFSET_Y, settings.offsetYDp)
            .putInt(KEY_WIDTH, settings.compactWidthDp)
            .putInt(KEY_HEIGHT, settings.compactHeightDp)
            .putBoolean(KEY_SHOW_NOTIFICATIONS, settings.showNotifications)
            .putBoolean(KEY_SHOW_MEDIA, settings.showMediaControls)
            .putBoolean(KEY_SHOW_CHARGING, settings.showChargingIndicator)
            .putBoolean(KEY_AUTO_HIDE_IDLE, settings.autoHideWhenIdle)
            .putBoolean(KEY_GESTURES_ENABLED, settings.gestureControlsEnabled)
            .putBoolean(KEY_DRAG_MODE_ENABLED, settings.dragToRepositionEnabled)
            .putBoolean(KEY_AMOLED_ANTI_BURN_IN, settings.amoledAntiBurnInEnabled)
            .putBoolean(KEY_ROBOT_COMPANION, settings.robotCompanionEnabled)
            .putString(KEY_ROBOT_THEME_COLOR, settings.robotThemeColor.name)
            .putString(KEY_CAPSULE_BORDER_STYLE, settings.capsuleBorderStyle.name)
            .putBoolean(KEY_ALBUM_GLOW, settings.albumGlowEnabled)
            .putBoolean(KEY_AUTO_HIDE_FULLSCREEN, settings.autoHideFullscreenEnabled)
            .putBoolean(KEY_ROBIT_VOICE_ENABLED, settings.robitVoiceEnabled)
            .putBoolean(KEY_HAPTIC_FEEDBACK, settings.hapticFeedbackEnabled)
            .putBoolean(KEY_POMODORO_AUTO_CONTINUE, settings.pomodoroAutoContinueEnabled)
            .putBoolean(KEY_BATTERY_ALERTS_ENABLED, settings.batteryAlertsEnabled)
            .putInt(KEY_LOW_BATTERY_THRESHOLD, settings.lowBatteryThresholdPercent)
            .putBoolean(KEY_FULL_BATTERY_ALERT, settings.fullBatteryAlertEnabled)
            .putBoolean(KEY_AUTO_CHECK_UPDATES, settings.autoCheckUpdatesEnabled)
            .putString(KEY_GITHUB_REPO_OVERRIDE, settings.githubRepoOverride)
            .putInt(KEY_DISMISSED_UPDATE_CODE, settings.dismissedUpdateVersionCode)
            .apply()
    }

    private fun IslandSettings.sanitized(): IslandSettings = copy(
        offsetXDp = offsetXDp.coerceIn(IslandSettings.MIN_OFFSET_X, IslandSettings.MAX_OFFSET_X),
        offsetYDp = offsetYDp.coerceIn(IslandSettings.MIN_OFFSET_Y, IslandSettings.MAX_OFFSET_Y),
        compactWidthDp = compactWidthDp.coerceIn(IslandSettings.MIN_WIDTH_DP, IslandSettings.MAX_WIDTH_DP),
        compactHeightDp = compactHeightDp.coerceIn(IslandSettings.MIN_HEIGHT_DP, IslandSettings.MAX_HEIGHT_DP),
        lowBatteryThresholdPercent = lowBatteryThresholdPercent.coerceIn(10, 30),
        githubRepoOverride = githubRepoOverride.trim(),
        dismissedUpdateVersionCode = dismissedUpdateVersionCode.coerceAtLeast(0)
    )

    companion object {
        private const val PREFS_NAME = "dynamic_island_prefs"
        private const val KEY_ENABLED = "is_overlay_enabled"
        private const val KEY_OFFSET_X = "offset_x_dp"
        private const val KEY_OFFSET_Y = "offset_y_dp"
        private const val KEY_WIDTH = "compact_width_dp"
        private const val KEY_HEIGHT = "compact_height_dp"
        private const val KEY_SHOW_NOTIFICATIONS = "show_notifications"
        private const val KEY_SHOW_MEDIA = "show_media_controls"
        private const val KEY_SHOW_CHARGING = "show_charging_indicator"
        private const val KEY_AUTO_HIDE_IDLE = "auto_hide_when_idle"
        private const val KEY_GESTURES_ENABLED = "gesture_controls_enabled"
        private const val KEY_DRAG_MODE_ENABLED = "drag_to_reposition_enabled"
        private const val KEY_AMOLED_ANTI_BURN_IN = "amoled_anti_burn_in_enabled"
        private const val KEY_ROBOT_COMPANION = "robot_companion_enabled"
        private const val KEY_ROBOT_THEME_COLOR = "robot_theme_color"
        private const val KEY_CAPSULE_BORDER_STYLE = "capsule_border_style"
        private const val KEY_ALBUM_GLOW = "album_glow_enabled"
        private const val KEY_AUTO_HIDE_FULLSCREEN = "auto_hide_fullscreen_enabled"
        private const val KEY_ROBIT_VOICE_ENABLED = "robit_voice_enabled"
        private const val KEY_HAPTIC_FEEDBACK = "haptic_feedback_enabled"
        private const val KEY_POMODORO_AUTO_CONTINUE = "pomodoro_auto_continue_enabled"
        private const val KEY_BATTERY_ALERTS_ENABLED = "battery_alerts_enabled"
        private const val KEY_LOW_BATTERY_THRESHOLD = "low_battery_threshold_percent"
        private const val KEY_FULL_BATTERY_ALERT = "full_battery_alert_enabled"
        private const val KEY_AUTO_CHECK_UPDATES = "auto_check_updates_enabled"
        private const val KEY_GITHUB_REPO_OVERRIDE = "github_repo_override"
        private const val KEY_DISMISSED_UPDATE_CODE = "dismissed_update_version_code"

        @Volatile
        private var instance: IslandPreferencesRepository? = null

        fun getInstance(context: Context): IslandPreferencesRepository {
            return instance ?: synchronized(this) {
                instance ?: IslandPreferencesRepository(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}
