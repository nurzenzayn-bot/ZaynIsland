package com.example

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dynamicisland.ai.RobotCompanionCoordinator
import com.example.dynamicisland.ai.configureAppCheck
import com.example.dynamicisland.ui.DynamicIslandScreen
import com.example.dynamicisland.ui.IslandControlViewModel
import com.example.dynamicisland.update.AppUpdateManager
import com.example.dynamicisland.util.PermissionHelper
import com.example.ui.theme.DynamicIslandTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: IslandControlViewModel by viewModels()
    private val openUpdateDialogFromIntent = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        RobotCompanionCoordinator.init(this)
        openUpdateDialogFromIntent.value =
            intent?.getBooleanExtra(AppUpdateManager.EXTRA_OPEN_UPDATE_DIALOG, false) == true

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            DynamicIslandTheme {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val updateStatus by viewModel.updateStatus.collectAsStateWithLifecycle()
                val forceOpenUpdateDialog by remember { openUpdateDialogFromIntent }
                val snackbarHostState = remember { SnackbarHostState() }
                val coroutineScope = rememberCoroutineScope()

                val postNotificationLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    viewModel.refreshPermissions()
                }

                // Refresh live permission state & resume pending APK install on return from Settings
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshPermissions()
                            viewModel.retryPendingApkInstall(onlyAfterPermissionGrant = true)
                            viewModel.checkForUpdatesIfStale()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                val showEnableOverlayHint: () -> Unit = {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            getString(R.string.toast_enable_overlay_first)
                        )
                    }
                }

                DynamicIslandScreen(
                    uiState = uiState,
                    updateStatus = updateStatus,
                    forceOpenUpdateDialog = forceOpenUpdateDialog,
                    onConsumeForceOpenUpdateDialog = {
                        openUpdateDialogFromIntent.value = false
                    },
                    snackbarHostState = snackbarHostState,
                    onToggleOverlay = { enable ->
                        val started = viewModel.setOverlayEnabled(enable)
                        if (enable && !started) {
                            showEnableOverlayHint()
                            startActivity(PermissionHelper.createOverlayPermissionIntent(context))
                        }
                    },
                    onRequestOverlayPermission = {
                        startActivity(PermissionHelper.createOverlayPermissionIntent(context))
                    },
                    onRequestNotificationListenerPermission = {
                        startActivity(PermissionHelper.createNotificationListenerIntent())
                    },
                    onRequestAccessibilityPermission = {
                        startActivity(PermissionHelper.createAccessibilitySettingsIntent())
                    },
                    onRequestPostNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenHyperOsAppSettings = {
                        startActivity(PermissionHelper.createAppDetailsIntent(context))
                    },
                    onOffsetXChange = viewModel::updateOffsetX,
                    onOffsetYChange = viewModel::updateOffsetY,
                    onWidthChange = viewModel::updateCompactWidth,
                    onHeightChange = viewModel::updateCompactHeight,
                    onApplyCenterPreset = viewModel::applyCenterPreset,
                    onApplyLeftPreset = viewModel::applyLeftPreset,
                    onApplyMiniPreset = viewModel::applyMiniPreset,
                    onApplyBelowStatusBarPreset = viewModel::applyBelowStatusBarPreset,
                    onResetGeometry = viewModel::resetGeometry,
                    onToggleShowNotifications = viewModel::setShowNotifications,
                    onToggleShowMedia = viewModel::setShowMediaControls,
                    onToggleShowCharging = viewModel::setShowChargingIndicator,
                    onToggleAutoHideIdle = viewModel::setAutoHideWhenIdle,
                    onToggleGestures = viewModel::setGestureControlsEnabled,
                    onToggleDragMode = viewModel::setDragToRepositionEnabled,
                    onToggleAmoledAntiBurnIn = viewModel::setAmoledAntiBurnInEnabled,
                    onToggleRobotCompanion = viewModel::setRobotCompanionEnabled,
                    onRobotThemeColorChange = viewModel::setRobotThemeColor,
                    onCapsuleBorderStyleChange = viewModel::setCapsuleBorderStyle,
                    onToggleAlbumGlow = viewModel::setAlbumGlowEnabled,
                    onToggleAutoHideFullscreen = viewModel::setAutoHideFullscreenEnabled,
                    onToggleRobitVoice = viewModel::setRobitVoiceEnabled,
                    onToggleHapticFeedback = viewModel::setHapticFeedbackEnabled,
                    onTogglePomodoroAutoContinue = viewModel::setPomodoroAutoContinueEnabled,
                    onToggleBatteryAlerts = viewModel::setBatteryAlertsEnabled,
                    onLowBatteryThresholdChange = viewModel::setLowBatteryThresholdPercent,
                    onToggleFullBatteryAlert = viewModel::setFullBatteryAlertEnabled,
                    onToggleAutoCheckUpdates = viewModel::setAutoCheckUpdatesEnabled,
                    onSaveGithubRepoOverride = viewModel::setGithubRepoOverride,
                    onCheckUpdatesNow = viewModel::checkForUpdatesNow,
                    onDownloadAndInstallUpdate = viewModel::downloadAndInstallUpdate,
                    onDismissUpdatePrompt = viewModel::dismissUpdatePrompt,
                    onGrantInstallPermission = {
                        startActivity(AppUpdateManager.createInstallPermissionIntent(context))
                    },
                    onRetryApkInstall = {
                        viewModel.retryPendingApkInstall(onlyAfterPermissionGrant = false)
                    },
                    onPatRobot = viewModel::patRobot,
                    onWaveRobot = viewModel::waveAndGreetRobot,
                    onAskRobot = viewModel::askRobot,
                    onStartVoiceToRobit = viewModel::startVoiceToRobit,
                    onOpenRobotInOverlay = {
                        if (!viewModel.openRobotInOverlay()) {
                            showEnableOverlayHint()
                        }
                    },
                    onStartLiveTimer = { seconds, label ->
                        if (!viewModel.startLiveTimer(seconds, label)) {
                            showEnableOverlayHint()
                        }
                    },
                    onStartPomodoro = { focusMinutes, breakMinutes ->
                        if (!viewModel.startPomodoroCycle(focusMinutes, breakMinutes)) {
                            showEnableOverlayHint()
                        }
                    },
                    onNextPomodoroPhase = {
                        if (!viewModel.nextPomodoroPhase()) {
                            showEnableOverlayHint()
                        }
                    },
                    onToggleLiveTimerPause = viewModel::toggleLiveTimerPause,
                    onAddLiveTimerMinute = viewModel::addOneMinuteLiveTimer,
                    onStopLiveTimer = viewModel::stopLiveTimer,
                    onToggleTorch = {
                        if (!viewModel.toggleTorchFromHub()) {
                            showEnableOverlayHint()
                        }
                    },
                    onOpenQuickActions = {
                        if (!viewModel.openQuickActionsOnOverlay()) {
                            showEnableOverlayHint()
                        }
                    },
                    onSendTestNotification = {
                        if (!viewModel.sendTestNotification()) {
                            showEnableOverlayHint()
                        }
                    },
                    onSimulateCharging = {
                        if (!viewModel.triggerChargingSimulation()) {
                            showEnableOverlayHint()
                        }
                    },
                    onSimulateBatteryAlert = { isLow ->
                        if (!viewModel.triggerBatteryAlertSimulation(isLow)) {
                            showEnableOverlayHint()
                        }
                    },
                    onSimulateCall = {
                        if (!viewModel.triggerCallSimulation()) {
                            showEnableOverlayHint()
                        }
                    },
                    onSimulateNavigation = {
                        if (!viewModel.triggerNavigationSimulation()) {
                            showEnableOverlayHint()
                        }
                    },
                    onSimulateDownload = {
                        if (!viewModel.triggerDownloadSimulation()) {
                            showEnableOverlayHint()
                        }
                    },
                    onToggleLiveExpand = {
                        if (!viewModel.triggerToggleExpand()) {
                            showEnableOverlayHint()
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(AppUpdateManager.EXTRA_OPEN_UPDATE_DIALOG, false)) {
            openUpdateDialogFromIntent.value = true
            viewModel.checkForUpdatesNow()
        }
    }
}
