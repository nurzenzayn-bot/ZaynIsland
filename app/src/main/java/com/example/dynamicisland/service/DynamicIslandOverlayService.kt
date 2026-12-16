package com.example.dynamicisland.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.format.DateUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.dynamicisland.animation.IslandSpringAnimator
import com.example.dynamicisland.data.IslandPreferencesRepository
import com.example.dynamicisland.data.IslandStateBus
import com.example.dynamicisland.model.IslandBatteryState
import com.example.dynamicisland.model.IslandCommand
import com.example.dynamicisland.model.IslandDisplayMode
import com.example.dynamicisland.model.IslandMediaState
import com.example.dynamicisland.model.IslandNotification
import com.example.dynamicisland.model.IslandSettings
import com.example.dynamicisland.model.IslandTimerState
import com.example.dynamicisland.model.MediaCommand
import com.example.dynamicisland.view.EqualizerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Persistent foreground overlay service that renders the XML-based Dynamic Island capsule
 * above all apps using WindowManager (TYPE_APPLICATION_OVERLAY) with native spring animations,
 * gesture controls (tap, long-press Quick Actions, swipe dismiss/skip, drag reposition),
 * live countdown timer, flashlight torch, volume HUD, and one-tap Quick Replies.
 */
class DynamicIslandOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var preferencesRepository: IslandPreferencesRepository
    private lateinit var interactiveController: IslandInteractiveController
    private val springAnimator = IslandSpringAnimator()
    private val powerStatusReceiver = PowerStatusReceiver()

    private var overlayRootView: View? = null
    private var windowParams: WindowManager.LayoutParams? = null
    private var pillBackground: GradientDrawable? = null

    // Core container views
    private lateinit var pillContainer: View
    private lateinit var compactLayout: View
    private lateinit var expandedLayout: View

    // Compact slots
    private lateinit var compactLeftIcon: ImageView
    private lateinit var compactEqualizer: EqualizerView
    private lateinit var compactRightText: TextView
    private lateinit var compactUnreadDot: View

    // Expanded panels
    private lateinit var notificationPanel: View
    private lateinit var mediaPanel: View
    private lateinit var chargingPanel: View
    private lateinit var timerPanel: View
    private lateinit var quickActionsPanel: View
    private lateinit var idlePanel: View

    // Notification + Quick Reply views
    private lateinit var ivNotifAppIcon: ImageView
    private lateinit var tvNotifSender: TextView
    private lateinit var tvNotifTime: TextView
    private lateinit var tvNotifMessage: TextView
    private lateinit var layoutQuickReplies: View
    private lateinit var chipReplyOk: TextView
    private lateinit var chipReplyWait: TextView
    private lateinit var chipReplyReady: TextView
    private lateinit var btnNotifOpen: View
    private lateinit var btnNotifDismiss: View
    private lateinit var btnNotifCollapse: View

    // Media panel views
    private lateinit var mediaHeaderClickable: View
    private lateinit var ivMediaArt: ImageView
    private lateinit var tvMediaTitle: TextView
    private lateinit var tvMediaArtist: TextView
    private lateinit var expandedEqualizer: EqualizerView
    private lateinit var btnMediaPrev: ImageButton
    private lateinit var btnMediaPlayPause: ImageButton
    private lateinit var btnMediaNext: ImageButton
    private lateinit var btnMediaCollapse: ImageButton

    // Charging panel views
    private lateinit var tvChargingStatus: TextView
    private lateinit var tvChargingSource: TextView
    private lateinit var tvChargingPercent: TextView
    private lateinit var progressChargingBattery: ProgressBar

    // Live Timer panel views
    private lateinit var tvTimerLabel: TextView
    private lateinit var tvTimerStatus: TextView
    private lateinit var tvTimerCountdown: TextView
    private lateinit var progressTimer: ProgressBar
    private lateinit var btnTimerPlusOne: TextView
    private lateinit var btnTimerPauseResume: TextView
    private lateinit var btnTimerStop: ImageButton
    private lateinit var btnTimerCollapse: ImageButton

    // Quick Actions panel views
    private lateinit var tvQuickBatteryBadge: TextView
    private lateinit var btnQuickCollapse: ImageButton
    private lateinit var btnQuickTorch: View
    private lateinit var tvQuickTorchState: TextView
    private lateinit var btnQuickTimer: View
    private lateinit var btnQuickOpenApp: View
    private lateinit var btnQuickVolDown: ImageButton
    private lateinit var progressQuickVolume: ProgressBar
    private lateinit var tvQuickVolumePercent: TextView
    private lateinit var btnQuickVolUp: ImageButton

    // Idle panel views
    private lateinit var tvIdleBatteryInfo: TextView
    private lateinit var btnIdleQuickHub: View
    private lateinit var btnIdleSettings: View

    private var isExpanded = false
    private var isQuickActionsOpen = false
    private var currentMode = IslandDisplayMode.IDLE
    private var lastNotificationKey: String? = null
    private var lastChargingTimestamp: Long = 0L
    private var autoDismissNotificationJob: Job? = null
    private var autoDismissChargingJob: Job? = null
    private var longPressJob: Job? = null
    private var isReceiverRegistered = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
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

        if (!Settings.canDrawOverlays(this)) {
            preferencesRepository.updateSettings { it.copy(isOverlayEnabled = false) }
            stopSelf()
            return START_NOT_STICKY
        }

        if (overlayRootView == null) {
            attachOverlayWindow()
            interactiveController.initialize()
            registerPowerReceiver()
            seedInitialBatteryReading()
            startObservingState()
            IslandStateBus.setOverlayRunning(true)
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        IslandStateBus.setOverlayRunning(false)
        longPressJob?.cancel()
        autoDismissNotificationJob?.cancel()
        autoDismissChargingJob?.cancel()
        interactiveController.release()
        springAnimator.cancelAll()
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
        val inflater = LayoutInflater.from(this)
        val root = inflater.inflate(R.layout.overlay_dynamic_island, null)
        overlayRootView = root

        bindViews(root)
        wireInteractions(root)

        val settings = preferencesRepository.settings.value
        val compactW = dpToPx(settings.compactWidthDp)
        val compactH = dpToPx(settings.compactHeightDp)

        pillContainer.layoutParams = pillContainer.layoutParams.apply {
            width = compactW
            height = compactH
        }
        pillBackground = (pillContainer.background?.mutate() as? GradientDrawable)?.also {
            it.cornerRadius = compactH / 2f
            pillContainer.background = it
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = dpToPx(settings.offsetXDp)
            y = dpToPx(settings.offsetYDp)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        windowParams = params
        windowManager.addView(root, params)
    }

    private fun detachOverlayWindow() {
        overlayRootView?.let { root ->
            try {
                windowManager.removeView(root)
            } catch (_: Exception) {
                // Ignore if already detached.
            }
        }
        overlayRootView = null
        windowParams = null
    }

    private fun bindViews(root: View) {
        pillContainer = root.findViewById(R.id.island_pill_container)
        compactLayout = root.findViewById(R.id.layout_compact)
        expandedLayout = root.findViewById(R.id.layout_expanded)

        compactLeftIcon = root.findViewById(R.id.compact_left_icon)
        compactEqualizer = root.findViewById(R.id.compact_equalizer)
        compactRightText = root.findViewById(R.id.compact_right_text)
        compactUnreadDot = root.findViewById(R.id.compact_unread_dot)

        notificationPanel = root.findViewById(R.id.expanded_notification_panel)
        mediaPanel = root.findViewById(R.id.expanded_media_panel)
        chargingPanel = root.findViewById(R.id.expanded_charging_panel)
        timerPanel = root.findViewById(R.id.expanded_timer_panel)
        quickActionsPanel = root.findViewById(R.id.expanded_quick_actions_panel)
        idlePanel = root.findViewById(R.id.expanded_idle_panel)

        ivNotifAppIcon = root.findViewById(R.id.iv_notif_app_icon)
        tvNotifSender = root.findViewById(R.id.tv_notif_sender)
        tvNotifTime = root.findViewById(R.id.tv_notif_time)
        tvNotifMessage = root.findViewById(R.id.tv_notif_message)
        layoutQuickReplies = root.findViewById(R.id.layout_quick_replies)
        chipReplyOk = root.findViewById(R.id.chip_reply_ok)
        chipReplyWait = root.findViewById(R.id.chip_reply_wait)
        chipReplyReady = root.findViewById(R.id.chip_reply_ready)
        btnNotifOpen = root.findViewById(R.id.btn_notif_open)
        btnNotifDismiss = root.findViewById(R.id.btn_notif_dismiss)
        btnNotifCollapse = root.findViewById(R.id.btn_notif_collapse)

        mediaHeaderClickable = root.findViewById(R.id.media_header_clickable)
        ivMediaArt = root.findViewById(R.id.iv_media_art)
        tvMediaTitle = root.findViewById(R.id.tv_media_title)
        tvMediaArtist = root.findViewById(R.id.tv_media_artist)
        expandedEqualizer = root.findViewById(R.id.expanded_equalizer)
        btnMediaPrev = root.findViewById(R.id.btn_media_prev)
        btnMediaPlayPause = root.findViewById(R.id.btn_media_play_pause)
        btnMediaNext = root.findViewById(R.id.btn_media_next)
        btnMediaCollapse = root.findViewById(R.id.btn_media_collapse)

        tvChargingStatus = root.findViewById(R.id.tv_charging_status)
        tvChargingSource = root.findViewById(R.id.tv_charging_source)
        tvChargingPercent = root.findViewById(R.id.tv_charging_percent)
        progressChargingBattery = root.findViewById(R.id.progress_charging_battery)

        tvTimerLabel = root.findViewById(R.id.tv_timer_label)
        tvTimerStatus = root.findViewById(R.id.tv_timer_status)
        tvTimerCountdown = root.findViewById(R.id.tv_timer_countdown)
        progressTimer = root.findViewById(R.id.progress_timer)
        btnTimerPlusOne = root.findViewById(R.id.btn_timer_plus_one)
        btnTimerPauseResume = root.findViewById(R.id.btn_timer_pause_resume)
        btnTimerStop = root.findViewById(R.id.btn_timer_stop)
        btnTimerCollapse = root.findViewById(R.id.btn_timer_collapse)

        tvQuickBatteryBadge = root.findViewById(R.id.tv_quick_battery_badge)
        btnQuickCollapse = root.findViewById(R.id.btn_quick_collapse)
        btnQuickTorch = root.findViewById(R.id.btn_quick_torch)
        tvQuickTorchState = root.findViewById(R.id.tv_quick_torch_state)
        btnQuickTimer = root.findViewById(R.id.btn_quick_timer)
        btnQuickOpenApp = root.findViewById(R.id.btn_quick_open_app)
        btnQuickVolDown = root.findViewById(R.id.btn_quick_vol_down)
        progressQuickVolume = root.findViewById(R.id.progress_quick_volume)
        tvQuickVolumePercent = root.findViewById(R.id.tv_quick_volume_percent)
        btnQuickVolUp = root.findViewById(R.id.btn_quick_vol_up)

        tvIdleBatteryInfo = root.findViewById(R.id.tv_idle_battery_info)
        btnIdleQuickHub = root.findViewById(R.id.btn_idle_quick_hub)
        btnIdleSettings = root.findViewById(R.id.btn_idle_settings)
    }

    private fun wireInteractions(root: View) {
        // Tap outside expanded capsule collapses smoothly
        root.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE && isExpanded) {
                collapsePill()
                true
            } else {
                false
            }
        }

        setupInteractivePillGestures()

        // Notification & Quick Reply actions
        btnNotifCollapse.setOnClickListener { collapsePill() }
        btnNotifOpen.setOnClickListener {
            val notif = IslandStateBus.activeNotification.value
            if (notif != null) {
                launchNotificationTarget(notif)
                IslandStateBus.clearNotification(notif.key)
            }
            collapsePill()
        }
        btnNotifDismiss.setOnClickListener {
            val notif = IslandStateBus.activeNotification.value
            if (notif != null) {
                IslandStateBus.requestDismissNotification(notif.key)
            }
            collapsePill()
        }
        val wireReplyChip: (TextView) -> Unit = { chip ->
            chip.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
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

        // Media transport actions
        mediaHeaderClickable.setOnClickListener {
            val media = IslandStateBus.activeMedia.value
            if (media != null) {
                launchMediaApp(media)
            }
            collapsePill()
        }
        btnMediaPrev.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            IslandStateBus.sendMediaCommand(MediaCommand.PREVIOUS)
        }
        btnMediaPlayPause.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            IslandStateBus.sendMediaCommand(MediaCommand.PLAY_PAUSE)
        }
        btnMediaNext.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            IslandStateBus.sendMediaCommand(MediaCommand.NEXT)
        }
        btnMediaCollapse.setOnClickListener { collapsePill() }

        // Live Timer panel actions
        btnTimerPlusOne.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            interactiveController.addOneMinuteToTimer()
        }
        btnTimerPauseResume.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            interactiveController.toggleTimerPause()
        }
        btnTimerStop.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            interactiveController.stopTimer()
            collapsePill()
        }
        btnTimerCollapse.setOnClickListener { collapsePill() }

        // Quick Actions Hub controls
        btnQuickCollapse.setOnClickListener { collapsePill() }
        btnQuickTorch.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            interactiveController.toggleTorch()
        }
        btnQuickTimer.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            isQuickActionsOpen = false
            interactiveController.startTimer(5 * 60, "Timer 5 Menit")
            currentMode = IslandDisplayMode.TIMER
            showActiveExpandedPanel(currentMode)
            updateExpandedGeometryForCurrentMode()
        }
        btnQuickOpenApp.setOnClickListener { openMainSettingsActivity() }
        btnQuickVolDown.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            interactiveController.adjustMediaVolume(-1)
        }
        btnQuickVolUp.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            interactiveController.adjustMediaVolume(1)
        }

        // Idle actions
        btnIdleQuickHub.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            openQuickActionsHub()
        }
        btnIdleSettings.setOnClickListener { openMainSettingsActivity() }
    }

    /**
     * Handles rich interactive gestures on the Dynamic Island capsule:
     * - Tap: Expand / Collapse
     * - Long-Press (450ms): Open Quick Action Hub (Torch, Timer, Volume)
     * - Swipe Left/Right: Skip media track or dismiss active notification
     * - Swipe Up (while expanded): Collapse smoothly
     * - Drag Mode (when enabled in settings): Reposition capsule directly on screen
     */
    private fun setupInteractivePillGestures() {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val swipeThresholdPx = dpToPx(44).toFloat()

        var downRawX = 0f
        var downRawY = 0f
        var startWindowX = 0
        var startWindowY = 0
        var isDraggingPosition = false
        var longPressTriggered = false

        pillContainer.setOnTouchListener { view, event ->
            val settings = preferencesRepository.settings.value
            val params = windowParams

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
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
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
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
                            val clampedX = (startWindowX + dx.toInt()).coerceIn(
                                dpToPx(IslandSettings.MIN_OFFSET_X),
                                dpToPx(IslandSettings.MAX_OFFSET_X)
                            )
                            val clampedY = (startWindowY + dy.toInt()).coerceIn(
                                dpToPx(IslandSettings.MIN_OFFSET_Y),
                                dpToPx(IslandSettings.MAX_OFFSET_Y)
                            )
                            params.x = clampedX
                            params.y = clampedY
                            try {
                                overlayRootView?.let { windowManager.updateViewLayout(it, params) }
                            } catch (_: Exception) {
                                // Ignore during window detach.
                            }
                        }
                    } else if (settings.gestureControlsEnabled && !longPressTriggered && abs(dx) > touchSlop) {
                        // Subtle elastic rubber-band horizontal feedback while swiping
                        view.translationX = (dx * 0.25f).coerceIn(-dpToPx(24).toFloat(), dpToPx(24).toFloat())
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    longPressJob?.cancel()
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY

                    // Spring back horizontal rubber-band offset
                    if (view.translationX != 0f) {
                        view.animate().translationX(0f).setDuration(180L).start()
                    }

                    if (isDraggingPosition && params != null) {
                        // Persist dragged X/Y directly into settings
                        preferencesRepository.updateSettings { current ->
                            current.copy(
                                offsetXDp = pxToDp(params.x),
                                offsetYDp = pxToDp(params.y)
                            )
                        }
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        return@setOnTouchListener true
                    }

                    if (longPressTriggered || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                        return@setOnTouchListener true
                    }

                    // Swipe Up to collapse expanded pill
                    if (settings.gestureControlsEnabled && isExpanded && dy < -swipeThresholdPx && abs(dy) > abs(dx)) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        collapsePill()
                        return@setOnTouchListener true
                    }

                    // Horizontal swipe actions (dismiss notification or skip track)
                    if (settings.gestureControlsEnabled && abs(dx) > swipeThresholdPx && abs(dx) > abs(dy)) {
                        handleHorizontalSwipe(view, swipedRight = dx > 0)
                        return@setOnTouchListener true
                    }

                    // Simple Tap: toggle expand/collapse
                    if (abs(dx) <= touchSlop && abs(dy) <= touchSlop) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (!isExpanded) {
                            expandPill()
                        } else if (currentMode == IslandDisplayMode.CHARGING || currentMode == IslandDisplayMode.IDLE) {
                            collapsePill()
                        }
                    }
                    true
                }

                else -> false
            }
        }
    }

    private fun handleHorizontalSwipe(view: View, swipedRight: Boolean) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        when (currentMode) {
            IslandDisplayMode.NOTIFICATION -> {
                IslandStateBus.activeNotification.value?.let { notif ->
                    IslandStateBus.requestDismissNotification(notif.key)
                }
                if (isExpanded) collapsePill()
            }

            IslandDisplayMode.MEDIA -> {
                val cmd = if (swipedRight) MediaCommand.PREVIOUS else MediaCommand.NEXT
                IslandStateBus.sendMediaCommand(cmd)
                springAnimator.animatePulseBounce(pillContainer)
            }

            else -> {
                if (isExpanded) collapsePill() else openQuickActionsHub()
            }
        }
    }

    private fun startObservingState() {
        // 1. Live geometry customization updates
        serviceScope.launch {
            preferencesRepository.settings.collectLatest { settings ->
                applyGeometryFromSettings(settings)
            }
        }

        // 2. Combined live content state across all interactive modules
        serviceScope.launch {
            combine(
                preferencesRepository.settings,
                IslandStateBus.activeNotification,
                IslandStateBus.activeMedia,
                IslandStateBus.batteryState,
                IslandStateBus.timerState
            ) { settings, notification, media, battery, timer ->
                OverlayRenderSnapshot(
                    settings = settings,
                    notification = notification,
                    media = media,
                    battery = battery,
                    timer = timer,
                    isTorchOn = IslandStateBus.isTorchOn.value,
                    volumePercent = IslandStateBus.mediaVolumePercent.value
                )
            }.combine(
                combine(IslandStateBus.isTorchOn, IslandStateBus.mediaVolumePercent) { torch, vol ->
                    Pair(torch, vol)
                }
            ) { snapshot, (torchOn, volPercent) ->
                snapshot.copy(isTorchOn = torchOn, volumePercent = volPercent)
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
                        val currentBattery = IslandStateBus.batteryState.value
                        IslandStateBus.updateBattery(
                            level = currentBattery.level,
                            isCharging = true,
                            chargeSource = "Simulasi Pengisian Cepat",
                            triggerBanner = true
                        )
                    }
                    IslandCommand.OpenQuickActions -> openQuickActionsHub()
                    IslandCommand.ToggleTorch -> {
                        interactiveController.toggleTorch()
                        springAnimator.animatePulseBounce(pillContainer)
                    }
                    is IslandCommand.StartTimer -> {
                        isQuickActionsOpen = false
                        interactiveController.startTimer(command.durationSeconds, command.label)
                        currentMode = IslandDisplayMode.TIMER
                        expandPill()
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
        val timer = snapshot.timer

        val nextMode = when {
            isQuickActionsOpen && isExpanded -> IslandDisplayMode.QUICK_ACTIONS
            settings.showChargingIndicator && battery.isTransientBannerActive -> IslandDisplayMode.CHARGING
            settings.showNotifications && notification != null -> IslandDisplayMode.NOTIFICATION
            timer.isActive -> IslandDisplayMode.TIMER
            settings.showMediaControls && media != null -> IslandDisplayMode.MEDIA
            else -> IslandDisplayMode.IDLE
        }

        currentMode = nextMode

        val hasAnyLiveBadge = nextMode != IslandDisplayMode.IDLE || snapshot.isTorchOn
        val shouldBeVisible = !(settings.autoHideWhenIdle && !hasAnyLiveBadge && !isExpanded)
        overlayRootView?.visibility = if (shouldBeVisible) View.VISIBLE else View.GONE

        // Keep Idle & Quick Actions badges fresh
        val batteryPrefix = if (battery.isCharging) "Mengisi daya" else "Baterai"
        tvIdleBatteryInfo.text = "$batteryPrefix ${battery.level}% • Tekan lama = Aksi Cepat"
        bindQuickActionsViews(battery, snapshot.isTorchOn, snapshot.volumePercent)

        when (nextMode) {
            IslandDisplayMode.QUICK_ACTIONS -> {
                bindCompactTorchOrIdle(snapshot.isTorchOn)
            }

            IslandDisplayMode.CHARGING -> {
                bindChargingViews(battery)
                if (battery.lastEventTimestamp != lastChargingTimestamp) {
                    lastChargingTimestamp = battery.lastEventTimestamp
                    expandPill()
                    springAnimator.animatePulseBounce(pillContainer)
                    scheduleChargingBannerReset()
                }
            }

            IslandDisplayMode.NOTIFICATION -> {
                if (notification != null) {
                    bindNotificationViews(notification)
                    if (notification.key != lastNotificationKey) {
                        lastNotificationKey = notification.key
                        springAnimator.animatePulseBounce(pillContainer)
                        if (!isExpanded) {
                            expandPill()
                        } else {
                            updateExpandedGeometryForCurrentMode()
                        }
                        scheduleNotificationAutoCollapse(notification.key)
                    }
                }
            }

            IslandDisplayMode.TIMER -> {
                bindTimerViews(timer)
            }

            IslandDisplayMode.MEDIA -> {
                if (media != null) {
                    bindMediaViews(media)
                }
            }

            IslandDisplayMode.IDLE -> {
                bindCompactTorchOrIdle(snapshot.isTorchOn)
            }
        }

        if (isExpanded) {
            showActiveExpandedPanel(nextMode)
        }
    }

    private fun bindNotificationViews(notification: IslandNotification) {
        compactLeftIcon.visibility = View.VISIBLE
        if (notification.appIcon != null) {
            compactLeftIcon.setImageDrawable(notification.appIcon)
        } else {
            compactLeftIcon.setImageResource(R.drawable.ic_island_bell)
        }
        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactRightText.visibility = View.GONE
        compactUnreadDot.visibility = View.VISIBLE

        if (notification.appIcon != null) {
            ivNotifAppIcon.setImageDrawable(notification.appIcon)
        } else {
            ivNotifAppIcon.setImageResource(R.drawable.ic_island_bell)
        }
        tvNotifSender.text = if (notification.title.equals(notification.appName, ignoreCase = true)) {
            notification.title
        } else {
            "${notification.appName} • ${notification.title}"
        }
        tvNotifMessage.text = notification.text.ifBlank { notification.title }
        tvNotifTime.text = DateUtils.getRelativeTimeSpanString(
            notification.timestampMillis,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE
        )
        layoutQuickReplies.visibility = if (notification.supportsQuickReply) View.VISIBLE else View.GONE
    }

    private fun bindMediaViews(media: IslandMediaState) {
        compactLeftIcon.visibility = View.VISIBLE
        when {
            media.albumArt != null -> compactLeftIcon.setImageBitmap(media.albumArt)
            media.appIcon != null -> compactLeftIcon.setImageDrawable(media.appIcon)
            else -> compactLeftIcon.setImageResource(R.drawable.ic_island_music)
        }
        compactEqualizer.visibility = View.VISIBLE
        compactEqualizer.setPlaying(media.isPlaying)
        compactRightText.visibility = View.GONE
        compactUnreadDot.visibility = View.GONE

        when {
            media.albumArt != null -> ivMediaArt.setImageBitmap(media.albumArt)
            media.appIcon != null -> ivMediaArt.setImageDrawable(media.appIcon)
            else -> ivMediaArt.setImageResource(R.drawable.ic_island_music)
        }
        tvMediaTitle.text = media.title.ifBlank { getString(R.string.island_no_media_title) }
        tvMediaArtist.text = "${media.artist.ifBlank { getString(R.string.island_unknown_artist) }} • ${media.appName}"
        expandedEqualizer.setPlaying(media.isPlaying)
        btnMediaPlayPause.setImageResource(
            if (media.isPlaying) R.drawable.ic_island_pause else R.drawable.ic_island_play
        )
    }

    private fun bindChargingViews(battery: IslandBatteryState) {
        compactLeftIcon.visibility = View.VISIBLE
        compactLeftIcon.setImageResource(R.drawable.ic_island_bolt)
        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactRightText.visibility = View.VISIBLE
        compactRightText.setTextColor(Color.parseColor("#FF34D399"))
        compactRightText.text = "${battery.level}%"
        compactUnreadDot.visibility = View.GONE

        tvChargingStatus.text = if (battery.level >= 100) {
            getString(R.string.island_battery_full)
        } else {
            getString(R.string.island_charging_title)
        }
        tvChargingSource.text = battery.chargeSource
        tvChargingPercent.text = "${battery.level}%"
        progressChargingBattery.progress = battery.level
    }

    private fun bindTimerViews(timer: IslandTimerState) {
        compactLeftIcon.visibility = View.VISIBLE
        compactLeftIcon.setImageResource(R.drawable.ic_island_timer)
        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactRightText.visibility = View.VISIBLE
        compactRightText.setTextColor(
            if (timer.isFinished) Color.parseColor("#FFFB7185") else Color.parseColor("#FF38BDF8")
        )
        compactRightText.text = if (timer.isFinished) "00:00" else timer.formattedRemaining
        compactUnreadDot.visibility = View.GONE

        tvTimerLabel.text = timer.label
        tvTimerStatus.text = when {
            timer.isFinished -> getString(R.string.island_timer_finished)
            timer.isRunning -> "Aktivitas Langsung • Berjalan"
            else -> "Dijeda"
        }
        tvTimerCountdown.text = timer.formattedRemaining
        tvTimerCountdown.setTextColor(
            if (timer.isFinished) Color.parseColor("#FFFB7185") else Color.parseColor("#FF38BDF8")
        )
        progressTimer.progress = timer.progressPercent
        btnTimerPauseResume.text = when {
            timer.isFinished -> getString(R.string.island_dismiss)
            timer.isRunning -> getString(R.string.island_timer_pause)
            else -> getString(R.string.island_timer_resume)
        }
    }

    private fun bindQuickActionsViews(
        battery: IslandBatteryState,
        isTorchOn: Boolean,
        volumePercent: Int
    ) {
        tvQuickBatteryBadge.text = "${battery.level}%"
        tvQuickTorchState.text = if (isTorchOn) {
            getString(R.string.island_torch_on)
        } else {
            getString(R.string.island_torch_label)
        }
        tvQuickTorchState.setTextColor(
            if (isTorchOn) Color.parseColor("#FFFBBF24") else Color.WHITE
        )
        progressQuickVolume.progress = volumePercent
        tvQuickVolumePercent.text = "$volumePercent%"
    }

    private fun bindCompactTorchOrIdle(isTorchOn: Boolean) {
        compactEqualizer.visibility = View.GONE
        compactEqualizer.setPlaying(false)
        compactUnreadDot.visibility = View.GONE

        if (isTorchOn) {
            compactLeftIcon.visibility = View.VISIBLE
            compactLeftIcon.setImageResource(R.drawable.ic_island_torch)
            compactRightText.visibility = View.VISIBLE
            compactRightText.setTextColor(Color.parseColor("#FFFBBF24"))
            compactRightText.text = "ON"
        } else {
            compactLeftIcon.visibility = View.GONE
            compactRightText.visibility = View.GONE
        }
    }

    private fun openQuickActionsHub() {
        interactiveController.syncMediaVolume()
        isQuickActionsOpen = true
        currentMode = IslandDisplayMode.QUICK_ACTIONS
        if (!isExpanded) {
            expandPill()
        } else {
            showActiveExpandedPanel(IslandDisplayMode.QUICK_ACTIONS)
            updateExpandedGeometryForCurrentMode()
        }
    }

    private fun openMainSettingsActivity() {
        val settingsIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(settingsIntent)
        collapsePill()
    }

    private fun showActiveExpandedPanel(mode: IslandDisplayMode) {
        notificationPanel.visibility = if (mode == IslandDisplayMode.NOTIFICATION) View.VISIBLE else View.GONE
        mediaPanel.visibility = if (mode == IslandDisplayMode.MEDIA) View.VISIBLE else View.GONE
        chargingPanel.visibility = if (mode == IslandDisplayMode.CHARGING) View.VISIBLE else View.GONE
        timerPanel.visibility = if (mode == IslandDisplayMode.TIMER) View.VISIBLE else View.GONE
        quickActionsPanel.visibility = if (mode == IslandDisplayMode.QUICK_ACTIONS) View.VISIBLE else View.GONE
        idlePanel.visibility = if (mode == IslandDisplayMode.IDLE) View.VISIBLE else View.GONE
    }

    private fun expandPill() {
        if (overlayRootView == null) return
        isExpanded = true
        showActiveExpandedPanel(currentMode)

        val targetW = computeExpandedWidthPx()
        val targetH = computeExpandedHeightPx(currentMode)
        val targetRadius = dpToPx(28).toFloat()

        springAnimator.animateMorph(
            pillContainer = pillContainer,
            pillBackground = pillBackground,
            compactContent = compactLayout,
            expandedContent = expandedLayout,
            targetWidthPx = targetW,
            targetHeightPx = targetH,
            targetCornerRadiusPx = targetRadius,
            expanding = true,
            onFrameUpdate = { updateWindowPositionSafely() }
        )
    }

    private fun collapsePill() {
        if (overlayRootView == null) return
        isExpanded = false
        isQuickActionsOpen = false
        val settings = preferencesRepository.settings.value
        val targetW = dpToPx(settings.compactWidthDp)
        val targetH = dpToPx(settings.compactHeightDp)
        val targetRadius = targetH / 2f

        springAnimator.animateMorph(
            pillContainer = pillContainer,
            pillBackground = pillBackground,
            compactContent = compactLayout,
            expandedContent = expandedLayout,
            targetWidthPx = targetW,
            targetHeightPx = targetH,
            targetCornerRadiusPx = targetRadius,
            expanding = false,
            onFrameUpdate = { updateWindowPositionSafely() },
            onComplete = {
                val latestSettings = preferencesRepository.settings.value
                val isIdleAndNoTorch = currentMode == IslandDisplayMode.IDLE && !IslandStateBus.isTorchOn.value
                if (latestSettings.autoHideWhenIdle && isIdleAndNoTorch) {
                    overlayRootView?.visibility = View.GONE
                }
            }
        )
    }

    private fun updateExpandedGeometryForCurrentMode() {
        if (!isExpanded || overlayRootView == null) return
        val targetW = computeExpandedWidthPx()
        val targetH = computeExpandedHeightPx(currentMode)
        springAnimator.animateMorph(
            pillContainer = pillContainer,
            pillBackground = pillBackground,
            compactContent = compactLayout,
            expandedContent = expandedLayout,
            targetWidthPx = targetW,
            targetHeightPx = targetH,
            targetCornerRadiusPx = dpToPx(28).toFloat(),
            expanding = true,
            durationMs = 300L,
            onFrameUpdate = { updateWindowPositionSafely() }
        )
    }

    private fun applyGeometryFromSettings(settings: IslandSettings) {
        val params = windowParams ?: return
        val root = overlayRootView ?: return

        params.x = if (isExpanded) 0 else dpToPx(settings.offsetXDp)
        params.y = dpToPx(settings.offsetYDp)

        if (!isExpanded) {
            val compactW = dpToPx(settings.compactWidthDp)
            val compactH = dpToPx(settings.compactHeightDp)
            pillContainer.layoutParams = pillContainer.layoutParams.apply {
                width = compactW
                height = compactH
            }
            pillBackground?.cornerRadius = compactH / 2f
        }

        try {
            windowManager.updateViewLayout(root, params)
        } catch (_: Exception) {
            // Safe guard if detaching.
        }
    }

    private fun updateWindowPositionSafely() {
        val params = windowParams ?: return
        val root = overlayRootView ?: return
        val settings = preferencesRepository.settings.value
        params.x = if (isExpanded) 0 else dpToPx(settings.offsetXDp)
        params.y = dpToPx(settings.offsetYDp)
        try {
            windowManager.updateViewLayout(root, params)
        } catch (_: Exception) {
            // Safe guard if window is detaching.
        }
    }

    private fun computeExpandedWidthPx(): Int {
        val screenWidth = resources.displayMetrics.widthPixels
        val marginPx = dpToPx(24)
        val maxPillWidth = dpToPx(356)
        return (screenWidth - marginPx).coerceIn(dpToPx(280), maxPillWidth)
    }

    private fun computeExpandedHeightPx(mode: IslandDisplayMode): Int {
        return when (mode) {
            IslandDisplayMode.NOTIFICATION -> {
                val hasReplies = IslandStateBus.activeNotification.value?.supportsQuickReply == true
                dpToPx(if (hasReplies) 186 else 148)
            }
            IslandDisplayMode.MEDIA -> dpToPx(150)
            IslandDisplayMode.CHARGING -> dpToPx(104)
            IslandDisplayMode.TIMER -> dpToPx(152)
            IslandDisplayMode.QUICK_ACTIONS -> dpToPx(162)
            IslandDisplayMode.IDLE -> dpToPx(88)
        }
    }

    private fun scheduleNotificationAutoCollapse(notificationKey: String) {
        autoDismissNotificationJob?.cancel()
        autoDismissNotificationJob = serviceScope.launch {
            delay(NOTIFICATION_AUTO_COLLAPSE_MS)
            if (IslandStateBus.activeNotification.value?.key == notificationKey) {
                if (isExpanded && currentMode == IslandDisplayMode.NOTIFICATION) {
                    collapsePill()
                }
                delay(NOTIFICATION_COMPACT_LINGER_MS)
                IslandStateBus.clearNotification(notificationKey)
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

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun pxToDp(px: Int): Int {
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        return (px / density).toInt()
    }

    private data class OverlayRenderSnapshot(
        val settings: IslandSettings,
        val notification: IslandNotification?,
        val media: IslandMediaState?,
        val battery: IslandBatteryState,
        val timer: IslandTimerState,
        val isTorchOn: Boolean,
        val volumePercent: Int
    )

    companion object {
        const val CHANNEL_FGS_ID = "dynamic_island_overlay_fgs"
        const val CHANNEL_DEMO_ID = "dynamic_island_demo_notifications"
        const val ACTION_STOP = "com.example.dynamicisland.ACTION_STOP_OVERLAY"
        private const val FGS_NOTIFICATION_ID = 4101
        private const val LONG_PRESS_MS = 450L
        private const val NOTIFICATION_AUTO_COLLAPSE_MS = 5500L
        private const val NOTIFICATION_COMPACT_LINGER_MS = 3500L
        private const val CHARGING_BANNER_DURATION_MS = 4500L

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
