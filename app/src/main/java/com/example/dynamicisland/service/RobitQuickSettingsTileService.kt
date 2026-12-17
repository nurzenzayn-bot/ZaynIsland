package com.example.dynamicisland.service

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity
import com.example.R
import com.example.dynamicisland.data.IslandPreferencesRepository
import com.example.dynamicisland.data.IslandStateBus
import com.example.dynamicisland.util.HapticFeedbackEngine
import com.example.dynamicisland.util.HapticPulse
import com.example.dynamicisland.util.PermissionHelper

/**
 * Android Quick Settings Tile allowing users to toggle the Robit Island floating capsule
 * in one tap from the system notification shade.
 */
class RobitQuickSettingsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
    }

    override fun onClick() {
        super.onClick()
        val repo = IslandPreferencesRepository.getInstance(this)
        val currentlyActive = IslandStateBus.isOverlayRunning.value || repo.settings.value.isOverlayEnabled

        if (currentlyActive) {
            HapticFeedbackEngine.performSystemPulse(this, HapticPulse.TICK)
            repo.updateSettings { it.copy(isOverlayEnabled = false) }
            DynamicIslandOverlayService.stop(this)
            syncTileUi(forcedState = false)
            return
        }

        val canRender = PermissionHelper.hasOverlayPermission(this) ||
            PermissionHelper.hasAccessibilityOverlayPermission(this)
        if (!canRender) {
            HapticFeedbackEngine.performSystemPulse(this, HapticPulse.ALERT)
            openMainAppForPermission()
            syncTileUi(forcedState = false)
            return
        }

        HapticFeedbackEngine.performSystemPulse(this, HapticPulse.EXPAND)
        repo.updateSettings { it.copy(isOverlayEnabled = true) }
        DynamicIslandOverlayService.start(this)
        syncTileUi(forcedState = true)
    }

    private fun openMainAppForPermission() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                709,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun syncTileUi(forcedState: Boolean? = null) {
        val tile = qsTile ?: return
        val repo = IslandPreferencesRepository.getInstance(this)
        val isActive = forcedState ?: (IslandStateBus.isOverlayRunning.value || repo.settings.value.isOverlayEnabled)

        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.qs_tile_label)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_island_status)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(
                if (isActive) R.string.qs_tile_active else R.string.qs_tile_inactive
            )
        }
        tile.updateTile()
    }

    companion object {
        fun requestRefresh(context: Context) {
            try {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, RobitQuickSettingsTileService::class.java)
                )
            } catch (_: Exception) {
                // Safe no-op if tile has not yet been pinned by user.
            }
        }
    }
}
