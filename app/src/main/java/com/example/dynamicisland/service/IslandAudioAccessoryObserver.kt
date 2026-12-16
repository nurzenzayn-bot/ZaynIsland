package com.example.dynamicisland.service

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.example.dynamicisland.data.IslandStateBus

/**
 * Observes external audio output connections (AirPods, Bluetooth TWS earbuds, headphones,
 * and USB/wired headsets) using AudioManager.AudioDeviceCallback without requiring runtime
 * BLUETOOTH_CONNECT permissions.
 */
class IslandAudioAccessoryObserver(private val context: Context) {

    private var audioManager: AudioManager? = null
    private var isRegistered = false
    private var registeredElapsedMs = 0L
    private var lastAnnouncedKey = ""
    private var lastAnnouncedElapsedMs = 0L

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            val now = SystemClock.elapsedRealtime()
            // Ignore initial already-connected device enumeration immediately after registration
            if (now - registeredElapsedMs < INITIAL_PRIME_WINDOW_MS) return

            val accessory = addedDevices
                ?.firstOrNull { it.isSink && isExternalAudioAccessory(it.type) }
                ?: return

            val isBluetooth = isBluetoothAccessory(accessory.type)
            val rawName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                accessory.productName?.toString()?.trim().orEmpty()
            } else {
                ""
            }
            val displayName = rawName.ifBlank {
                if (isBluetooth) "AirPods / TWS" else "Headset Audio"
            }
            val typeLabel = if (isBluetooth) {
                "Bluetooth Audio Terhubung"
            } else {
                "Headset Terhubung"
            }

            val dedupeKey = "${accessory.type}:$displayName"
            if (dedupeKey == lastAnnouncedKey && now - lastAnnouncedElapsedMs < DUPLICATE_DEBOUNCE_MS) {
                return
            }
            lastAnnouncedKey = dedupeKey
            lastAnnouncedElapsedMs = now

            IslandStateBus.postAccessoryConnected(
                deviceName = displayName,
                deviceTypeLabel = typeLabel
            )
        }
    }

    fun register() {
        if (isRegistered) return
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        audioManager = manager
        registeredElapsedMs = SystemClock.elapsedRealtime()
        manager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        isRegistered = true
    }

    fun unregister() {
        if (!isRegistered) return
        try {
            audioManager?.unregisterAudioDeviceCallback(deviceCallback)
        } catch (_: Exception) {
            // Safe guard if service tears down after AudioManager detach.
        }
        isRegistered = false
    }

    private fun isExternalAudioAccessory(type: Int): Boolean {
        if (isBluetoothAccessory(type)) return true
        if (type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            type == AudioDeviceInfo.TYPE_USB_HEADSET
        ) {
            return true
        }
        return false
    }

    private fun isBluetoothAccessory(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                type == AudioDeviceInfo.TYPE_BLE_SPEAKER
            ) {
                return true
            }
        }
        return false
    }

    companion object {
        private const val INITIAL_PRIME_WINDOW_MS = 1600L
        private const val DUPLICATE_DEBOUNCE_MS = 3500L
    }
}
