package com.example.dynamicisland.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.dynamicisland.model.IslandTimerState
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
    onToggleTimerPause: () -> Unit,
    onAddTimerMinute: () -> Unit,
    onStopTimer: () -> Unit,
    onToggleTorch: () -> Unit,
    onOpenQuickActions: () -> Unit
) {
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

            // Active Live Timer telemetry banner when running
            if (timerState.isActive) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ElectricCyan.copy(alpha = 0.1f),
                    border = BorderStroke(
                        1.dp,
                        if (timerState.isFinished) CoralAlert.copy(alpha = 0.7f) else ElectricCyan.copy(alpha = 0.45f)
                    )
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
                            Column {
                                Text(
                                    text = timerState.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when {
                                        timerState.isFinished -> stringResource(R.string.island_timer_finished)
                                        timerState.isRunning -> "Aktif di Dynamic Island"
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
                                color = if (timerState.isFinished) CoralAlert else ElectricCyan
                            )
                        }

                        LinearProgressIndicator(
                            progress = { timerState.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (timerState.isFinished) CoralAlert else ElectricCyan,
                            trackColor = ObsidianSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onAddTimerMinute,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_hub_timer_plus_one"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                border = BorderStroke(1.dp, ObsidianOutline)
                            ) {
                                Text(text = stringResource(R.string.island_timer_plus_one))
                            }
                            Button(
                                onClick = onToggleTimerPause,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_hub_timer_pause"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricCyan,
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

            // One-tap Live Timer Presets
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = listOf(
                    Triple(60, "Timer 1 Menit", "1 Mnt"),
                    Triple(5 * 60, "Timer 5 Menit", "5 Mnt"),
                    Triple(15 * 60, "Fokus 15 Mnt", "15 Mnt"),
                    Triple(25 * 60, "Pomodoro 25m", "25m Fokus")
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
                GestureBadge("Geser Kiri/Kanan", "Lewati Lagu / Hapus")
                GestureBadge("Geser Atas", "Kecilkan")
            }
        }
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
