package com.example.dynamicisland.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.dynamicisland.model.IslandSettings
import com.example.dynamicisland.model.IslandTimerState
import com.example.dynamicisland.model.PomodoroPhase
import com.example.ui.theme.JetBrainsMonoFontFamily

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
    val activeContainer = when {
        timerState.isFinished -> MaterialTheme.colorScheme.errorContainer
        isBreakPhase -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val activeOnContainer = when {
        timerState.isFinished -> MaterialTheme.colorScheme.onErrorContainer
        isBreakPhase -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val activeAccent = when {
        timerState.isFinished -> MaterialTheme.colorScheme.error
        isBreakPhase -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ExpressiveSectionHeader(
                icon = Icons.Rounded.Timer,
                title = stringResource(R.string.section_live_hub),
                subtitle = stringResource(R.string.live_hub_subtitle),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer
            )

            // Active Live Timer / Pomodoro telemetry banner when running
            if (timerState.isActive) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = activeContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                        style = MaterialTheme.typography.titleSmall,
                                        color = activeOnContainer
                                    )
                                    if (timerState.isPomodoro) {
                                        Surface(
                                            shape = CircleShape,
                                            color = activeAccent.copy(alpha = 0.22f)
                                        ) {
                                            Text(
                                                text = timerState.phaseLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = activeOnContainer,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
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
                                    color = activeOnContainer.copy(alpha = 0.8f)
                                )
                            }
                            Text(
                                text = timerState.formattedRemaining,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = activeOnContainer
                            )
                        }

                        LinearProgressIndicator(
                            progress = { timerState.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = activeAccent,
                            trackColor = activeOnContainer.copy(alpha = 0.16f)
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onAddTimerMinute,
                                modifier = Modifier.testTag("btn_hub_timer_plus_one"),
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Text(text = stringResource(R.string.island_timer_plus_one))
                            }
                            Button(
                                onClick = onToggleTimerPause,
                                modifier = Modifier.testTag("btn_hub_timer_pause"),
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = activeAccent,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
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
                                FilledTonalButton(
                                    onClick = onNextPomodoroPhase,
                                    modifier = Modifier.testTag("btn_hub_pomodoro_next"),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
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
                            FilledTonalButton(
                                onClick = onStopTimer,
                                modifier = Modifier.testTag("btn_hub_timer_stop"),
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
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

            // Primary Expressive Pomodoro 25/5 Cycle Launch Button
            Button(
                onClick = { onStartPomodoro(25, 5) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("btn_hub_start_pomodoro"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isOverlayRunning) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (isOverlayRunning) {
                        MaterialTheme.colorScheme.onSecondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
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
                    FilledTonalButton(
                        onClick = { onStartTimer(secs, title) },
                        modifier = Modifier.testTag("btn_preset_timer_$secs"),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isOverlayRunning) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (isOverlayRunning) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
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
                        .heightIn(min = 48.dp)
                        .testTag("btn_hub_torch"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isTorchOn) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (isTorchOn) {
                            MaterialTheme.colorScheme.onTertiary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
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

                FilledTonalButton(
                    onClick = onOpenQuickActions,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_hub_quick_actions"),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (isOverlayRunning) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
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

            // Interactive Gestures Cheat-Sheet inside a soft tonal container
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Gestur Langsung di Kapsul",
                            style = MaterialTheme.typography.titleSmall,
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
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ExpressiveSectionHeader(
            icon = Icons.Rounded.BatteryChargingFull,
            title = stringResource(R.string.section_battery_haptic),
            subtitle = stringResource(R.string.battery_haptic_subtitle),
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = expressiveGroupItemShape(0, 4),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    SettingsFeatureSwitchRow(
                        icon = Icons.Rounded.BatteryAlert,
                        title = stringResource(R.string.feature_battery_alerts),
                        subtitle = stringResource(R.string.feature_battery_alerts_desc),
                        checked = settings.batteryAlertsEnabled,
                        testTag = "switch_feature_battery_alerts",
                        onCheckedChange = onToggleBatteryAlerts
                    )

                    if (settings.batteryAlertsEnabled) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Batas Peringatan Baterai Lemah: ${settings.lowBatteryThresholdPercent}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error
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
                                        shape = CircleShape,
                                        label = {
                                            Text(
                                                text = "$threshold%",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        border = null
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ExpressiveGroupedSwitchItem(
                index = 1,
                total = 4,
                icon = Icons.Rounded.BatteryChargingFull,
                title = stringResource(R.string.feature_full_battery_alert),
                subtitle = stringResource(R.string.feature_full_battery_alert_desc),
                checked = settings.fullBatteryAlertEnabled,
                testTag = "switch_feature_full_battery",
                onCheckedChange = onToggleFullBatteryAlert
            )

            ExpressiveGroupedSwitchItem(
                index = 2,
                total = 4,
                icon = Icons.Rounded.AutoMode,
                title = stringResource(R.string.feature_pomodoro_auto),
                subtitle = stringResource(R.string.feature_pomodoro_auto_desc),
                checked = settings.pomodoroAutoContinueEnabled,
                testTag = "switch_feature_pomodoro_auto",
                onCheckedChange = onTogglePomodoroAutoContinue
            )

            ExpressiveGroupedSwitchItem(
                index = 3,
                total = 4,
                icon = Icons.Rounded.Vibration,
                title = stringResource(R.string.feature_haptic_feedback),
                subtitle = stringResource(R.string.feature_haptic_feedback_desc),
                checked = settings.hapticFeedbackEnabled,
                testTag = "switch_feature_haptic_feedback",
                onCheckedChange = onToggleHapticFeedback
            )
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DashboardCustomize,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "Tip Quick Settings Tile: Tarik panel notifikasi Android → Edit Tile → tambahkan \"Robit Island\" untuk menyalakan atau mematikan kapsul dalam 1 ketukan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun GestureBadge(gesture: String, action: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = gesture,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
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
