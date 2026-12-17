package com.example.dynamicisland.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.example.dynamicisland.ai.RobotCompanionCoordinator
import com.example.dynamicisland.data.IslandPreferencesRepository
import com.example.dynamicisland.data.IslandStateBus
import com.example.dynamicisland.model.BatteryAlertKind
import com.example.dynamicisland.util.HapticFeedbackEngine
import com.example.dynamicisland.util.HapticPulse

/**
 * Listens for charger connection/disconnection and live battery percentage broadcasts
 * to trigger Robit Island charging animations and automated Low / Full (100%) battery alerts
 * with per-cycle deduplication.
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
                lowBatteryAlertedInCycle = false
                if (level < 100) {
                    fullBatteryAlertedInCycle = false
                }
                IslandStateBus.updateBattery(
                    level = level,
                    isCharging = true,
                    chargeSource = source,
                    triggerBanner = true
                )
                HapticFeedbackEngine.performSystemPulse(context, HapticPulse.EXPAND)
            }

            Intent.ACTION_POWER_DISCONNECTED -> {
                val batteryIntent = context.registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                )
                val level = extractBatteryLevel(batteryIntent)
                if (level < 98) {
                    fullBatteryAlertedInCycle = false
                }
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
                val settings = IslandPreferencesRepository.getInstance(context).settings.value

                if (isCharging) {
                    if (level >= settings.lowBatteryThresholdPercent + 5) {
                        lowBatteryAlertedInCycle = false
                    }
                    if (settings.batteryAlertsEnabled &&
                        settings.fullBatteryAlertEnabled &&
                        level >= 100 &&
                        !fullBatteryAlertedInCycle
                    ) {
                        fullBatteryAlertedInCycle = true
                        IslandStateBus.updateBattery(
                            level = 100,
                            isCharging = true,
                            chargeSource = source,
                            triggerBanner = true,
                            alertKind = BatteryAlertKind.FULL,
                            alertMessage = "Siap dicabut agar sel baterai awet",
                            triggerThresholdAlert = true
                        )
                        RobotCompanionCoordinator.notifyBatteryThresholdAlert(isLow = false, levelPercent = 100)
                        HapticFeedbackEngine.performSystemPulse(context, HapticPulse.SUCCESS)
                        return
                    }
                } else {
                    if (level < 96) {
                        fullBatteryAlertedInCycle = false
                    }
                    if (settings.batteryAlertsEnabled &&
                        level in 1..settings.lowBatteryThresholdPercent &&
                        !lowBatteryAlertedInCycle
                    ) {
                        lowBatteryAlertedInCycle = true
                        IslandStateBus.updateBattery(
                            level = level,
                            isCharging = false,
                            chargeSource = "Baterai Tinggal $level%",
                            triggerBanner = true,
                            alertKind = BatteryAlertKind.LOW,
                            alertMessage = "Segera isi daya agar aktivitas lancar",
                            triggerThresholdAlert = true
                        )
                        RobotCompanionCoordinator.notifyBatteryThresholdAlert(isLow = true, levelPercent = level)
                        HapticFeedbackEngine.performSystemPulse(context, HapticPulse.ALERT)
                        return
                    }
                }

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
        @Volatile
        private var lowBatteryAlertedInCycle = false

        @Volatile
        private var fullBatteryAlertedInCycle = false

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
