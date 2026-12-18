package com.example.dynamicisland.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.text.Editable
import android.text.TextWatcher
import android.text.format.DateUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.dynamicisland.ai.RobitVoiceCaptureActivity
import com.example.dynamicisland.ai.RobotCompanionCoordinator
import com.example.dynamicisland.ai.ensureFirebaseAndAppCheck
import com.example.dynamicisland.animation.IslandSpringAnimator
import com.example.dynamicisland.data.IslandPreferencesRepository
import com.example.dynamicisland.data.IslandStateBus
import com.example.dynamicisland.model.BatteryAlertKind
import com.example.dynamicisland.model.CapsuleBorderStyle
import com.example.dynamicisland.model.IslandAccessoryState
import com.example.dynamicisland.model.IslandBatteryState
import com.example.dynamicisland.model.IslandCallState
import com.example.dynamicisland.model.IslandCommand
import com.example.dynamicisland.model.IslandDisplayMode
import com.example.dynamicisland.model.IslandDownloadState
import com.example.dynamicisland.model.IslandMediaState
import com.example.dynamicisland.model.IslandNavigationState
import com.example.dynamicisland.model.IslandNotification
import com.example.dynamicisland.model.IslandSettings
import com.example.dynamicisland.model.IslandTimerState
import com.example.dynamicisland.model.MediaCommand
import com.example.dynamicisland.model.PomodoroPhase
import com.example.dynamicisland.model.RobotCompanionState
import com.example.dynamicisland.model.RobotGesture
import com.example.dynamicisland.model.RobotMood
import com.example.dynamicisland.update.AppUpdateManager
import com.example.dynamicisland.util.HapticFeedbackEngine
import com.example.dynamicisland.util.HapticPulse
import com.example.dynamicisland.util.PermissionHelper
import com.example.dynamicisland.view.EqualizerView
import com.example.dynamicisland.view.ReplyEditText
import com.example.dynamicisland.view.RobotArmView
import com.example.dynamicisland.view.RobotFaceView
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Persistent foreground overlay service that renders the XML-based Dynamic Island capsule
 * above all apps. Supports AMOLED anti-burn-in protection, fluid damped-spring morphing,
 * inline messaging replies, universal media controls, audio accessory alerts, and smart
 * landscape orientation (floating top-center banner for regular notifications; vertical
 * side-edge pill for system notifications & Live Activities).
 */
class DynamicIslandOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var appWindowManager: WindowManager
    private lateinit var geometry: IslandOverlayGeometry
    private lateinit var audioAccessoryObserver: IslandAudioAccessoryObserver
    private var attachedWindowManager: WindowManager? = null
    private var isUsingAccessibilityLayer = false

    private lateinit var preferencesRepository: IslandPreferencesRepository
    private lateinit var interactiveController: IslandInteractiveController
    private val springAnimator = IslandSpringAnimator()
    private val powerStatusReceiver = PowerStatusReceiver()

    private var overlayRootView: View? = null
    private var windowParams: WindowManager.LayoutParams? = null
    private var pillBackground: GradientDrawable? = null

    // Core container views
    private lateinit var rootTouchCatcher: View
    private lateinit var pillContainer: View
    private lateinit var compactLayout: View
    private lateinit var compactLandscapeLayout: View
    private lateinit var expandedLayout: View
    private lateinit var verticalExpandedLayout: View

    // Portrait compact slots
    private lateinit var compactLeftIcon: ImageView
    private lateinit var compactRobotFace: RobotFaceView
    private lateinit var compactRobotSpeech: TextView
    private lateinit var compactRobotArm: RobotArmView
    private lateinit var compactEqualizer: EqualizerView
    private lateinit var compactRightText: TextView
    private lateinit var compactUnreadDot: View
    private lateinit var compactSecondaryBadge: ImageView

    // Landscape compact vertical slots
    private lateinit var compactLandTopIcon: ImageView
    private lateinit var compactLandRobotFace: RobotFaceView
    private lateinit var compactLandRobotArm: RobotArmView
    private lateinit var compactLandEqualizer: EqualizerView
    private lateinit var compactLandBottomText: TextView
    private lateinit var compactLandUnreadDot: View
    private lateinit var compactLandSecondaryBadge: ImageView

    // Multi-Activity Switcher Strip
    private lateinit var layoutActivitySwitcher: View
    private lateinit var tvSwitcherPrimary: TextView
    private lateinit var tvSwitcherSecondary: TextView
    private lateinit var btnSwitcherCycle: ImageButton

    // Horizontal expanded panels (Portrait & Landscape Floating Banner)
    private lateinit var notificationPanel: View
    private lateinit var mediaPanel: View
    private lateinit var chargingPanel: View
    private lateinit var accessoryPanel: View
    private lateinit var timerPanel: View
    private lateinit var quickActionsPanel: View
    private lateinit var robotPanel: View
    private lateinit var idlePanel: View
    private lateinit var callPanel: View
    private lateinit var navigationPanel: View
    private lateinit var downloadPanel: View

    // Landscape vertical expanded panels
    private lateinit var vertNotifPanel: View
    private lateinit var vertMediaPanel: View
    private lateinit var vertChargingPanel: View
    private lateinit var vertAccessoryPanel: View
    private lateinit var vertTimerPanel: View
    private lateinit var vertQuickActionsPanel: View
    private lateinit var vertRobotPanel: View
    private lateinit var vertIdlePanel: View
    private lateinit var vertCallPanel: View
    private lateinit var vertNavigationPanel: View
    private lateinit var vertDownloadPanel: View

    // Notification + Quick Reply + AI Reply views
    private lateinit var ivNotifAppIcon: ImageView
    private lateinit var tvNotifSender: TextView
    private lateinit var tvNotifTime: TextView
    private lateinit var tvNotifMessage: TextView
    private lateinit var layoutQuickReplies: View
    private lateinit var chipReplyOk: TextView
    private lateinit var chipReplyWait: TextView
    private lateinit var chipReplyReady: TextView
    private lateinit var etNotifReply: ReplyEditText
    private lateinit var btnNotifAiReply: TextView
    private lateinit var btnNotifReplySend: ImageButton
    private lateinit var btnNotifOpen: View
    private lateinit var btnNotifDismiss: View
    private lateinit var btnNotifCollapse: View

    // Vertical Notification views
    private lateinit var ivVertNotifIcon: ImageView
    private lateinit var tvVertNotifSender: TextView
    private lateinit var tvVertNotifMessage: TextView
    private lateinit var btnVertNotifOpen: View
    private lateinit var btnVertNotifDismiss: View

    // Media panel views
    private lateinit var mediaHeaderClickable: View
    private lateinit var ivMediaArt: ImageView
    private lateinit var tvMediaTitle: TextView
    private lateinit var tvMediaArtist: TextView
    private lateinit var tvMediaMetaBadge: TextView
    private lateinit var expandedEqualizer: EqualizerView
    private lateinit var layoutMediaSeekbar: View
    private lateinit var tvMediaElapsed: TextView
    private lateinit var seekbarMediaProgress: SeekBar
    private lateinit var tvMediaDuration: TextView
    private lateinit var btnMediaPrev: ImageButton
    private lateinit var btnMediaPlayPause: ImageButton
    private lateinit var btnMediaNext: ImageButton
    private lateinit var btnMediaCollapse: ImageButton

    // Vertical Media views
    private lateinit var vertMediaHeaderClickable: View
    private lateinit var ivVertMediaArt: ImageView
    private lateinit var tvVertMediaTitle: TextView
    private lateinit var tvVertMediaArtist: TextView
    private lateinit var tvVertMediaMeta: TextView
    private lateinit var vertMediaEqualizer: EqualizerView
    private lateinit var btnVertMediaPrev: ImageButton
    private lateinit var btnVertMediaPlayPause: ImageButton
    private lateinit var btnVertMediaNext: ImageButton
    private lateinit var btnVertMediaCollapse: ImageButton

    // Charging panel views
    private lateinit var tvChargingStatus: TextView
    private lateinit var tvChargingSource: TextView
    private lateinit var tvChargingPercent: TextView
    private lateinit var progressChargingBattery: ProgressBar

    // Vertical Charging views
    private lateinit var tvVertChargingPercent: TextView
    private lateinit var tvVertChargingStatus: TextView
    private lateinit var tvVertChargingSource: TextView
    private lateinit var progressVertCharging: ProgressBar

    // Audio Accessory (AirPods / TWS / Headset) views
    private lateinit var tvAccessoryName: TextView
    private lateinit var tvAccessoryStatus: TextView
    private lateinit var btnAccessoryCollapse: ImageButton
    private lateinit var tvVertAccessoryName: TextView
    private lateinit var tvVertAccessoryStatus: TextView
    private lateinit var btnVertAccessoryCollapse: ImageButton

    // Live Timer / Pomodoro panel views
    private lateinit var tvTimerLabel: TextView
    private lateinit var tvTimerStatus: TextView
    private lateinit var tvTimerCountdown: TextView
    private lateinit var progressTimer: ProgressBar
    private lateinit var btnTimerNextPhase: TextView
    private lateinit var btnTimerPlusOne: TextView
    private lateinit var btnTimerPauseResume: TextView
    private lateinit var btnTimerStop: ImageButton
    private lateinit var btnTimerCollapse: ImageButton

    // Vertical Timer views
    private lateinit var tvVertTimerLabel: TextView
    private lateinit var tvVertTimerCountdown: TextView
    private lateinit var progressVertTimer: ProgressBar
    private lateinit var btnVertTimerPlusOne: TextView
    private lateinit var btnVertTimerPauseResume: TextView
    private lateinit var btnVertTimerStop: ImageButton
    private lateinit var btnVertTimerCollapse: ImageButton

    // Quick Actions panel views
    private lateinit var tvQuickBatteryBadge: TextView
    private lateinit var btnQuickCollapse: ImageButton
    private lateinit var btnQuickTorch: View
    private lateinit var tvQuickTorchState: TextView
    private lateinit var btnQuickTimer: View
    private lateinit var btnQuickPomodoro: View
    private lateinit var btnQuickOpenApp: View
    private lateinit var btnQuickVolDown: ImageButton
    private lateinit var progressQuickVolume: ProgressBar
    private lateinit var tvQuickVolumePercent: TextView
    private lateinit var btnQuickVolUp: ImageButton
    private lateinit var btnQuickClipSave: TextView
    private lateinit var tvQuickClip1: TextView
    private lateinit var tvQuickClip2: TextView
    private lateinit var tvQuickClip3: TextView
    private val clipboardHistory = ArrayDeque<String>()
    private var clipboardManager: ClipboardManager? = null
    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentClipboard(showFeedback = false)
    }

    // Vertical Quick Actions views
    private lateinit var tvVertQuickBattery: TextView
    private lateinit var btnVertQuickCollapse: ImageButton
    private lateinit var btnVertQuickTorch: View
    private lateinit var tvVertQuickTorchState: TextView
    private lateinit var btnVertQuickTimer: View
    private lateinit var btnVertQuickVolDown: ImageButton
    private lateinit var progressVertQuickVolume: ProgressBar
    private lateinit var btnVertQuickVolUp: ImageButton
    private lateinit var btnVertQuickOpenApp: View

    // Idle panel views
    private lateinit var tvIdleBatteryInfo: TextView
    private lateinit var btnIdleQuickHub: View
    private lateinit var btnIdleSettings: View
    private lateinit var tvVertIdleBattery: TextView
    private lateinit var btnVertIdleQuickHub: View
    private lateinit var btnVertIdleSettings: View

    // Robot Companion & AI Assistant views (Horizontal + Vertical)
    private lateinit var expandedRobotFace: RobotFaceView
    private lateinit var tvRobotStatus: TextView
    private lateinit var expandedRobotArm: RobotArmView
    private lateinit var btnRobotCollapse: ImageButton
    private lateinit var tvRobotReply: TextView
    private lateinit var chipRobotGreet: TextView
    private lateinit var chipRobotStatus: TextView
    private lateinit var chipRobotFocus: TextView
    private lateinit var btnRobotHub: TextView
    private lateinit var etRobotPrompt: ReplyEditText
    private lateinit var btnRobotMic: ImageButton
    private lateinit var btnRobotSend: ImageButton

    private lateinit var vertRobotFace: RobotFaceView
    private lateinit var vertRobotArm: RobotArmView
    private lateinit var tvVertRobotReply: TextView
    private lateinit var btnVertRobotGreet: TextView
    private lateinit var btnVertRobotHub: TextView
    private lateinit var btnVertRobotCollapse: ImageButton

    // Live Call views (Horizontal + Vertical)
    private lateinit var ivCallIcon: ImageView
    private lateinit var tvCallCallerName: TextView
    private lateinit var tvCallStatus: TextView
    private lateinit var btnCallCollapse: ImageButton
    private lateinit var btnCallAnswer: TextView
    private lateinit var btnCallDecline: TextView
    private lateinit var tvVertCallName: TextView
    private lateinit var tvVertCallStatus: TextView
    private lateinit var btnVertCallAnswer: TextView
    private lateinit var btnVertCallDecline: TextView

    // Live Maps Navigation views (Horizontal + Vertical)
    private lateinit var ivNavIcon: ImageView
    private lateinit var tvNavInstruction: TextView
    private lateinit var tvNavEta: TextView
    private lateinit var btnNavCollapse: ImageButton
    private lateinit var btnNavOpen: View
    private lateinit var btnNavDismiss: View
    private lateinit var tvVertNavInstruction: TextView
    private lateinit var tvVertNavEta: TextView
    private lateinit var btnVertNavOpen: View
    private lateinit var btnVertNavDismiss: View

    // Live Download views (Horizontal + Vertical)
    private lateinit var tvDownloadTitle: TextView
    private lateinit var tvDownloadStatus: TextView
    private lateinit var tvDownloadPercent: TextView
    private lateinit var btnDownloadCollapse: ImageButton
    private lateinit var progressDownload: ProgressBar
    private lateinit var btnDownloadOpen: View
    private lateinit var btnDownloadDismiss: View
    private lateinit var tvVertDownloadTitle: TextView
    private lateinit var tvVertDownloadPercent: TextView
    private lateinit var progressVertDownload: ProgressBar
    private lateinit var btnVertDownloadOpen: View
    private lateinit var btnVertDownloadDismiss: View

    private var isExpanded = false
    private var isQuickActionsOpen = false
    private var isRobotAssistantOpen = false
    private var isComposingReply = false
    private var isComposingRobotPrompt = false
    private var isSeekingMedia = false
    private var isWindowFocusable = false
    private var isShowingFloatingBanner = false
    private var isDraggingPosition = false
    private var currentMode = IslandDisplayMode.IDLE
    private var lastNotificationKey: String? = null
    private var lastCallKey: String? = null
    private var lastChargingTimestamp: Long = 0L
    private var lastAccessoryTimestamp: Long = 0L
    private var displayedMediaPositionMs: Long = 0L
    private var burnInStepIndex = 0
    private var ambientCycleStep = 0

    private var autoDismissNotificationJob: Job? = null
    private var autoDismissChargingJob: Job? = null
    private var autoDismissAccessoryJob: Job? = null
    private var mediaProgressTickerJob: Job? = null
    private var simulatedDownloadJob: Job? = null
    private var longPressJob: Job? = null
    private var antiBurnInLoopJob: Job? = null
    private var robotAmbientJob: Job? = null
    private var periodicUpdateCheckJob: Job? = null
    private var idleDimJob: Job? = null
    private var isIdleDimmed = false
    private var isReceiverRegistered = false
    private var isObservingStarted = false

    override fun onCreate() {
        super.onCreate()
        ensureFirebaseAndAppCheck(this)
        RobotCompanionCoordinator.init(this)
        appWindowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        geometry = IslandOverlayGeometry(this, appWindowManager)
        audioAccessoryObserver = IslandAudioAccessoryObserver(this)
        preferencesRepository = IslandPreferencesRepository.getInstance(this)
        interactiveController = IslandInteractiveController(
            context = this,
            scope = serviceScope,
            onTimerFinishedCallback = {
                if (overlayRootView != null) {
                    isQuickActionsOpen = false
                    currentMode = IslandDisplayMode.TIMER
                    expandPill()
                    springAnimator.animatePulseBounce(pillContainer)
                }
            }
        )
        createNotificationChannels()
        startAsForegroundService()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            preferencesRepository.updateSettings { it.copy(isOverlayEnabled = false) }
            stopSelf()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_DEMO_REPLY) {
            val replyText = android.app.RemoteInput.getResultsFromIntent(intent)
                ?.getCharSequence(DEMO_REPLY_KEY)
                ?.toString()
                ?.trim()
                .orEmpty()
            val notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notifManager?.cancel(4202)
            if (replyText.isNotEmpty()) {
                android.widget.Toast.makeText(
                    this,
                    "Balasan terkirim: $replyText",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
            return START_STICKY
        }

        val hasAccessibility = DynamicIslandAccessibilityService.activeInstance != null
        if (!Settings.canDrawOverlays(this) && !hasAccessibility) {
            preferencesRepository.updateSettings { it.copy(isOverlayEnabled = false) }
            stopSelf()
            return START_NOT_STICKY
        }

        if (overlayRootView == null) {
            attachOverlayWindow()
            interactiveController.initialize()
            registerPowerReceiver()
            audioAccessoryObserver.register()
            seedInitialBatteryReading()
            requestNotificationListenerRebindIfNeeded()
            if (!isObservingStarted) {
                isObservingStarted = true
                startObservingState()
            }
            startAntiBurnInLoop()
            startRobotAmbientLoop()
            startPeriodicUpdateCheckLoop()
            IslandStateBus.setOverlayRunning(true)
            RobitQuickSettingsTileService.requestRefresh(this)
        } else {
            requestNotificationListenerRebindIfNeeded()
            RobitQuickSettingsTileService.requestRefresh(this)
        }

        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (overlayRootView == null) return
        val params = windowParams ?: return
        val settings = preferencesRepository.settings.value

        springAnimator.cancelAll()
        unlockWindowSize(applyLayoutImmediately = false)
        updateTouchCatcherPadding()

        val activeLiveModes = computeActiveLiveModes(
            settings = preferencesRepository.settings.value,
            call = IslandStateBus.activeCall.value,
            navigation = IslandStateBus.activeNavigation.value,
            download = IslandStateBus.activeDownload.value,
            notification = IslandStateBus.activeNotification.value,
            timer = IslandStateBus.timerState.value,
            media = IslandStateBus.activeMedia.value
        )
        val hasSecondaryBadge = activeLiveModes.size >= 2
        val hasSwitcherStrip = hasSecondaryBadge && currentMode !in listOf(
            IslandDisplayMode.QUICK_ACTIONS,
            IslandDisplayMode.CHARGING,
            IslandDisplayMode.ACCESSORY
        )

        if (isExpanded) {
            val notif = IslandStateBus.activeNotification.value
            val media = IslandStateBus.activeMedia.value
            val floatingBanner = geometry.isFloatingBannerNotification(currentMode, notif)
            isShowingFloatingBanner = floatingBanner
            applyExpandedPadding(floatingBanner)
            syncPillContainerGravity(floatingBanner)
            showActiveExpandedPanel(currentMode, forceHorizontalBanner = floatingBanner)
            geometry.applyWindowPlacement(
                params = params,
                settings = settings,
                expanded = true,
                isFloatingBanner = floatingBanner,
                isUsingAccessibilityLayer = isUsingAccessibilityLayer
            )
            val targetW = geometry.computeExpandedWidthPx(
                mode = currentMode,
                isFloatingBanner = floatingBanner,
                isUsingAccessibilityLayer = isUsingAccessibilityLayer,
                settings = settings
            )
            val targetH = geometry.computeExpandedHeightPx(
                mode = currentMode,
                hasQuickReplies = notif?.supportsQuickReply == true,
                isFloatingBanner = floatingBanner,
                isUsingAccessibilityLayer = isUsingAccessibilityLayer,
                settings = settings,
                hasSwitcherStrip = hasSwitcherStrip,
                hasMediaSeekbar = (media?.durationMs ?: 0L) > 0L
            )
            val radius = geometry.computeExpandedCornerRadiusPx(floatingBanner)
            pillContainer.layoutParams = pillContainer.layoutParams.apply {
                width = targetW
                height = targetH
            }
            pillBackground?.cornerRadius = radius
            compactLayout.visibility = View.GONE
            compactLandscapeLayout.visibility = View.GONE
            expandedLayout.visibility = View.VISIBLE
            expandedLayout.alpha = 1f
            expandedLayout.scaleX = 1f
            expandedLayout.scaleY = 1f
            expandedLayout.translationY = 0f
            updateLayoutSafely()
        } else {
            isShowingFloatingBanner = false
            syncPillContainerGravity(floatingBanner = false)
            syncCompactContainerVisibility()
            geometry.applyWindowPlacement(
                params = params,
                settings = settings,
                expanded = false,
                isFloatingBanner = false,
                isUsingAccessibilityLayer = isUsingAccessibilityLayer
            )
            val compactW = geometry.computeCompactWidthPx(
                settings = settings,
                isRobotSpeaking = shouldWidenCompactForRobot(
                    currentMode,
                    IslandStateBus.robotState.value,
                    IslandStateBus.isTorchOn.value
                ),
                hasSecondaryBadge = hasSecondaryBadge
            )
            val compactH = geometry.computeCompactHeightPx(
                settings = settings,
                hasSecondaryBadge = hasSecondaryBadge
            )
            pillContainer.layoutParams = pillContainer.layoutParams.apply {
                width = compactW
                height = compactH
            }
            pillBackground?.cornerRadius = minOf(compactW, compactH) / 2f
            updateLayoutSafely()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        DynamicIslandAccessibilityService.onWindowStateChangedCallback = null
        try {
            clipboardManager?.removePrimaryClipChangedListener(clipboardListener)
        } catch (_: Exception) {
            // Ignore cleanup failure
        }
        IslandStateBus.setOverlayRunning(false)
        RobitQuickSettingsTileService.requestRefresh(this)
        longPressJob?.cancel()
        autoDismissNotificationJob?.cancel()
        autoDismissChargingJob?.cancel()
        autoDismissAccessoryJob?.cancel()
        mediaProgressTickerJob?.cancel()
        simulatedDownloadJob?.cancel()
        antiBurnInLoopJob?.cancel()
        robotAmbientJob?.cancel()
        periodicUpdateCheckJob?.cancel()
        idleDimJob?.cancel()
        interactiveController.release()
        springAnimator.cancelAll()
        audioAccessoryObserver.unregister()
        unregisterPowerReceiver()
        detachOverlayWindow()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startAsForegroundService() {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, DynamicIslandOverlayService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_FGS_ID)
            .setSmallIcon(R.drawable.ic_island_status)
            .setContentTitle(getString(R.string.fgs_notification_title))
            .setContentText(getString(R.string.fgs_notification_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(0, getString(R.string.fgs_action_stop), stopPendingIntent)
            .build()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }

        ServiceCompat.startForeground(this, FGS_NOTIFICATION_ID, notification, fgsType)
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val fgsChannel = NotificationChannel(
            CHANNEL_FGS_ID,
            getString(R.string.fgs_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.fgs_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(fgsChannel)

        val demoChannel = NotificationChannel(
            CHANNEL_DEMO_ID,
            getString(R.string.demo_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.demo_channel_desc)
        }
        manager.createNotificationChannel(demoChannel)
    }

    private fun attachOverlayWindow() {
        val accessibilityService = DynamicIslandAccessibilityService.activeInstance
        val useAccessibility = accessibilityService != null
        val targetWindowManager = accessibilityService?.getOverlayWindowManager() ?: appWindowManager
        val windowType = if (useAccessibility) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        }

        val inflater = LayoutInflater.from(this)
        val root = inflater.inflate(R.layout.overlay_dynamic_island, null)
        overlayRootView = root
        attachedWindowManager = targetWindowManager
        isUsingAccessibilityLayer = useAccessibility

        bindViews(root)
        wireInteractions(root)
        updateTouchCatcherPadding()
        syncCompactContainerVisibility()

        val settings = preferencesRepository.settings.value
        val compactW = geometry.computeCompactWidthPx(settings)
        val compactH = geometry.computeCompactHeightPx(settings)

        pillContainer.layoutParams = pillContainer.layoutParams.apply {
            width = compactW
            height = compactH
        }
        pillBackground = (pillContainer.background?.mutate() as? GradientDrawable)?.also {
            it.cornerRadius = minOf(compactW, compactH) / 2f
            pillContainer.background = it
        }

        val initialWindowWidth = if (geometry.isLandscapeMode()) {
            WindowManager.LayoutParams.WRAP_CONTENT
        } else {
            WindowManager.LayoutParams.MATCH_PARENT
        }
        val params = WindowManager.LayoutParams(
            initialWindowWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            windowAnimations = 0
            geometry.applyWindowPlacement(
                params = this,
                settings = settings,
                expanded = isExpanded,
                isFloatingBanner = false,
                isUsingAccessibilityLayer = useAccessibility
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        windowParams = params
        installFullscreenInsetsMonitor(root)
        try {
            targetWindowManager.addView(root, params)
        } catch (_: Exception) {
            if (useAccessibility && Settings.canDrawOverlays(this)) {
                isUsingAccessibilityLayer = false
                attachedWindowManager = appWindowManager
                params.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                geometry.applyWindowPlacement(
                    params = params,
                    settings = settings,
                    expanded = isExpanded,
                    isFloatingBanner = false,
                    isUsingAccessibilityLayer = false
                )
                appWindowManager.addView(root, params)
            } else {
                overlayRootView = null
                attachedWindowManager = null
                windowParams = null
            }
        }
    }

    private fun installFullscreenInsetsMonitor(root: View) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            root.setOnApplyWindowInsetsListener { _, insets ->
                updateFullscreenFromInsets(insets)
                insets
            }
            DynamicIslandAccessibilityService.onWindowStateChangedCallback = {
                serviceScope.launch {
                    overlayRootView?.rootWindowInsets?.let { updateFullscreenFromInsets(it) }
                }
            }
        }
    }

    private fun updateFullscreenFromInsets(insets: WindowInsets) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val statusBarHeight = insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
        if (statusBarHeight <= 0) {
            IslandStateBus.setFullscreenAppActive(false)
            return
        }
        val statusBarVisible = insets.isVisible(WindowInsets.Type.statusBars())
        IslandStateBus.setFullscreenAppActive(!statusBarVisible)
    }

    private fun detachOverlayWindow() {
        val root = overlayRootView ?: return
        if (::etNotifReply.isInitialized) {
            exitReplyComposeMode(clearText = false)
        }
        if (::etRobotPrompt.isInitialized) {
            exitRobotComposeMode(clearText = false)
        }
        isComposingReply = false
        isComposingRobotPrompt = false
        isWindowFocusable = false
        isShowingFloatingBanner = false
        val wm = attachedWindowManager ?: appWindowManager
        try {
            wm.removeView(root)
        } catch (_: Exception) {
            // Ignore if already detached.
        }
        overlayRootView = null
        attachedWindowManager = null
        windowParams = null
    }

    private fun reattachIfLayerChanged(accessibilityConnected: Boolean) {
        if (overlayRootView == null) return
        val shouldUseAccessibility = accessibilityConnected &&
            DynamicIslandAccessibilityService.activeInstance != null
        if (shouldUseAccessibility != isUsingAccessibilityLayer) {
            springAnimator.cancelAll()
            isExpanded = false
            isQuickActionsOpen = false
            isRobotAssistantOpen = false
            isShowingFloatingBanner = false
            detachOverlayWindow()
            attachOverlayWindow()
        }
    }

    private fun bindViews(root: View) {
        rootTouchCatcher = root.findViewById(R.id.island_root_touch_catcher)
        pillContainer = root.findViewById(R.id.island_pill_container)
        compactLayout = root.findViewById(R.id.layout_compact)
        compactLandscapeLayout = root.findViewById(R.id.layout_compact_landscape)
        expandedLayout = root.findViewById(R.id.layout_expanded)
        verticalExpandedLayout = root.findViewById(R.id.layout_expanded_vertical)

        compactLeftIcon = root.findViewById(R.id.compact_left_icon)
        compactRobotFace = root.findViewById(R.id.compact_robot_face)
        compactRobotSpeech = root.findViewById(R.id.compact_robot_speech)
        compactRobotArm = root.findViewById(R.id.compact_robot_arm)
        compactEqualizer = root.findViewById(R.id.compact_equalizer)
        compactRightText = root.findViewById(R.id.compact_right_text)
        compactUnreadDot = root.findViewById(R.id.compact_unread_dot)
        compactSecondaryBadge = root.findViewById(R.id.compact_secondary_badge)

        compactLandTopIcon = root.findViewById(R.id.compact_land_top_icon)
        compactLandRobotFace = root.findViewById(R.id.compact_land_robot_face)
        compactLandRobotArm = root.findViewById(R.id.compact_land_robot_arm)
        compactLandEqualizer = root.findViewById(R.id.compact_land_equalizer)
        compactLandBottomText = root.findViewById(R.id.compact_land_bottom_text)
        compactLandUnreadDot = root.findViewById(R.id.compact_land_unread_dot)
        compactLandSecondaryBadge = root.findViewById(R.id.compact_land_secondary_badge)

        layoutActivitySwitcher = root.findViewById(R.id.layout_activity_switcher)
        tvSwitcherPrimary = root.findViewById(R.id.tv_switcher_primary)
        tvSwitcherSecondary = root.findViewById(R.id.tv_switcher_secondary)
        btnSwitcherCycle = root.findViewById(R.id.btn_switcher_cycle)

        notificationPanel = root.findViewById(R.id.expanded_notification_panel)
        mediaPanel = root.findViewById(R.id.expanded_media_panel)
        chargingPanel = root.findViewById(R.id.expanded_charging_panel)
        accessoryPanel = root.findViewById(R.id.expanded_accessory_panel)
        timerPanel = root.findViewById(R.id.expanded_timer_panel)
        quickActionsPanel = root.findViewById(R.id.expanded_quick_actions_panel)
        robotPanel = root.findViewById(R.id.expanded_robot_panel)
        idlePanel = root.findViewById(R.id.expanded_idle_panel)
        callPanel = root.findViewById(R.id.expanded_call_panel)
        navigationPanel = root.findViewById(R.id.expanded_navigation_panel)
        downloadPanel = root.findViewById(R.id.expanded_download_panel)

        vertNotifPanel = root.findViewById(R.id.vert_notif_panel)
        vertMediaPanel = root.findViewById(R.id.vert_media_panel)
        vertChargingPanel = root.findViewById(R.id.vert_charging_panel)
        vertAccessoryPanel = root.findViewById(R.id.vert_accessory_panel)
        vertTimerPanel = root.findViewById(R.id.vert_timer_panel)
        vertQuickActionsPanel = root.findViewById(R.id.vert_quick_actions_panel)
        vertRobotPanel = root.findViewById(R.id.vert_robot_panel)
        vertIdlePanel = root.findViewById(R.id.vert_idle_panel)
        vertCallPanel = root.findViewById(R.id.vert_call_panel)
        vertNavigationPanel = root.findViewById(R.id.vert_navigation_panel)
        vertDownloadPanel = root.findViewById(R.id.vert_download_panel)

        ivNotifAppIcon = root.findViewById(R.id.iv_notif_app_icon)
        tvNotifSender = root.findViewById(R.id.tv_notif_sender)
        tvNotifTime = root.findViewById(R.id.tv_notif_time)
        tvNotifMessage = root.findViewById(R.id.tv_notif_message)
        layoutQuickReplies = root.findViewById(R.id.layout_quick_replies)
        chipReplyOk = root.findViewById(R.id.chip_reply_ok)
        chipReplyWait = root.findViewById(R.id.chip_reply_wait)
        chipReplyReady = root.findViewById(R.id.chip_reply_ready)
        etNotifReply = root.findViewById(R.id.et_notif_reply)
        btnNotifAiReply = root.findViewById(R.id.btn_notif_ai_reply)
        btnNotifReplySend = root.findViewById(R.id.btn_notif_reply_send)
        btnNotifOpen = root.findViewById(R.id.btn_notif_open)
        btnNotifDismiss = root.findViewById(R.id.btn_notif_dismiss)
        btnNotifCollapse = root.findViewById(R.id.btn_notif_collapse)

        ivVertNotifIcon = root.findViewById(R.id.iv_vert_notif_icon)
        tvVertNotifSender = root.findViewById(R.id.tv_vert_notif_sender)
        tvVertNotifMessage = root.findViewById(R.id.tv_vert_notif_message)
        btnVertNotifOpen = root.findViewById(R.id.btn_vert_notif_open)
        btnVertNotifDismiss = root.findViewById(R.id.btn_vert_notif_dismiss)

        mediaHeaderClickable = root.findViewById(R.id.media_header_clickable)
        ivMediaArt = root.findViewById(R.id.iv_media_art)
        tvMediaTitle = root.findViewById(R.id.tv_media_title)
        tvMediaArtist = root.findViewById(R.id.tv_media_artist)
        tvMediaMetaBadge = root.findViewById(R.id.tv_media_meta_badge)
        expandedEqualizer = root.findViewById(R.id.expanded_equalizer)
        layoutMediaSeekbar = root.findViewById(R.id.layout_media_seekbar)
        tvMediaElapsed = root.findViewById(R.id.tv_media_elapsed)
        seekbarMediaProgress = root.findViewById(R.id.seekbar_media_progress)
        tvMediaDuration = root.findViewById(R.id.tv_media_duration)
        btnMediaPrev = root.findViewById(R.id.btn_media_prev)
        btnMediaPlayPause = root.findViewById(R.id.btn_media_play_pause)
        btnMediaNext = root.findViewById(R.id.btn_media_next)
        btnMediaCollapse = root.findViewById(R.id.btn_media_collapse)

        vertMediaHeaderClickable = root.findViewById(R.id.vert_media_header_clickable)
        ivVertMediaArt = root.findViewById(R.id.iv_vert_media_art)
        tvVertMediaTitle = root.findViewById(R.id.tv_vert_media_title)
        tvVertMediaArtist = root.findViewById(R.id.tv_vert_media_artist)
        tvVertMediaMeta = root.findViewById(R.id.tv_vert_media_meta)
        vertMediaEqualizer = root.findViewById(R.id.vert_media_equalizer)
        btnVertMediaPrev = root.findViewById(R.id.btn_vert_media_prev)
        btnVertMediaPlayPause = root.findViewById(R.id.btn_vert_media_play_pause)
        btnVertMediaNext = root.findViewById(R.id.btn_vert_media_next)
        btnVertMediaCollapse = root.findViewById(R.id.btn_vert_media_collapse)

        compactEqualizer.setBarCount(5)
        compactLandEqualizer.setBarCount(4)
        expandedEqualizer.setBarCount(12)
        vertMediaEqualizer.setBarCount(12)

        tvChargingStatus = root.findViewById(R.id.tv_charging_status)
        tvChargingSource = root.findViewById(R.id.tv_charging_source)
        tvChargingPercent = root.findViewById(R.id.tv_charging_percent)
        progressChargingBattery = root.findViewById(R.id.progress_charging_battery)

        tvVertChargingPercent = root.findViewById(R.id.tv_vert_charging_percent)
        tvVertChargingStatus = root.findViewById(R.id.tv_vert_charging_status)
        tvVertChargingSource = root.findViewById(R.id.tv_vert_charging_source)
        progressVertCharging = root.findViewById(R.id.progress_vert_charging)

        tvAccessoryName = root.findViewById(R.id.tv_accessory_name)
        tvAccessoryStatus = root.findViewById(R.id.tv_accessory_status)
        btnAccessoryCollapse = root.findViewById(R.id.btn_accessory_collapse)
        tvVertAccessoryName = root.findViewById(R.id.tv_vert_accessory_name)
        tvVertAccessoryStatus = root.findViewById(R.id.tv_vert_accessory_status)
        btnVertAccessoryCollapse = root.findViewById(R.id.btn_vert_accessory_collapse)

        tvTimerLabel = root.findViewById(R.id.tv_timer_label)
        tvTimerStatus = root.findViewById(R.id.tv_timer_status)
        tvTimerCountdown = root.findViewById(R.id.tv_timer_countdown)
        progressTimer = root.findViewById(R.id.progress_timer)
        btnTimerNextPhase = root.findViewById(R.id.btn_timer_next_phase)
        btnTimerPlusOne = root.findViewById(R.id.btn_timer_plus_one)
        btnTimerPauseResume = root.findViewById(R.id.btn_timer_pause_resume)
        btnTimerStop = root.findViewById(R.id.btn_timer_stop)
        btnTimerCollapse = root.findViewById(R.id.btn_timer_collapse)

        tvVertTimerLabel = root.findViewById(R.id.tv_vert_timer_label)
        tvVertTimerCountdown = root.findViewById(R.id.tv_vert_timer_countdown)
        progressVertTimer = root.findViewById(R.id.progress_vert_timer)
        btnVertTimerPlusOne = root.findViewById(R.id.btn_vert_timer_plus_one)
        btnVertTimerPauseResume = root.findViewById(R.id.btn_vert_timer_pause_resume)
        btnVertTimerStop = root.findViewById(R.id.btn_vert_timer_stop)
        btnVertTimerCollapse = root.findViewById(R.id.btn_vert_timer_collapse)

        tvQuickBatteryBadge = root.findViewById(R.id.tv_quick_battery_badge)
        btnQuickCollapse = root.findViewById(R.id.btn_quick_collapse)
        btnQuickTorch = root.findViewById(R.id.btn_quick_torch)
        tvQuickTorchState = root.findViewById(R.id.tv_quick_torch_state)
        btnQuickTimer = root.findViewById(R.id.btn_quick_timer)
        btnQuickPomodoro = root.findViewById(R.id.btn_quick_pomodoro)
        btnQuickOpenApp = root.findViewById(R.id.btn_quick_open_app)
        btnQuickVolDown = root.findViewById(R.id.btn_quick_vol_down)
        progressQuickVolume = root.findViewById(R.id.progress_quick_volume)
        tvQuickVolumePercent = root.findViewById(R.id.tv_quick_volume_percent)
        btnQuickVolUp = root.findViewById(R.id.btn_quick_vol_up)
        btnQuickClipSave = root.findViewById(R.id.btn_quick_clip_save)
        tvQuickClip1 = root.findViewById(R.id.tv_quick_clip_1)
        tvQuickClip2 = root.findViewById(R.id.tv_quick_clip_2)
        tvQuickClip3 = root.findViewById(R.id.tv_quick_clip_3)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        try {
            clipboardManager?.addPrimaryClipChangedListener(clipboardListener)
        } catch (_: Exception) {
            // Ignore registration failure
        }
        renderQuickClipboardChips()

        tvVertQuickBattery = root.findViewById(R.id.tv_vert_quick_battery)
        btnVertQuickCollapse = root.findViewById(R.id.btn_vert_quick_collapse)
        btnVertQuickTorch = root.findViewById(R.id.btn_vert_quick_torch)
        tvVertQuickTorchState = root.findViewById(R.id.tv_vert_quick_torch_state)
        btnVertQuickTimer = root.findViewById(R.id.btn_vert_quick_timer)
        btnVertQuickVolDown = root.findViewById(R.id.btn_vert_quick_vol_down)
        progressVertQuickVolume = root.findViewById(R.id.progress_vert_quick_volume)
        btnVertQuickVolUp = root.findViewById(R.id.btn_vert_quick_vol_up)
        btnVertQuickOpenApp = root.findViewById(R.id.btn_vert_quick_open_app)

        tvIdleBatteryInfo = root.findViewById(R.id.tv_idle_battery_info)
        btnIdleQuickHub = root.findViewById(R.id.btn_idle_quick_hub)
        btnIdleSettings = root.findViewById(R.id.btn_idle_settings)
        tvVertIdleBattery = root.findViewById(R.id.tv_vert_idle_battery)
        btnVertIdleQuickHub = root.findViewById(R.id.btn_vert_idle_quick_hub)
        btnVertIdleSettings = root.findViewById(R.id.btn_vert_idle_settings)

        expandedRobotFace = root.findViewById(R.id.expanded_robot_face)
        tvRobotStatus = root.findViewById(R.id.tv_robot_status)
        expandedRobotArm = root.findViewById(R.id.expanded_robot_arm)
        btnRobotCollapse = root.findViewById(R.id.btn_robot_collapse)
        tvRobotReply = root.findViewById(R.id.tv_robot_reply)
        chipRobotGreet = root.findViewById(R.id.chip_robot_greet)
        chipRobotStatus = root.findViewById(R.id.chip_robot_status)
        chipRobotFocus = root.findViewById(R.id.chip_robot_focus)
        btnRobotHub = root.findViewById(R.id.btn_robot_hub)
        etRobotPrompt = root.findViewById(R.id.et_robot_prompt)
        btnRobotMic = root.findViewById(R.id.btn_robot_mic)
        btnRobotSend = root.findViewById(R.id.btn_robot_send)

        vertRobotFace = root.findViewById(R.id.vert_robot_face)
        vertRobotArm = root.findViewById(R.id.vert_robot_arm)
        tvVertRobotReply = root.findViewById(R.id.tv_vert_robot_reply)
        btnVertRobotGreet = root.findViewById(R.id.btn_vert_robot_greet)
        btnVertRobotHub = root.findViewById(R.id.btn_vert_robot_hub)
        btnVertRobotCollapse = root.findViewById(R.id.btn_vert_robot_collapse)

        ivCallIcon = root.findViewById(R.id.iv_call_icon)
        tvCallCallerName = root.findViewById(R.id.tv_call_caller_name)
        tvCallStatus = root.findViewById(R.id.tv_call_status)
        btnCallCollapse = root.findViewById(R.id.btn_call_collapse)
        btnCallAnswer = root.findViewById(R.id.btn_call_answer)
        btnCallDecline = root.findViewById(R.id.btn_call_decline)
        tvVertCallName = root.findViewById(R.id.tv_vert_call_name)
        tvVertCallStatus = root.findViewById(R.id.tv_vert_call_status)
        btnVertCallAnswer = root.findViewById(R.id.btn_vert_call_answer)
        btnVertCallDecline = root.findViewById(R.id.btn_vert_call_decline)

        ivNavIcon = root.findViewById(R.id.iv_nav_icon)
        tvNavInstruction = root.findViewById(R.id.tv_nav_instruction)
        tvNavEta = root.findViewById(R.id.tv_nav_eta)
        btnNavCollapse = root.findViewById(R.id.btn_nav_collapse)
        btnNavOpen = root.findViewById(R.id.btn_nav_open)
        btnNavDismiss = root.findViewById(R.id.btn_nav_dismiss)
        tvVertNavInstruction = root.findViewById(R.id.tv_vert_nav_instruction)
        tvVertNavEta = root.findViewById(R.id.tv_vert_nav_eta)
        btnVertNavOpen = root.findViewById(R.id.btn_vert_nav_open)
        btnVertNavDismiss = root.findViewById(R.id.btn_vert_nav_dismiss)

        tvDownloadTitle = root.findViewById(R.id.tv_download_title)
        tvDownloadStatus = root.findViewById(R.id.tv_download_status)
        tvDownloadPercent = root.findViewById(R.id.tv_download_percent)
        btnDownloadCollapse = root.findViewById(R.id.btn_download_collapse)
        progressDownload = root.findViewById(R.id.progress_download)
        btnDownloadOpen = root.findViewById(R.id.btn_download_open)
        btnDownloadDismiss = root.findViewById(R.id.btn_download_dismiss)
        tvVertDownloadTitle = root.findViewById(R.id.tv_vert_download_title)
        tvVertDownloadPercent = root.findViewById(R.id.tv_vert_download_percent)
        progressVertDownload = root.findViewById(R.id.progress_vert_download)
        btnVertDownloadOpen = root.findViewById(R.id.btn_vert_download_open)
        btnVertDownloadDismiss = root.findViewById(R.id.btn_vert_download_dismiss)
    }

    private fun wireInteractions(root: View) {
        setupInteractiveTouchHandling(root)

        val openNotifHandler: (View) -> Unit = {
            exitReplyComposeMode(clearText = true)
            val notif = IslandStateBus.activeNotification.value
            if (notif != null) {
                launchNotificationTarget(notif)
                IslandStateBus.clearNotification(notif.key)
            }
            collapsePill()
        }
        val dismissNotifHandler: (View) -> Unit = {
            exitReplyComposeMode(clearText = true)
            val notif = IslandStateBus.activeNotification.value
            if (notif != null) {
                IslandStateBus.requestDismissNotification(notif.key)
            }
            collapsePill()
        }

        // Notification & Quick Reply actions (Horizontal + Vertical)
        btnNotifCollapse.setOnClickListener { collapsePill() }
        btnNotifOpen.setOnClickListener(openNotifHandler)
        btnNotifDismiss.setOnClickListener(dismissNotifHandler)
        btnVertNotifOpen.setOnClickListener(openNotifHandler)
        btnVertNotifDismiss.setOnClickListener(dismissNotifHandler)

        val wireReplyChip: (TextView) -> Unit = { chip ->
            chip.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                exitReplyComposeMode(clearText = true)
                val notif = IslandStateBus.activeNotification.value
                if (notif != null) {
                    interactiveController.sendQuickReply(notif, chip.text.toString())
                }
                collapsePill()
            }
        }
        wireReplyChip(chipReplyOk)
        wireReplyChip(chipReplyWait)
        wireReplyChip(chipReplyReady)

        etNotifReply.setOnClickListener { enterReplyComposeMode() }
        etNotifReply.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                enterReplyComposeMode()
            }
        }
        etNotifReply.onImeBackPressed = {
            exitReplyComposeMode(clearText = false)
            IslandStateBus.activeNotification.value?.key?.let { key ->
                scheduleNotificationAutoCollapse(key)
            }
        }
        etNotifReply.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (!s.isNullOrEmpty()) {
                    isComposingReply = true
                    autoDismissNotificationJob?.cancel()
                }
            }
        })
        etNotifReply.setOnEditorActionListener { _, actionId, event ->
            val isSendAction = actionId == EditorInfo.IME_ACTION_SEND ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_UP)
            if (isSendAction) {
                submitInlineReply()
                true
            } else {
                false
            }
        }
        btnNotifAiReply.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            val notif = IslandStateBus.activeNotification.value ?: return@setOnClickListener
            autoDismissNotificationJob?.cancel()
            RobotCompanionCoordinator.requestSmartRepliesForNotification(notif)
        }
        btnNotifReplySend.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            submitInlineReply()
        }

        // Multi-Activity Switcher actions
        val cycleActivityHandler: (View) -> Unit = {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            cyclePreferredLiveMode()
        }
        tvSwitcherSecondary.setOnClickListener(cycleActivityHandler)
        btnSwitcherCycle.setOnClickListener(cycleActivityHandler)
        compactSecondaryBadge.setOnClickListener(cycleActivityHandler)
        compactLandSecondaryBadge.setOnClickListener(cycleActivityHandler)

        // Media transport & SeekBar actions (Horizontal + Vertical)
        val openMediaHandler: (View) -> Unit = {
            IslandStateBus.activeMedia.value?.let { launchMediaApp(it) }
            collapsePill()
        }
        val prevMediaHandler: (View) -> Unit = {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            dispatchMediaControlCommand(MediaCommand.PREVIOUS, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        val playPauseMediaHandler: (View) -> Unit = {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            dispatchMediaControlCommand(MediaCommand.PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
        val nextMediaHandler: (View) -> Unit = {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            dispatchMediaControlCommand(MediaCommand.NEXT, KeyEvent.KEYCODE_MEDIA_NEXT)
        }
        mediaHeaderClickable.setOnClickListener(openMediaHandler)
        btnMediaPrev.setOnClickListener(prevMediaHandler)
        btnMediaPlayPause.setOnClickListener(playPauseMediaHandler)
        btnMediaNext.setOnClickListener(nextMediaHandler)
        btnMediaCollapse.setOnClickListener { collapsePill() }

        seekbarMediaProgress.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                val duration = IslandStateBus.activeMedia.value?.durationMs ?: 0L
                if (duration > 0L) {
                    val targetPos = (duration * progress) / 1000L
                    tvMediaElapsed.text = formatDurationMs(targetPos)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isSeekingMedia = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                val duration = IslandStateBus.activeMedia.value?.durationMs ?: 0L
                val progress = seekBar?.progress ?: 0
                isSeekingMedia = false
                if (duration > 0L) {
                    val targetPos = (duration * progress) / 1000L
                    displayedMediaPositionMs = targetPos
                    IslandStateBus.sendMediaCommand(MediaCommand.SEEK_TO(targetPos))
                }
            }
        })

        vertMediaHeaderClickable.setOnClickListener(openMediaHandler)
        btnVertMediaPrev.setOnClickListener(prevMediaHandler)
        btnVertMediaPlayPause.setOnClickListener(playPauseMediaHandler)
        btnVertMediaNext.setOnClickListener(nextMediaHandler)
        btnVertMediaCollapse.setOnClickListener { collapsePill() }

        // Incoming / Ongoing Call actions (Horizontal + Vertical)
        val answerCallHandler: (View) -> Unit = {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            val call = IslandStateBus.activeCall.value
            if (!interactiveController.triggerNotificationAction(call.answerAction)) {
                interactiveController.openPendingIntent(call.contentIntent)
            }
            collapsePill()
        }
        val declineCallHandler: (View) -> Unit = {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            val call = IslandStateBus.activeCall.value
            if (!interactiveController.triggerNotificationAction(call.declineAction)) {
                IslandStateBus.requestDismissNotification(call.key)
            } else {
                IslandStateBus.clearCall(call.key)
            }
            collapsePill()
        }
        btnCallAnswer.setOnClickListener(answerCallHandler)
        btnCallDecline.setOnClickListener(declineCallHandler)
        btnCallCollapse.setOnClickListener { collapsePill() }
        btnVertCallAnswer.setOnClickListener(answerCallHandler)
        btnVertCallDecline.setOnClickListener(declineCallHandler)

        // Live Maps Navigation actions (Horizontal + Vertical)
        val openNavHandler: (View) -> Unit = {
            val nav = IslandStateBus.activeNavigation.value
            interactiveController.openPendingIntent(nav.contentIntent)
            collapsePill()
        }
        val dismissNavHandler: (View) -> Unit = {
            val nav = IslandStateBus.activeNavigation.value
            IslandStateBus.requestDismissNotification(nav.key)
            collapsePill()
        }
        btnNavOpen.setOnClickListener(openNavHandler)
        btnNavDismiss.setOnClickListener(dismissNavHandler)
        btnNavCollapse.setOnClickListener { collapsePill() }
        btnVertNavOpen.setOnClickListener(openNavHandler)
        btnVertNavDismiss.setOnClickListener(dismissNavHandler)

        // Live Download progress actions (Horizontal + Vertical)
        val openDownloadHandler: (View) -> Unit = {
            val download = IslandStateBus.activeDownload.value
            interactiveController.openPendingIntent(download.contentIntent)
            collapsePill()
        }
        val dismissDownloadHandler: (View) -> Unit = {
            val download = IslandStateBus.activeDownload.value
            simulatedDownloadJob?.cancel()
            IslandStateBus.requestDismissNotification(download.key)
            collapsePill()
        }
        btnDownloadOpen.setOnClickListener(openDownloadHandler)
        btnDownloadDismiss.setOnClickListener(dismissDownloadHandler)
        btnDownloadCollapse.setOnClickListener { collapsePill() }
        btnVertDownloadOpen.setOnClickListener(openDownloadHandler)
        btnVertDownloadDismiss.setOnClickListener(dismissDownloadHandler)

        // Audio Accessory collapse
        btnAccessoryCollapse.setOnClickListener { collapsePill() }
        btnVertAccessoryCollapse.setOnClickListener { collapsePill() }

        // Live Timer / Pomodoro panel actions (Horizontal + Vertical)
        btnTimerNextPhase.setOnClickListener {
            HapticFeedbackEngine.performViewPulse(it, HapticPulse.EXPAND)
            interactiveController.advanceToNextPomodoroPhase()
        }
        val plusOneHandler: (View) -> Unit = {
            HapticFeedbackEngine.performViewPulse(it, HapticPulse.TICK)
            interactiveController.addOneMinuteToTimer()
        }
        val pauseResumeHandler: (View) -> Unit = {
            HapticFeedbackEngine.performViewPulse(it, HapticPulse.TICK)
            interactiveController.toggleTimerPause()
        }
        val stopTimerHandler: (View) -> Unit = {
            HapticFeedbackEngine.performViewPulse(it, HapticPulse.TICK)
            interactiveController.stopTimer()
            collapsePill()
        }
        btnTimerPlusOne.setOnClickListener(plusOneHandler)
        btnTimerPauseResume.setOnClickListener(pauseResumeHandler)
        btnTimerStop.setOnClickListener(stopTimerHandler)
        btnTimerCollapse.setOnClickListener { collapsePill() }

        btnVertTimerPlusOne.setOnClickListener(plusOneHandler)
        btnVertTimerPauseResume.setOnClickListener(pauseResumeHandler)
        btnVertTimerStop.setOnClickListener(stopTimerHandler)
        btnVertTimerCollapse.setOnClickListener { collapsePill() }

        // Quick Actions Hub controls (Horizontal + Vertical)
        val torchHandler: (View) -> Unit = {
            HapticFeedbackEngine.performViewPulse(it, HapticPulse.TICK)
            interactiveController.toggleTorch()
        }
        val startQuickTimerHandler: (View) -> Unit = {
            HapticFeedbackEngine.performViewPulse(it, HapticPulse.EXPAND)
            isQuickActionsOpen = false
            interactiveController.startTimer(5 * 60, "Timer 5 Menit")
            currentMode = IslandDisplayMode.TIMER
            showActiveExpandedPanel(currentMode, forceHorizontalBanner = false)
            updateExpandedGeometryForCurrentMode()
        }
        val volDownHandler: (View) -> Unit = {
            HapticFeedbackEngine.performViewPulse(it, HapticPulse.TICK)
            interactiveController.adjustMediaVolume(-1)
        }
        val volUpHandler: (View) -> Unit = {
            HapticFeedbackEngine.performViewPulse(it, HapticPulse.TICK)
            interactiveController.adjustMediaVolume(1)
        }
        btnQuickCollapse.setOnClickListener { collapsePill() }
        btnQuickTorch.setOnClickListener(torchHandler)
        btnQuickTimer.setOnClickListener(startQuickTimerHandler)
        btnQuickPomodoro.setOnClickListener {
            HapticFeedbackEngine.performViewPulse(it, HapticPulse.EXPAND)
            isQuickActionsOpen = false
            interactiveController.startPomodoroCycle(25, 5)
            IslandStateBus.setPreferredLiveMode(IslandDisplayMode.TIMER)
            currentMode = IslandDisplayMode.TIMER
            showActiveExpandedPanel(currentMode, forceHorizontalBanner = false)
            updateExpandedGeometryForCurrentMode()
        }
        btnQuickOpenApp.setOnClickListener { openMainSettingsActivity() }
        btnQuickVolDown.setOnClickListener(volDownHandler)
        btnQuickVolUp.setOnClickListener(volUpHandler)
        btnQuickClipSave.setOnClickListener {
            HapticFeedbackEngine.performViewPulse(it, HapticPulse.TICK)
            captureCurrentClipboard(showFeedback = true)
        }
        listOf(tvQuickClip1, tvQuickClip2, tvQuickClip3).forEachIndexed { idx, chip ->
            chip.setOnClickListener {
                copyHistoryClipToClipboard(idx, chip)
            }
        }

        btnVertQuickCollapse.setOnClickListener { collapsePill() }
        btnVertQuickTorch.setOnClickListener(torchHandler)
        btnVertQuickTimer.setOnClickListener(startQuickTimerHandler)
        btnVertQuickOpenApp.setOnClickListener { openMainSettingsActivity() }
        btnVertQuickVolDown.setOnClickListener(volDownHandler)
        btnVertQuickVolUp.setOnClickListener(volUpHandler)

        // Idle actions (Horizontal + Vertical)
        btnIdleQuickHub.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            openQuickActionsHub()
        }
        btnIdleSettings.setOnClickListener { openMainSettingsActivity() }
        btnVertIdleQuickHub.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            openQuickActionsHub()
        }
        btnVertIdleSettings.setOnClickListener { openMainSettingsActivity() }

        // Interactive ROBIT Companion & AI Assistant controls
        val patRobotHandler: (View) -> Unit = {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            RobotCompanionCoordinator.patRobot()
            springAnimator.animatePulseBounce(pillContainer)
        }
        expandedRobotFace.setOnClickListener(patRobotHandler)
        vertRobotFace.setOnClickListener(patRobotHandler)
        expandedRobotArm.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            RobotCompanionCoordinator.triggerLocalGreeting()
        }
        vertRobotArm.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            RobotCompanionCoordinator.triggerLocalGreeting()
        }

        chipRobotGreet.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            RobotCompanionCoordinator.triggerLocalGreeting()
        }
        btnVertRobotGreet.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            RobotCompanionCoordinator.triggerLocalGreeting()
        }
        chipRobotStatus.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            RobotCompanionCoordinator.askRobot("Cek kondisi HP sekarang dan beri satu saran singkat.")
        }
        chipRobotFocus.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            RobotCompanionCoordinator.askRobot("Berikan satu tips fokus atau semangat singkat untuk sekarang.")
        }
        btnRobotHub.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            exitRobotComposeMode(clearText = false)
            isRobotAssistantOpen = false
            openQuickActionsHub()
        }
        btnVertRobotHub.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            isRobotAssistantOpen = false
            openQuickActionsHub()
        }
        btnRobotCollapse.setOnClickListener { collapsePill() }
        btnVertRobotCollapse.setOnClickListener { collapsePill() }

        etRobotPrompt.setOnClickListener { enterRobotComposeMode() }
        etRobotPrompt.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                enterRobotComposeMode()
            }
        }
        etRobotPrompt.onImeBackPressed = {
            exitRobotComposeMode(clearText = false)
        }
        etRobotPrompt.setOnEditorActionListener { _, actionId, event ->
            val isSendAction = actionId == EditorInfo.IME_ACTION_SEND ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_UP)
            if (isSendAction) {
                submitRobotPrompt()
                true
            } else {
                false
            }
        }
        btnRobotMic.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            exitRobotComposeMode(clearText = false)
            RobitVoiceCaptureActivity.launch(this)
        }
        btnRobotSend.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            submitRobotPrompt()
        }
    }

    private fun setupInteractiveTouchHandling(root: View) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val swipeThresholdPx = geometry.dpToPx(44).toFloat()

        var downRawX = 0f
        var downRawY = 0f
        var startWindowX = 0
        var startWindowY = 0
        var longPressTriggered = false

        val pillGestureListener = View.OnTouchListener { _, event ->
            val settings = preferencesRepository.settings.value
            val params = windowParams

            when (event.actionMasked) {
                MotionEvent.ACTION_OUTSIDE -> {
                    if (isExpanded) {
                        collapsePill()
                        true
                    } else {
                        false
                    }
                }

                MotionEvent.ACTION_DOWN -> {
                    wakeUpFromAntiBurnIn(resetTranslation = false)
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startWindowX = params?.x ?: 0
                    startWindowY = params?.y ?: 0
                    isDraggingPosition = false
                    longPressTriggered = false

                    longPressJob?.cancel()
                    if (settings.gestureControlsEnabled && !settings.dragToRepositionEnabled) {
                        longPressJob = serviceScope.launch {
                            delay(LONG_PRESS_MS)
                            longPressTriggered = true
                            pillContainer.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            openQuickActionsHub()
                        }
                    }
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY

                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                        longPressJob?.cancel()
                    }

                    if (settings.dragToRepositionEnabled && !isExpanded && params != null) {
                        if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                            isDraggingPosition = true
                            if (geometry.isLandscapeMode()) {
                                val edgeDelta = if (geometry.isCutoutOnRightSide()) -dx.toInt() else dx.toInt()
                                params.x = (startWindowX + edgeDelta).coerceIn(
                                    geometry.dpToPx(IslandSettings.MIN_OFFSET_Y),
                                    geometry.dpToPx(IslandSettings.MAX_OFFSET_Y)
                                )
                                params.y = (startWindowY + dy.toInt()).coerceIn(
                                    geometry.dpToPx(-100),
                                    geometry.dpToPx(100)
                                )
                            } else {
                                params.x = (startWindowX + dx.toInt()).coerceIn(
                                    geometry.dpToPx(IslandSettings.MIN_OFFSET_X),
                                    geometry.dpToPx(IslandSettings.MAX_OFFSET_X)
                                )
                                params.y = (startWindowY + dy.toInt()).coerceIn(
                                    geometry.dpToPx(IslandSettings.MIN_OFFSET_Y),
                                    geometry.dpToPx(IslandSettings.MAX_OFFSET_Y)
                                )
                            }
                            updateLayoutSafely()
                        }
                    } else if (settings.gestureControlsEnabled && !longPressTriggered && abs(dx) > touchSlop) {
                        pillContainer.translationX =
                            (dx * 0.25f).coerceIn(-geometry.dpToPx(24).toFloat(), geometry.dpToPx(24).toFloat())
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    longPressJob?.cancel()
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY

                    if (pillContainer.translationX != 0f) {
                        pillContainer.animate().translationX(0f).setDuration(180L).start()
                    }

                    if (isDraggingPosition && params != null) {
                        isDraggingPosition = false
                        preferencesRepository.updateSettings { current ->
                            if (geometry.isLandscapeMode()) {
                                current.copy(
                                    offsetXDp = geometry.pxToDp(params.y)
                                        .coerceIn(IslandSettings.MIN_OFFSET_X, IslandSettings.MAX_OFFSET_X),
                                    offsetYDp = geometry.pxToDp(params.x)
                                        .coerceIn(IslandSettings.MIN_OFFSET_Y, IslandSettings.MAX_OFFSET_Y)
                                )
                            } else {
                                current.copy(
                                    offsetXDp = geometry.pxToDp(params.x),
                                    offsetYDp = geometry.pxToDp(params.y)
                                )
                            }
                        }
                        pillContainer.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        return@OnTouchListener true
                    }
                    isDraggingPosition = false

                    if (longPressTriggered || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                        return@OnTouchListener true
                    }

                    if (settings.gestureControlsEnabled && isExpanded && dy < -swipeThresholdPx && abs(dy) > abs(dx)) {
                        pillContainer.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        collapsePill()
                        return@OnTouchListener true
                    }

                    if (settings.gestureControlsEnabled && abs(dx) > swipeThresholdPx && abs(dx) > abs(dy)) {
                        handleHorizontalSwipe(pillContainer, swipedRight = dx > 0)
                        return@OnTouchListener true
                    }

                    if (abs(dx) <= touchSlop && abs(dy) <= touchSlop) {
                        pillContainer.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (!isExpanded) {
                            expandPill()
                        } else if (currentMode == IslandDisplayMode.CHARGING ||
                            currentMode == IslandDisplayMode.ACCESSORY ||
                            currentMode == IslandDisplayMode.IDLE
                        ) {
                            collapsePill()
                        }
                    }
                    true
                }

                else -> false
            }
        }

        root.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_OUTSIDE, MotionEvent.ACTION_DOWN -> {
                    if (isExpanded) {
                        collapsePill()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
        pillContainer.setOnTouchListener(pillGestureListener)
    }

    private fun handleHorizontalSwipe(view: View, swipedRight: Boolean) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        val liveModes = computeActiveLiveModes(
            settings = preferencesRepository.settings.value,
            call = IslandStateBus.activeCall.value,
            navigation = IslandStateBus.activeNavigation.value,
            download = IslandStateBus.activeDownload.value,
            notification = IslandStateBus.activeNotification.value,
            timer = IslandStateBus.timerState.value,
            media = IslandStateBus.activeMedia.value
        )
        when (currentMode) {
            IslandDisplayMode.NOTIFICATION -> {
                IslandStateBus.activeNotification.value?.let { notif ->
                    IslandStateBus.requestDismissNotification(notif.key)
                }
                if (isExpanded) collapsePill()
            }

            IslandDisplayMode.MEDIA -> {
                val cmd = if (swipedRight) MediaCommand.PREVIOUS else MediaCommand.NEXT
                val keyCode = if (swipedRight) {
                    KeyEvent.KEYCODE_MEDIA_PREVIOUS
                } else {
                    KeyEvent.KEYCODE_MEDIA_NEXT
                }
                dispatchMediaControlCommand(cmd, keyCode)
                springAnimator.animatePulseBounce(pillContainer)
            }

            else -> {
                if (liveModes.size >= 2) {
                    cyclePreferredLiveMode()
                } else if (isExpanded) {
                    collapsePill()
                } else {
                    openQuickActionsHub()
                }
            }
        }
    }

    private fun startObservingState() {
        // 0. Upgrade/downgrade window type live when user toggles Accessibility Service
        serviceScope.launch {
            IslandStateBus.isAccessibilityServiceConnected.collectLatest { connected ->
                reattachIfLayerChanged(connected)
            }
        }

        // 1. Live geometry & anti-burn-in customization updates
        serviceScope.launch {
            preferencesRepository.settings.collectLatest { settings ->
                applyGeometryFromSettings(settings)
                if (!settings.amoledAntiBurnInEnabled) {
                    wakeUpFromAntiBurnIn(resetTranslation = true)
                }
                if (!settings.robitVoiceEnabled) {
                    RobotCompanionCoordinator.stopSpeakingVoice()
                }
            }
        }

        // 2. Combined live content state across all interactive modules
        serviceScope.launch {
            val primaryFlow = combine(
                preferencesRepository.settings,
                IslandStateBus.activeNotification,
                IslandStateBus.activeMedia,
                IslandStateBus.batteryState,
                IslandStateBus.timerState
            ) { settings, notification, media, battery, timer ->
                PrimaryOverlayState(settings, notification, media, battery, timer)
            }

            val secondaryFlow = combine(
                IslandStateBus.accessoryState,
                IslandStateBus.isTorchOn,
                IslandStateBus.mediaVolumePercent,
                IslandStateBus.robotState
            ) { accessory, torch, vol, robot ->
                SecondaryOverlayState(accessory, torch, vol, robot)
            }

            val activityFlow = combine(
                IslandStateBus.activeCall,
                IslandStateBus.activeNavigation,
                IslandStateBus.activeDownload,
                IslandStateBus.preferredLiveMode,
                IslandStateBus.isFullscreenAppActive
            ) { call, nav, download, preferredMode, isFullscreen ->
                ActivityOverlayState(call, nav, download, preferredMode, isFullscreen)
            }

            combine(primaryFlow, secondaryFlow, activityFlow) { primary, sec, act ->
                OverlayRenderSnapshot(
                    settings = primary.settings,
                    notification = primary.notification,
                    media = primary.media,
                    battery = primary.battery,
                    accessory = sec.accessory,
                    timer = primary.timer,
                    robot = sec.robot,
                    isTorchOn = sec.isTorchOn,
                    volumePercent = sec.volumePercent,
                    call = act.call,
                    navigation = act.navigation,
                    download = act.download,
                    preferredLiveMode = act.preferredLiveMode,
                    isFullscreen = act.isFullscreen
                )
            }.collectLatest { snapshot ->
                renderSnapshot(snapshot)
            }
        }

        // 3. Interactive commands from Settings UI & Live Hub
        serviceScope.launch {
            IslandStateBus.overlayCommands.collectLatest { command ->
                when (command) {
                    IslandCommand.ToggleExpand -> {
                        if (isExpanded) collapsePill() else expandPill()
                    }
                    IslandCommand.Collapse -> collapsePill()
                    IslandCommand.SimulateChargingBanner -> {
                        isQuickActionsOpen = false
                        isRobotAssistantOpen = false
                        val currentBattery = IslandStateBus.batteryState.value
                        IslandStateBus.updateBattery(
                            level = currentBattery.level,
                            isCharging = true,
                            chargeSource = "Simulasi Pengisian Cepat",
                            triggerBanner = true
                        )
                        HapticFeedbackEngine.performSystemPulse(this@DynamicIslandOverlayService, HapticPulse.EXPAND)
                    }
                    is IslandCommand.SimulateBatteryAlert -> {
                        isQuickActionsOpen = false
                        isRobotAssistantOpen = false
                        val threshold = preferencesRepository.settings.value.lowBatteryThresholdPercent
                        if (command.isLow) {
                            val simLevel = threshold.coerceAtMost(15)
                            IslandStateBus.updateBattery(
                                level = simLevel,
                                isCharging = false,
                                chargeSource = "Baterai Tinggal $simLevel%",
                                triggerBanner = true,
                                alertKind = BatteryAlertKind.LOW,
                                alertMessage = "Segera isi daya agar aktivitas lancar",
                                triggerThresholdAlert = true
                            )
                            RobotCompanionCoordinator.notifyBatteryThresholdAlert(isLow = true, levelPercent = simLevel)
                            HapticFeedbackEngine.performSystemPulse(this@DynamicIslandOverlayService, HapticPulse.ALERT)
                        } else {
                            IslandStateBus.updateBattery(
                                level = 100,
                                isCharging = true,
                                chargeSource = "Baterai Penuh",
                                triggerBanner = true,
                                alertKind = BatteryAlertKind.FULL,
                                alertMessage = "Siap dicabut agar sel baterai awet",
                                triggerThresholdAlert = true
                            )
                            RobotCompanionCoordinator.notifyBatteryThresholdAlert(isLow = false, levelPercent = 100)
                            HapticFeedbackEngine.performSystemPulse(this@DynamicIslandOverlayService, HapticPulse.SUCCESS)
                        }
                    }
                    IslandCommand.OpenQuickActions -> openQuickActionsHub()
                    IslandCommand.OpenRobotAssistant -> {
                        isQuickActionsOpen = false
                        isRobotAssistantOpen = true
                        currentMode = IslandDisplayMode.ROBOT
                        if (!isExpanded) expandPill() else updateExpandedGeometryForCurrentMode()
                    }
                    IslandCommand.PatRobot -> {
                        wakeUpFromAntiBurnIn(resetTranslation = false)
                        RobotCompanionCoordinator.patRobot()
                        HapticFeedbackEngine.performSystemPulse(this@DynamicIslandOverlayService, HapticPulse.SUCCESS)
                        springAnimator.animatePulseBounce(pillContainer)
                    }
                    is IslandCommand.AskRobot -> {
                        wakeUpFromAntiBurnIn(resetTranslation = false)
                        RobotCompanionCoordinator.askRobot(command.prompt)
                    }
                    IslandCommand.RequestVoiceToRobit -> {
                        RobitVoiceCaptureActivity.launch(this@DynamicIslandOverlayService)
                    }
                    IslandCommand.CycleActiveActivity -> cyclePreferredLiveMode()
                    is IslandCommand.SelectActivityMode -> {
                        IslandStateBus.setPreferredLiveMode(command.mode)
                        currentMode = command.mode
                        if (!isExpanded) expandPill() else updateExpandedGeometryForCurrentMode()
                    }
                    IslandCommand.SimulateIncomingCall -> startSimulatedCall()
                    IslandCommand.SimulateNavigation -> startSimulatedNavigation()
                    IslandCommand.SimulateDownload -> startSimulatedDownload()
                    IslandCommand.ToggleTorch -> {
                        interactiveController.toggleTorch()
                        springAnimator.animatePulseBounce(pillContainer)
                    }
                    is IslandCommand.StartTimer -> {
                        isQuickActionsOpen = false
                        isRobotAssistantOpen = false
                        interactiveController.startTimer(command.durationSeconds, command.label)
                        IslandStateBus.setPreferredLiveMode(IslandDisplayMode.TIMER)
                        currentMode = IslandDisplayMode.TIMER
                        if (!isExpanded) expandPill() else updateExpandedGeometryForCurrentMode()
                    }
                    is IslandCommand.StartPomodoro -> {
                        isQuickActionsOpen = false
                        isRobotAssistantOpen = false
                        interactiveController.startPomodoroCycle(command.focusMinutes, command.breakMinutes)
                        IslandStateBus.setPreferredLiveMode(IslandDisplayMode.TIMER)
                        currentMode = IslandDisplayMode.TIMER
                        if (!isExpanded) expandPill() else updateExpandedGeometryForCurrentMode()
                    }
                    IslandCommand.NextPomodoroPhase -> {
                        interactiveController.advanceToNextPomodoroPhase()
                        springAnimator.animatePulseBounce(pillContainer)
                    }
                    IslandCommand.ToggleTimerPause -> interactiveController.toggleTimerPause()
                    IslandCommand.AddTimerMinute -> interactiveController.addOneMinuteToTimer()
                    IslandCommand.StopTimer -> {
                        interactiveController.stopTimer()
                        if (isExpanded && currentMode == IslandDisplayMode.TIMER) collapsePill()
                    }
                    is IslandCommand.AdjustVolume -> interactiveController.adjustMediaVolume(command.direction)
                }
            }
        }
    }

    private fun renderSnapshot(snapshot: OverlayRenderSnapshot) {
        val settings = snapshot.settings
        val notification = snapshot.notification
        val media = snapshot.media
        val battery = snapshot.battery
        val accessory = snapshot.accessory
        val timer = snapshot.timer
        val robot = snapshot.robot
        val call = snapshot.call
        val navigation = snapshot.navigation
        val download = snapshot.download

        val liveModes = computeActiveLiveModes(
            settings = settings,
            call = call,
            navigation = navigation,
            download = download,
            notification = notification,
            timer = timer,
            media = media
        )
        val hasSecondaryBadge = liveModes.size >= 2

        val preferred = snapshot.preferredLiveMode
        val showBatteryBanner = (battery.isThresholdAlertActive && settings.batteryAlertsEnabled) ||
            (settings.showChargingIndicator && battery.isTransientBannerActive)
        val nextMode = when {
            isQuickActionsOpen && isExpanded -> IslandDisplayMode.QUICK_ACTIONS
            isRobotAssistantOpen && isExpanded -> IslandDisplayMode.ROBOT
            showBatteryBanner -> IslandDisplayMode.CHARGING
            accessory.isTransientBannerActive -> IslandDisplayMode.ACCESSORY
            preferred != null && preferred in liveModes -> preferred
            liveModes.isNotEmpty() -> liveModes.first()
            settings.robotCompanionEnabled -> IslandDisplayMode.ROBOT
            else -> IslandDisplayMode.IDLE
        }

        val previousMode = currentMode
        currentMode = nextMode

        val hasAnyLiveBadge = (nextMode != IslandDisplayMode.IDLE && nextMode != IslandDisplayMode.ROBOT) ||
            snapshot.isTorchOn ||
            (nextMode == IslandDisplayMode.ROBOT && (robot.isSpeaking || robot.isAiThinking))

        val isMorphing = springAnimator.isMorphRunning
        val hiddenByFullscreen = settings.autoHideFullscreenEnabled &&
            snapshot.isFullscreen &&
            !isExpanded &&
            !isMorphing &&
            nextMode != IslandDisplayMode.CALL

        val shouldBeVisible = !hiddenByFullscreen && !(settings.autoHideWhenIdle && !hasAnyLiveBadge && !isExpanded && !isMorphing)
        overlayRootView?.visibility = if (shouldBeVisible) View.VISIBLE else View.GONE

        applyVisualTheme(settings, nextMode, media)

        val batteryPrefix = if (battery.isCharging) "Mengisi" else "Baterai"
        val idleSummary = "$batteryPrefix ${battery.level}% • Tahan: Hub"
        tvIdleBatteryInfo.text = idleSummary
        tvVertIdleBattery.text = "$batteryPrefix ${battery.level}%"
        bindQuickActionsViews(battery, snapshot.isTorchOn, snapshot.volumePercent)
        bindRobotExpandedViews(robot, battery, settings)

        val secondaryMode = liveModes.firstOrNull { it != nextMode }
        bindCompactSecondaryBadge(secondaryMode, settings.robotThemeColor.colorInt)
        bindActivitySwitcherStrip(nextMode, secondaryMode, liveModes, snapshot)

        when (nextMode) {
            IslandDisplayMode.QUICK_ACTIONS -> bindCompactTorchOrIdle(snapshot.isTorchOn)

            IslandDisplayMode.ROBOT -> {
                if (snapshot.isTorchOn) {
                    bindCompactTorchOrIdle(true)
                } else {
                    bindRobotCompactViews(robot, settings)
                }
            }

            IslandDisplayMode.CALL -> bindCallViews(call)

            IslandDisplayMode.NAVIGATION -> bindNavigationViews(navigation)

            IslandDisplayMode.DOWNLOAD -> bindDownloadViews(download)

            IslandDisplayMode.CHARGING -> {
                bindChargingViews(battery)
                if (battery.lastEventTimestamp != lastChargingTimestamp) {
                    lastChargingTimestamp = battery.lastEventTimestamp
                    if (!isExpanded) expandPill() else updateExpandedGeometryForCurrentMode()
                    scheduleChargingBannerReset()
                }
            }

            IslandDisplayMode.ACCESSORY -> {
                bindAccessoryViews(accessory)
                if (accessory.lastEventTimestamp != lastAccessoryTimestamp) {
                    lastAccessoryTimestamp = accessory.lastEventTimestamp
                    if (!isExpanded) expandPill() else updateExpandedGeometryForCurrentMode()
                    scheduleAccessoryBannerReset()
                }
            }

            IslandDisplayMode.NOTIFICATION -> {
                if (notification != null) {
                    bindNotificationViews(notification, settings.robotThemeColor.colorInt)
                    if (notification.key != lastNotificationKey) {
                        lastNotificationKey = notification.key
                        if (!isExpanded) {
                            expandPill()
                        } else {
                            updateExpandedGeometryForCurrentMode()
                        }
                        scheduleNotificationAutoCollapse(notification.key)
                    }
                }
            }

            IslandDisplayMode.TIMER -> bindTimerViews(timer)

            IslandDisplayMode.MEDIA -> {
                if (media != null) {
                    bindMediaViews(media, settings)
                }
            }

            IslandDisplayMode.IDLE -> bindCompactTorchOrIdle(snapshot.isTorchOn)
        }

        if (nextMode != IslandDisplayMode.MEDIA) {
            mediaProgressTickerJob?.cancel()
            mediaProgressTickerJob = null
        }

        if (nextMode == IslandDisplayMode.CALL && call.isIncoming && call.key != lastCallKey) {
            lastCallKey = call.key
            if (!isExpanded) expandPill() else updateExpandedGeometryForCurrentMode()
        }

        if (isExpanded) {
            val floatingBanner = geometry.isFloatingBannerNotification(nextMode, notification)
            if (previousMode != nextMode && nextMode != IslandDisplayMode.NOTIFICATION) {
                updateExpandedGeometryForCurrentMode()
            } else {
                showActiveExpandedPanel(nextMode, forceHorizontalBanner = floatingBanner)
            }
        } else if (!springAnimator.isMorphRunning) {
            syncCompactContainerVisibility()
            if (!geometry.isLandscapeMode() && !isDraggingPosition) {
                val targetW = geometry.computeCompactWidthPx(
                    settings = settings,
                    isRobotSpeaking = shouldWidenCompactForRobot(nextMode, robot, snapshot.isTorchOn),
                    hasSecondaryBadge = hasSecondaryBadge
                )
                val targetH = geometry.computeCompactHeightPx(settings, hasSecondaryBadge)
                if (pillContainer.layoutParams?.width != targetW || pillContainer.layoutParams?.height != targetH) {
                    lockWindowSizeForMorph(
                        maxOf(targetW, pillContainer.layoutParams?.width ?: targetW),
                        maxOf(targetH, pillContainer.layoutParams?.height ?: targetH)
                    )
                    springAnimator.animateCompactSize(
                        pillContainer,
                        pillBackground,
                        targetW,
                        targetH,
                        onComplete = {
                            overlayRootView?.post {
                                if (!isExpanded && !springAnimator.isMorphRunning) {
                                    unlockWindowSize(
                                        targetPillWidthPx = targetW,
                                        targetPillHeightPx = targetH
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }

        val isQuietIdleOrWatching = (nextMode == IslandDisplayMode.IDLE ||
            (nextMode == IslandDisplayMode.ROBOT && !robot.isSpeaking && !robot.isAiThinking))
        if (isQuietIdleOrWatching &&
            !snapshot.isTorchOn &&
            !isExpanded &&
            !springAnimator.isMorphRunning &&
            settings.amoledAntiBurnInEnabled &&
            shouldBeVisible
        ) {
            scheduleIdleDimIfNeeded()
        } else {
            wakeUpFromAntiBurnIn(resetTranslation = false)
        }
    }

    private fun computeActiveLiveModes(
        settings: IslandSettings,
        call: IslandCallState,
        navigation: IslandNavigationState,
        download: IslandDownloadState,
        notification: IslandNotification?,
        timer: IslandTimerState,
        media: IslandMediaState?
    ): List<IslandDisplayMode> {
        return buildList {
            if (call.isActive) add(IslandDisplayMode.CALL)
            if (navigation.isActive) add(IslandDisplayMode.NAVIGATION)
            if (download.isActive) add(IslandDisplayMode.DOWNLOAD)
            if (settings.showNotifications && notification != null) add(IslandDisplayMode.NOTIFICATION)
            if (timer.isActive) add(IslandDisplayMode.TIMER)
            if (settings.showMediaControls && media != null) add(IslandDisplayMode.MEDIA)
        }
    }

    private fun cyclePreferredLiveMode() {
        val settings = preferencesRepository.settings.value
        val liveModes = computeActiveLiveModes(
            settings = settings,
            call = IslandStateBus.activeCall.value,
            navigation = IslandStateBus.activeNavigation.value,
            download = IslandStateBus.activeDownload.value,
            notification = IslandStateBus.activeNotification.value,
            timer = IslandStateBus.timerState.value,
            media = IslandStateBus.activeMedia.value
        )
        if (liveModes.size < 2) return
        val currentIdx = liveModes.indexOf(currentMode).let { if (it < 0) 0 else it }
        val next = liveModes[(currentIdx + 1) % liveModes.size]
        IslandStateBus.setPreferredLiveMode(next)
        currentMode = next
        if (isExpanded) {
            updateExpandedGeometryForCurrentMode()
        } else {
            springAnimator.animatePulseBounce(pillContainer)
        }
    }

    private fun applyVisualTheme(
        settings: IslandSettings,
        mode: IslandDisplayMode,
        media: IslandMediaState?
    ) {
        val eyeColor = settings.robotThemeColor.colorInt
        compactRobotFace.setAccentColor(eyeColor)
        compactLandRobotFace.setAccentColor(eyeColor)
        expandedRobotFace.setAccentColor(eyeColor)
        vertRobotFace.setAccentColor(eyeColor)
        compactRobotArm.setAccentColor(eyeColor)
        compactLandRobotArm.setAccentColor(eyeColor)
        expandedRobotArm.setAccentColor(eyeColor)
        vertRobotArm.setAccentColor(eyeColor)

        val bg = pillBackground ?: return
        bg.setColor(Color.BLACK)
        val strokeColor = computeCapsuleStrokeColor(settings, mode, media, dimmed = isIdleDimmed)
        val strokeWidthDp = if ((settings.albumGlowEnabled && mode == IslandDisplayMode.MEDIA && media != null) ||
            settings.capsuleBorderStyle == CapsuleBorderStyle.NEON_ACCENT
        ) {
            2
        } else {
            1
        }
        bg.setStroke(geometry.dpToPx(strokeWidthDp), strokeColor)
    }

    private fun computeCapsuleStrokeColor(
        settings: IslandSettings,
        mode: IslandDisplayMode,
        media: IslandMediaState?,
        dimmed: Boolean
    ): Int {
        if (settings.albumGlowEnabled && mode == IslandDisplayMode.MEDIA && media != null) {
            return withAlpha(media.accentColor, if (dimmed) 0x55 else 0xCC)
        }
        return when (settings.capsuleBorderStyle) {
            CapsuleBorderStyle.PURE_STEALTH -> Color.TRANSPARENT
            CapsuleBorderStyle.NEON_ACCENT -> withAlpha(
                settings.robotThemeColor.colorInt,
                if (dimmed) 0x44 else 0xB8
            )
            CapsuleBorderStyle.SUBTLE_WHITE -> Color.parseColor(if (dimmed) "#12FFFFFF" else "#30FFFFFF")
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }

    private fun bindCompactSecondaryBadge(secondaryMode: IslandDisplayMode?, accentColor: Int) {
        if (secondaryMode == null) {
            compactSecondaryBadge.visibility = View.GONE
            compactLandSecondaryBadge.visibility = View.GONE
            return
        }
        val iconRes = when (secondaryMode) {
            IslandDisplayMode.CALL -> R.drawable.ic_island_call
            IslandDisplayMode.NAVIGATION -> R.drawable.ic_island_nav
            IslandDisplayMode.DOWNLOAD -> R.drawable.ic_island_download
            IslandDisplayMode.NOTIFICATION -> R.drawable.ic_island_bell
            IslandDisplayMode.TIMER -> R.drawable.ic_island_timer
            IslandDisplayMode.MEDIA -> R.drawable.ic_island_music
            else -> R.drawable.ic_island_status
        }
        compactSecondaryBadge.visibility = View.VISIBLE
        compactSecondaryBadge.setImageResource(iconRes)
        compactSecondaryBadge.imageTintList = ColorStateList.valueOf(accentColor)

        compactLandSecondaryBadge.visibility = View.VISIBLE
        compactLandSecondaryBadge.setImageResource(iconRes)
        compactLandSecondaryBadge.imageTintList = ColorStateList.valueOf(accentColor)
    }

    private fun bindActivitySwitcherStrip(
        activeMode: IslandDisplayMode,
        secondaryMode: IslandDisplayMode?,
        liveModes: List<IslandDisplayMode>,
        snapshot: OverlayRenderSnapshot
    ) {
        val showSwitcher = liveModes.size >= 2 && activeMode !in listOf(
            IslandDisplayMode.QUICK_ACTIONS,
            IslandDisplayMode.CHARGING,
            IslandDisplayMode.ACCESSORY
        )
        if (!showSwitcher || secondaryMode == null) {
            layoutActivitySwitcher.visibility = View.GONE
            return
        }
        layoutActivitySwitcher.visibility = View.VISIBLE
        tvSwitcherPrimary.text = formatActivityChipLabel(activeMode, snapshot)
        tvSwitcherSecondary.text = formatActivityChipLabel(secondaryMode, snapshot)
    }

    private fun formatActivityChipLabel(
        mode: IslandDisplayMode,
        snapshot: OverlayRenderSnapshot
    ): String {
        return when (mode) {
            IslandDisplayMode.CALL -> "Telepon • ${snapshot.call.callerName.ifBlank { "Aktif" }}"
            IslandDisplayMode.NAVIGATION -> "Maps • ${snapshot.navigation.distanceOrEta.ifBlank { "Rute" }}"
            IslandDisplayMode.DOWNLOAD -> "Unduhan ${snapshot.download.percent}%"
            IslandDisplayMode.NOTIFICATION -> "Pesan • ${snapshot.notification?.appName.orEmpty()}"
            IslandDisplayMode.TIMER -> if (snapshot.timer.isPomodoro) {
                "${snapshot.timer.phaseLabel} ${snapshot.timer.formattedRemaining}"
            } else {
                "Timer ${snapshot.timer.formattedRemaining}"
            }
            IslandDisplayMode.MEDIA -> "Musik • ${snapshot.media?.title?.take(14).orEmpty()}"
            else -> "Aktivitas"
        }
    }

    private fun bindCallViews(call: IslandCallState) {
        hideCompactRobotViews()
        val callGreen = Color.parseColor("#FF34D399")
        compactLeftIcon.visibility = View.VISIBLE
        if (call.callerIcon != null) {
            compactLeftIcon.setImageDrawable(call.callerIcon)
            ivCallIcon.setImageDrawable(call.callerIcon)
        } else {
            compactLeftIcon.setImageResource(R.drawable.ic_island_call)
            ivCallIcon.setImageResource(R.drawable.ic_island_call)
        }
        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactRightText.visibility = View.VISIBLE
        compactRightText.setTextColor(callGreen)
        compactRightText.text = if (call.isIncoming) "CALL" else "ON"
        compactUnreadDot.visibility = View.GONE

        compactLandTopIcon.visibility = View.VISIBLE
        if (call.callerIcon != null) {
            compactLandTopIcon.setImageDrawable(call.callerIcon)
        } else {
            compactLandTopIcon.setImageResource(R.drawable.ic_island_call)
        }
        compactLandEqualizer.visibility = View.GONE
        compactLandEqualizer.setPlaying(false)
        compactLandBottomText.visibility = View.VISIBLE
        compactLandBottomText.setTextColor(callGreen)
        compactLandBottomText.text = if (call.isIncoming) "CALL" else "ON"
        compactLandUnreadDot.visibility = View.GONE

        val caller = call.callerName.ifBlank { getString(R.string.island_call_incoming) }
        val status = buildString {
            append(call.callStatus.ifBlank { getString(R.string.island_call_incoming) })
            if (call.appName.isNotBlank()) {
                append(" • ${call.appName}")
            }
        }
        tvCallCallerName.text = caller
        tvCallStatus.text = status
        tvVertCallName.text = caller
        tvVertCallStatus.text = status

        val showAnswer = call.isIncoming && (call.answerAction != null || call.contentIntent != null)
        btnCallAnswer.visibility = if (showAnswer) View.VISIBLE else View.GONE
        btnVertCallAnswer.visibility = if (showAnswer) View.VISIBLE else View.GONE

        val declineLabel = if (call.isIncoming) {
            getString(R.string.island_call_decline)
        } else {
            getString(R.string.island_call_hangup)
        }
        btnCallDecline.text = declineLabel
        btnVertCallDecline.text = declineLabel
    }

    private fun bindNavigationViews(nav: IslandNavigationState) {
        hideCompactRobotViews()
        val navCyan = Color.parseColor("#FF38BDF8")
        val shortDistance = nav.distanceOrEta.substringBefore("•").trim().take(8).ifBlank { "MAPS" }

        compactLeftIcon.visibility = View.VISIBLE
        if (nav.navIcon != null) {
            compactLeftIcon.setImageDrawable(nav.navIcon)
            ivNavIcon.setImageDrawable(nav.navIcon)
        } else {
            compactLeftIcon.setImageResource(R.drawable.ic_island_nav)
            ivNavIcon.setImageResource(R.drawable.ic_island_nav)
        }
        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactRightText.visibility = View.VISIBLE
        compactRightText.setTextColor(navCyan)
        compactRightText.text = shortDistance
        compactUnreadDot.visibility = View.GONE

        compactLandTopIcon.visibility = View.VISIBLE
        if (nav.navIcon != null) {
            compactLandTopIcon.setImageDrawable(nav.navIcon)
        } else {
            compactLandTopIcon.setImageResource(R.drawable.ic_island_nav)
        }
        compactLandEqualizer.visibility = View.GONE
        compactLandEqualizer.setPlaying(false)
        compactLandBottomText.visibility = View.VISIBLE
        compactLandBottomText.setTextColor(navCyan)
        compactLandBottomText.text = shortDistance
        compactLandUnreadDot.visibility = View.GONE

        val instruction = nav.instruction.ifBlank { "Navigasi Aktif" }
        val eta = nav.distanceOrEta.ifBlank { "Ikuti petunjuk arah" }
        tvNavInstruction.text = instruction
        tvNavEta.text = eta
        tvVertNavInstruction.text = instruction
        tvVertNavEta.text = eta
    }

    private fun bindDownloadViews(download: IslandDownloadState) {
        hideCompactRobotViews()
        val dlViolet = Color.parseColor("#FFA78BFA")
        val pctLabel = if (download.isIndeterminate) "…" else "${download.percent}%"

        compactLeftIcon.visibility = View.VISIBLE
        compactLeftIcon.setImageResource(R.drawable.ic_island_download)
        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactRightText.visibility = View.VISIBLE
        compactRightText.setTextColor(dlViolet)
        compactRightText.text = pctLabel
        compactUnreadDot.visibility = View.GONE

        compactLandTopIcon.visibility = View.VISIBLE
        compactLandTopIcon.setImageResource(R.drawable.ic_island_download)
        compactLandEqualizer.visibility = View.GONE
        compactLandEqualizer.setPlaying(false)
        compactLandBottomText.visibility = View.VISIBLE
        compactLandBottomText.setTextColor(dlViolet)
        compactLandBottomText.text = pctLabel
        compactLandUnreadDot.visibility = View.GONE

        tvDownloadTitle.text = download.title.ifBlank { "Mengunduh File" }
        tvDownloadStatus.text = download.statusText.ifBlank { "Aktivitas Langsung • Unduhan" }
        tvDownloadPercent.text = pctLabel
        progressDownload.isIndeterminate = download.isIndeterminate
        progressDownload.progress = download.percent

        tvVertDownloadTitle.text = download.title.ifBlank { "Mengunduh File" }
        tvVertDownloadPercent.text = pctLabel
        progressVertDownload.isIndeterminate = download.isIndeterminate
        progressVertDownload.progress = download.percent
    }

    private fun startSimulatedCall() {
        isQuickActionsOpen = false
        isRobotAssistantOpen = false
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            401,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val demoCall = IslandCallState(
            key = "sim_call_${System.currentTimeMillis()}",
            packageName = packageName,
            appName = "Telepon Demo",
            callerName = "Raka Pratama",
            callStatus = getString(R.string.island_call_incoming),
            isIncoming = true,
            contentIntent = pi,
            startedAtMillis = System.currentTimeMillis()
        )
        IslandStateBus.postCall(demoCall)
        IslandStateBus.setPreferredLiveMode(IslandDisplayMode.CALL)
        currentMode = IslandDisplayMode.CALL
        if (!isExpanded) expandPill() else updateExpandedGeometryForCurrentMode()
        springAnimator.animatePulseBounce(pillContainer)
    }

    private fun startSimulatedNavigation() {
        isQuickActionsOpen = false
        isRobotAssistantOpen = false
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            402,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        IslandStateBus.postNavigation(
            IslandNavigationState(
                key = "sim_nav_${System.currentTimeMillis()}",
                packageName = "com.google.android.apps.maps",
                instruction = "250 m lagi belok kanan ke Jl. Sudirman",
                distanceOrEta = "12 mnt (4.8 km) • Tiba 16:40",
                maneuverHint = "RIGHT",
                contentIntent = pi
            )
        )
        IslandStateBus.setPreferredLiveMode(IslandDisplayMode.NAVIGATION)
        currentMode = IslandDisplayMode.NAVIGATION
        if (!isExpanded) expandPill() else updateExpandedGeometryForCurrentMode()
        springAnimator.animatePulseBounce(pillContainer)
    }

    private fun startSimulatedDownload() {
        isQuickActionsOpen = false
        isRobotAssistantOpen = false
        simulatedDownloadJob?.cancel()
        val key = "sim_dl_${System.currentTimeMillis()}"
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            403,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        IslandStateBus.postDownload(
            IslandDownloadState(
                key = key,
                title = "Robit-Island-Assets.zip",
                progress = 15,
                max = 100,
                isIndeterminate = false,
                statusText = "Mengunduh 2.4 MB/dtk…",
                contentIntent = pi
            )
        )
        IslandStateBus.setPreferredLiveMode(IslandDisplayMode.DOWNLOAD)
        currentMode = IslandDisplayMode.DOWNLOAD
        if (!isExpanded) expandPill() else updateExpandedGeometryForCurrentMode()

        simulatedDownloadJob = serviceScope.launch {
            var pct = 15
            while (pct < 100) {
                delay(700L)
                pct = (pct + 17).coerceAtMost(100)
                if (IslandStateBus.activeDownload.value.key != key) return@launch
                IslandStateBus.postDownload(
                    IslandDownloadState(
                        key = key,
                        title = "Robit-Island-Assets.zip",
                        progress = pct,
                        max = 100,
                        isIndeterminate = false,
                        statusText = if (pct >= 100) "Unduhan selesai!" else "Mengunduh $pct%…",
                        contentIntent = pi
                    )
                )
            }
            delay(2500L)
            IslandStateBus.clearDownload(key)
        }
    }

    private fun bindNotificationViews(notification: IslandNotification, accentColor: Int) {
        hideCompactRobotViews()
        compactLeftIcon.visibility = View.VISIBLE
        compactLandTopIcon.visibility = View.VISIBLE
        if (notification.appIcon != null) {
            compactLeftIcon.setImageDrawable(notification.appIcon)
            compactLandTopIcon.setImageDrawable(notification.appIcon)
            ivNotifAppIcon.setImageDrawable(notification.appIcon)
            ivVertNotifIcon.setImageDrawable(notification.appIcon)
        } else {
            compactLeftIcon.setImageResource(R.drawable.ic_island_bell)
            compactLandTopIcon.setImageResource(R.drawable.ic_island_bell)
            ivNotifAppIcon.setImageResource(R.drawable.ic_island_bell)
            ivVertNotifIcon.setImageResource(R.drawable.ic_island_bell)
        }

        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactRightText.visibility = View.GONE
        compactUnreadDot.visibility = View.VISIBLE

        compactLandEqualizer.visibility = View.GONE
        compactLandEqualizer.setPlaying(false)
        compactLandBottomText.visibility = View.GONE
        compactLandUnreadDot.visibility = View.VISIBLE

        val senderLine = if (notification.title.equals(notification.appName, ignoreCase = true)) {
            notification.title
        } else {
            "${notification.appName} • ${notification.title}"
        }
        val bodyLine = notification.text.ifBlank { notification.title }

        tvNotifSender.text = senderLine
        tvNotifMessage.text = bodyLine
        tvNotifTime.text = DateUtils.getRelativeTimeSpanString(
            notification.timestampMillis,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE
        )
        tvVertNotifSender.text = senderLine
        tvVertNotifMessage.text = bodyLine

        layoutQuickReplies.visibility = if (notification.supportsQuickReply) View.VISIBLE else View.GONE
        if (notification.supportsQuickReply) {
            val aiReplies = notification.aiReplies
            val chips = listOf(chipReplyOk, chipReplyWait, chipReplyReady)
            val fallbackLabels = listOf(
                getString(R.string.quick_reply_ok),
                getString(R.string.quick_reply_wait),
                getString(R.string.quick_reply_ready)
            )
            chips.forEachIndexed { idx, chipView ->
                chipView.text = aiReplies.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: fallbackLabels[idx]
                chipView.setTextColor(accentColor)
            }

            if (notification.isGeneratingAiReplies) {
                btnNotifAiReply.text = getString(R.string.island_ai_reply_loading)
                btnNotifAiReply.isEnabled = false
                btnNotifAiReply.alpha = 0.65f
            } else {
                btnNotifAiReply.text = getString(R.string.island_ai_reply_btn)
                btnNotifAiReply.isEnabled = true
                btnNotifAiReply.alpha = 1f
            }
            btnNotifAiReply.setTextColor(accentColor)
            etNotifReply.hint = notification.aiReplyError?.take(34) ?: getString(R.string.island_reply_hint)
        }

        if (!notification.supportsQuickReply && isComposingReply) {
            exitReplyComposeMode(clearText = true)
        } else if (notification.key != lastNotificationKey && !isComposingReply && ::etNotifReply.isInitialized) {
            etNotifReply.setText("")
        }
    }

    private fun bindMediaViews(media: IslandMediaState, settings: IslandSettings) {
        hideCompactRobotViews()
        compactLeftIcon.visibility = View.VISIBLE
        compactLandTopIcon.visibility = View.VISIBLE
        when {
            media.albumArt != null -> {
                compactLeftIcon.setImageBitmap(media.albumArt)
                compactLandTopIcon.setImageBitmap(media.albumArt)
                ivMediaArt.setImageBitmap(media.albumArt)
                ivVertMediaArt.setImageBitmap(media.albumArt)
            }
            media.appIcon != null -> {
                compactLeftIcon.setImageDrawable(media.appIcon)
                compactLandTopIcon.setImageDrawable(media.appIcon)
                ivMediaArt.setImageDrawable(media.appIcon)
                ivVertMediaArt.setImageDrawable(media.appIcon)
            }
            else -> {
                compactLeftIcon.setImageResource(R.drawable.ic_island_music)
                compactLandTopIcon.setImageResource(R.drawable.ic_island_music)
                ivMediaArt.setImageResource(R.drawable.ic_island_music)
                ivVertMediaArt.setImageResource(R.drawable.ic_island_music)
            }
        }

        val eqAccent = if (settings.albumGlowEnabled) media.accentColor else settings.robotThemeColor.colorInt

        compactEqualizer.visibility = View.VISIBLE
        compactEqualizer.setAccentColors(eqAccent)
        compactEqualizer.setPlaying(media.isPlaying)
        compactRightText.visibility = View.GONE
        compactUnreadDot.visibility = View.GONE

        compactLandEqualizer.visibility = View.VISIBLE
        compactLandEqualizer.setAccentColors(eqAccent)
        compactLandEqualizer.setPlaying(media.isPlaying)
        compactLandBottomText.visibility = View.GONE
        compactLandUnreadDot.visibility = View.GONE

        val titleText = media.title.ifBlank { getString(R.string.island_no_media_title) }
        val baseArtist = media.artist.ifBlank { getString(R.string.island_unknown_artist) }
        val artistText = if (media.albumName.isNotBlank() && !media.albumName.equals(baseArtist, ignoreCase = true)) {
            "$baseArtist • ${media.albumName}"
        } else {
            baseArtist
        }
        val speedBadge = if (abs(media.playbackSpeed - 1f) > 0.05f) {
            " • ${String.format("%.2gx", media.playbackSpeed)}"
        } else {
            ""
        }
        val metaBadge = "${media.appName}$speedBadge"
        val playPauseRes = if (media.isPlaying) R.drawable.ic_island_pause else R.drawable.ic_island_play

        tvMediaTitle.text = titleText
        tvMediaArtist.text = artistText
        tvMediaMetaBadge.text = metaBadge
        tvMediaMetaBadge.setTextColor(eqAccent)
        expandedEqualizer.setAccentColors(eqAccent)
        expandedEqualizer.setPlaying(media.isPlaying)
        btnMediaPlayPause.setImageResource(playPauseRes)

        tvVertMediaTitle.text = titleText
        tvVertMediaArtist.text = artistText
        tvVertMediaMeta.text = metaBadge
        tvVertMediaMeta.setTextColor(eqAccent)
        vertMediaEqualizer.setAccentColors(eqAccent)
        vertMediaEqualizer.setPlaying(media.isPlaying)
        btnVertMediaPlayPause.setImageResource(playPauseRes)

        if (media.durationMs > 0L) {
            layoutMediaSeekbar.visibility = View.VISIBLE
            displayedMediaPositionMs = media.positionMs.coerceIn(0L, media.durationMs)
            updateMediaSeekbarUi(displayedMediaPositionMs, media.durationMs, eqAccent)
            startOrStopMediaTicker(media)
        } else {
            layoutMediaSeekbar.visibility = View.GONE
            mediaProgressTickerJob?.cancel()
            mediaProgressTickerJob = null
        }
    }

    private fun updateMediaSeekbarUi(positionMs: Long, durationMs: Long, accentColor: Int) {
        if (!::seekbarMediaProgress.isInitialized || isSeekingMedia) return
        val safeDur = durationMs.coerceAtLeast(1L)
        val safePos = positionMs.coerceIn(0L, safeDur)
        val progress = ((safePos * 1000L) / safeDur).toInt().coerceIn(0, 1000)
        seekbarMediaProgress.progress = progress
        seekbarMediaProgress.progressTintList = ColorStateList.valueOf(accentColor)
        tvMediaElapsed.text = formatDurationMs(safePos)
        tvMediaDuration.text = formatDurationMs(safeDur)
    }

    private fun startOrStopMediaTicker(media: IslandMediaState) {
        mediaProgressTickerJob?.cancel()
        if (!media.isPlaying || media.durationMs <= 0L) {
            mediaProgressTickerJob = null
            return
        }
        val accent = if (preferencesRepository.settings.value.albumGlowEnabled) {
            media.accentColor
        } else {
            preferencesRepository.settings.value.robotThemeColor.colorInt
        }
        mediaProgressTickerJob = serviceScope.launch {
            while (isActive) {
                delay(1000L)
                val latest = IslandStateBus.activeMedia.value ?: break
                if (!latest.isPlaying || latest.durationMs <= 0L || currentMode != IslandDisplayMode.MEDIA) break
                if (!isSeekingMedia) {
                    displayedMediaPositionMs = (displayedMediaPositionMs + 1000L).coerceAtMost(latest.durationMs)
                    if (isExpanded) {
                        updateMediaSeekbarUi(displayedMediaPositionMs, latest.durationMs, accent)
                    }
                }
            }
        }
    }

    private fun formatDurationMs(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format("%02d:%02d", minutes, seconds)
    }

    private fun bindChargingViews(battery: IslandBatteryState) {
        hideCompactRobotViews()
        val isLowAlert = battery.isThresholdAlertActive && battery.alertKind == BatteryAlertKind.LOW
        val isFullAlert = battery.isThresholdAlertActive && battery.alertKind == BatteryAlertKind.FULL
        val badgeColor = when {
            isLowAlert -> Color.parseColor("#FFFB7185")
            else -> Color.parseColor("#FF34D399")
        }

        compactLeftIcon.visibility = View.VISIBLE
        compactLeftIcon.setImageResource(R.drawable.ic_island_bolt)
        compactLeftIcon.imageTintList = if (isLowAlert) ColorStateList.valueOf(badgeColor) else null
        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactRightText.visibility = View.VISIBLE
        compactRightText.setTextColor(badgeColor)
        compactRightText.text = "${battery.level}%"
        compactUnreadDot.visibility = View.GONE

        compactLandTopIcon.visibility = View.VISIBLE
        compactLandTopIcon.setImageResource(R.drawable.ic_island_bolt)
        compactLandTopIcon.imageTintList = if (isLowAlert) ColorStateList.valueOf(badgeColor) else null
        compactLandEqualizer.visibility = View.GONE
        compactLandEqualizer.setPlaying(false)
        compactLandBottomText.visibility = View.VISIBLE
        compactLandBottomText.setTextColor(badgeColor)
        compactLandBottomText.text = "${battery.level}%"
        compactLandUnreadDot.visibility = View.GONE

        val statusText = when {
            isLowAlert -> getString(R.string.island_battery_low_title)
            isFullAlert || battery.level >= 100 -> getString(R.string.island_battery_full_title)
            else -> getString(R.string.island_charging_title)
        }
        val detailText = when {
            isLowAlert -> battery.alertMessage.ifBlank { getString(R.string.island_battery_low_desc) }
            isFullAlert -> battery.alertMessage.ifBlank { getString(R.string.island_battery_full_desc) }
            else -> battery.chargeSource
        }

        tvChargingStatus.text = statusText
        tvChargingSource.text = detailText
        tvChargingPercent.text = "${battery.level}%"
        tvChargingPercent.setTextColor(badgeColor)
        progressChargingBattery.progress = battery.level
        progressChargingBattery.progressTintList = ColorStateList.valueOf(badgeColor)

        tvVertChargingStatus.text = statusText
        tvVertChargingSource.text = detailText
        tvVertChargingPercent.text = "${battery.level}%"
        tvVertChargingPercent.setTextColor(badgeColor)
        progressVertCharging.progress = battery.level
        progressVertCharging.progressTintList = ColorStateList.valueOf(badgeColor)
    }

    private fun bindAccessoryViews(accessory: IslandAccessoryState) {
        hideCompactRobotViews()
        compactLeftIcon.visibility = View.VISIBLE
        compactLeftIcon.setImageResource(R.drawable.ic_island_headphones)
        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactRightText.visibility = View.VISIBLE
        compactRightText.setTextColor(Color.parseColor("#FF38BDF8"))
        compactRightText.text = "BT"
        compactUnreadDot.visibility = View.GONE

        compactLandTopIcon.visibility = View.VISIBLE
        compactLandTopIcon.setImageResource(R.drawable.ic_island_headphones)
        compactLandEqualizer.visibility = View.GONE
        compactLandEqualizer.setPlaying(false)
        compactLandBottomText.visibility = View.VISIBLE
        compactLandBottomText.setTextColor(Color.parseColor("#FF38BDF8"))
        compactLandBottomText.text = "BT"
        compactLandUnreadDot.visibility = View.GONE

        val name = accessory.deviceName.ifBlank { "AirPods / TWS" }
        val status = accessory.deviceTypeLabel.ifBlank { getString(R.string.island_accessory_connected) }
        tvAccessoryName.text = name
        tvAccessoryStatus.text = status
        tvVertAccessoryName.text = name
        tvVertAccessoryStatus.text = status
    }

    private fun bindTimerViews(timer: IslandTimerState) {
        hideCompactRobotViews()
        val color = when {
            timer.isFinished -> Color.parseColor("#FFFB7185")
            timer.pomodoroPhase == PomodoroPhase.SHORT_BREAK ||
                timer.pomodoroPhase == PomodoroPhase.LONG_BREAK -> Color.parseColor("#FF34D399")
            else -> Color.parseColor("#FF38BDF8")
        }
        val timeText = if (timer.isFinished) "00:00" else timer.formattedRemaining

        compactLeftIcon.visibility = View.VISIBLE
        compactLeftIcon.setImageResource(R.drawable.ic_island_timer)
        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactRightText.visibility = View.VISIBLE
        compactRightText.setTextColor(color)
        compactRightText.text = timeText
        compactUnreadDot.visibility = View.GONE

        compactLandTopIcon.visibility = View.VISIBLE
        compactLandTopIcon.setImageResource(R.drawable.ic_island_timer)
        compactLandEqualizer.visibility = View.GONE
        compactLandEqualizer.setPlaying(false)
        compactLandBottomText.visibility = View.VISIBLE
        compactLandBottomText.setTextColor(color)
        compactLandBottomText.text = timeText
        compactLandUnreadDot.visibility = View.GONE

        val displayTitle = if (timer.isPomodoro) timer.phaseLabel else timer.label
        tvTimerLabel.text = displayTitle
        tvTimerStatus.text = when {
            timer.isFinished && timer.pomodoroPhase == PomodoroPhase.FOCUS ->
                "Fokus selesai! Waktunya istirahat & minum air"
            timer.isFinished -> getString(R.string.island_timer_finished)
            timer.isPomodoro && timer.isRunning -> "Mode Pomodoro • ROBIT menemani"
            timer.isRunning -> "Aktivitas Langsung • Berjalan"
            else -> "Dijeda"
        }
        tvTimerCountdown.text = timer.formattedRemaining
        tvTimerCountdown.setTextColor(color)
        progressTimer.progress = timer.progressPercent

        if (timer.isPomodoro) {
            btnTimerNextPhase.visibility = View.VISIBLE
            btnTimerNextPhase.text = if (timer.pomodoroPhase == PomodoroPhase.FOCUS) {
                getString(R.string.island_pomodoro_start_break)
            } else {
                getString(R.string.island_pomodoro_next_focus)
            }
            btnTimerNextPhase.setTextColor(color)
        } else {
            btnTimerNextPhase.visibility = View.GONE
        }

        val pauseResumeText = when {
            timer.isFinished -> getString(R.string.island_dismiss)
            timer.isRunning -> getString(R.string.island_timer_pause)
            else -> getString(R.string.island_timer_resume)
        }
        btnTimerPauseResume.text = pauseResumeText

        tvVertTimerLabel.text = displayTitle
        tvVertTimerCountdown.text = timer.formattedRemaining
        tvVertTimerCountdown.setTextColor(color)
        progressVertTimer.progress = timer.progressPercent
        btnVertTimerPauseResume.text = pauseResumeText
    }

    private fun bindQuickActionsViews(
        battery: IslandBatteryState,
        isTorchOn: Boolean,
        volumePercent: Int
    ) {
        val torchLabel = if (isTorchOn) {
            getString(R.string.island_torch_on)
        } else {
            getString(R.string.island_torch_label)
        }
        val torchColor = if (isTorchOn) Color.parseColor("#FFFBBF24") else Color.WHITE

        tvQuickBatteryBadge.text = "${battery.level}%"
        tvQuickTorchState.text = torchLabel
        tvQuickTorchState.setTextColor(torchColor)
        progressQuickVolume.progress = volumePercent
        tvQuickVolumePercent.text = "$volumePercent%"

        tvVertQuickBattery.text = "${battery.level}%"
        tvVertQuickTorchState.text = torchLabel
        tvVertQuickTorchState.setTextColor(torchColor)
        progressVertQuickVolume.progress = volumePercent
    }

    private fun bindCompactTorchOrIdle(isTorchOn: Boolean) {
        hideCompactRobotViews()
        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactUnreadDot.visibility = View.GONE

        compactLandEqualizer.visibility = View.GONE
        compactLandEqualizer.setPlaying(false)
        compactLandUnreadDot.visibility = View.GONE

        if (isTorchOn) {
            compactLeftIcon.visibility = View.VISIBLE
            compactLeftIcon.setImageResource(R.drawable.ic_island_torch)
            compactRightText.visibility = View.VISIBLE
            compactRightText.setTextColor(Color.parseColor("#FFFBBF24"))
            compactRightText.text = "ON"

            compactLandTopIcon.visibility = View.VISIBLE
            compactLandTopIcon.setImageResource(R.drawable.ic_island_torch)
            compactLandBottomText.visibility = View.VISIBLE
            compactLandBottomText.setTextColor(Color.parseColor("#FFFBBF24"))
            compactLandBottomText.text = "ON"
        } else {
            compactLeftIcon.visibility = View.GONE
            compactRightText.visibility = View.GONE
            compactLandTopIcon.visibility = View.GONE
            compactLandBottomText.visibility = View.GONE
        }
    }

    private fun hideCompactRobotViews() {
        compactRobotFace.visibility = View.GONE
        compactRobotSpeech.visibility = View.GONE
        compactRobotArm.visibility = View.GONE
        compactLandRobotFace.visibility = View.GONE
        compactLandRobotArm.visibility = View.GONE
    }

    private fun shouldWidenCompactForRobot(
        mode: IslandDisplayMode,
        robot: RobotCompanionState,
        isTorchOn: Boolean
    ): Boolean {
        return mode == IslandDisplayMode.ROBOT &&
            !isTorchOn &&
            (robot.isSpeaking || robot.isAiThinking) &&
            robot.compactSpeech.isNotBlank()
    }

    private fun bindRobotCompactViews(robot: RobotCompanionState, settings: IslandSettings) {
        compactLeftIcon.visibility = View.GONE
        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactRightText.visibility = View.GONE
        compactUnreadDot.visibility = View.GONE

        compactLandTopIcon.visibility = View.GONE
        compactLandEqualizer.visibility = View.GONE
        compactLandEqualizer.setPlaying(false)
        compactLandBottomText.visibility = View.GONE
        compactLandUnreadDot.visibility = View.GONE

        val hasActiveGesture = robot.gesture != RobotGesture.IDLE

        compactRobotFace.visibility = View.VISIBLE
        compactRobotFace.setAccentColor(settings.robotThemeColor.colorInt)
        compactRobotFace.setMood(robot.mood, robot.isSpeaking)
        compactRobotArm.visibility = if (hasActiveGesture) View.VISIBLE else View.GONE
        compactRobotArm.setAccentColor(settings.robotThemeColor.colorInt)
        compactRobotArm.setGesture(robot.gesture)

        if ((robot.isSpeaking || robot.isAiThinking) && robot.compactSpeech.isNotBlank()) {
            compactRobotSpeech.visibility = View.VISIBLE
            compactRobotSpeech.text = robot.compactSpeech
        } else {
            compactRobotSpeech.visibility = View.GONE
        }

        compactLandRobotFace.visibility = View.VISIBLE
        compactLandRobotFace.setAccentColor(settings.robotThemeColor.colorInt)
        compactLandRobotFace.setMood(robot.mood, robot.isSpeaking)
        compactLandRobotArm.visibility = if (hasActiveGesture) View.VISIBLE else View.GONE
        compactLandRobotArm.setAccentColor(settings.robotThemeColor.colorInt)
        compactLandRobotArm.setGesture(robot.gesture)
    }

    private fun bindRobotExpandedViews(
        robot: RobotCompanionState,
        battery: IslandBatteryState,
        settings: IslandSettings
    ) {
        val hasActiveGesture = robot.gesture != RobotGesture.IDLE
        expandedRobotFace.setAccentColor(settings.robotThemeColor.colorInt)
        expandedRobotFace.setMood(robot.mood, robot.isSpeaking)
        expandedRobotArm.visibility = if (hasActiveGesture) View.VISIBLE else View.GONE
        expandedRobotArm.setAccentColor(settings.robotThemeColor.colorInt)
        expandedRobotArm.setGesture(robot.gesture)
        vertRobotFace.setAccentColor(settings.robotThemeColor.colorInt)
        vertRobotFace.setMood(robot.mood, robot.isSpeaking)
        vertRobotArm.visibility = if (hasActiveGesture) View.VISIBLE else View.GONE
        vertRobotArm.setAccentColor(settings.robotThemeColor.colorInt)
        vertRobotArm.setGesture(robot.gesture)

        val statusLabel = when {
            robot.isAiThinking -> "Berpikir… • Baterai ${battery.level}%"
            robot.aiError != null -> "Gangguan AI • Baterai ${battery.level}%"
            robot.mood == RobotMood.LOVE -> "Senang! (${robot.petCount}x elus) • ${battery.level}%"
            robot.isSpeaking -> "Berbicara • Baterai ${battery.level}%"
            else -> "Memantau • Baterai ${battery.level}%"
        }
        tvRobotStatus.text = statusLabel
        tvRobotStatus.setTextColor(settings.robotThemeColor.colorInt)

        val displayMessage = when {
            robot.isAiThinking -> "ROBIT sedang memikirkan jawaban…"
            robot.aiError != null -> "Maaf: ${robot.aiError}"
            else -> robot.fullReply
        }
        tvRobotReply.text = displayMessage
        tvRobotReply.setTextColor(
            if (robot.aiError != null) Color.parseColor("#FFFBBF24") else Color.parseColor("#E6FFFFFF")
        )
        tvVertRobotReply.text = displayMessage
    }

    private fun activeCompactView(): View {
        return if (geometry.isLandscapeMode()) compactLandscapeLayout else compactLayout
    }

    private fun syncCompactContainerVisibility() {
        if (isExpanded) {
            compactLayout.visibility = View.GONE
            compactLandscapeLayout.visibility = View.GONE
            return
        }
        val targetAlpha = if (isIdleDimmed) IDLE_OLED_DIM_ALPHA else 1f
        if (geometry.isLandscapeMode()) {
            compactLayout.visibility = View.GONE
            compactLandscapeLayout.visibility = View.VISIBLE
            compactLandscapeLayout.alpha = targetAlpha
            compactLandscapeLayout.scaleX = 1f
            compactLandscapeLayout.scaleY = 1f
        } else {
            compactLandscapeLayout.visibility = View.GONE
            compactLayout.visibility = View.VISIBLE
            compactLayout.alpha = targetAlpha
            compactLayout.scaleX = 1f
            compactLayout.scaleY = 1f
        }
    }

    private fun openQuickActionsHub() {
        interactiveController.syncMediaVolume()
        captureCurrentClipboard(showFeedback = false)
        renderQuickClipboardChips()
        isQuickActionsOpen = true
        currentMode = IslandDisplayMode.QUICK_ACTIONS
        if (!isExpanded) {
            expandPill()
        } else {
            updateExpandedGeometryForCurrentMode()
        }
    }

    private fun captureCurrentClipboard(showFeedback: Boolean) {
        val cm = clipboardManager ?: return
        val rawText = try {
            cm.primaryClip?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)
                ?.coerceToText(this)
                ?.toString()
                ?.trim()
        } catch (_: Exception) {
            null
        }
        if (!rawText.isNullOrBlank()) {
            clipboardHistory.remove(rawText)
            clipboardHistory.addFirst(rawText)
            while (clipboardHistory.size > 3) {
                clipboardHistory.removeLast()
            }
            renderQuickClipboardChips()
            if (showFeedback && ::btnQuickClipSave.isInitialized) {
                btnQuickClipSave.text = "Tersimpan"
                btnQuickClipSave.postDelayed({
                    if (::btnQuickClipSave.isInitialized) btnQuickClipSave.text = "+ Klip"
                }, 900L)
            }
        } else if (showFeedback && ::btnQuickClipSave.isInitialized) {
            btnQuickClipSave.text = "Kosong"
            btnQuickClipSave.postDelayed({
                if (::btnQuickClipSave.isInitialized) btnQuickClipSave.text = "+ Klip"
            }, 900L)
        }
    }

    private fun copyHistoryClipToClipboard(index: Int, chip: TextView) {
        val clipText = clipboardHistory.elementAtOrNull(index) ?: run {
            captureCurrentClipboard(showFeedback = true)
            return
        }
        try {
            clipboardManager?.setPrimaryClip(ClipData.newPlainText("Robit Clip", clipText))
            HapticFeedbackEngine.performViewPulse(chip, HapticPulse.EXPAND)
            chip.text = "Disalin!"
            chip.postDelayed({ renderQuickClipboardChips() }, 900L)
        } catch (_: Exception) {
            // Ignore clipboard write failure
        }
    }

    private fun renderQuickClipboardChips() {
        if (!::tvQuickClip1.isInitialized) return
        val chips = listOf(tvQuickClip1, tvQuickClip2, tvQuickClip3)
        if (clipboardHistory.isEmpty()) {
            tvQuickClip1.visibility = View.VISIBLE
            tvQuickClip1.text = "Ketuk + Klip"
            tvQuickClip2.visibility = View.GONE
            tvQuickClip3.visibility = View.GONE
            return
        }
        chips.forEachIndexed { idx, chip ->
            val item = clipboardHistory.elementAtOrNull(idx)
            if (item != null) {
                chip.visibility = View.VISIBLE
                chip.text = item.replace('\n', ' ')
            } else {
                chip.visibility = View.GONE
            }
        }
    }

    private fun openMainSettingsActivity() {
        val settingsIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(settingsIntent)
        collapsePill()
    }

    private fun showActiveExpandedPanel(mode: IslandDisplayMode, forceHorizontalBanner: Boolean) {
        val showVerticalSide = geometry.isLandscapeMode() && !forceHorizontalBanner
        if (showVerticalSide) {
            notificationPanel.visibility = View.GONE
            mediaPanel.visibility = View.GONE
            chargingPanel.visibility = View.GONE
            accessoryPanel.visibility = View.GONE
            timerPanel.visibility = View.GONE
            quickActionsPanel.visibility = View.GONE
            robotPanel.visibility = View.GONE
            idlePanel.visibility = View.GONE
            callPanel.visibility = View.GONE
            navigationPanel.visibility = View.GONE
            downloadPanel.visibility = View.GONE

            verticalExpandedLayout.visibility = View.VISIBLE
            vertNotifPanel.visibility = if (mode == IslandDisplayMode.NOTIFICATION) View.VISIBLE else View.GONE
            vertMediaPanel.visibility = if (mode == IslandDisplayMode.MEDIA) View.VISIBLE else View.GONE
            vertChargingPanel.visibility = if (mode == IslandDisplayMode.CHARGING) View.VISIBLE else View.GONE
            vertAccessoryPanel.visibility = if (mode == IslandDisplayMode.ACCESSORY) View.VISIBLE else View.GONE
            vertTimerPanel.visibility = if (mode == IslandDisplayMode.TIMER) View.VISIBLE else View.GONE
            vertQuickActionsPanel.visibility = if (mode == IslandDisplayMode.QUICK_ACTIONS) View.VISIBLE else View.GONE
            vertRobotPanel.visibility = if (mode == IslandDisplayMode.ROBOT) View.VISIBLE else View.GONE
            vertIdlePanel.visibility = if (mode == IslandDisplayMode.IDLE) View.VISIBLE else View.GONE
            vertCallPanel.visibility = if (mode == IslandDisplayMode.CALL) View.VISIBLE else View.GONE
            vertNavigationPanel.visibility = if (mode == IslandDisplayMode.NAVIGATION) View.VISIBLE else View.GONE
            vertDownloadPanel.visibility = if (mode == IslandDisplayMode.DOWNLOAD) View.VISIBLE else View.GONE
        } else {
            verticalExpandedLayout.visibility = View.GONE
            notificationPanel.visibility = if (mode == IslandDisplayMode.NOTIFICATION) View.VISIBLE else View.GONE
            mediaPanel.visibility = if (mode == IslandDisplayMode.MEDIA) View.VISIBLE else View.GONE
            chargingPanel.visibility = if (mode == IslandDisplayMode.CHARGING) View.VISIBLE else View.GONE
            accessoryPanel.visibility = if (mode == IslandDisplayMode.ACCESSORY) View.VISIBLE else View.GONE
            timerPanel.visibility = if (mode == IslandDisplayMode.TIMER) View.VISIBLE else View.GONE
            quickActionsPanel.visibility = if (mode == IslandDisplayMode.QUICK_ACTIONS) View.VISIBLE else View.GONE
            robotPanel.visibility = if (mode == IslandDisplayMode.ROBOT) View.VISIBLE else View.GONE
            idlePanel.visibility = if (mode == IslandDisplayMode.IDLE) View.VISIBLE else View.GONE
            callPanel.visibility = if (mode == IslandDisplayMode.CALL) View.VISIBLE else View.GONE
            navigationPanel.visibility = if (mode == IslandDisplayMode.NAVIGATION) View.VISIBLE else View.GONE
            downloadPanel.visibility = if (mode == IslandDisplayMode.DOWNLOAD) View.VISIBLE else View.GONE
        }
    }

    private fun expandPill() {
        val root = overlayRootView ?: return
        val params = windowParams ?: return
        val settings = preferencesRepository.settings.value
        val notif = IslandStateBus.activeNotification.value
        val media = IslandStateBus.activeMedia.value
        val floatingBanner = geometry.isFloatingBannerNotification(currentMode, notif)
        val hasSwitcherStrip = layoutActivitySwitcher.visibility == View.VISIBLE

        val targetW = geometry.computeExpandedWidthPx(
            mode = currentMode,
            isFloatingBanner = floatingBanner,
            isUsingAccessibilityLayer = isUsingAccessibilityLayer,
            settings = settings
        )
        val targetH = geometry.computeExpandedHeightPx(
            mode = currentMode,
            hasQuickReplies = notif?.supportsQuickReply == true,
            isFloatingBanner = floatingBanner,
            isUsingAccessibilityLayer = isUsingAccessibilityLayer,
            settings = settings,
            hasSwitcherStrip = hasSwitcherStrip,
            hasMediaSeekbar = (media?.durationMs ?: 0L) > 0L
        )
        val targetRadius = geometry.computeExpandedCornerRadiusPx(floatingBanner)

        wakeUpFromAntiBurnIn(resetTranslation = true)
        HapticFeedbackEngine.performSystemPulse(this, HapticPulse.EXPAND)
        isExpanded = true
        isShowingFloatingBanner = floatingBanner
        root.visibility = View.VISIBLE
        updateTouchCatcherPadding()
        applyExpandedPadding(floatingBanner)
        syncPillContainerGravity(floatingBanner)
        showActiveExpandedPanel(currentMode, forceHorizontalBanner = floatingBanner)

        geometry.applyWindowPlacement(
            params = params,
            settings = settings,
            expanded = true,
            isFloatingBanner = floatingBanner,
            isUsingAccessibilityLayer = isUsingAccessibilityLayer
        )

        if (floatingBanner) {
            unlockWindowSize(applyLayoutImmediately = false)
            updateLayoutSafely()
            compactLayout.visibility = View.GONE
            compactLandscapeLayout.visibility = View.GONE
            springAnimator.animateFloatingBannerIn(
                pillContainer = pillContainer,
                pillBackground = pillBackground,
                compactContent = activeCompactView(),
                expandedContent = expandedLayout,
                targetWidthPx = targetW,
                targetHeightPx = targetH,
                targetCornerRadiusPx = targetRadius
            )
        } else {
            val inactiveCompact = if (geometry.isLandscapeMode()) compactLayout else compactLandscapeLayout
            inactiveCompact.visibility = View.GONE
            val startW = (pillContainer.layoutParams?.width?.takeIf { it > 0 } ?: pillContainer.width)
            val startH = (pillContainer.layoutParams?.height?.takeIf { it > 0 } ?: pillContainer.height)
            val resizedWindow = lockWindowSizeForMorph(
                widthPx = maxOf(startW, targetW),
                heightPx = maxOf(startH, targetH),
                applyLayoutImmediately = false
            )
            updateLayoutSafely() 
            val runExpandMorph = {
                if (isExpanded && !isShowingFloatingBanner) {
            springAnimator.animateMorph(
                pillContainer = pillContainer,
                pillBackground = pillBackground,
                compactContent = activeCompactView(),
                expandedContent = expandedLayout,
                targetWidthPx = targetW,
                targetHeightPx = targetH,
                targetCornerRadiusPx = targetRadius,
                expanding = true,
                centerContent = geometry.isLandscapeMode(),
                onComplete = null
            )   }
            }
            if (resizedWindow) {
                root.post { runExpandMorph() }
            } else {
                runExpandMorph()
            }
                
                
            
        }
    }

    private fun collapsePill() {
        if (overlayRootView == null) return
        if (::etNotifReply.isInitialized) {
            exitReplyComposeMode(clearText = true)
        }
        if (::etRobotPrompt.isInitialized) {
            exitRobotComposeMode(clearText = false)
        }
        val wasFloatingBanner = isShowingFloatingBanner
        HapticFeedbackEngine.performSystemPulse(this, HapticPulse.TICK)
        isExpanded = false
        isQuickActionsOpen = false
        isRobotAssistantOpen = false
        isShowingFloatingBanner = false

        val settings = preferencesRepository.settings.value
        val robot = IslandStateBus.robotState.value
        val torchOn = IslandStateBus.isTorchOn.value
        val liveModes = computeActiveLiveModes(
            settings = settings,
            call = IslandStateBus.activeCall.value,
            navigation = IslandStateBus.activeNavigation.value,
            download = IslandStateBus.activeDownload.value,
            notification = IslandStateBus.activeNotification.value,
            timer = IslandStateBus.timerState.value,
            media = IslandStateBus.activeMedia.value
        )
        val hasSecondaryBadge = liveModes.size >= 2
        val collapsedMode = liveModes.firstOrNull()
            ?: if (settings.robotCompanionEnabled) IslandDisplayMode.ROBOT else IslandDisplayMode.IDLE
        val targetW = geometry.computeCompactWidthPx(
            settings = settings,
            isRobotSpeaking = shouldWidenCompactForRobot(collapsedMode, robot, torchOn),
            hasSecondaryBadge = hasSecondaryBadge
        )
        val targetH = geometry.computeCompactHeightPx(settings, hasSecondaryBadge)
        val targetRadius = minOf(targetW, targetH) / 2f

        val finalizeCompactWindow = {
            updateTouchCatcherPadding()
            syncPillContainerGravity(floatingBanner = false)
            unlockWindowSize(
                applyLayoutImmediately = false,
                targetPillWidthPx = targetW,
                targetPillHeightPx = targetH
            )
            windowParams?.let { params ->
                geometry.applyWindowPlacement(
                    params = params,
                    settings = settings,
                    expanded = false,
                    isFloatingBanner = false,
                    isUsingAccessibilityLayer = isUsingAccessibilityLayer
                )
                updateLayoutSafely()
            }
            val latestSettings = preferencesRepository.settings.value
            val latestRobot = IslandStateBus.robotState.value
            val isQuiet = (currentMode == IslandDisplayMode.IDLE ||
                (currentMode == IslandDisplayMode.ROBOT && !latestRobot.isSpeaking && !latestRobot.isAiThinking)) &&
                !IslandStateBus.isTorchOn.value
            val hiddenFullscreen = latestSettings.autoHideFullscreenEnabled &&
                IslandStateBus.isFullscreenAppActive.value &&
                currentMode != IslandDisplayMode.CALL
            if (hiddenFullscreen || (latestSettings.autoHideWhenIdle && isQuiet)) {
                overlayRootView?.visibility = View.GONE
            } else if (isQuiet && latestSettings.amoledAntiBurnInEnabled) {
                scheduleIdleDimIfNeeded()
            }
        }

        if (wasFloatingBanner) {
            // Detached landscape banner: snap back to side-edge vertical compact pill cleanly
            springAnimator.cancelAll()
            expandedLayout.visibility = View.GONE
            expandedLayout.alpha = 0f
            syncCompactContainerVisibility()
            pillContainer.alpha = 1f
            pillContainer.translationY = 0f
            pillContainer.layoutParams = pillContainer.layoutParams.apply {
                width = targetW
                height = targetH
            }
            pillBackground?.cornerRadius = targetRadius
            finalizeCompactWindow()
            springAnimator.animatePulseBounce(pillContainer)
            return
        }

        val inactiveCompact = if (geometry.isLandscapeMode()) compactLayout else compactLandscapeLayout
        inactiveCompact.visibility = View.GONE
        val startW = (pillContainer.layoutParams?.width?.takeIf { it > 0 } ?: pillContainer.width).coerceAtLeast(targetW)
        val startH = (pillContainer.layoutParams?.height?.takeIf { it > 0 } ?: pillContainer.height).coerceAtLeast(targetH)
        val resizedWindow = lockWindowSizeForMorph(maxOf(startW, targetW), maxOf(startH, targetH))
     val runCollapseMorph = { if (!isExpanded) {    springAnimator.animateMorph(
            pillContainer = pillContainer,
            pillBackground = pillBackground,
            compactContent = activeCompactView(),
            expandedContent = expandedLayout,
            targetWidthPx = targetW,
            targetHeightPx = targetH,
            targetCornerRadiusPx = targetRadius,
            expanding = false,
            centerContent = geometry.isLandscapeMode(),
            onComplete = {
                    overlayRootView?.post {
                        if (!isExpanded && !springAnimator.isMorphRunning) {
                            finalizeCompactWindow()
                        }
                    }
                }
        )
        }
        }
        if (resizedWindow) {
            overlayRootView?.post { runCollapseMorph() }
        } else {
            runCollapseMorph()
        }
    }

    private fun updateExpandedGeometryForCurrentMode() {
        if (!isExpanded || overlayRootView == null) return
        val params = windowParams ?: return
        val settings = preferencesRepository.settings.value
        val notif = IslandStateBus.activeNotification.value
        val media = IslandStateBus.activeMedia.value
        val floatingBanner = geometry.isFloatingBannerNotification(currentMode, notif)
        val hasSwitcherStrip = layoutActivitySwitcher.visibility == View.VISIBLE
        val changedPlacementMode = floatingBanner != isShowingFloatingBanner
        isShowingFloatingBanner = floatingBanner

        applyExpandedPadding(floatingBanner)
        syncPillContainerGravity(floatingBanner)
        showActiveExpandedPanel(currentMode, forceHorizontalBanner = floatingBanner)

        val targetW = geometry.computeExpandedWidthPx(
            mode = currentMode,
            isFloatingBanner = floatingBanner,
            isUsingAccessibilityLayer = isUsingAccessibilityLayer,
            settings = settings
        )
        val targetH = geometry.computeExpandedHeightPx(
            mode = currentMode,
            hasQuickReplies = notif?.supportsQuickReply == true,
            isFloatingBanner = floatingBanner,
            isUsingAccessibilityLayer = isUsingAccessibilityLayer,
            settings = settings,
            hasSwitcherStrip = hasSwitcherStrip,
            hasMediaSeekbar = (media?.durationMs ?: 0L) > 0L
        )
        val targetRadius = geometry.computeExpandedCornerRadiusPx(floatingBanner)

        if (changedPlacementMode) {
            geometry.applyWindowPlacement(
                params = params,
                settings = settings,
                expanded = true,
                isFloatingBanner = floatingBanner,
                isUsingAccessibilityLayer = isUsingAccessibilityLayer
            )
        }

        if (floatingBanner && changedPlacementMode) {
            unlockWindowSize(applyLayoutImmediately = false)
            updateLayoutSafely()
            springAnimator.animateFloatingBannerIn(
                pillContainer = pillContainer,
                pillBackground = pillBackground,
                compactContent = activeCompactView(),
                expandedContent = expandedLayout,
                targetWidthPx = targetW,
                targetHeightPx = targetH,
                targetCornerRadiusPx = targetRadius
            )
        } else {
            val startW = pillContainer.layoutParams?.width?.takeIf { it > 0 } ?: pillContainer.width
            val startH = pillContainer.layoutParams?.height?.takeIf { it > 0 } ?: pillContainer.height
            lockWindowSizeForMorph(
                widthPx = maxOf(startW, targetW),
                heightPx = maxOf(startH, targetH),
                applyLayoutImmediately = false
            )
            updateLayoutSafely()
            springAnimator.animateResizeExpanded(
                pillContainer = pillContainer,
                pillBackground = pillBackground,
                compactContent = activeCompactView(),
                expandedContent = expandedLayout,
                targetWidthPx = targetW,
                targetHeightPx = targetH,
                targetCornerRadiusPx = targetRadius,
                centerContent = geometry.isLandscapeMode() && !floatingBanner,
                durationMs = 320L,
                onComplete = null
            )
        }
    }

    private fun applyGeometryFromSettings(settings: IslandSettings) {
        val params = windowParams ?: return
        if (overlayRootView == null) return

        val floatingBanner = isExpanded && isShowingFloatingBanner
        if (!springAnimator.isMorphRunning) {
            unlockWindowSize(applyLayoutImmediately = false)
        }
        syncPillContainerGravity(floatingBanner)
        geometry.applyWindowPlacement(
            params = params,
            settings = settings,
            expanded = isExpanded,
            isFloatingBanner = floatingBanner,
            isUsingAccessibilityLayer = isUsingAccessibilityLayer
        )

        if (!isExpanded && !springAnimator.isMorphRunning) {
            syncCompactContainerVisibility()
            val liveModes = computeActiveLiveModes(
                settings = settings,
                call = IslandStateBus.activeCall.value,
                navigation = IslandStateBus.activeNavigation.value,
                download = IslandStateBus.activeDownload.value,
                notification = IslandStateBus.activeNotification.value,
                timer = IslandStateBus.timerState.value,
                media = IslandStateBus.activeMedia.value
            )
            val hasSecondaryBadge = liveModes.size >= 2
            val compactW = geometry.computeCompactWidthPx(
                settings = settings,
                isRobotSpeaking = shouldWidenCompactForRobot(
                    currentMode,
                    IslandStateBus.robotState.value,
                    IslandStateBus.isTorchOn.value
                ),
                hasSecondaryBadge = hasSecondaryBadge
            )
            val compactH = geometry.computeCompactHeightPx(settings, hasSecondaryBadge)
            pillContainer.layoutParams = pillContainer.layoutParams.apply {
                width = compactW
                height = compactH
            }
            pillBackground?.cornerRadius = minOf(compactW, compactH) / 2f
        } else if (isExpanded) {
            applyExpandedPadding(floatingBanner)
        }

        updateLayoutSafely()
    }

    private fun syncPillContainerGravity(floatingBanner: Boolean) {
        val lp = pillContainer.layoutParams as? FrameLayout.LayoutParams ?: return
        val desiredGravity = if (geometry.isLandscapeMode() && !floatingBanner) {
            Gravity.CENTER_VERTICAL or (if (geometry.isCutoutOnRightSide()) Gravity.RIGHT else Gravity.LEFT)
        } else {
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }
        if (lp.gravity != desiredGravity) {
            lp.gravity = desiredGravity
            pillContainer.layoutParams = lp
        }
    }

    private fun applyExpandedPadding(isFloatingBanner: Boolean) {
        val settings = preferencesRepository.settings.value
        when {
            isFloatingBanner -> {
                val pad = geometry.dpToPx(14)
                expandedLayout.setPadding(geometry.dpToPx(16), pad, geometry.dpToPx(16), pad)
            }
            geometry.isLandscapeMode() -> {
                val baseSide = geometry.dpToPx(14)
                val extraSide = geometry.computeLandscapeCutoutSidePaddingPx(
                    isUsingAccessibilityLayer = isUsingAccessibilityLayer,
                    settings = settings
                )
                val leftPad = if (geometry.isCutoutOnRightSide()) baseSide else baseSide + extraSide
                val rightPad = if (geometry.isCutoutOnRightSide()) baseSide + extraSide else baseSide
                val vertPad = geometry.dpToPx(14)
                expandedLayout.setPadding(leftPad, vertPad, rightPad, vertPad)
            }
            else -> {
                val sidePad = geometry.dpToPx(16)
                val bottomPad = geometry.dpToPx(16)
                val topPad = geometry.dpToPx(14) + geometry.computePortraitPunchHoleTopPaddingPx(
                    isUsingAccessibilityLayer = isUsingAccessibilityLayer,
                    settings = settings
                )
                expandedLayout.setPadding(sidePad, topPad, sidePad, bottomPad)
            }
        }
    }

    private fun updateTouchCatcherPadding() {
        if (!::rootTouchCatcher.isInitialized) return
        if (isExpanded) {
            val horiz = geometry.dpToPx(6)
            val vert = geometry.dpToPx(4)
            rootTouchCatcher.setPadding(horiz, vert, horiz, vert)
        } else if (geometry.isLandscapeMode()) {
            val inward = if (isUsingAccessibilityLayer) geometry.dpToPx(8) else geometry.dpToPx(16)
            val rightCutout = geometry.isCutoutOnRightSide()
            rootTouchCatcher.setPadding(
                if (rightCutout) inward else geometry.dpToPx(2),
                geometry.dpToPx(10),
                if (rightCutout) geometry.dpToPx(2) else inward,
                geometry.dpToPx(10)
            )
        } else {
            val horiz = geometry.dpToPx(6)
            val top = geometry.dpToPx(2)
            val bottom = if (isUsingAccessibilityLayer) geometry.dpToPx(8) else geometry.dpToPx(18)
            rootTouchCatcher.setPadding(horiz, top, horiz, bottom)
        }
    }

    private fun updateLayoutSafely() {
        val params = windowParams ?: return
        val root = overlayRootView ?: return
        val wm = attachedWindowManager ?: appWindowManager
        try {
            wm.updateViewLayout(root, params)
        } catch (_: Exception) {
            // Safe guard if window is detaching.
        }
    }

    /**
     * Window ini WRAP_CONTENT, jadi setiap perubahan ukuran pill memaksa WindowManager
     * melakukan relayout + resize surface lewat binder — puluhan kali per animasi.
     * Itu penyebab utama animasi terasa "patah-patah".
     *
     * Solusinya: kunci ukuran window ke ukuran terbesar (ditambah padding rootTouchCatcher
     * dan margin untuk overshoot spring) selama morph agar animasi berjalan penuh tanpa terpotong.
     */
    private fun lockWindowSizeForMorph(
        widthPx: Int,
        heightPx: Int,
        applyLayoutImmediately: Boolean = true
    ): Boolean {
        val params = windowParams ?: return false
        val padH = if (::rootTouchCatcher.isInitialized) {
            rootTouchCatcher.paddingLeft + rootTouchCatcher.paddingRight
        } else 0
        val padV = if (::rootTouchCatcher.isInitialized) {
            rootTouchCatcher.paddingTop + rootTouchCatcher.paddingBottom
        } else 0
        val marginPx = geometry.dpToPx(8)
        val neededW = widthPx + marginPx + padH
        val neededH = heightPx + marginPx + padV
        val currentW = params.width
        val currentH = params.height
        val targetW = if (!geometry.isLandscapeMode()) {
            WindowManager.LayoutParams.MATCH_PARENT
        } else if (currentW > 0) {
            maxOf(currentW, neededW)
        } else {
            neededW
        }
        val targetH = if (currentH > 0) maxOf(currentH, neededH) else neededH
        if (currentW == targetW && currentH == targetH) return false
        params.width = targetW
        params.height = targetH
        if (applyLayoutImmediately) {
            updateLayoutSafely()
        }
        return true
    }

    private fun unlockWindowSize(
        applyLayoutImmediately: Boolean = true,
        targetPillWidthPx: Int? = null,
        targetPillHeightPx: Int? = null
    ) {
        val params = windowParams ?: return
        val (nextW, nextH) = if (!geometry.isLandscapeMode()) {
            val padV = if (::rootTouchCatcher.isInitialized) {
                rootTouchCatcher.paddingTop + rootTouchCatcher.paddingBottom
            } else 0
            val portraitH = targetPillHeightPx?.let { it + padV }
                ?: WindowManager.LayoutParams.WRAP_CONTENT
            WindowManager.LayoutParams.MATCH_PARENT to portraitH
        } else {
            WindowManager.LayoutParams.WRAP_CONTENT to WindowManager.LayoutParams.WRAP_CONTENT
        }
        if (params.width == nextW && params.height == nextH) {
            return
        }
        params.width = nextW
        params.height = nextH
        if (applyLayoutImmediately) {
            updateLayoutSafely()
        }
    }

    private fun startAntiBurnInLoop() {
        antiBurnInLoopJob?.cancel()
        antiBurnInLoopJob = serviceScope.launch {
            while (isActive) {
                delay(BURN_IN_SHIFT_INTERVAL_MS)
                val settings = preferencesRepository.settings.value
                if (settings.amoledAntiBurnInEnabled &&
                    overlayRootView?.visibility == View.VISIBLE &&
                    !isExpanded &&
                    !isDraggingPosition &&
                    !springAnimator.isMorphRunning
                ) {
                    burnInStepIndex = (burnInStepIndex + 1) % BURN_IN_SHIFTS_DP.size
                    val (dxDp, dyDp) = BURN_IN_SHIFTS_DP[burnInStepIndex]
                    pillContainer.animate()
                        .translationX(geometry.dpToPxF(dxDp))
                        .translationY(geometry.dpToPxF(dyDp))
                        .setDuration(650L)
                        .start()
                }
            }
        }
    }

    private fun startPeriodicUpdateCheckLoop() {
        periodicUpdateCheckJob?.cancel()
        periodicUpdateCheckJob = serviceScope.launch {
            delay(25_000L)
            while (isActive) {
                if (preferencesRepository.settings.value.autoCheckUpdatesEnabled) {
                    AppUpdateManager.checkForUpdates(
                        context = this@DynamicIslandOverlayService,
                        userInitiated = false,
                        notifyIfFound = true
                    )
                }
                delay(4 * 60 * 60 * 1000L)
            }
        }
    }

    private fun startRobotAmbientLoop() {
        robotAmbientJob?.cancel()
        robotAmbientJob = serviceScope.launch {
            while (isActive) {
                delay(ROBOT_AMBIENT_INTERVAL_MS)
                val settings = preferencesRepository.settings.value
                val robot = IslandStateBus.robotState.value
                if (!settings.robotCompanionEnabled ||
                    isExpanded ||
                    robot.isAiThinking ||
                    robot.isSpeaking ||
                    currentMode != IslandDisplayMode.ROBOT
                ) {
                    continue
                }
                ambientCycleStep++
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val battery = IslandStateBus.batteryState.value
                val media = IslandStateBus.activeMedia.value

                when {
                    battery.level <= 20 && !battery.isCharging -> {
                        IslandStateBus.updateRobotState {
                            it.copy(
                                mood = RobotMood.ALERT,
                                gesture = RobotGesture.IDLE,
                                compactSpeech = "Baterai ${battery.level}%",
                                isSpeaking = ambientCycleStep % 2 == 0,
                                fullReply = "Perhatian! Baterai tersisa ${battery.level}%, sebaiknya colok charger ya."
                            )
                        }
                        if (ambientCycleStep % 2 == 0) {
                            RobotCompanionCoordinator.scheduleCompactSpeechReset(3500L)
                        }
                    }
                    battery.isCharging -> {
                        IslandStateBus.updateRobotState {
                            it.copy(
                                mood = RobotMood.CHARGING,
                                gesture = RobotGesture.IDLE
                            )
                        }
                    }
                    media?.isPlaying == true -> {
                        IslandStateBus.updateRobotState {
                            it.copy(
                                mood = RobotMood.MUSIC,
                                gesture = RobotGesture.IDLE
                            )
                        }
                    }
                    hour >= 23 || hour < 5 -> {
                        IslandStateBus.updateRobotState {
                            it.copy(
                                mood = RobotMood.SLEEPY,
                                gesture = RobotGesture.IDLE
                            )
                        }
                    }
                    else -> {
                        IslandStateBus.updateRobotState {
                            it.copy(
                                mood = RobotMood.WATCHING,
                                gesture = RobotGesture.IDLE
                            )
                        }
                    }
                }
            }
        }
    }

    private fun scheduleIdleDimIfNeeded() {
        if (idleDimJob?.isActive == true || isIdleDimmed) return
        idleDimJob = serviceScope.launch {
            delay(IDLE_OLED_DIM_DELAY_MS)
            val settings = preferencesRepository.settings.value
            val robot = IslandStateBus.robotState.value
            val isQuiet = currentMode == IslandDisplayMode.IDLE ||
                (currentMode == IslandDisplayMode.ROBOT && !robot.isSpeaking && !robot.isAiThinking)
            if (settings.amoledAntiBurnInEnabled &&
                isQuiet &&
                !IslandStateBus.isTorchOn.value &&
                !isExpanded &&
                !isDraggingPosition
            ) {
                isIdleDimmed = true
                // Keep #FF000000 capsule 100% opaque so background never turns translucent;
                // dim only the bright inner glyphs/border to prevent AMOLED burn-in.
                pillContainer.alpha = 1f
                compactLayout.animate()
                    .alpha(IDLE_OLED_DIM_ALPHA)
                    .setDuration(750L)
                    .start()
                compactLandscapeLayout.animate()
                    .alpha(IDLE_OLED_DIM_ALPHA)
                    .setDuration(750L)
                    .start()
                val strokeColor = computeCapsuleStrokeColor(
                    settings = settings,
                    mode = currentMode,
                    media = IslandStateBus.activeMedia.value,
                    dimmed = true
                )
                pillBackground?.setStroke(geometry.dpToPx(1), strokeColor)
            }
        }
    }

    private fun wakeUpFromAntiBurnIn(resetTranslation: Boolean) {
        idleDimJob?.cancel()
        idleDimJob = null
        if (!::pillContainer.isInitialized) return
        pillContainer.alpha = 1f
        if (isIdleDimmed || compactLayout.alpha < 0.99f || compactLandscapeLayout.alpha < 0.99f) {
            isIdleDimmed = false
            compactLayout.animate().alpha(1f).setDuration(160L).start()
            compactLandscapeLayout.animate().alpha(1f).setDuration(160L).start()
            val settings = preferencesRepository.settings.value
            val strokeColor = computeCapsuleStrokeColor(
                settings = settings,
                mode = currentMode,
                media = IslandStateBus.activeMedia.value,
                dimmed = false
            )
            pillBackground?.setStroke(geometry.dpToPx(1), strokeColor)
        }
        if (resetTranslation && (pillContainer.translationX != 0f || pillContainer.translationY != 0f)) {
            pillContainer.animate()
                .translationX(0f)
                .translationY(0f)
                .setDuration(180L)
                .start()
        }
    }

    private fun scheduleNotificationAutoCollapse(notificationKey: String) {
        autoDismissNotificationJob?.cancel()
        if (isComposingReply) return
        autoDismissNotificationJob = serviceScope.launch {
            delay(NOTIFICATION_AUTO_COLLAPSE_MS)
            if (isComposingReply) return@launch
            if (IslandStateBus.activeNotification.value?.key == notificationKey) {
                if (isExpanded && currentMode == IslandDisplayMode.NOTIFICATION) {
                    collapsePill()
                }
                delay(NOTIFICATION_COMPACT_LINGER_MS)
                if (!isComposingReply) {
                    IslandStateBus.clearNotification(notificationKey)
                }
            }
        }
    }

    private fun scheduleChargingBannerReset() {
        autoDismissChargingJob?.cancel()
        autoDismissChargingJob = serviceScope.launch {
            delay(CHARGING_BANNER_DURATION_MS)
            IslandStateBus.clearChargingBanner()
            if (isExpanded && currentMode == IslandDisplayMode.CHARGING) {
                collapsePill()
            }
        }
    }

    private fun scheduleAccessoryBannerReset() {
        autoDismissAccessoryJob?.cancel()
        autoDismissAccessoryJob = serviceScope.launch {
            delay(ACCESSORY_BANNER_DURATION_MS)
            IslandStateBus.clearAccessoryBanner()
            if (isExpanded && currentMode == IslandDisplayMode.ACCESSORY) {
                collapsePill()
            }
        }
    }

    private fun launchNotificationTarget(notification: IslandNotification) {
        try {
            val contentIntent = notification.contentIntent
            if (contentIntent != null) {
                contentIntent.send()
                return
            }
            val launchIntent = packageManager.getLaunchIntentForPackage(notification.packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launchIntent)
            }
        } catch (_: Exception) {
            // PendingIntent may have expired.
        }
    }

    private fun launchMediaApp(media: IslandMediaState) {
        try {
            val sessionIntent = media.sessionActivity
            if (sessionIntent != null) {
                sessionIntent.send()
                return
            }
            val launchIntent = packageManager.getLaunchIntentForPackage(media.packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launchIntent)
            }
        } catch (_: Exception) {
            // Target media player unavailable.
        }
    }

    private fun enterReplyComposeMode() {
        if (overlayRootView == null) return
        isComposingReply = true
        autoDismissNotificationJob?.cancel()
        setWindowFocusable(true)
        etNotifReply.post {
            if (!isComposingReply) return@post
            etNotifReply.requestFocus()
            etNotifReply.setSelection(etNotifReply.text?.length ?: 0)
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(etNotifReply, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun exitReplyComposeMode(clearText: Boolean) {
        isComposingReply = false
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        if (::etNotifReply.isInitialized) {
            imm?.hideSoftInputFromWindow(etNotifReply.windowToken, 0)
            etNotifReply.clearFocus()
            if (clearText) {
                etNotifReply.setText("")
            }
        }
        setWindowFocusable(false)
    }

    private fun setWindowFocusable(focusable: Boolean) {
        val params = windowParams ?: return
        if (isWindowFocusable == focusable) return
        isWindowFocusable = focusable
        if (focusable) {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            params.softInputMode =
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        } else {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
        }
        updateLayoutSafely()
    }

    private fun submitInlineReply() {
        val notif = IslandStateBus.activeNotification.value ?: return
        val replyText = etNotifReply.text?.toString()?.trim().orEmpty()
        if (replyText.isEmpty()) {
            enterReplyComposeMode()
            return
        }
        val sent = interactiveController.sendQuickReply(notif, replyText)
        if (sent) {
            exitReplyComposeMode(clearText = true)
            collapsePill()
        }
    }

    private fun enterRobotComposeMode() {
        if (overlayRootView == null) return
        isComposingRobotPrompt = true
        setWindowFocusable(true)
        etRobotPrompt.post {
            if (!isComposingRobotPrompt) return@post
            etRobotPrompt.requestFocus()
            etRobotPrompt.setSelection(etRobotPrompt.text?.length ?: 0)
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(etRobotPrompt, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun exitRobotComposeMode(clearText: Boolean) {
        isComposingRobotPrompt = false
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        if (::etRobotPrompt.isInitialized) {
            imm?.hideSoftInputFromWindow(etRobotPrompt.windowToken, 0)
            etRobotPrompt.clearFocus()
            if (clearText) {
                etRobotPrompt.setText("")
            }
        }
        if (!isComposingReply) {
            setWindowFocusable(false)
        }
    }

    private fun submitRobotPrompt() {
        val prompt = etRobotPrompt.text?.toString()?.trim().orEmpty()
        if (prompt.isEmpty()) {
            enterRobotComposeMode()
            return
        }
        exitRobotComposeMode(clearText = true)
        RobotCompanionCoordinator.askRobot(prompt)
    }

    private fun dispatchMediaControlCommand(command: MediaCommand, fallbackKeyCode: Int) {
        requestNotificationListenerRebindIfNeeded()
        if (IslandStateBus.isNotificationListenerBound.value) {
            IslandStateBus.sendMediaCommand(command)
        } else {
            dispatchFallbackMediaKey(fallbackKeyCode)
            IslandStateBus.sendMediaCommand(command)
        }
    }

    private fun dispatchFallbackMediaKey(keyCode: Int) {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val eventTime = SystemClock.uptimeMillis()
        try {
            audioManager.dispatchMediaKeyEvent(
                KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
            )
            audioManager.dispatchMediaKeyEvent(
                KeyEvent(eventTime, eventTime + 20L, KeyEvent.ACTION_UP, keyCode, 0)
            )
        } catch (_: Exception) {
            // Safe fallback if system audio service rejects media key event.
        }
    }

    private fun requestNotificationListenerRebindIfNeeded() {
        if (!IslandStateBus.isNotificationListenerBound.value &&
            PermissionHelper.hasNotificationListenerPermission(this)
        ) {
            try {
                NotificationListenerService.requestRebind(
                    ComponentName(this, IslandNotificationListenerService::class.java)
                )
            } catch (_: Exception) {
                // Safe guard if system delays rebind.
            }
        }
    }

    private fun registerPowerReceiver() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            powerStatusReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        isReceiverRegistered = true
    }

    private fun unregisterPowerReceiver() {
        if (!isReceiverRegistered) return
        try {
            unregisterReceiver(powerStatusReceiver)
        } catch (_: Exception) {
            // Ignore if already unregistered.
        }
        isReceiverRegistered = false
    }

    private fun seedInitialBatteryReading() {
        val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = PowerStatusReceiver.extractBatteryLevel(batteryIntent)
        val status = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
            status == android.os.BatteryManager.BATTERY_STATUS_FULL
        val source = if (isCharging) {
            PowerStatusReceiver.extractChargeSource(batteryIntent)
        } else {
            "Baterai"
        }
        IslandStateBus.updateBattery(
            level = level,
            isCharging = isCharging,
            chargeSource = source,
            triggerBanner = false
        )
    }

    private data class PrimaryOverlayState(
        val settings: IslandSettings,
        val notification: IslandNotification?,
        val media: IslandMediaState?,
        val battery: IslandBatteryState,
        val timer: IslandTimerState
    )

    private data class SecondaryOverlayState(
        val accessory: IslandAccessoryState,
        val isTorchOn: Boolean,
        val volumePercent: Int,
        val robot: RobotCompanionState
    )

    private data class ActivityOverlayState(
        val call: IslandCallState,
        val navigation: IslandNavigationState,
        val download: IslandDownloadState,
        val preferredLiveMode: IslandDisplayMode?,
        val isFullscreen: Boolean
    )

    private data class OverlayRenderSnapshot(
        val settings: IslandSettings,
        val notification: IslandNotification?,
        val media: IslandMediaState?,
        val battery: IslandBatteryState,
        val accessory: IslandAccessoryState,
        val timer: IslandTimerState,
        val robot: RobotCompanionState,
        val isTorchOn: Boolean,
        val volumePercent: Int,
        val call: IslandCallState = IslandCallState(),
        val navigation: IslandNavigationState = IslandNavigationState(),
        val download: IslandDownloadState = IslandDownloadState(),
        val preferredLiveMode: IslandDisplayMode? = null,
        val isFullscreen: Boolean = false
    )

    companion object {
        const val CHANNEL_FGS_ID = "dynamic_island_overlay_fgs"
        const val CHANNEL_DEMO_ID = "dynamic_island_demo_notifications"
        const val ACTION_STOP = "com.example.dynamicisland.ACTION_STOP_OVERLAY"
        const val ACTION_DEMO_REPLY = "com.example.dynamicisland.ACTION_DEMO_REPLY"
        const val DEMO_REPLY_KEY = "demo_reply_text"
        private const val FGS_NOTIFICATION_ID = 4101
        private const val LONG_PRESS_MS = 450L
        private const val NOTIFICATION_AUTO_COLLAPSE_MS = 5500L
        private const val NOTIFICATION_COMPACT_LINGER_MS = 3500L
        private const val CHARGING_BANNER_DURATION_MS = 4500L
        private const val ACCESSORY_BANNER_DURATION_MS = 4500L
        private const val BURN_IN_SHIFT_INTERVAL_MS = 45_000L
        private const val ROBOT_AMBIENT_INTERVAL_MS = 24_000L
        private const val IDLE_OLED_DIM_DELAY_MS = 12_000L
        private const val IDLE_OLED_DIM_ALPHA = 0.72f

        private val BURN_IN_SHIFTS_DP = listOf(
            0f to 0f,
            1.5f to 0f,
            1.5f to 1.5f,
            0f to 1.5f,
            -1.5f to 1.5f,
            -1.5f to 0f,
            -1.5f to -1.5f,
            0f to -1.5f,
            1.5f to -1.5f
        )

        fun start(context: Context) {
            val intent = Intent(context, DynamicIslandOverlayService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, DynamicIslandOverlayService::class.java)
            context.stopService(intent)
        }
    }
}
