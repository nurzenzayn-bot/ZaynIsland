package com.example.dynamicisland.data

import com.example.dynamicisland.model.BatteryAlertKind
import com.example.dynamicisland.model.IslandAccessoryState
import com.example.dynamicisland.model.IslandBatteryState
import com.example.dynamicisland.model.IslandCallState
import com.example.dynamicisland.model.IslandCommand
import com.example.dynamicisland.model.IslandDisplayMode
import com.example.dynamicisland.model.IslandDownloadState
import com.example.dynamicisland.model.IslandMediaState
import com.example.dynamicisland.model.IslandNavigationState
import com.example.dynamicisland.model.IslandNotification
import com.example.dynamicisland.model.IslandTimerState
import com.example.dynamicisland.model.MediaCommand
import com.example.dynamicisland.model.RobotCompanionState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-process reactive state bus connecting IslandNotificationListenerService,
 * DynamicIslandAccessibilityService, PowerStatusReceiver, DynamicIslandOverlayService, and MainActivity.
 */
object IslandStateBus {

    private val _isOverlayRunning = MutableStateFlow(false)
    val isOverlayRunning: StateFlow<Boolean> = _isOverlayRunning.asStateFlow()

    private val _isNotificationListenerBound = MutableStateFlow(false)
    val isNotificationListenerBound: StateFlow<Boolean> = _isNotificationListenerBound.asStateFlow()

    private val _isAccessibilityServiceConnected = MutableStateFlow(false)
    val isAccessibilityServiceConnected: StateFlow<Boolean> = _isAccessibilityServiceConnected.asStateFlow()

    private val _isFullscreenAppActive = MutableStateFlow(false)
    val isFullscreenAppActive: StateFlow<Boolean> = _isFullscreenAppActive.asStateFlow()

    private val _activeNotification = MutableStateFlow<IslandNotification?>(null)
    val activeNotification: StateFlow<IslandNotification?> = _activeNotification.asStateFlow()

    private val _activeMedia = MutableStateFlow<IslandMediaState?>(null)
    val activeMedia: StateFlow<IslandMediaState?> = _activeMedia.asStateFlow()

    private val _activeCall = MutableStateFlow(IslandCallState())
    val activeCall: StateFlow<IslandCallState> = _activeCall.asStateFlow()

    private val _activeNavigation = MutableStateFlow(IslandNavigationState())
    val activeNavigation: StateFlow<IslandNavigationState> = _activeNavigation.asStateFlow()

    private val _activeDownload = MutableStateFlow(IslandDownloadState())
    val activeDownload: StateFlow<IslandDownloadState> = _activeDownload.asStateFlow()

    private val _batteryState = MutableStateFlow(IslandBatteryState())
    val batteryState: StateFlow<IslandBatteryState> = _batteryState.asStateFlow()

    private val _accessoryState = MutableStateFlow(IslandAccessoryState())
    val accessoryState: StateFlow<IslandAccessoryState> = _accessoryState.asStateFlow()

    private val _timerState = MutableStateFlow(IslandTimerState())
    val timerState: StateFlow<IslandTimerState> = _timerState.asStateFlow()

    private val _robotState = MutableStateFlow(RobotCompanionState())
    val robotState: StateFlow<RobotCompanionState> = _robotState.asStateFlow()

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    private val _mediaVolumePercent = MutableStateFlow(50)
    val mediaVolumePercent: StateFlow<Int> = _mediaVolumePercent.asStateFlow()

    private val _preferredLiveMode = MutableStateFlow<IslandDisplayMode?>(null)
    val preferredLiveMode: StateFlow<IslandDisplayMode?> = _preferredLiveMode.asStateFlow()

    private val _mediaCommands = MutableSharedFlow<MediaCommand>(extraBufferCapacity = 16)
    val mediaCommands: SharedFlow<MediaCommand> = _mediaCommands.asSharedFlow()

    private val _dismissNotificationRequests = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val dismissNotificationRequests: SharedFlow<String> = _dismissNotificationRequests.asSharedFlow()

    private val _overlayCommands = MutableSharedFlow<IslandCommand>(extraBufferCapacity = 32)
    val overlayCommands: SharedFlow<IslandCommand> = _overlayCommands.asSharedFlow()

    fun updateRobotState(transform: (RobotCompanionState) -> RobotCompanionState) {
        _robotState.update { current ->
            transform(current).copy(updatedAtMillis = System.currentTimeMillis())
        }
    }

    fun setOverlayRunning(running: Boolean) {
        _isOverlayRunning.value = running
    }

    fun setNotificationListenerBound(bound: Boolean) {
        _isNotificationListenerBound.value = bound
    }

