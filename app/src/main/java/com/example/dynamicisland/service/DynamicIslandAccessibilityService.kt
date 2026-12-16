package com.example.dynamicisland.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.example.dynamicisland.data.IslandStateBus

/**
 * Optional AccessibilityService used strictly to obtain the TYPE_ACCESSIBILITY_OVERLAY
 * WindowManager layer so the Dynamic Island capsule can render ABOVE the system status bar
 * (clock, network speed, battery icons) and receive touches cleanly in the notch/punch-hole zone
 * on Android 12-15 and HyperOS.
 *
 * canRetrieveWindowContent is explicitly false; no screen content or events are inspected.
 */
class DynamicIslandAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        IslandStateBus.setAccessibilityServiceConnected(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Re-check fullscreen visibility when foreground window changes (privacy-safe: no content read).
        val pkg = event?.packageName?.toString()
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            !pkg.isNullOrBlank() &&
            pkg != packageName &&
            pkg != "com.android.systemui"
        ) {
            onWindowStateChangedCallback?.invoke()
        }
    }

    override fun onInterrupt() {
        // Intentionally no-op.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (activeInstance === this) {
            activeInstance = null
        }
        IslandStateBus.setAccessibilityServiceConnected(false)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        IslandStateBus.setAccessibilityServiceConnected(false)
        super.onDestroy()
    }

    fun getOverlayWindowManager(): WindowManager {
        return getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    companion object {
        @Volatile
        var activeInstance: DynamicIslandAccessibilityService? = null
            private set

        @Volatile
        var onWindowStateChangedCallback: (() -> Unit)? = null
    }
}
