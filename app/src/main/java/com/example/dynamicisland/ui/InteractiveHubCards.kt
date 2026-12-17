package com.example.dynamicisland.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.dynamicisland.model.IslandSettings
import com.example.dynamicisland.model.IslandTimerState
import com.example.dynamicisland.model.PomodoroPhase
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveActivityHubCard(
    isOverlayRunning: Boolean,
    timerState: IslandTimerState,
    isTorchOn: Boolean,
    onStartTimer: (Int, String) -> Unit,
    onStartPomodoro: (Int, Int) -> Unit,
    onNextPomodoroPhase: () -> Unit,
    onToggleTimerPause: () -> Unit,
    onAddTimerMinute: () -> Unit,
    onStopTimer: () -> Unit,
    onToggleTorch: () -> Unit,
    onOpenQuickActions: () -> Unit
) {
    val isBreakPhase = timerState.pomodoroPhase == PomodoroPhase.SHORT_BREAK ||
        timerState.pomodoroPhase == PomodoroPhase.LONG_BREAK
    val activeAccent = when {
        timerState.isFinished -> CoralAlert
        isBreakPhase -> EmeraldGlow
        else -> ElectricCyan
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(1.dp, ObsidianOutline)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.section_live_hub),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = stringResource(R.string.live_hub_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Active Live Timer / Pomodoro telemetry banner when running
            if (timerState.isActive) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = activeAccent.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = timerState.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (timerState.isPomodoro) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = activeAccent.copy(alpha = 0.2f),
                                            border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.55f))
                                        ) {
                                            Text(
                                                text = timerState.phaseLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = activeAccent,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = when {
                                        timerState.isFinished -> stringResource(R.string.island_timer_finished)
                                        timerState.isRunning -> "Aktif di Robit Island"
                                        else -> "Dijeda"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (timerState.isFinished) CoralAlert else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = timerState.formattedRemaining,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = activeAccent
                            )
                        }

                        LinearProgressIndicator(
                            progress = { timerState.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = activeAccent,
                            trackColor = ObsidianSurfaceVariant
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onAddTimerMinute,
                                modifier = Modifier.testTag("btn_hub_timer_plus_one"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                border = BorderStroke(1.dp, ObsidianOutline)
                            ) {
                                Text(text = stringResource(R.string.island_timer_plus_one))
                            }
                            Button(
                                onClick = onToggleTimerPause,
                                modifier = Modifier.testTag("btn_hub_timer_pause"),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = activeAccent,
                                    contentColor = Color(0xFF04101A)
                                )
                            ) {
                                Icon(
                                    imageVector = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (timerState.isRunning) {
                                        stringResource(R.string.island_timer_pause)
                                    } else {
                                        stringResource(R.string.island_timer_resume)
                                    }
                                )
                            }
                            if (timerState.isPomodoro) {
                                OutlinedButton(
                                    onClick = onNextPomodoroPhase,
                                    modifier = Modifier.testTag("btn_hub_pomodoro_next"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldGlow)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (timerState.pomodoroPhase == PomodoroPhase.FOCUS) {
                                            stringResource(R.string.island_pomodoro_start_break)
                                        } else {
                                            stringResource(R.string.island_pomodoro_next_focus)
                                        }
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onStopTimer,
                                modifier = Modifier.testTag("btn_hub_timer_stop"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralAlert)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.island_timer_stop),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Primary Pomodoro 25/5 Cycle Launch Button
            Button(
                onClick = { onStartPomodoro(25, 5) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_hub_start_pomodoro"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isOverlayRunning) EmeraldGlow else ObsidianSurfaceVariant,
                    contentColor = if (isOverlayRunning) Color(0xFF04101A) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Coffee,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Mulai Siklus Pomodoro 25/5 + Pengingat ROBIT",
                    fontWeight = FontWeight.Bold
                )
            }

            // One-tap Live Timer Presets
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = listOf(
                    Triple(60, "Timer 1 Menit", "1 Mnt"),
                    Triple(5 * 60, "Timer 5 Menit", "5 Mnt"),
                    Triple(15 * 60, "Fokus 15 Mnt", "15 Mnt")
                )
                presets.forEach { (secs, title, shortLabel) ->
                    OutlinedButton(
                        onClick = { onStartTimer(secs, title) },
                        modifier = Modifier.testTag("btn_preset_timer_$secs"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isOverlayRunning) ElectricCyan.copy(alpha = 0.55f) else ObsidianOutline
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isOverlayRunning) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = shortLabel, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Direct Hardware Quick Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onToggleTorch,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_hub_torch"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isTorchOn) AmberWarning else ObsidianSurfaceVariant,
                        contentColor = if (isTorchOn) Color(0xFF1A1200) else MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = if (isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isTorchOn) "Senter: ON" else "Senter",
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onOpenQuickActions,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_hub_quick_actions"),
                    border = BorderStroke(
                        1.dp,
                        if (isOverlayRunning) EmeraldGlow.copy(alpha = 0.65f) else ObsidianOutline
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isOverlayRunning) EmeraldGlow else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.island_quick_actions_title),
                        maxLines = 1
                    )
                }
            }

            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.6f))

            // Interactive Gestures Cheat-Sheet
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = null,
                    tint = EmeraldGlow,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Gestur Langsung di Kapsul:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GestureBadge("Ketuk", "Melebar / Kecil")
                GestureBadge("Tekan Lama", "Aksi Cepat")
                GestureBadge("Geser Kiri/Kanan", "Ganti Aktivitas / Lagu")
                GestureBadge("Geser Atas", "Kecilkan")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BatteryGuardAndHapticCard(
    settings: IslandSettings,
    onToggleBatteryAlerts: (Boolean) -> Unit,
    onLowBatteryThresholdChange: (Int) -> Unit,
    onToggleFullBatteryAlert: (Boolean) -> Unit,
    onTogglePomodoroAutoContinue: (Boolean) -> Unit,
    onToggleHapticFeedback: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(1.dp, ObsidianOutline)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(EmeraldGlow.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = null,
                        tint = EmeraldGlow,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.section_battery_haptic),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.battery_haptic_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HubSwitchRow(
                icon = Icons.Rounded.BatteryAlert,
                title = stringResource(R.string.feature_battery_alerts),
                subtitle = stringResource(R.string.feature_battery_alerts_desc),
                checked = settings.batteryAlertsEnabled,
                testTag = "switch_feature_battery_alerts",
                onCheckedChange = onToggleBatteryAlerts
            )

            if (settings.batteryAlertsEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Batas Peringatan Baterai Lemah: ${settings.lowBatteryThresholdPercent}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = CoralAlert
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 20, 25).forEach { threshold ->
                            val selected = settings.lowBatteryThresholdPercent == threshold
                            FilterChip(
                                selected = selected,
                                onClick = { onLowBatteryThresholdChange(threshold) },
                                modifier = Modifier.testTag("chip_low_battery_$threshold"),
                                label = {
                                    Text(
                                        text = "$threshold%",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CoralAlert.copy(alpha = 0.22f),
                                    selectedLabelColor = CoralAlert,
                                    containerColor = ObsidianSurfaceVariant,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianOutline,
                                    selectedBorderColor = CoralAlert
                                )
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.6f))

            HubSwitchRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = stringResource(R.string.feature_full_battery_alert),
                subtitle = stringResource(R.string.feature_full_battery_alert_desc),
                checked = settings.fullBatteryAlertEnabled,
                testTag = "switch_feature_full_battery",
                onCheckedChange = onToggleFullBatteryAlert
            )

            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.6f))

            HubSwitchRow(
                icon = Icons.Rounded.AutoMode,
                title = stringResource(R.string.feature_pomodoro_auto),
                subtitle = stringResource(R.string.feature_pomodoro_auto_desc),
                checked = settings.pomodoroAutoContinueEnabled,
                testTag = "switch_feature_pomodoro_auto",
                onCheckedChange = onTogglePomodoroAutoContinue
            )

            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.6f))

            HubSwitchRow(
                icon = Icons.Rounded.Vibration,
                title = stringResource(R.string.feature_haptic_feedback),
                subtitle = stringResource(R.string.feature_haptic_feedback_desc),
                checked = settings.hapticFeedbackEnabled,
                testTag = "switch_feature_haptic_feedback",
                onCheckedChange = onToggleHapticFeedback
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ElectricCyan.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DashboardCustomize,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Tip Quick Settings Tile: Tarik panel notifikasi Android → Edit Tile → tambahkan \"Robit Island\" untuk menyalakan atau mematikan kapsul dalam 1 ketukan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HubSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF04101A),
                checkedTrackColor = ElectricCyan,
                uncheckedTrackColor = ObsidianSurfaceVariant
            )
        )
    }
}

@Composable
private fun GestureBadge(gesture: String, action: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianSurfaceVariant,
        border = BorderStroke(1.dp, ObsidianOutline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ElectricCyan.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = gesture,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = action,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
