package com.example.dynamicisland.service

import android.app.Notification
import android.app.Person
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.KeyEvent
import com.example.dynamicisland.data.IslandStateBus
import com.example.dynamicisland.model.IslandCallState
import com.example.dynamicisland.model.IslandDownloadState
import com.example.dynamicisland.model.IslandMediaState
import com.example.dynamicisland.model.IslandNavigationState
import com.example.dynamicisland.model.IslandNotification
import com.example.dynamicisland.model.MediaCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Captures live incoming app notifications (WhatsApp, Telegram, Messages, etc.) and monitors
 * active media sessions via MediaSessionManager + Notification.EXTRA_MEDIA_SESSION so the
 * Dynamic Island overlay can display interactive message replies and reliable Play/Pause/Next/Prev
 * controls across all music and video players.
 */
class IslandNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeMediaController: MediaController? = null
    private var mediaTokenFromNotification: MediaSession.Token? = null
    private var commandObserverJob: Job? = null
    private var dismissObserverJob: Job? = null
    private var mediaVerifyFallbackJob: Job? = null

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            selectAndAttachMediaController(controllers.orEmpty())
        }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishCurrentMediaState()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishCurrentMediaState()
        }

        override fun onSessionDestroyed() {
            detachMediaController()
            refreshActiveMediaSessions()
        }
    }

    override fun onCreate() {
        super.onCreate()
        observeControlCommands()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        IslandStateBus.setNotificationListenerBound(true)
        registerMediaSessionMonitoring()
        observeControlCommands()
    }

    override fun onListenerDisconnected() {
        IslandStateBus.setNotificationListenerBound(false)
        unregisterMediaSessionMonitoring()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        IslandStateBus.setNotificationListenerBound(false)
        mediaVerifyFallbackJob?.cancel()
        commandObserverJob?.cancel()
        dismissObserverJob?.cancel()
        unregisterMediaSessionMonitoring()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotif = sbn ?: return
        val notification = statusBarNotif.notification ?: return
        val extras = notification.extras

        // Capture MediaSession token from media/transport notifications as a reliable backup
        // for players whose sessions lag in MediaSessionManager.getActiveSessions().
        val notifMediaToken = extractMediaSessionToken(extras)
        if (notifMediaToken != null) {
            mediaTokenFromNotification = notifMediaToken
            attachTokenControllerIfNeeded(notifMediaToken)
        }

        // Never mirror our own persistent foreground service notification
        if (statusBarNotif.packageName == packageName &&
            notification.channelId == DynamicIslandOverlayService.CHANNEL_FGS_ID
        ) {
            return
        }

        val replyPair = extractQuickReplyAction(notification)
        val isSystemOrCall = isSystemOrCallNotification(statusBarNotif.packageName, notification)
        val isDemoTestNotification = statusBarNotif.packageName == packageName &&
            notification.channelId == DynamicIslandOverlayService.CHANNEL_DEMO_ID
        if (!isDemoTestNotification) {
            if (notification.category == Notification.CATEGORY_TRANSPORT) return
            if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0 && replyPair == null) {
                return
            }
            val allowOngoingLive = notification.category == Notification.CATEGORY_CALL ||
                notification.category == Notification.CATEGORY_NAVIGATION ||
                notification.category == Notification.CATEGORY_ALARM ||
                notification.fullScreenIntent != null
            if (statusBarNotif.isOngoing && replyPair == null && !allowOngoingLive) return
        }

        val safeExtras = extras ?: return
        val content = extractNotificationContent(safeExtras)
        val appName = resolveAppLabel(statusBarNotif.packageName)
        val iconDrawable = resolveNotificationIcon(statusBarNotif)

        // 1. Live Call Live Activity (CATEGORY_CALL)
        if (notification.category == Notification.CATEGORY_CALL &&
            (content.title.isNotEmpty() || content.body.isNotEmpty())
        ) {
            val (answerAction, declineAction) = extractCallActions(notification)
            val isIncoming = answerAction != null ||
                content.body.contains("masuk", ignoreCase = true) ||
                content.body.contains("incoming", ignoreCase = true) ||
                content.body.contains("calling", ignoreCase = true)
            IslandStateBus.postCall(
                IslandCallState(
                    key = statusBarNotif.key,
                    packageName = statusBarNotif.packageName,
                    appName = appName,
                    callerName = content.title.ifEmpty { appName },
                    callStatus = content.body.ifEmpty { if (isIncoming) "Panggilan Masuk" else "Berlangsung" },
                    isIncoming = isIncoming,
                    answerAction = answerAction,
                    declineAction = declineAction,
                    contentIntent = notification.contentIntent,
                    callerIcon = iconDrawable,
                    startedAtMillis = statusBarNotif.postTime.takeIf { it > 0L }
                        ?: System.currentTimeMillis()
                )
            )
            return
        }

        // 2. Live Maps / Turn-by-Turn Navigation Activity
        val isNavigationNotif = notification.category == Notification.CATEGORY_NAVIGATION ||
            (statusBarNotif.isOngoing && (
                statusBarNotif.packageName == "com.google.android.apps.maps" ||
                    statusBarNotif.packageName == "com.waze"
                ))
        if (isNavigationNotif && (content.title.isNotEmpty() || content.body.isNotEmpty())) {
            val primaryInstruction = content.title.ifEmpty { content.body }
            val secondaryEta = if (content.title.isNotEmpty()) content.body else appName
            IslandStateBus.postNavigation(
                IslandNavigationState(
                    key = statusBarNotif.key,
                    packageName = statusBarNotif.packageName,
                    instruction = primaryInstruction,
                    distanceOrEta = secondaryEta,
                    maneuverHint = detectManeuverHint("$primaryInstruction $secondaryEta"),
                    contentIntent = notification.contentIntent,
                    navIcon = iconDrawable
                )
            )
            return
        }

        // 3. Live Download / Progress Transfer Activity
        val progressMax = safeExtras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progressVal = safeExtras.getInt(Notification.EXTRA_PROGRESS, 0)
        val progressIndeterminate = safeExtras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val hasProgress = notification.category == Notification.CATEGORY_PROGRESS ||
            ((progressMax > 0 || progressIndeterminate) && statusBarNotif.isOngoing &&
                notification.category != Notification.CATEGORY_TRANSPORT)
        if (hasProgress && !isDemoTestNotification) {
            if (progressMax > 0 && progressVal >= progressMax && !statusBarNotif.isOngoing) {
                IslandStateBus.clearDownload(statusBarNotif.key)
            } else {
                IslandStateBus.postDownload(
                    IslandDownloadState(
                        key = statusBarNotif.key,
                        title = content.title.ifEmpty { appName },
                        progress = progressVal.coerceAtLeast(0),
                        max = if (progressMax > 0) progressMax else 100,
                        isIndeterminate = progressIndeterminate,
                        statusText = content.body,
                        contentIntent = notification.contentIntent
                    )
                )
            }
            return
        }

        if (content.title.isEmpty() && content.body.isEmpty()) return

        IslandStateBus.postNotification(
            IslandNotification(
                key = statusBarNotif.key,
                packageName = statusBarNotif.packageName,
                appName = appName,
                title = content.title.ifEmpty { appName },
                text = content.body,
                timestampMillis = statusBarNotif.postTime.takeIf { it > 0L }
                    ?: System.currentTimeMillis(),
                appIcon = iconDrawable,
                contentIntent = notification.contentIntent,
                replyAction = replyPair?.first,
                remoteInput = replyPair?.second,
                isSystemOrLiveActivity = isSystemOrCall
            )
        )
    }

    private fun isSystemOrCallNotification(pkg: String, notification: Notification): Boolean {
        val category = notification.category
        if (category == Notification.CATEGORY_CALL ||
            category == Notification.CATEGORY_ALARM ||
            category == Notification.CATEGORY_SYSTEM ||
            category == Notification.CATEGORY_STATUS ||
            category == Notification.CATEGORY_NAVIGATION ||
            category == Notification.CATEGORY_PROGRESS ||
            category == Notification.CATEGORY_ERROR
        ) {
            return true
        }
        if (notification.fullScreenIntent != null) return true
        val lowerPkg = pkg.lowercase()
        return lowerPkg == "android" ||
            lowerPkg == "com.android.systemui" ||
            lowerPkg == "com.android.phone" ||
            lowerPkg == "com.android.server.telecom" ||
            lowerPkg.contains("dialer") ||
            lowerPkg.contains("incallui") ||
            lowerPkg.contains("telecom") ||
            lowerPkg == "com.xiaomi.bluetooth"
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        IslandStateBus.clearNotification(key)
        IslandStateBus.clearCall(key)
        IslandStateBus.clearNavigation(key)
        IslandStateBus.clearDownload(key)
    }

    private fun extractCallActions(
        notification: Notification
    ): Pair<Notification.Action?, Notification.Action?> {
        val candidates = mutableListOf<Notification.Action>()
        notification.actions?.let { candidates.addAll(it) }
        try {
            candidates.addAll(Notification.WearableExtender(notification).actions)
        } catch (_: Exception) {
            // Safe ignore
        }

        var answer: Notification.Action? = null
        var decline: Notification.Action? = null

        for (action in candidates) {
            val label = action.title?.toString()?.lowercase().orEmpty()
            val semantic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) action.semanticAction else 0
            val isAnswer = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                semantic == Notification.Action.SEMANTIC_ACTION_CALL) ||
                label.contains("answer") || label.contains("accept") ||
                label.contains("angkat") || label.contains("terima") || label.contains("jawab")
            val isDecline = label.contains("decline") || label.contains("reject") ||
                label.contains("dismiss") || label.contains("hang up") ||
                label.contains("end") || label.contains("tolak") ||
                label.contains("tutup") || label.contains("akhiri")

            if (isAnswer && answer == null) {
                answer = action
            } else if (isDecline && decline == null) {
                decline = action
            }
        }
        if (decline == null && candidates.size == 1 && answer == null) {
            decline = candidates.first()
        }
        return Pair(answer, decline)
    }

    private fun detectManeuverHint(text: String): String {
        val lower = text.lowercase()
        return when {
            "putar" in lower || "u-turn" in lower || "balik" in lower -> "UTURN"
            "kiri" in lower || "left" in lower -> "LEFT"
            "kanan" in lower || "right" in lower -> "RIGHT"
            else -> "STRAIGHT"
        }
    }

    private data class ExtractedContent(
        val title: String,
        val body: String
    )

    private fun extractNotificationContent(extras: Bundle): ExtractedContent {
        var title = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
            .orEmpty()
        if (title.isEmpty()) {
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        }

        // Parse MessagingStyle EXTRA_MESSAGES when available (WhatsApp, Telegram, Messenger, etc.)
        val messages = getParcelableBundleArrayCompat(extras, Notification.EXTRA_MESSAGES)
        if (!messages.isNullOrEmpty()) {
            val latestMsg = messages.lastOrNull()
            val msgText = latestMsg?.getCharSequence("text")?.toString()?.trim().orEmpty()
            val senderName = extractMessageSenderName(latestMsg)
            if (msgText.isNotEmpty()) {
                val resolvedTitle = when {
                    title.isNotEmpty() && senderName.isNotEmpty() &&
                        !title.contains(senderName, ignoreCase = true) -> "$title ($senderName)"
                    title.isNotEmpty() -> title
                    senderName.isNotEmpty() -> senderName
                    else -> ""
                }
                return ExtractedContent(title = resolvedTitle, body = msgText)
            }
        }

        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val body = bigText.ifEmpty { text }.ifEmpty { subText }
        return ExtractedContent(title = title, body = body)
    }

    private fun extractMessageSenderName(messageBundle: Bundle?): String {
        if (messageBundle == null) return ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val person = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                messageBundle.getParcelable("sender_person", Person::class.java)
            } else {
                @Suppress("DEPRECATION")
                messageBundle.getParcelable("sender_person") as? Person
            }
            val personName = person?.name?.toString()?.trim().orEmpty()
            if (personName.isNotEmpty()) return personName
        }
        return messageBundle.getCharSequence("sender")?.toString()?.trim().orEmpty()
    }

    /**
     * Scans standard Notification.actions and Notification.WearableExtender actions so inline
     * direct reply works across WhatsApp, WhatsApp Business, Telegram, Messenger, Instagram,
     * Signal, Discord, Line, and SMS/RCS apps.
     */
    private fun extractQuickReplyAction(
        notification: Notification
    ): Pair<Notification.Action, RemoteInput>? {
        val candidates = mutableListOf<Notification.Action>()
        notification.actions?.let { candidates.addAll(it) }

        try {
            val wearableActions = Notification.WearableExtender(notification).actions
            if (wearableActions.isNotEmpty()) {
                candidates.addAll(wearableActions)
            }
        } catch (_: Exception) {
            // Some OEM notifications may not include readable WearableExtender bundles.
        }

        var fallbackPair: Pair<Notification.Action, RemoteInput>? = null
        var freeFormPair: Pair<Notification.Action, RemoteInput>? = null

        for (action in candidates) {
            if (action.actionIntent == null) continue
            val remoteInputs = action.remoteInputs ?: continue
            if (remoteInputs.isEmpty()) continue

            val freeFormInput = remoteInputs.firstOrNull { it.allowFreeFormInput }
            val chosenInput = freeFormInput ?: remoteInputs.firstOrNull() ?: continue
            val pair = Pair(action, chosenInput)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                action.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY &&
                chosenInput.allowFreeFormInput
            ) {
                return pair
            }
            if (freeFormInput != null && freeFormPair == null) {
                freeFormPair = pair
            }
            if (fallbackPair == null) {
                fallbackPair = pair
            }
        }
        return freeFormPair ?: fallbackPair
    }

    private fun extractMediaSessionToken(extras: Bundle?): MediaSession.Token? {
        extras ?: return null
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable(Notification.EXTRA_MEDIA_SESSION) as? MediaSession.Token
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getParcelableBundleArrayCompat(extras: Bundle, key: String): Array<Bundle>? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelableArray(key, Bundle::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelableArray(key)?.mapNotNull { it as? Bundle }?.toTypedArray()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun attachTokenControllerIfNeeded(token: MediaSession.Token) {
        val current = activeMediaController
        val currentState = current?.playbackState?.state ?: PlaybackState.STATE_NONE
        if (current != null &&
            (currentState == PlaybackState.STATE_PLAYING || currentState == PlaybackState.STATE_BUFFERING) &&
            current.sessionToken == token
        ) {
            return
        }
        try {
            val tokenController = MediaController(this, token)
            if (activeMediaController?.sessionToken != token) {
                detachMediaController()
                activeMediaController = tokenController
                tokenController.registerCallback(mediaCallback)
            }
            publishCurrentMediaState()
        } catch (_: Exception) {
            // Session token may have already been released.
        }
    }

    private fun registerMediaSessionMonitoring() {
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                ?: return
            mediaSessionManager = manager
            val component = ComponentName(this, IslandNotificationListenerService::class.java)
            try {
                manager.removeOnActiveSessionsChangedListener(sessionsChangedListener)
            } catch (_: Exception) {
                // Ignore if not previously registered.
            }
            manager.addOnActiveSessionsChangedListener(sessionsChangedListener, component)
            refreshActiveMediaSessions()
        } catch (_: SecurityException) {
            IslandStateBus.updateMedia(null)
        }
    }

    private fun unregisterMediaSessionMonitoring() {
        try {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        } catch (_: Exception) {
            // Ignore cleanup exception when service is torn down.
        }
        detachMediaController()
        IslandStateBus.updateMedia(null)
    }

    private fun refreshActiveMediaSessions(): List<MediaController> {
        return try {
            val manager = mediaSessionManager
                ?: (getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager)
                    ?.also { mediaSessionManager = it }
                ?: return emptyList()
            val component = ComponentName(this, IslandNotificationListenerService::class.java)
            val controllers = manager.getActiveSessions(component).orEmpty()
            selectAndAttachMediaController(controllers)
            controllers
        } catch (_: SecurityException) {
            detachMediaController()
            IslandStateBus.updateMedia(null)
            emptyList()
        }
    }

    private fun selectAndAttachMediaController(controllers: List<MediaController>) {
        if (controllers.isEmpty()) {
            val backupToken = mediaTokenFromNotification
            if (backupToken != null) {
                try {
                    val backupController = MediaController(this, backupToken)
                    val state = backupController.playbackState?.state ?: PlaybackState.STATE_NONE
                    if (state != PlaybackState.STATE_NONE && state != PlaybackState.STATE_STOPPED) {
                        if (activeMediaController?.sessionToken != backupToken) {
                            detachMediaController()
                            activeMediaController = backupController
                            backupController.registerCallback(mediaCallback)
                        }
                        publishCurrentMediaState()
                        return
                    }
                } catch (_: Exception) {
                    mediaTokenFromNotification = null
                }
            }
            detachMediaController()
            IslandStateBus.updateMedia(null)
            return
        }

        val currentPkg = activeMediaController?.packageName ?: IslandStateBus.activeMedia.value?.packageName
        val preferred = controllers.firstOrNull { controller ->
            val state = controller.playbackState?.state
            state == PlaybackState.STATE_PLAYING ||
                state == PlaybackState.STATE_BUFFERING ||
                state == PlaybackState.STATE_CONNECTING
        } ?: controllers.firstOrNull { controller ->
            currentPkg != null && controller.packageName == currentPkg &&
                (controller.metadata != null || controller.playbackState != null)
        } ?: controllers.firstOrNull { controller ->
            controller.metadata != null
        } ?: controllers.first()

        if (activeMediaController?.sessionToken != preferred.sessionToken) {
            detachMediaController()
            activeMediaController = preferred
            preferred.registerCallback(mediaCallback)
        }
        publishCurrentMediaState()
    }

    private fun detachMediaController() {
        activeMediaController?.let { controller ->
            try {
                controller.unregisterCallback(mediaCallback)
            } catch (_: Exception) {
                // Ignore if already unregistered.
            }
        }
        activeMediaController = null
    }

    private fun publishCurrentMediaState() {
        val controller = activeMediaController
        if (controller == null) {
            IslandStateBus.updateMedia(null)
            return
        }

        val playbackState = controller.playbackState?.state ?: PlaybackState.STATE_NONE
        if (playbackState == PlaybackState.STATE_STOPPED || playbackState == PlaybackState.STATE_NONE) {
            val metadata = controller.metadata
            if (metadata == null) {
                IslandStateBus.updateMedia(null)
                return
            }
        }

        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: resolveAppLabel(controller.packageName)
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: resolveAppLabel(controller.packageName)
        val albumName = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?.trim()
            .orEmpty()
        val albumArt: Bitmap? = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        val playback = controller.playbackState
        val durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val rawPositionMs = playback?.position?.coerceAtLeast(0L) ?: 0L
        val positionMs = if (durationMs > 0L) rawPositionMs.coerceAtMost(durationMs) else rawPositionMs
        val playbackSpeed = playback?.playbackSpeed?.takeIf { it > 0.1f } ?: 1f
        val isPlaying = playbackState == PlaybackState.STATE_PLAYING ||
            playbackState == PlaybackState.STATE_BUFFERING ||
            playbackState == PlaybackState.STATE_CONNECTING

        IslandStateBus.updateMedia(
            IslandMediaState(
                packageName = controller.packageName,
                appName = resolveAppLabel(controller.packageName),
                title = title,
                artist = artist,
                isPlaying = isPlaying,
                albumArt = albumArt,
                appIcon = resolveAppIcon(controller.packageName),
                sessionActivity = controller.sessionActivity,
                durationMs = durationMs,
                positionMs = positionMs,
                accentColor = extractDominantAccentColor(albumArt),
                albumName = albumName,
                playbackSpeed = playbackSpeed
            )
        )
    }

    private fun extractDominantAccentColor(bitmap: Bitmap?): Int {
        val fallback = Color.parseColor("#FF38BDF8")
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return fallback
        return try {
            val stepX = (bitmap.width / 10).coerceAtLeast(1)
            val stepY = (bitmap.height / 10).coerceAtLeast(1)
            val hsv = FloatArray(3)
            var bestScore = -1f
            var bestColor = fallback
            var y = stepY / 2
            while (y < bitmap.height) {
                var x = stepX / 2
                while (x < bitmap.width) {
                    val px = bitmap.getPixel(x, y)
                    if (Color.alpha(px) > 128) {
                        Color.colorToHSV(px, hsv)
                        val sat = hsv[1]
                        val brightness = hsv[2]
                        if (brightness in 0.25f..0.96f) {
                            val score = sat * 2.2f + brightness * 0.6f
                            if (score > bestScore) {
                                bestScore = score
                                bestColor = Color.rgb(Color.red(px), Color.green(px), Color.blue(px))
                            }
                        }
                    }
                    x += stepX
                }
                y += stepY
            }
            bestColor
        } catch (_: Exception) {
            fallback
        }
    }

    private fun observeControlCommands() {
        commandObserverJob?.cancel()
        commandObserverJob = serviceScope.launch {
            IslandStateBus.mediaCommands.collect { command ->
                handleMediaCommand(command)
            }
        }

        dismissObserverJob?.cancel()
        dismissObserverJob = serviceScope.launch {
            IslandStateBus.dismissNotificationRequests.collect { key ->
                try {
                    cancelNotification(key)
                } catch (_: Exception) {
                    // Notification may have already been dismissed by the user.
                }
            }
        }
    }

    private fun handleMediaCommand(command: MediaCommand) {
        val liveSessions = refreshActiveMediaSessions()
        val controller = resolveCommandController(liveSessions)

        if (controller == null) {
            val fallbackKeyCode = when (command) {
                MediaCommand.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                MediaCommand.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
                MediaCommand.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                is MediaCommand.SEEK_TO -> null
            }
            if (fallbackKeyCode != null) {
                dispatchMediaKeyViaAudioManager(fallbackKeyCode)
            }
            return
        }

        val prePlaybackState = controller.playbackState
        val preStateCode = prePlaybackState?.state ?: PlaybackState.STATE_NONE
        val preActions = prePlaybackState?.actions ?: 0L
        val prePosition = prePlaybackState?.position ?: -1L
        val preTitle = controller.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val wasPlaying = preStateCode == PlaybackState.STATE_PLAYING ||
            preStateCode == PlaybackState.STATE_BUFFERING ||
            preStateCode == PlaybackState.STATE_CONNECTING

        // Tier 1: Direct TransportControls (respecting PlaybackState actions bitmask)
        val controls = controller.transportControls
        when (command) {
            MediaCommand.PLAY_PAUSE -> {
                if (wasPlaying) {
                    when {
                        (preActions and PlaybackState.ACTION_PAUSE) != 0L -> controls.pause()
                        (preActions and PlaybackState.ACTION_PLAY_PAUSE) != 0L ->
                            dispatchMediaKeyToController(controller, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                        (preActions and PlaybackState.ACTION_STOP) != 0L -> controls.stop()
                        else -> controls.pause()
                    }
                } else {
                    when {
                        (preActions and PlaybackState.ACTION_PLAY) != 0L -> controls.play()
                        (preActions and PlaybackState.ACTION_PLAY_PAUSE) != 0L ->
                            dispatchMediaKeyToController(controller, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                        else -> controls.play()
                    }
                }
            }

            MediaCommand.NEXT -> {
                if (preActions == 0L || (preActions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L) {
                    controls.skipToNext()
                } else {
                    dispatchMediaKeyToController(controller, KeyEvent.KEYCODE_MEDIA_NEXT)
                }
            }

            MediaCommand.PREVIOUS -> {
                if (preActions == 0L || (preActions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L) {
                    controls.skipToPrevious()
                } else {
                    dispatchMediaKeyToController(controller, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                }
            }

            is MediaCommand.SEEK_TO -> {
                controls.seekTo(command.positionMs.coerceAtLeast(0L))
                publishCurrentMediaState()
                return
            }
        }

        // Tier 2 & 3: Verification + hardware KeyEvent fallback for players/OEM ROMs
        // that ignore TransportControls calls from background overlays.
        mediaVerifyFallbackJob?.cancel()
        mediaVerifyFallbackJob = serviceScope.launch {
            delay(200L)
            val currentState = controller.playbackState
            val currentStateCode = currentState?.state ?: PlaybackState.STATE_NONE
            val isNowPlaying = currentStateCode == PlaybackState.STATE_PLAYING ||
                currentStateCode == PlaybackState.STATE_BUFFERING ||
                currentStateCode == PlaybackState.STATE_CONNECTING

            when (command) {
                MediaCommand.PLAY_PAUSE -> {
                    if (isNowPlaying == wasPlaying) {
                        val idempotentKey = if (wasPlaying) {
                            KeyEvent.KEYCODE_MEDIA_PAUSE
                        } else {
                            KeyEvent.KEYCODE_MEDIA_PLAY
                        }
                        val handledBySession = dispatchMediaKeyToController(controller, idempotentKey)
                        if (!handledBySession) {
                            dispatchMediaKeyViaAudioManager(idempotentKey)
                        } else {
                            dispatchMediaKeyViaAudioManager(idempotentKey)
                        }
                        delay(160L)
                        val afterKeyState = controller.playbackState?.state ?: PlaybackState.STATE_NONE
                        val stillUnchanged = (afterKeyState == PlaybackState.STATE_PLAYING ||
                            afterKeyState == PlaybackState.STATE_BUFFERING ||
                            afterKeyState == PlaybackState.STATE_CONNECTING) == wasPlaying
                        if (stillUnchanged) {
                            dispatchMediaKeyToController(controller, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                            dispatchMediaKeyViaAudioManager(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                        }
                    }
                }

                MediaCommand.NEXT -> {
                    val currentTitle = controller.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                    val currentPosition = currentState?.position ?: -1L
                    if (currentTitle == preTitle && currentStateCode == preStateCode && currentPosition == prePosition) {
                        dispatchMediaKeyToController(controller, KeyEvent.KEYCODE_MEDIA_NEXT)
                        dispatchMediaKeyViaAudioManager(KeyEvent.KEYCODE_MEDIA_NEXT)
                    }
                }

                MediaCommand.PREVIOUS -> {
                    val currentTitle = controller.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                    val currentPosition = currentState?.position ?: -1L
                    if (currentTitle == preTitle && currentStateCode == preStateCode && currentPosition == prePosition) {
                        dispatchMediaKeyToController(controller, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                        dispatchMediaKeyViaAudioManager(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                    }
                }

                is MediaCommand.SEEK_TO -> Unit
            }
            publishCurrentMediaState()
        }
    }

    private fun resolveCommandController(liveSessions: List<MediaController>): MediaController? {
        val current = activeMediaController
        if (current != null && (liveSessions.isEmpty() || liveSessions.any { it.sessionToken == current.sessionToken })) {
            return current
        }
        val activeFromList = liveSessions.firstOrNull { session ->
            val st = session.playbackState?.state
            st == PlaybackState.STATE_PLAYING ||
                st == PlaybackState.STATE_BUFFERING ||
                st == PlaybackState.STATE_CONNECTING
        } ?: liveSessions.firstOrNull()
        if (activeFromList != null) {
            return activeFromList
        }
        val token = mediaTokenFromNotification
        if (token != null) {
            return try {
                MediaController(this, token)
            } catch (_: Exception) {
                null
            }
        }
        return current
    }

    private fun dispatchMediaKeyToController(controller: MediaController, keyCode: Int): Boolean {
        val eventTime = SystemClock.uptimeMillis()
        val downEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
        val upEvent = KeyEvent(eventTime, eventTime + 20L, KeyEvent.ACTION_UP, keyCode, 0)
        return try {
            val downHandled = controller.dispatchMediaButtonEvent(downEvent)
            val upHandled = controller.dispatchMediaButtonEvent(upEvent)
            downHandled || upHandled
        } catch (_: Exception) {
            false
        }
    }

    private fun dispatchMediaKeyViaAudioManager(keyCode: Int) {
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
            // Safe fallback on restricted audio configurations.
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        return try {
            val appInfo = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    private fun resolveAppIcon(pkg: String): Drawable? {
        return try {
            packageManager.getApplicationIcon(pkg)
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveNotificationIcon(sbn: StatusBarNotification): Drawable? {
        return try {
            sbn.notification.getLargeIcon()?.loadDrawable(this)
                ?: resolveAppIcon(sbn.packageName)
                ?: sbn.notification.smallIcon?.loadDrawable(this)
        } catch (_: Exception) {
            resolveAppIcon(sbn.packageName)
        }
    }
}
