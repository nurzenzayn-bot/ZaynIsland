package com.example.dynamicisland.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.dynamicisland.model.CapsuleBorderStyle
import com.example.dynamicisland.model.IslandDisplayMode
import com.example.dynamicisland.model.IslandSettings
import com.example.dynamicisland.model.RobotCompanionState
import com.example.dynamicisland.model.RobotGesture
import com.example.dynamicisland.model.RobotMood
import com.example.dynamicisland.model.RobotThemeColor
import com.example.dynamicisland.update.AppUpdateInfo
import com.example.dynamicisland.update.AppUpdateStatus
import com.example.dynamicisland.view.RobotArmView
import com.example.dynamicisland.view.RobotFaceView
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureBlackPill
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun DynamicIslandScreen(
    uiState: IslandControlUiState,
    updateStatus: AppUpdateStatus,
    forceOpenUpdateDialog: Boolean,
    onConsumeForceOpenUpdateDialog: () -> Unit,
    snackbarHostState: SnackbarHostState,
    onToggleOverlay: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationListenerPermission: () -> Unit,
    onRequestAccessibilityPermission: () -> Unit,
    onRequestPostNotificationPermission: () -> Unit,
    onOpenHyperOsAppSettings: () -> Unit,
    onOffsetXChange: (Int) -> Unit,
    onOffsetYChange: (Int) -> Unit,
    onWidthChange: (Int) -> Unit,
    onHeightChange: (Int) -> Unit,
    onApplyCenterPreset: () -> Unit,
    onApplyLeftPreset: () -> Unit,
    onApplyMiniPreset: () -> Unit,
    onApplyBelowStatusBarPreset: () -> Unit,
    onResetGeometry: () -> Unit,
    onToggleShowNotifications: (Boolean) -> Unit,
    onToggleShowMedia: (Boolean) -> Unit,
    onToggleShowCharging: (Boolean) -> Unit,
    onToggleAutoHideIdle: (Boolean) -> Unit,
    onToggleGestures: (Boolean) -> Unit,
    onToggleDragMode: (Boolean) -> Unit,
    onToggleAmoledAntiBurnIn: (Boolean) -> Unit,
    onToggleRobotCompanion: (Boolean) -> Unit,
    onRobotThemeColorChange: (RobotThemeColor) -> Unit,
    onCapsuleBorderStyleChange: (CapsuleBorderStyle) -> Unit,
    onToggleAlbumGlow: (Boolean) -> Unit,
    onToggleAutoHideFullscreen: (Boolean) -> Unit,
    onToggleRobitVoice: (Boolean) -> Unit,
    onToggleHapticFeedback: (Boolean) -> Unit,
    onTogglePomodoroAutoContinue: (Boolean) -> Unit,
    onToggleBatteryAlerts: (Boolean) -> Unit,
    onLowBatteryThresholdChange: (Int) -> Unit,
    onToggleFullBatteryAlert: (Boolean) -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onSaveGithubRepoOverride: (String) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onDownloadAndInstallUpdate: (AppUpdateInfo) -> Unit,
    onDismissUpdatePrompt: (Int) -> Unit,
    onGrantInstallPermission: () -> Unit,
    onRetryApkInstall: () -> Unit,
    onPatRobot: () -> Unit,
    onWaveRobot: () -> Unit,
    onAskRobot: (String) -> Unit,
    onStartVoiceToRobit: () -> Unit,
    onOpenRobotInOverlay: () -> Unit,
    onStartLiveTimer: (Int, String) -> Unit,
    onStartPomodoro: (Int, Int) -> Unit,
    onNextPomodoroPhase: () -> Unit,
    onToggleLiveTimerPause: () -> Unit,
    onAddLiveTimerMinute: () -> Unit,
    onStopLiveTimer: () -> Unit,
    onToggleTorch: () -> Unit,
    onOpenQuickActions: () -> Unit,
    onSendTestNotification: () -> Unit,
    onSimulateCharging: () -> Unit,
    onSimulateBatteryAlert: (Boolean) -> Unit,
    onSimulateCall: () -> Unit,
    onSimulateNavigation: () -> Unit,
    onSimulateDownload: () -> Unit,
    onToggleLiveExpand: () -> Unit
) {
    var manualOpenUpdateDialog by remember { mutableStateOf(false) }

    val shouldAutoShowDialog = when (updateStatus) {
        is AppUpdateStatus.UpdateAvailable ->
            forceOpenUpdateDialog ||
                manualOpenUpdateDialog ||
                updateStatus.info.versionCode > uiState.settings.dismissedUpdateVersionCode
        is AppUpdateStatus.ReadyToInstall ->
            forceOpenUpdateDialog || manualOpenUpdateDialog || updateStatus.needsInstallPermission
        else -> false
    }

    if (shouldAutoShowDialog) {
        AppUpdateModalDialog(
            updateStatus = updateStatus,
            onDismiss = { versionCode ->
                manualOpenUpdateDialog = false
                onConsumeForceOpenUpdateDialog()
                onDismissUpdatePrompt(versionCode)
            },
            onDownloadAndInstall = onDownloadAndInstallUpdate,
            onGrantInstallPermission = onGrantInstallPermission,
            onRetryInstall = onRetryApkInstall
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 80.dp)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.background
                        )
                    )
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            val tabs = remember { SettingsTabGroup.entries }
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
            val tabScope = rememberCoroutineScope()
            val accentColor = Color(uiState.settings.robotThemeColor.colorInt)

            val missingCriticalPerm = !uiState.permissions.hasOverlayPermission ||
                !uiState.permissions.hasNotificationPermission
            val hasUpdateReady = updateStatus is AppUpdateStatus.UpdateAvailable ||
                updateStatus is AppUpdateStatus.ReadyToInstall
            val robitActive = uiState.timerState.isActive || uiState.isTorchOn

            val tabBadges = remember(missingCriticalPerm, hasUpdateReady, robitActive) {
                mapOf(
                    SettingsTabGroup.ROBIT to if (robitActive) ElectricCyan else null,
                    SettingsTabGroup.SYSTEM to when {
                        hasUpdateReady -> EmeraldGlow
                        missingCriticalPerm -> AmberWarning
                        else -> null
                    }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = innerPadding.calculateTopPadding() + 10.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HeaderSection(
                        isRunning = uiState.isOverlayRunning,
                        onToggleStatus = { onToggleOverlay(!uiState.isOverlayRunning) }
                    )

                    AppUpdateAvailableBanner(
                        updateStatus = updateStatus,
                        onOpenDetails = { manualOpenUpdateDialog = true },
                        onDownloadAndInstall = onDownloadAndInstallUpdate,
                        onGrantInstallPermission = onGrantInstallPermission,
                        onRetryInstall = onRetryApkInstall
                    )

                }

                Spacer(modifier = Modifier.height(12.dp))

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    val pageContentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = innerPadding.calculateBottomPadding() + 104.dp
                    )

                    when (tabs[page]) {
                        SettingsTabGroup.HOME -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = pageContentPadding,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item(key = "master_toggle") {
                                    MasterToggleCard(
                                        isEnabled = uiState.isOverlayRunning,
                                        hasOverlayPermission = uiState.permissions.hasOverlayPermission,
                                        onToggle = onToggleOverlay
                                    )
                                }

                                item(key = "preview_stage") {
                                    InteractiveIslandPreviewCard(
                                        settings = uiState.settings,
                                        batteryLevel = uiState.batteryState.level,
                                        robotState = uiState.robotState
                                    )
                                }

                                item(key = "live_tester") {
                                    LiveTesterCard(
                                        isOverlayRunning = uiState.isOverlayRunning,
                                        onSendTestNotification = onSendTestNotification,
                                        onSimulateCharging = onSimulateCharging,
                                        onSimulateBatteryAlert = onSimulateBatteryAlert,
                                        onSimulateCall = onSimulateCall,
                                        onSimulateNavigation = onSimulateNavigation,
                                        onSimulateDownload = onSimulateDownload,
                                        onOpenQuickActions = onOpenQuickActions,
                                        onStartQuickTimer = { onStartLiveTimer(60, "Timer 1 Menit") },
                                        onStartPomodoro = { onStartPomodoro(25, 5) },
                                        onToggleLiveExpand = onToggleLiveExpand
                                    )
                                }
                            }
                        }

                        SettingsTabGroup.ROBIT -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = pageContentPadding,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item(key = "robot_assistant") {
                                    RobotAssistantCard(
                                        robotState = uiState.robotState,
                                        robotThemeColor = uiState.settings.robotThemeColor,
                                        isRobotEnabled = uiState.settings.robotCompanionEnabled,
                                        isOverlayRunning = uiState.isOverlayRunning,
                                        onToggleEnabled = onToggleRobotCompanion,
                                        onPatRobot = onPatRobot,
                                        onWaveRobot = onWaveRobot,
                                        onAskRobot = onAskRobot,
                                        onVoiceToRobit = onStartVoiceToRobit,
                                        onOpenInOverlay = onOpenRobotInOverlay
                                    )
                                }

                                item(key = "live_hub") {
                                    LiveActivityHubCard(
                                        isOverlayRunning = uiState.isOverlayRunning,
                                        timerState = uiState.timerState,
                                        isTorchOn = uiState.isTorchOn,
                                        onStartTimer = onStartLiveTimer,
                                        onStartPomodoro = onStartPomodoro,
                                        onNextPomodoroPhase = onNextPomodoroPhase,
                                        onToggleTimerPause = onToggleLiveTimerPause,
                                        onAddTimerMinute = onAddLiveTimerMinute,
                                        onStopTimer = onStopLiveTimer,
                                        onToggleTorch = onToggleTorch,
                                        onOpenQuickActions = onOpenQuickActions
                                    )
                                }
                            }
                        }

                        SettingsTabGroup.APPEARANCE -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = pageContentPadding,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item(key = "appearance_studio") {
                                    AppearanceStudioCard(
                                        settings = uiState.settings,
                                        onThemeColorChange = onRobotThemeColorChange,
                                        onBorderStyleChange = onCapsuleBorderStyleChange,
                                        onToggleAlbumGlow = onToggleAlbumGlow,
                                        onToggleAmoledAntiBurnIn = onToggleAmoledAntiBurnIn
                                    )
                                }

                                item(key = "geometry_studio") {
                                    GeometryStudioCard(
                                        settings = uiState.settings,
                                        onOffsetXChange = onOffsetXChange,
                                        onOffsetYChange = onOffsetYChange,
                                        onWidthChange = onWidthChange,
                                        onHeightChange = onHeightChange,
                                        onApplyCenterPreset = onApplyCenterPreset,
                                        onApplyLeftPreset = onApplyLeftPreset,
                                        onApplyMiniPreset = onApplyMiniPreset,
                                        onApplyBelowStatusBarPreset = onApplyBelowStatusBarPreset,
                                        onResetGeometry = onResetGeometry
                                    )
                                }
                            }
                        }

                        SettingsTabGroup.FEATURES -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = pageContentPadding,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item(key = "modules_media") {
                                    ModulesAndMediaCard(
                                        settings = uiState.settings,
                                        onToggleRobotCompanion = onToggleRobotCompanion,
                                        onToggleRobitVoice = onToggleRobitVoice,
                                        onToggleShowNotifications = onToggleShowNotifications,
                                        onToggleShowMedia = onToggleShowMedia,
                                        onToggleShowCharging = onToggleShowCharging
                                    )
                                }

                                item(key = "behavior_gestures") {
                                    BehaviorAndGesturesCard(
                                        settings = uiState.settings,
                                        onToggleGestures = onToggleGestures,
                                        onToggleDragMode = onToggleDragMode,
                                        onToggleAutoHideFullscreen = onToggleAutoHideFullscreen,
                                        onToggleAutoHideIdle = onToggleAutoHideIdle
                                    )
                                }

                                item(key = "battery_haptic") {
                                    BatteryGuardAndHapticCard(
                                        settings = uiState.settings,
                                        onToggleBatteryAlerts = onToggleBatteryAlerts,
                                        onLowBatteryThresholdChange = onLowBatteryThresholdChange,
                                        onToggleFullBatteryAlert = onToggleFullBatteryAlert,
                                        onTogglePomodoroAutoContinue = onTogglePomodoroAutoContinue,
                                        onToggleHapticFeedback = onToggleHapticFeedback
                                    )
                                }
                            }
                        }

                        SettingsTabGroup.SYSTEM -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = pageContentPadding,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                item(key = "permissions") {
                                    PermissionsOnboardingCard(
                                        permissions = uiState.permissions,
                                        isHyperOsDevice = uiState.isHyperOsDevice,
                                        onRequestOverlay = onRequestOverlayPermission,
                                        onRequestNotificationAccess = onRequestNotificationListenerPermission,
                                        onRequestAccessibility = onRequestAccessibilityPermission,
                                        onRequestPostNotifications = onRequestPostNotificationPermission,
                                        onOpenHyperOsSettings = onOpenHyperOsAppSettings
                                    )
                                }

                                item(key = "app_update") {
                                    AppUpdateCard(
                                        updateStatus = updateStatus,
                                        autoCheckEnabled = uiState.settings.autoCheckUpdatesEnabled,
                                        githubRepoOverride = uiState.settings.githubRepoOverride,
                                        onToggleAutoCheck = onToggleAutoCheckUpdates,
                                        onSaveRepoOverride = onSaveGithubRepoOverride,
                                        onCheckNow = onCheckUpdatesNow,
                                        onDownloadAndInstall = onDownloadAndInstallUpdate,
                                        onGrantInstallPermission = onGrantInstallPermission,
                                        onRetryInstall = onRetryApkInstall,
                                        onOpenDialog = { manualOpenUpdateDialog = true }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Material 3 Expressive Floating Bottom Navigation Pill Dock
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                SlidingPillTabBar(
                    tabs = tabs,
                    pagerState = pagerState,
                    accentColor = accentColor,
                    badgeColors = tabBadges,
                    onSelectTab = { tab ->
                        tabScope.launch {
                            pagerState.animateScrollToPage(tab.index)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun HeaderSection(
    isRunning: Boolean,
    onToggleStatus: () -> Unit
) {
    val pillContainer by animateColorAsState(
        targetValue = if (isRunning) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "headerStatusBg"
    )
    val pillContent by animateColorAsState(
        targetValue = if (isRunning) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "headerStatusContent"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.header_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.header_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(onClick = onToggleStatus)
                .testTag("header_status_pill"),
            color = pillContainer,
            shape = CircleShape
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (isRunning) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                )
                Text(
                    text = if (isRunning) "LIVE" else "STANDBY",
                    style = MaterialTheme.typography.labelSmall,
                    color = pillContent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveIslandPreviewCard(
    settings: IslandSettings,
    batteryLevel: Int,
    robotState: RobotCompanionState
) {
    var previewMode by remember { mutableStateOf(IslandDisplayMode.ROBOT) }
    var isPreviewExpanded by remember { mutableStateOf(false) }
    var previewPlaying by remember { mutableStateOf(true) }
    var previewTorchOn by remember { mutableStateOf(false) }
    var previewVolume by remember { mutableIntStateOf(65) }
    var previewReplyStatus by remember { mutableStateOf<String?>(null) }

    val targetWidth by animateDpAsState(
        targetValue = if (isPreviewExpanded) {
            296.dp
        } else if (previewMode == IslandDisplayMode.ROBOT && robotState.isSpeaking) {
            196.dp
        } else {
            settings.compactWidthDp.dp.coerceIn(104.dp, 220.dp)
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "previewWidth"
    )

    val targetHeight by animateDpAsState(
        targetValue = if (isPreviewExpanded) {
            when (previewMode) {
                IslandDisplayMode.CHARGING -> 88.dp
                IslandDisplayMode.IDLE -> 72.dp
                IslandDisplayMode.NOTIFICATION, IslandDisplayMode.ROBOT -> 132.dp
                IslandDisplayMode.QUICK_ACTIONS -> 124.dp
                else -> 114.dp
            }
        } else {
            settings.compactHeightDp.dp.coerceIn(28.dp, 52.dp)
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "previewHeight"
    )

    val targetCorner by animateDpAsState(
        targetValue = if (isPreviewExpanded) 24.dp else (settings.compactHeightDp / 2).dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "previewCorner"
    )

    val scaledOffsetX = if (isPreviewExpanded) 0.dp else (settings.offsetXDp * 0.35f).dp
    val scaledOffsetY = (settings.offsetYDp * 0.45f).dp.coerceIn(2.dp, 24.dp)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceContainerLowest,
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f)
                            )
                        )
                    )
                    .clickable {
                        if (isPreviewExpanded) isPreviewExpanded = false
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "09:41",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Text(
                        text = "5G  $batteryLevel%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }

                val previewBorderColor = when (settings.capsuleBorderStyle) {
                    CapsuleBorderStyle.PURE_STEALTH -> Color.Transparent
                    CapsuleBorderStyle.NEON_ACCENT -> Color(settings.robotThemeColor.colorInt).copy(alpha = 0.78f)
                    CapsuleBorderStyle.SUBTLE_WHITE -> Color.White.copy(alpha = 0.18f)
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(x = scaledOffsetX, y = scaledOffsetY)
                        .size(width = targetWidth, height = targetHeight)
                        .clip(RoundedCornerShape(targetCorner))
                        .background(PureBlackPill)
                        .border(
                            width = if (settings.capsuleBorderStyle == CapsuleBorderStyle.NEON_ACCENT) 1.5.dp else 1.dp,
                            color = previewBorderColor,
                            shape = RoundedCornerShape(targetCorner)
                        )
                        .testTag("preview_island_pill")
                        .clickable { isPreviewExpanded = !isPreviewExpanded }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = Pair(isPreviewExpanded, previewMode),
                        label = "previewContent"
                    ) { (expanded, mode) ->
                        if (!expanded) {
                            PreviewCompactContent(
                                mode = mode,
                                batteryLevel = batteryLevel,
                                robotState = robotState,
                                robotThemeColor = settings.robotThemeColor
                            )
                        } else {
                            PreviewExpandedContent(
                                mode = mode,
                                batteryLevel = batteryLevel,
                                robotState = robotState,
                                robotThemeColor = settings.robotThemeColor,
                                isPlaying = previewPlaying,
                                isTorchOn = previewTorchOn,
                                volumePercent = previewVolume,
                                replyStatus = previewReplyStatus,
                                onTogglePlay = { previewPlaying = !previewPlaying },
                                onToggleTorch = { previewTorchOn = !previewTorchOn },
                                onAdjustVolume = { delta ->
                                    previewVolume = (previewVolume + delta).coerceIn(0, 100)
                                },
                                onQuickReply = { text -> previewReplyStatus = "Terkirim: $text" },
                                onCollapse = { isPreviewExpanded = false }
                            )
                        }
                    }
                }

                Text(
                    text = if (isPreviewExpanded) {
                        "Ketuk di luar kapsul untuk mengecilkan"
                    } else {
                        "Ketuk kapsul hitam untuk simulasi interaktif"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val modes = listOf(
                    IslandDisplayMode.ROBOT to "ROBIT AI",
                    IslandDisplayMode.MEDIA to "Musik",
                    IslandDisplayMode.CALL to "Telepon",
                    IslandDisplayMode.NAVIGATION to "Maps",
                    IslandDisplayMode.DOWNLOAD to "Download",
                    IslandDisplayMode.NOTIFICATION to "Notif + AI",
                    IslandDisplayMode.TIMER to "Timer",
                    IslandDisplayMode.QUICK_ACTIONS to "Aksi Cepat",
                    IslandDisplayMode.CHARGING to "Charger"
                )
                modes.forEach { (mode, label) ->
                    FilterChip(
                        selected = previewMode == mode,
                        onClick = {
                            previewMode = mode
                            previewReplyStatus = null
                        },
                        shape = CircleShape,
                        label = { Text(text = label, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = null
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewCompactContent(
    mode: IslandDisplayMode,
    batteryLevel: Int,
    robotState: RobotCompanionState,
    robotThemeColor: RobotThemeColor
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        when (mode) {
            IslandDisplayMode.ROBOT -> {
                AndroidView(
                    factory = { context -> RobotFaceView(context) },
                    update = { view ->
                        view.setAccentColor(robotThemeColor.colorInt)
                        view.setMood(robotState.mood, robotState.isSpeaking)
                    },
                    modifier = Modifier.size(width = 26.dp, height = 20.dp)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF141414))
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (robotState.isSpeaking && robotState.compactSpeech.isNotBlank()) {
                        Text(
                            text = robotState.compactSpeech,
                            fontSize = 10.sp,
                            color = Color(0xFFE0F2FE),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 68.dp)
                        )
                    }
                    if (robotState.gesture != RobotGesture.IDLE) {
                        AndroidView(
                            factory = { context -> RobotArmView(context) },
                            update = { view ->
                                view.setAccentColor(robotThemeColor.colorInt)
                                view.setGesture(robotState.gesture)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            IslandDisplayMode.CALL -> {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = null,
                    tint = EmeraldGlow,
                    modifier = Modifier.size(16.dp)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF141414))
                )
                Text(
                    text = "CALL",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldGlow
                )
            }

            IslandDisplayMode.NAVIGATION -> {
                Icon(
                    imageVector = Icons.Rounded.Navigation,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(16.dp)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF141414))
                )
                Text(
                    text = "250 m",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = ElectricCyan
                )
            }

            IslandDisplayMode.DOWNLOAD -> {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = Color(0xFFA78BFA),
                    modifier = Modifier.size(16.dp)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF141414))
                )
                Text(
                    text = "68%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFA78BFA)
                )
            }

            IslandDisplayMode.MEDIA -> {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(16.dp)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF141414))
                )
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = EmeraldGlow,
                    modifier = Modifier.size(16.dp)
                )
            }

            IslandDisplayMode.NOTIFICATION -> {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(16.dp)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF141414))
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(ElectricCyan)
                )
            }

            IslandDisplayMode.TIMER -> {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "04:58",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = ElectricCyan
                )
            }

            IslandDisplayMode.QUICK_ACTIONS -> {
                Icon(
                    imageVector = Icons.Rounded.FlashlightOn,
                    contentDescription = null,
                    tint = AmberWarning,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "HUB",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = AmberWarning
                )
            }

            IslandDisplayMode.CHARGING -> {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = EmeraldGlow,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$batteryLevel%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldGlow
                )
            }

            IslandDisplayMode.ACCESSORY -> {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "TWS",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = ElectricCyan
                )
            }

            IslandDisplayMode.IDLE -> {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF161616))
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewExpandedContent(
    mode: IslandDisplayMode,
    batteryLevel: Int,
    robotState: RobotCompanionState,
    robotThemeColor: RobotThemeColor,
    isPlaying: Boolean,
    isTorchOn: Boolean,
    volumePercent: Int,
    replyStatus: String?,
    onTogglePlay: () -> Unit,
    onToggleTorch: () -> Unit,
    onAdjustVolume: (Int) -> Unit,
    onQuickReply: (String) -> Unit,
    onCollapse: () -> Unit
) {
    when (mode) {
        IslandDisplayMode.CALL -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(EmeraldGlow.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = null,
                            tint = EmeraldGlow,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Raka Pratama",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = "Panggilan Masuk • WhatsApp",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldGlow,
                            maxLines = 1
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = EmeraldGlow,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clickable { onCollapse() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Angkat",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF04101A),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clickable { onCollapse() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Tolak",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFB7185),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        IslandDisplayMode.NAVIGATION -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ElectricCyan.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "250 m belok kanan ke Jl. Sudirman",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "12 mnt (4.8 km) • Tiba 16:40",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            maxLines = 1
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = ElectricCyan,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clickable { onCollapse() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Buka Maps",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF04101A),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clickable { onCollapse() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Tutup", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
            }
        }

        IslandDisplayMode.DOWNLOAD -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = Color(0xFFA78BFA),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Robit-Island-Assets.zip",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Mengunduh 2.4 MB/dtk…",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.6f)
                            )
                        }
                    }
                    Text(
                        text = "68%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFA78BFA)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.15f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.68f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFA78BFA))
                    )
                }
            }
        }
        IslandDisplayMode.MEDIA -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElectricCyan.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Midnight Echo",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Spotify • MediaSession",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = EmeraldGlow,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.island_cd_prev),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(20.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ElectricCyan)
                            .clickable { onTogglePlay() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.island_cd_play_pause),
                            tint = Color(0xFF04101A),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(20.dp))
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.island_cd_next),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        IslandDisplayMode.NOTIFICATION -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(EmeraldGlow.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = EmeraldGlow,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "WhatsApp • Raka",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = replyStatus ?: "Jadi ketemu jam 4 sore ini?",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (replyStatus != null) EmeraldGlow else Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Oke 👍", "Sebentar", "Siap!").forEach { reply ->
                        Surface(
                            color = ElectricCyan.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp)
                                .clickable { onQuickReply(reply) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = reply,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = ElectricCyan,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clickable { onCollapse() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Buka",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF04101A),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clickable { onCollapse() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Tutup",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        IslandDisplayMode.TIMER -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Pomodoro Fokus",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Text(
                                text = "Aktivitas Langsung",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.6f)
                            )
                        }
                    }
                    Text(
                        text = "04:58",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = ElectricCyan
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clickable { }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("+1 Mnt", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                    Surface(
                        color = ElectricCyan,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clickable { onCollapse() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "Jeda",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF04101A),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        IslandDisplayMode.QUICK_ACTIONS -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Aksi Cepat (Tekan Lama)",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                    Text(
                        text = "$batteryLevel%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = EmeraldGlow
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = if (isTorchOn) AmberWarning else Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                            .clickable { onToggleTorch() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isTorchOn) "Senter ON" else "Senter",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isTorchOn) Color(0xFF1A1200) else Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                            .clickable { onCollapse() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Timer 5m",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp)
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(24.dp)
                            .clickable { onAdjustVolume(-10) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("-", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = "Vol $volumePercent%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(24.dp)
                            .clickable { onAdjustVolume(10) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("+", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        IslandDisplayMode.CHARGING -> {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = EmeraldGlow,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Mengisi Daya",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                        Text(
                            text = "Pengisian Cepat",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                }
                Text(
                    text = "$batteryLevel%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldGlow
                )
            }
        }

        IslandDisplayMode.ACCESSORY -> {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "AirPods / TWS",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                        Text(
                            text = "Perangkat Audio Terhubung",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                }
                Text(
                    text = "OK",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    modifier = Modifier.clickable { onCollapse() }
                )
            }
        }

        IslandDisplayMode.ROBOT -> {
            val eyeTint = Color(robotThemeColor.colorInt)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AndroidView(
                            factory = { context -> RobotFaceView(context) },
                            update = { view ->
                                view.setAccentColor(robotThemeColor.colorInt)
                                view.setMood(robotState.mood, robotState.isSpeaking)
                            },
                            modifier = Modifier.size(width = 36.dp, height = 28.dp)
                        )
                        Column {
                            Text(
                                text = "ROBIT • Asisten Robot",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Text(
                                text = "Memantau • Baterai $batteryLevel%",
                                style = MaterialTheme.typography.labelSmall,
                                color = eyeTint
                            )
                        }
                    }
                    if (robotState.gesture != RobotGesture.IDLE) {
                        AndroidView(
                            factory = { context -> RobotArmView(context) },
                            update = { view ->
                                view.setAccentColor(robotThemeColor.colorInt)
                                view.setGesture(robotState.gesture)
                            },
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Text(
                    text = robotState.fullReply,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "Tutup",
                        style = MaterialTheme.typography.labelSmall,
                        color = eyeTint,
                        modifier = Modifier.clickable { onCollapse() }
                    )
                }
            }
        }

        IslandDisplayMode.IDLE -> {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Robit Island",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                    Text(
                        text = "Baterai $batteryLevel% • Siap siaga",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
                Text(
                    text = "OK",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    modifier = Modifier.clickable { onCollapse() }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RobotAssistantCard(
    robotState: RobotCompanionState,
    robotThemeColor: RobotThemeColor,
    isRobotEnabled: Boolean,
    isOverlayRunning: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onPatRobot: () -> Unit,
    onWaveRobot: () -> Unit,
    onAskRobot: (String) -> Unit,
    onVoiceToRobit: () -> Unit,
    onOpenInOverlay: () -> Unit
) {
    var promptText by remember { mutableStateOf("") }
    val eyeAccentColor = Color(robotThemeColor.colorInt)

    val baseMoodLabel = when (robotState.mood) {
        RobotMood.WATCHING -> "Memantau"
        RobotMood.HAPPY -> "Senang"
        RobotMood.WAVE -> "Menyapa"
        RobotMood.THINKING -> "Berpikir…"
        RobotMood.SPEAKING -> "Berbicara"
        RobotMood.MUSIC -> "Mode Musik"
        RobotMood.CHARGING -> "Mengisi Daya"
        RobotMood.LOVE -> "Disayang"
        RobotMood.SLEEPY -> "Mengantuk"
        RobotMood.ALERT -> "Siaga"
    }
    val gestureBadge = when (robotState.gesture) {
        RobotGesture.IDLE -> null
        RobotGesture.WAVE -> "Melambai 👋"
        RobotGesture.PEACE -> "Peace ✌️"
        RobotGesture.HEART_FINGER -> "Finger Heart ♥"
        RobotGesture.SALUTE -> "Hormat 🫡"
        RobotGesture.THUMBS_UP -> "Jempol 👍"
        RobotGesture.CHEER -> "Sorak 🎉"
        RobotGesture.THINK_CHIN -> "Berpikir 🤔"
        RobotGesture.POINT_UP -> "Menunjuk 👆"
    }
    val moodLabel = if (gestureBadge != null) "$baseMoodLabel • $gestureBadge" else baseMoodLabel

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SmartToy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.robot_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = moodLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (robotState.aiError != null) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }
                ExpressiveSwitch(
                    checked = isRobotEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("switch_robot_companion_card")
                )
            }

            Text(
                text = stringResource(R.string.robot_section_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Interactive mini camera-cutout robot stage (face left, camera center, waving arm + speech right)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("robot_stage_pill")
                    .clickable { onPatRobot() },
                shape = RoundedCornerShape(999.dp),
                color = PureBlackPill,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AndroidView(
                        factory = { context -> RobotFaceView(context) },
                        update = { view ->
                            view.setAccentColor(robotThemeColor.colorInt)
                            view.setMood(robotState.mood, robotState.isSpeaking)
                        },
                        modifier = Modifier.size(width = 48.dp, height = 36.dp)
                    )

                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1A1A1A))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (robotState.compactSpeech.isNotBlank()) {
                            Text(
                                text = robotState.compactSpeech,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFE0F2FE),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 120.dp)
                            )
                        }
                        if (robotState.gesture != RobotGesture.IDLE) {
                            AndroidView(
                                factory = { context -> RobotArmView(context) },
                                update = { view ->
                                    view.setAccentColor(robotThemeColor.colorInt)
                                    view.setGesture(robotState.gesture)
                                },
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
            }

            // Speech bubble / AI answer display
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (robotState.aiError != null) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (robotState.isAiThinking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.5.dp,
                            color = eyeAccentColor
                        )
                    }
                    Text(
                        text = when {
                            robotState.isAiThinking -> "ROBIT sedang memikirkan jawaban…"
                            robotState.aiError != null -> "Terjadi kendala AI: ${robotState.aiError}"
                            else -> robotState.fullReply
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (robotState.aiError != null) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onPatRobot,
                    modifier = Modifier.testTag("btn_robot_pat"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.robot_btn_pat))
                }

                FilledTonalButton(
                    onClick = onWaveRobot,
                    modifier = Modifier.testTag("btn_robot_wave"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WavingHand,
                        contentDescription = null,
                        tint = eyeAccentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.robot_btn_wave))
                }

                FilledTonalButton(
                    onClick = onVoiceToRobit,
                    modifier = Modifier.testTag("btn_robot_voice"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.robot_btn_voice))
                }

                Button(
                    onClick = onOpenInOverlay,
                    modifier = Modifier.testTag("btn_robot_open_overlay"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.robot_btn_open_overlay))
                }
            }

            // Quick AI prompt chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Cek kondisi HP" to "Cek kondisi baterai, waktu, dan musik saat ini lalu beri saran singkat.",
                    "Tips Fokus" to "Berikan satu tips fokus singkat untuk aktivitas sekarang.",
                    "Beri Semangat" to "Berikan kalimat penyemangat singkat yang ceria."
                ).forEach { (chipLabel, prompt) ->
                    FilterChip(
                        selected = false,
                        onClick = { onAskRobot(prompt) },
                        shape = CircleShape,
                        label = { Text(text = chipLabel, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            labelColor = MaterialTheme.colorScheme.primary
                        ),
                        border = null
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.robot_prompt_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            val clean = promptText.trim()
                            if (clean.isNotEmpty() && !robotState.isAiThinking) {
                                onAskRobot(clean)
                                promptText = ""
                            }
                        }
                    ),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("et_robot_dashboard_prompt")
                )

                Surface(
                    shape = CircleShape,
                    color = if (promptText.isNotBlank() && !robotState.isAiThinking) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    IconButton(
                        onClick = {
                            val clean = promptText.trim()
                            if (clean.isNotEmpty() && !robotState.isAiThinking) {
                                onAskRobot(clean)
                                promptText = ""
                            }
                        },
                        enabled = promptText.isNotBlank() && !robotState.isAiThinking,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("btn_robot_dashboard_send")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.robot_cd_send),
                            tint = if (promptText.isNotBlank() && !robotState.isAiThinking) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceStudioCard(
    settings: IslandSettings,
    onThemeColorChange: (RobotThemeColor) -> Unit,
    onBorderStyleChange: (CapsuleBorderStyle) -> Unit,
    onToggleAlbumGlow: (Boolean) -> Unit,
    onToggleAmoledAntiBurnIn: (Boolean) -> Unit
) {
    val activeAccent = Color(settings.robotThemeColor.colorInt)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ExpressiveSectionHeader(
                icon = Icons.Rounded.Palette,
                title = stringResource(R.string.section_appearance_studio),
                subtitle = stringResource(R.string.appearance_studio_subtitle),
                containerColor = activeAccent.copy(alpha = 0.22f),
                iconTint = activeAccent
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Warna Mata & Aksen ROBIT (${settings.robotThemeColor.label})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RobotThemeColor.entries.forEach { preset ->
                        val isSelected = settings.robotThemeColor == preset
                        val swatchColor = Color(preset.colorInt)
                        val swatchCorner by animateDpAsState(
                            targetValue = if (isSelected) 12.dp else 22.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "swatchCorner_${preset.name}"
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.RadioButton,
                                    onClickLabel = "Pilih warna ${preset.label}"
                                ) { onThemeColorChange(preset) }
                                .testTag("swatch_${preset.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 42.dp else 36.dp)
                                    .clip(RoundedCornerShape(swatchCorner))
                                    .background(swatchColor),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Warna ${preset.label} aktif",
                                        tint = Color(0xFF04101A),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Gaya Tepi Kapsul AMOLED",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CapsuleBorderStyle.entries.forEach { style ->
                        val selected = settings.capsuleBorderStyle == style
                        FilterChip(
                            selected = selected,
                            onClick = { onBorderStyleChange(style) },
                            modifier = Modifier.testTag("chip_border_${style.name.lowercase()}"),
                            shape = CircleShape,
                            label = {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = null
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(
                    shape = expressiveGroupItemShape(0, 2),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    SettingsFeatureSwitchRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = stringResource(R.string.feature_album_glow),
                        subtitle = stringResource(R.string.feature_album_glow_desc),
                        checked = settings.albumGlowEnabled,
                        testTag = "switch_feature_album_glow",
                        onCheckedChange = onToggleAlbumGlow,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
                Surface(
                    shape = expressiveGroupItemShape(1, 2),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    SettingsFeatureSwitchRow(
                        icon = Icons.Rounded.Brightness4,
                        title = stringResource(R.string.feature_amoled_burn_in),
                        subtitle = stringResource(R.string.feature_amoled_burn_in_desc),
                        checked = settings.amoledAntiBurnInEnabled,
                        testTag = "switch_feature_amoled_burn_in",
                        onCheckedChange = onToggleAmoledAntiBurnIn,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MasterToggleCard(
    isEnabled: Boolean,
    hasOverlayPermission: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (isEnabled) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "masterToggleBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isEnabled) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        label = "masterToggleContent"
    )
    val badgeCorner by animateDpAsState(
        targetValue = if (isEnabled) 24.dp else 16.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "masterBadgeCorner"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle(!isEnabled) }
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(badgeCorner))
                    .background(
                        if (isEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = if (isEnabled) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.master_toggle_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isEnabled) {
                        stringResource(R.string.master_toggle_active)
                    } else if (!hasOverlayPermission) {
                        stringResource(R.string.master_toggle_inactive)
                    } else {
                        "Izin siap — geser untuk menampilkan kapsul melayang"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.82f)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            ExpressiveSwitch(
                checked = isEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("master_overlay_switch")
            )
        }
    }
}

@Composable
private fun PermissionsOnboardingCard(
    permissions: PermissionSnapshot,
    isHyperOsDevice: Boolean,
    onRequestOverlay: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestPostNotifications: () -> Unit,
    onOpenHyperOsSettings: () -> Unit
) {
    val showPostNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val totalItems = if (showPostNotif) 4 else 3

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ExpressiveSectionHeader(
            icon = Icons.Rounded.Layers,
            title = stringResource(R.string.section_permissions),
            subtitle = "Aktifkan izin inti agar kapsul & notifikasi berjalan mulus",
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Surface(
                shape = expressiveGroupItemShape(0, totalItems),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                PermissionItemRow(
                    icon = Icons.Rounded.Layers,
                    title = stringResource(R.string.perm_overlay_title),
                    description = stringResource(R.string.perm_overlay_desc),
                    isGranted = permissions.hasOverlayPermission,
                    buttonTestTag = "btn_grant_overlay",
                    onGrantClick = onRequestOverlay
                )
            }

            Surface(
                shape = expressiveGroupItemShape(1, totalItems),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                PermissionItemRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = stringResource(R.string.perm_notification_title),
                    description = stringResource(R.string.perm_notification_desc),
                    isGranted = permissions.hasNotificationPermission,
                    buttonTestTag = "btn_grant_notification",
                    onGrantClick = onRequestNotificationAccess
                )
            }

            Surface(
                shape = expressiveGroupItemShape(2, totalItems),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                PermissionItemRow(
                    icon = Icons.Rounded.TouchApp,
                    title = stringResource(R.string.perm_accessibility_title),
                    description = stringResource(R.string.perm_accessibility_desc),
                    isGranted = permissions.hasAccessibilityPermission,
                    buttonTestTag = "btn_grant_accessibility",
                    onGrantClick = onRequestAccessibility
                )
            }

            if (showPostNotif) {
                Surface(
                    shape = expressiveGroupItemShape(3, totalItems),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    PermissionItemRow(
                        icon = Icons.Rounded.PhoneAndroid,
                        title = stringResource(R.string.perm_post_notif_title),
                        description = stringResource(R.string.perm_post_notif_desc),
                        isGranted = permissions.hasPostNotificationsPermission,
                        buttonTestTag = "btn_grant_post_notif",
                        onGrantClick = onRequestPostNotifications
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isHyperOsDevice) {
                            "${stringResource(R.string.hyperos_card_title)} (Terdeteksi)"
                        } else {
                            stringResource(R.string.hyperos_card_title)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                Text(
                    text = stringResource(R.string.hyperos_card_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                )
                Button(
                    onClick = onOpenHyperOsSettings,
                    modifier = Modifier.testTag("btn_open_hyperos_settings"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.hyperos_open_settings),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionItemRow(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    buttonTestTag: String,
    onGrantClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(if (isGranted) CircleShape else RoundedCornerShape(14.dp))
                .background(
                    if (isGranted) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isGranted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (isGranted) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        if (isGranted) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = CircleShape
            ) {
                Text(
                    text = stringResource(R.string.perm_granted),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        } else {
            Button(
                onClick = onGrantClick,
                modifier = Modifier.testTag(buttonTestTag),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(text = stringResource(R.string.perm_grant_action), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeometryStudioCard(
    settings: IslandSettings,
    onOffsetXChange: (Int) -> Unit,
    onOffsetYChange: (Int) -> Unit,
    onWidthChange: (Int) -> Unit,
    onHeightChange: (Int) -> Unit,
    onApplyCenterPreset: () -> Unit,
    onApplyLeftPreset: () -> Unit,
    onApplyMiniPreset: () -> Unit,
    onApplyBelowStatusBarPreset: () -> Unit,
    onResetGeometry: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.section_geometry),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                FilledTonalButton(
                    onClick = onResetGeometry,
                    modifier = Modifier.testTag("btn_reset_geometry"),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = stringResource(R.string.action_reset_geometry))
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onApplyCenterPreset,
                    modifier = Modifier.testTag("preset_center_btn"),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = stringResource(R.string.preset_center),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                FilledTonalButton(
                    onClick = onApplyLeftPreset,
                    modifier = Modifier.testTag("preset_left_btn"),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = stringResource(R.string.preset_left),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                FilledTonalButton(
                    onClick = onApplyMiniPreset,
                    modifier = Modifier.testTag("preset_mini_btn"),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = stringResource(R.string.preset_mini),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                FilledTonalButton(
                    onClick = onApplyBelowStatusBarPreset,
                    modifier = Modifier.testTag("preset_below_statusbar_btn"),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                ) {
                    Text(
                        text = stringResource(R.string.preset_below_statusbar),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            GeometrySliderRow(
                label = stringResource(R.string.label_pos_x),
                value = settings.offsetXDp,
                range = IslandSettings.MIN_OFFSET_X..IslandSettings.MAX_OFFSET_X,
                unit = "dp",
                sliderTestTag = "slider_offset_x",
                onValueChange = onOffsetXChange
            )

            GeometrySliderRow(
                label = stringResource(R.string.label_pos_y),
                value = settings.offsetYDp,
                range = IslandSettings.MIN_OFFSET_Y..IslandSettings.MAX_OFFSET_Y,
                unit = "dp",
                sliderTestTag = "slider_offset_y",
                onValueChange = onOffsetYChange
            )

            GeometrySliderRow(
                label = stringResource(R.string.label_width),
                value = settings.compactWidthDp,
                range = IslandSettings.MIN_WIDTH_DP..IslandSettings.MAX_WIDTH_DP,
                unit = "dp",
                sliderTestTag = "slider_width",
                onValueChange = onWidthChange
            )

            GeometrySliderRow(
                label = stringResource(R.string.label_height),
                value = settings.compactHeightDp,
                range = IslandSettings.MIN_HEIGHT_DP..IslandSettings.MAX_HEIGHT_DP,
                unit = "dp",
                sliderTestTag = "slider_height",
                onValueChange = onHeightChange
            )
        }
    }
}

@Composable
private fun GeometrySliderRow(
    label: String,
    value: Int,
    range: IntRange,
    unit: String,
    sliderTestTag: String,
    onValueChange: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape
            ) {
                Text(
                    text = "$value $unit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                IconButton(
                    onClick = { onValueChange((value - 2).coerceIn(range.first, range.last)) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Kurangi $label",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Slider(
                value = value.toFloat(),
                onValueChange = { onValueChange(it.roundToInt()) },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                modifier = Modifier
                    .weight(1f)
                    .testTag(sliderTestTag),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                IconButton(
                    onClick = { onValueChange((value + 2).coerceIn(range.first, range.last)) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambah $label",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveTesterCard(
    isOverlayRunning: Boolean,
    onSendTestNotification: () -> Unit,
    onSimulateCharging: () -> Unit,
    onSimulateBatteryAlert: (Boolean) -> Unit,
    onSimulateCall: () -> Unit,
    onSimulateNavigation: () -> Unit,
    onSimulateDownload: () -> Unit,
    onOpenQuickActions: () -> Unit,
    onStartQuickTimer: () -> Unit,
    onStartPomodoro: () -> Unit,
    onToggleLiveExpand: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.section_tester),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.tester_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSendTestNotification,
                    modifier = Modifier.testTag("btn_test_notification"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.test_btn_notification))
                }

                FilledTonalButton(
                    onClick = onSimulateCall,
                    modifier = Modifier.testTag("btn_test_call"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.test_btn_call))
                }

                FilledTonalButton(
                    onClick = onSimulateNavigation,
                    modifier = Modifier.testTag("btn_test_nav"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.test_btn_nav))
                }

                FilledTonalButton(
                    onClick = onSimulateDownload,
                    modifier = Modifier.testTag("btn_test_download"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.test_btn_download))
                }

                FilledTonalButton(
                    onClick = onSimulateCharging,
                    modifier = Modifier.testTag("btn_test_charging"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.test_btn_charging))
                }

                FilledTonalButton(
                    onClick = onOpenQuickActions,
                    modifier = Modifier.testTag("btn_test_quick_actions"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.test_btn_quick_actions))
                }

                FilledTonalButton(
                    onClick = onStartQuickTimer,
                    modifier = Modifier.testTag("btn_test_timer"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.test_btn_timer_1m))
                }

                FilledTonalButton(
                    onClick = onStartPomodoro,
                    modifier = Modifier.testTag("btn_test_pomodoro"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Coffee,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.test_btn_pomodoro))
                }

                FilledTonalButton(
                    onClick = { onSimulateBatteryAlert(true) },
                    modifier = Modifier.testTag("btn_test_battery_low"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryAlert,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.test_btn_battery_low))
                }

                FilledTonalButton(
                    onClick = { onSimulateBatteryAlert(false) },
                    modifier = Modifier.testTag("btn_test_battery_full"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.test_btn_battery_full))
                }

                FilledTonalButton(
                    onClick = onToggleLiveExpand,
                    modifier = Modifier.testTag("btn_test_expand"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.test_btn_expand))
                }
            }
        }
    }
}