    fun setAccessibilityServiceConnected(connected: Boolean) {
        _isAccessibilityServiceConnected.value = connected
        if (!connected) {
            _isFullscreenAppActive.value = false
        }
    }

    fun setFullscreenAppActive(fullscreen: Boolean) {
        _isFullscreenAppActive.value = fullscreen
    }

    fun setPreferredLiveMode(mode: IslandDisplayMode?) {
        _preferredLiveMode.value = mode
    }

    fun postNotification(notification: IslandNotification) {
        _activeNotification.value = notification
    }

    fun updateNotificationSmartReplies(
        notificationKey: String,
        replies: List<String> = emptyList(),
        isGenerating: Boolean = false,
        error: String? = null
    ) {
        val current = _activeNotification.value ?: return
        if (current.key != notificationKey) return
        _activeNotification.value = current.copy(
            aiReplies = replies,
            isGeneratingAiReplies = isGenerating,
            aiReplyError = error
        )
    }

    fun clearNotification(key: String? = null) {
        val current = _activeNotification.value ?: return
        if (key == null || current.key == key) {
            _activeNotification.value = null
        }
    }

    fun updateMedia(media: IslandMediaState?) {
        _activeMedia.value = media
    }

    fun postCall(callState: IslandCallState) {
        _activeCall.value = callState
    }

    fun clearCall(key: String? = null) {
        val current = _activeCall.value
        if (!current.isActive) return
        if (key == null || current.key == key) {
            _activeCall.value = IslandCallState()
        }
    }

    fun postNavigation(navState: IslandNavigationState) {
        _activeNavigation.value = navState
    }

    fun clearNavigation(key: String? = null) {
        val current = _activeNavigation.value
        if (!current.isActive) return
        if (key == null || current.key == key) {
            _activeNavigation.value = IslandNavigationState()
        }
    }

    fun postDownload(downloadState: IslandDownloadState) {
        _activeDownload.value = downloadState
    }

    fun clearDownload(key: String? = null) {
        val current = _activeDownload.value
        if (!current.isActive) return
        if (key == null || current.key == key) {
            _activeDownload.value = IslandDownloadState()
        }
    }

    fun updateBattery(
        level: Int,
        isCharging: Boolean,
        chargeSource: String,
        triggerBanner: Boolean,
        alertKind: BatteryAlertKind = BatteryAlertKind.NONE,
        alertMessage: String = "",
        triggerThresholdAlert: Boolean = false
    ) {
        val current = _batteryState.value
        val activeAlert = triggerThresholdAlert && alertKind != BatteryAlertKind.NONE
        _batteryState.value = current.copy(
            level = level.coerceIn(0, 100),
            isCharging = isCharging,
            chargeSource = chargeSource,
            isTransientBannerActive = if (triggerBanner || activeAlert) true else current.isTransientBannerActive,
            alertKind = if (activeAlert) alertKind else if (triggerBanner) BatteryAlertKind.NONE else current.alertKind,
            alertMessage = if (activeAlert) alertMessage else if (triggerBanner) "" else current.alertMessage,
            isThresholdAlertActive = if (activeAlert) true else if (triggerBanner) false else current.isThresholdAlertActive,
            lastEventTimestamp = if (triggerBanner || activeAlert) System.currentTimeMillis() else current.lastEventTimestamp
        )
    }

    fun clearChargingBanner() {
        _batteryState.value = _batteryState.value.copy(
            isTransientBannerActive = false,
            isThresholdAlertActive = false
        )
    }

    fun postAccessoryConnected(deviceName: String, deviceTypeLabel: String) {
        _accessoryState.value = IslandAccessoryState(
            deviceName = deviceName,
            deviceTypeLabel = deviceTypeLabel,
            isTransientBannerActive = true,
            lastEventTimestamp = System.currentTimeMillis()
        )
    }

    fun clearAccessoryBanner() {
        _accessoryState.value = _accessoryState.value.copy(isTransientBannerActive = false)
    }

    fun updateTimer(state: IslandTimerState) {
        _timerState.value = state
    }

    fun setTorchOn(enabled: Boolean) {
        _isTorchOn.value = enabled
    }

    fun updateMediaVolumePercent(percent: Int) {
        _mediaVolumePercent.value = percent.coerceIn(0, 100)
    }

    fun sendMediaCommand(command: MediaCommand) {
        _mediaCommands.tryEmit(command)
    }

    fun requestDismissNotification(key: String) {
        clearNotification(key)
        clearCall(key)
        clearNavigation(key)
        clearDownload(key)
        _dismissNotificationRequests.tryEmit(key)
    }

    fun sendOverlayCommand(command: IslandCommand) {
        _overlayCommands.tryEmit(command)
    }
}
