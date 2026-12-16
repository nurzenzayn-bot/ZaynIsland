package com.example.dynamicisland.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.dynamicisland.data.IslandStateBus
import com.example.dynamicisland.model.IslandMediaState
import com.example.dynamicisland.model.IslandNotification
import com.example.dynamicisland.model.MediaCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Captures live incoming app notifications (WhatsApp, Telegram, Messages, etc.) and monitors
 * active media sessions via MediaSessionManager so the Dynamic Island overlay can display
 * interactive message cards and Play/Pause/Next/Prev media controls.
 */
class IslandNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeMediaController: MediaController? = null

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
        unregisterMediaSessionMonitoring()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotif = sbn ?: return
        val notification = statusBarNotif.notification ?: return

        // Never mirror our own persistent foreground service notification
        if (statusBarNotif.packageName == packageName &&
            notification.channelId == DynamicIslandOverlayService.CHANNEL_FGS_ID
        ) {
            return
        }

        // Ignore silent group summary shells and ongoing system status notifications
        val isDemoTestNotification = statusBarNotif.packageName == packageName &&
            notification.channelId == DynamicIslandOverlayService.CHANNEL_DEMO_ID
        if (!isDemoTestNotification) {
            if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
            if (statusBarNotif.isOngoing) return
            if (notification.category == Notification.CATEGORY_TRANSPORT) return
        }

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val bodyText = bigText.ifEmpty {
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        }

        if (title.isEmpty() && bodyText.isEmpty()) return

        val appName = resolveAppLabel(statusBarNotif.packageName)
        val iconDrawable = resolveNotificationIcon(statusBarNotif)
        val replyPair = extractQuickReplyAction(notification)

        IslandStateBus.postNotification(
            IslandNotification(
                key = statusBarNotif.key,
                packageName = statusBarNotif.packageName,
                appName = appName,
                title = title.ifEmpty { appName },
                text = bodyText,
                timestampMillis = statusBarNotif.postTime.takeIf { it > 0L }
                    ?: System.currentTimeMillis(),
                appIcon = iconDrawable,
                contentIntent = notification.contentIntent,
                replyAction = replyPair?.first,
                remoteInput = replyPair?.second
            )
        )
    }

    private fun extractQuickReplyAction(
        notification: Notification
    ): Pair<Notification.Action, android.app.RemoteInput>? {
        val actions = notification.actions ?: return null
        for (action in actions) {
            val remoteInputs = action.remoteInputs ?: continue
            val input = remoteInputs.firstOrNull { it.allowFreeFormInput } ?: remoteInputs.firstOrNull()
            if (input != null && action.actionIntent != null) {
                return Pair(action, input)
            }
        }
        return null
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        IslandStateBus.clearNotification(key)
    }

    private fun registerMediaSessionMonitoring() {
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                ?: return
            mediaSessionManager = manager
            val component = ComponentName(this, IslandNotificationListenerService::class.java)
            manager.addOnActiveSessionsChangedListener(sessionsChangedListener, component)
            refreshActiveMediaSessions()
        } catch (_: SecurityException) {
            // Permission may have been revoked asynchronously by the user.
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

    private fun refreshActiveMediaSessions() {
        try {
            val component = ComponentName(this, IslandNotificationListenerService::class.java)
            val controllers = mediaSessionManager?.getActiveSessions(component).orEmpty()
            selectAndAttachMediaController(controllers)
        } catch (_: SecurityException) {
            detachMediaController()
            IslandStateBus.updateMedia(null)
        }
    }

    private fun selectAndAttachMediaController(controllers: List<MediaController>) {
        if (controllers.isEmpty()) {
            detachMediaController()
            IslandStateBus.updateMedia(null)
            return
        }

        val preferred = controllers.firstOrNull { controller ->
            val state = controller.playbackState?.state
            state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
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
        val albumArt: Bitmap? = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        val isPlaying = playbackState == PlaybackState.STATE_PLAYING ||
            playbackState == PlaybackState.STATE_BUFFERING

        IslandStateBus.updateMedia(
            IslandMediaState(
                packageName = controller.packageName,
                appName = resolveAppLabel(controller.packageName),
                title = title,
                artist = artist,
                isPlaying = isPlaying,
                albumArt = albumArt,
                appIcon = resolveAppIcon(controller.packageName),
                sessionActivity = controller.sessionActivity
            )
        )
    }

    private fun observeControlCommands() {
        serviceScope.launch {
            IslandStateBus.mediaCommands.collectLatest { command ->
                val controller = activeMediaController ?: return@collectLatest
                val controls = controller.transportControls
                when (command) {
                    MediaCommand.PLAY_PAUSE -> {
                        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
                        if (isPlaying) controls.pause() else controls.play()
                    }
                    MediaCommand.NEXT -> controls.skipToNext()
                    MediaCommand.PREVIOUS -> controls.skipToPrevious()
                }
            }
        }

        serviceScope.launch {
            IslandStateBus.dismissNotificationRequests.collectLatest { key ->
                try {
                    cancelNotification(key)
                } catch (_: Exception) {
                    // Notification may have already been dismissed by the user.
                }
            }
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
