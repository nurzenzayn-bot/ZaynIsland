package com.example.dynamicisland.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.example.dynamicisland.data.IslandStateBus

/**
 * Listens for charger connection/disconnection and live battery percentage broadcasts
 * to trigger the Dynamic Island charging animation and battery status display.
 */
class PowerStatusReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> {
                val batteryIntent = context.registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                )
                val level = extractBatteryLevel(batteryIntent)
                val source = extractChargeSource(batteryIntent)
                IslandStateBus.updateBattery(
                    level = level,
                    isCharging = true,
                    chargeSource = source,
                    triggerBanner = true
                )
            }

            Intent.ACTION_POWER_DISCONNECTED -> {
                val batteryIntent = context.registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                )
                val level = extractBatteryLevel(batteryIntent)
                IslandStateBus.updateBattery(
                    level = level,
                    isCharging = false,
                    chargeSource = "Daya Terputus",
                    triggerBanner = false
                )
                IslandStateBus.clearChargingBanner()
            }

            Intent.ACTION_BATTERY_CHANGED -> {
                val level = extractBatteryLevel(intent)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                val source = if (isCharging) extractChargeSource(intent) else "Baterai"
                IslandStateBus.updateBattery(
                    level = level,
                    isCharging = isCharging,
                    chargeSource = source,
                    triggerBanner = false
                )
            }
        }
    }

    companion object {
        fun extractBatteryLevel(intent: Intent?): Int {
            if (intent == null) return 100
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level < 0 || scale <= 0) return 100
            return ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100)
        }

        fun extractChargeSource(intent: Intent?): String {
            if (intent == null) return "Mengisi Daya"
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            if (status == BatteryManager.BATTERY_STATUS_FULL) {
                return "Baterai Penuh"
            }
            return when (intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
                BatteryManager.BATTERY_PLUGGED_AC -> "Pengisian Cepat (AC)"
                BatteryManager.BATTERY_PLUGGED_USB -> "Pengisian USB"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Pengisian Nirkabel"
                else -> "Mengisi Daya"
            }
        }
    }
}
