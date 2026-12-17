package com.example.dynamicisland.ui

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput as CompatRemoteInput
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MainActivity
import com.example.R
import com.example.dynamicisland.ai.RobitVoiceCaptureActivity
import com.example.dynamicisland.ai.RobotCompanionCoordinator
import com.example.dynamicisland.data.IslandPreferencesRepository
import com.example.dynamicisland.data.IslandStateBus
import com.example.dynamicisland.model.CapsuleBorderStyle
import com.example.dynamicisland.model.IslandBatteryState
import com.example.dynamicisland.model.IslandCommand
import com.example.dynamicisland.model.IslandMediaState
import com.example.dynamicisland.model.IslandNotification
import com.example.dynamicisland.model.IslandSettings
import com.example.dynamicisland.model.IslandTimerState
import com.example.dynamicisland.model.RobotCompanionState
import com.example.dynamicisland.model.RobotThemeColor
import com.example.dynamicisland.service.DynamicIslandOverlayService
import com.example.dynamicisland.update.AppUpdateInfo
import com.example.dynamicisland.update.AppUpdateManager
import com.example.dynamicisland.update.AppUpdateStatus
import com.example.dynamicisland.util.PermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PermissionSnapshot(
    val hasOverlayPermission: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val hasAccessibilityPermission: Boolean = false,
    val hasPostNotificationsPermission: Boolean = true
)

data class IslandControlUiState(
    val settings: IslandSettings = IslandSettings(),
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val isOverlayRunning: Boolean = false,
    val isListenerBound: Boolean = false,
    val batteryState: IslandBatteryState = IslandBatteryState(),
    val timerState: IslandTimerState = IslandTimerState(),
    val isTorchOn: Boolean = false,
    val mediaVolumePercent: Int = 50,
    val activeMedia: IslandMediaState? = null,
    val activeNotification: IslandNotification? = null,
    val robotState: RobotCompanionState = RobotCompanionState(),
    val isHyperOsDevice: Boolean = false
)

class IslandControlViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = IslandPreferencesRepository.getInstance(application)
    val updateStatus: StateFlow<AppUpdateStatus> = AppUpdateManager.status

    init {
        RobotCompanionCoordinator.init(application)
        if (repository.settings.value.autoCheckUpdatesEnabled) {
            viewModelScope.launch {
                AppUpdateManager.checkForUpdates(
                    context = application,
                    userInitiated = false,
                    notifyIfFound = true
                )
            }
        }
    }
    private val permissionFlow = MutableStateFlow(readPermissions(application))

    private val listenerAndMediaFlow = combine(
        IslandStateBus.isNotificationListenerBound,
        IslandStateBus.activeMedia,
        IslandStateBus.activeNotification
    ) { bound, media, notification ->
        ListenerMediaBundle(bound, media, notification)
    }

    private val liveActivityFlow = combine(
        IslandStateBus.timerState,
        IslandStateBus.isTorchOn,
        IslandStateBus.mediaVolumePercent,
        IslandStateBus.robotState,
        listenerAndMediaFlow
    ) { timer, torch, volume, robot, listenerMedia ->
        LiveActivityBundle(timer, torch, volume, robot, listenerMedia)
    }

    val uiState: StateFlow<IslandControlUiState> = combine(
        repository.settings,
        permissionFlow,
        IslandStateBus.isOverlayRunning,
        IslandStateBus.batteryState,
        liveActivityFlow
    ) { settings, permissions, running, battery, live ->
        IslandControlUiState(
            settings = settings,
            permissions = permissions,
            isOverlayRunning = running,
            isListenerBound = live.listenerMedia.isListenerBound,
            batteryState = battery,
            timerState = live.timer,
            isTorchOn = live.torch,
            mediaVolumePercent = live.volume,
            activeMedia = live.listenerMedia.activeMedia,
            activeNotification = live.listenerMedia.activeNotification,
            robotState = live.robot,
            isHyperOsDevice = PermissionHelper.isXiaomiOrHyperOs()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = IslandControlUiState(
            settings = repository.settings.value,
            permissions = readPermissions(application),
            isOverlayRunning = IslandStateBus.isOverlayRunning.value,
            isListenerBound = IslandStateBus.isNotificationListenerBound.value,
            batteryState = IslandStateBus.batteryState.value,
            timerState = IslandStateBus.timerState.value,
            isTorchOn = IslandStateBus.isTorchOn.value,
            mediaVolumePercent = IslandStateBus.mediaVolumePercent.value,
            robotState = IslandStateBus.robotState.value,
            isHyperOsDevice = PermissionHelper.isXiaomiOrHyperOs()
        )
    )

    private data class ListenerMediaBundle(
        val isListenerBound: Boolean,
        val activeMedia: IslandMediaState?,
        val activeNotification: IslandNotification?
    )

    private data class LiveActivityBundle(
        val timer: IslandTimerState,
        val torch: Boolean,
        val volume: Int,
        val robot: RobotCompanionState,
        val listenerMedia: ListenerMediaBundle
    )

    fun refreshPermissions() {
        val context = getApplication<Application>()
        val latest = readPermissions(context)
        permissionFlow.value = latest
        val canRenderOverlay = latest.hasOverlayPermission || latest.hasAccessibilityPermission

        if (repository.settings.value.isOverlayEnabled &&
            canRenderOverlay &&
            !IslandStateBus.isOverlayRunning.value
        ) {
            DynamicIslandOverlayService.start(context)
        } else if (!canRenderOverlay && IslandStateBus.isOverlayRunning.value) {
            DynamicIslandOverlayService.stop(context)
        }
    }

    fun setOverlayEnabled(enabled: Boolean): Boolean {
        val context = getApplication<Application>()
        refreshPermissions()

        val canRenderOverlay = PermissionHelper.hasOverlayPermission(context) ||
            PermissionHelper.hasAccessibilityOverlayPermission(context)
        if (enabled && !canRenderOverlay) {
            repository.updateSettings { it.copy(isOverlayEnabled = false) }
            return false
        }

        repository.updateSettings { it.copy(isOverlayEnabled = enabled) }
        if (enabled) {
            DynamicIslandOverlayService.start(context)
        } else {
            DynamicIslandOverlayService.stop(context)
        }
        return true
    }

    fun updateOffsetX(offsetX: Int) {
        repository.updateSettings { it.copy(offsetXDp = offsetX) }
    }

    fun updateOffsetY(offsetY: Int) {
        repository.updateSettings { it.copy(offsetYDp = offsetY) }
    }

    fun updateCompactWidth(widthDp: Int) {
        repository.updateSettings { it.copy(compactWidthDp = widthDp) }
    }

    fun updateCompactHeight(heightDp: Int) {
        repository.updateSettings { it.copy(compactHeightDp = heightDp) }
    }

    fun applyCenterPreset() = repository.applyCenterPunchHolePreset()
    fun applyLeftPreset() = repository.applyLeftPunchHolePreset()
    fun applyMiniPreset() = repository.applyCompactMiniPreset()
    fun applyBelowStatusBarPreset() = repository.applyBelowStatusBarPreset()
    fun resetGeometry() = repository.resetGeometry()

    fun setShowNotifications(enabled: Boolean) {
        repository.updateSettings { it.copy(showNotifications = enabled) }
    }

    fun setShowMediaControls(enabled: Boolean) {
        repository.updateSettings { it.copy(showMediaControls = enabled) }
    }

    fun setShowChargingIndicator(enabled: Boolean) {
        repository.updateSettings { it.copy(showChargingIndicator = enabled) }
    }

    fun setAutoHideWhenIdle(enabled: Boolean) {
        repository.updateSettings { it.copy(autoHideWhenIdle = enabled) }
    }

    fun setGestureControlsEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(gestureControlsEnabled = enabled) }
    }

    fun setDragToRepositionEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(dragToRepositionEnabled = enabled) }
    }

    fun setAmoledAntiBurnInEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(amoledAntiBurnInEnabled = enabled) }
    }

    fun setRobotCompanionEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(robotCompanionEnabled = enabled) }
        if (enabled) {
            RobotCompanionCoordinator.triggerLocalGreeting()
        }
    }

    fun setRobotThemeColor(color: RobotThemeColor) {
        repository.updateSettings { it.copy(robotThemeColor = color) }
    }

    fun setCapsuleBorderStyle(style: CapsuleBorderStyle) {
        repository.updateSettings { it.copy(capsuleBorderStyle = style) }
    }

    fun setAlbumGlowEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(albumGlowEnabled = enabled) }
    }

    fun setAutoHideFullscreenEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(autoHideFullscreenEnabled = enabled) }
    }

    fun setRobitVoiceEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(robitVoiceEnabled = enabled) }
        if (!enabled) {
            RobotCompanionCoordinator.stopSpeakingVoice()
        }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(hapticFeedbackEnabled = enabled) }
    }

    fun setPomodoroAutoContinueEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(pomodoroAutoContinueEnabled = enabled) }
    }

    fun setBatteryAlertsEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(batteryAlertsEnabled = enabled) }
    }

    fun setLowBatteryThresholdPercent(percent: Int) {
        repository.updateSettings {
            it.copy(lowBatteryThresholdPercent = percent.coerceIn(10, 30))
        }
    }

    fun setFullBatteryAlertEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(fullBatteryAlertEnabled = enabled) }
    }

    fun setAutoCheckUpdatesEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(autoCheckUpdatesEnabled = enabled) }
    }

    fun setGithubRepoOverride(rawRepo: String) {
        val cleaned = if (rawRepo.isBlank()) "" else AppUpdateManager.normalizeRepoSlug(rawRepo)
            .ifBlank { rawRepo.trim() }
        repository.updateSettings { it.copy(githubRepoOverride = cleaned) }
    }

    fun dismissUpdatePrompt(versionCode: Int) {
        repository.updateSettings { it.copy(dismissedUpdateVersionCode = versionCode) }
    }

    fun checkForUpdatesNow() {
        viewModelScope.launch {
            AppUpdateManager.checkForUpdates(
                context = getApplication(),
                userInitiated = true,
                notifyIfFound = false
            )
        }
    }

    fun checkForUpdatesIfStale() {
        if (!repository.settings.value.autoCheckUpdatesEnabled) return
        viewModelScope.launch {
            AppUpdateManager.checkForUpdatesIfStale(getApplication())
        }
    }

    fun downloadAndInstallUpdate(info: AppUpdateInfo) {
        AppUpdateManager.startDownloadAndInstall(getApplication(), info)
    }

    fun retryPendingApkInstall(onlyAfterPermissionGrant: Boolean = false): Boolean {
        return AppUpdateManager.retryInstallIfReady(
            context = getApplication(),
            onlyAfterPermissionGrant = onlyAfterPermissionGrant
        )
    }

    fun patRobot() {
        if (IslandStateBus.isOverlayRunning.value) {
            IslandStateBus.sendOverlayCommand(IslandCommand.PatRobot)
        } else {
            RobotCompanionCoordinator.patRobot()
        }
    }

    fun waveAndGreetRobot() {
        RobotCompanionCoordinator.triggerLocalGreeting()
    }

    fun askRobot(prompt: String) {
        RobotCompanionCoordinator.askRobot(prompt)
    }

    fun startVoiceToRobit() {
        RobitVoiceCaptureActivity.launch(getApplication())
    }

    fun openRobotInOverlay(): Boolean {
        if (!IslandStateBus.isOverlayRunning.value) return false
        IslandStateBus.sendOverlayCommand(IslandCommand.OpenRobotAssistant)
        return true
    }

    fun startLiveTimer(durationSeconds: Int, label: String): Boolean {
        if (!IslandStateBus.isOverlayRunning.value) return false
        IslandStateBus.sendOverlayCommand(IslandCommand.StartTimer(durationSeconds, label))
        return true
    }

    fun startPomodoroCycle(focusMinutes: Int = 25, breakMinutes: Int = 5): Boolean {
        if (!IslandStateBus.isOverlayRunning.value) return false
        IslandStateBus.sendOverlayCommand(IslandCommand.StartPomodoro(focusMinutes, breakMinutes))
        return true
    }

    fun nextPomodoroPhase(): Boolean {
        if (!IslandStateBus.isOverlayRunning.value) return false
        IslandStateBus.sendOverlayCommand(IslandCommand.NextPomodoroPhase)
        return true
    }

    fun toggleLiveTimerPause() {
        IslandStateBus.sendOverlayCommand(IslandCommand.ToggleTimerPause)
    }

    fun addOneMinuteLiveTimer() {
        IslandStateBus.sendOverlayCommand(IslandCommand.AddTimerMinute)
    }

    fun stopLiveTimer() {
        IslandStateBus.sendOverlayCommand(IslandCommand.StopTimer)
    }

    fun toggleTorchFromHub(): Boolean {
        if (!IslandStateBus.isOverlayRunning.value) return false
        IslandStateBus.sendOverlayCommand(IslandCommand.ToggleTorch)
        return true
    }

    fun openQuickActionsOnOverlay(): Boolean {
        if (!IslandStateBus.isOverlayRunning.value) return false
        IslandStateBus.sendOverlayCommand(IslandCommand.OpenQuickActions)
        return true
    }

    fun sendTestNotification(): Boolean {
        val context = getApplication<Application>()
        if (!IslandStateBus.isOverlayRunning.value) return false

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            202,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val replyIntent = Intent(context, DynamicIslandOverlayService::class.java).apply {
            action = DynamicIslandOverlayService.ACTION_DEMO_REPLY
        }
        val mutableFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPendingIntent = PendingIntent.getService(context, 203, replyIntent, mutableFlags)

        if (PermissionHelper.hasPostNotificationsPermission(context) &&
            PermissionHelper.hasNotificationListenerPermission(context)
        ) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                DynamicIslandOverlayService.CHANNEL_DEMO_ID,
                context.getString(R.string.demo_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)

            val compatRemoteInput = CompatRemoteInput.Builder(DynamicIslandOverlayService.DEMO_REPLY_KEY)
                .setLabel(context.getString(R.string.island_reply_hint))
                .build()
            val replyAction = NotificationCompat.Action.Builder(
                R.drawable.ic_island_send,
                context.getString(R.string.island_cd_send_reply),
                replyPendingIntent
            )
                .addRemoteInput(compatRemoteInput)
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
                .build()

            val notif = NotificationCompat.Builder(context, DynamicIslandOverlayService.CHANNEL_DEMO_ID)
                .setSmallIcon(R.drawable.ic_island_bell)
                .setContentTitle(context.getString(R.string.demo_notification_title))
                .setContentText(context.getString(R.string.demo_notification_body))
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .addAction(replyAction)
                .build()
            manager.notify(DEMO_NOTIFICATION_ID, notif)
        } else {
            val platformRemoteInput = RemoteInput.Builder(DynamicIslandOverlayService.DEMO_REPLY_KEY)
                .setLabel(context.getString(R.string.island_reply_hint))
                .build()
            val platformAction = Notification.Action.Builder(
                R.drawable.ic_island_send,
                context.getString(R.string.island_cd_send_reply),
                replyPendingIntent
            )
                .addRemoteInput(platformRemoteInput)
                .build()

            IslandStateBus.postNotification(
                IslandNotification(
                    key = "local_test_${System.currentTimeMillis()}",
                    packageName = context.packageName,
                    appName = context.getString(R.string.app_name),
                    title = context.getString(R.string.demo_notification_title),
                    text = context.getString(R.string.demo_notification_body),
                    timestampMillis = System.currentTimeMillis(),
                    appIcon = context.getDrawable(R.drawable.ic_island_bell),
                    contentIntent = pendingIntent,
                    replyAction = platformAction,
                    remoteInput = platformRemoteInput
                )
            )
        }
        return true
    }

    fun triggerChargingSimulation(): Boolean {
        if (!IslandStateBus.isOverlayRunning.value) return false
        IslandStateBus.sendOverlayCommand(IslandCommand.SimulateChargingBanner)
        return true
    }

    fun triggerBatteryAlertSimulation(isLow: Boolean): Boolean {
        if (!IslandStateBus.isOverlayRunning.value) return false
        IslandStateBus.sendOverlayCommand(IslandCommand.SimulateBatteryAlert(isLow))
        return true
    }

    fun triggerCallSimulation(): Boolean {
        if (!IslandStateBus.isOverlayRunning.value) return false
        IslandStateBus.sendOverlayCommand(IslandCommand.SimulateIncomingCall)
        return true
    }

    fun triggerNavigationSimulation(): Boolean {
        if (!IslandStateBus.isOverlayRunning.value) return false
        IslandStateBus.sendOverlayCommand(IslandCommand.SimulateNavigation)
        return true
    }

    fun triggerDownloadSimulation(): Boolean {
        if (!IslandStateBus.isOverlayRunning.value) return false
        IslandStateBus.sendOverlayCommand(IslandCommand.SimulateDownload)
        return true
    }

    fun triggerToggleExpand(): Boolean {
        if (!IslandStateBus.isOverlayRunning.value) return false
        IslandStateBus.sendOverlayCommand(IslandCommand.ToggleExpand)
        return true
    }

    private fun readPermissions(context: Context): PermissionSnapshot {
        return PermissionSnapshot(
            hasOverlayPermission = PermissionHelper.hasOverlayPermission(context),
            hasNotificationPermission = PermissionHelper.hasNotificationListenerPermission(context),
            hasAccessibilityPermission = PermissionHelper.hasAccessibilityOverlayPermission(context),
            hasPostNotificationsPermission = PermissionHelper.hasPostNotificationsPermission(context)
        )
    }

    companion object {
        private const val DEMO_NOTIFICATION_ID = 4202
    }
}
