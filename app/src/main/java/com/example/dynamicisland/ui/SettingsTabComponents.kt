package com.example.dynamicisland.ui

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.dynamicisland.model.IslandSettings
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

enum class SettingsTabGroup(
    val index: Int,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val testTag: String
) {
    HOME(
        index = 0,
        labelRes = R.string.tab_home,
        icon = Icons.Rounded.SpaceDashboard,
        testTag = "tab_home"
    ),
    ROBIT(
        index = 1,
        labelRes = R.string.tab_robit,
        icon = Icons.Rounded.SmartToy,
        testTag = "tab_robit"
    ),
    APPEARANCE(
        index = 2,
        labelRes = R.string.tab_appearance,
        icon = Icons.Rounded.Palette,
        testTag = "tab_appearance"
    ),
    FEATURES(
        index = 3,
        labelRes = R.string.tab_features,
        icon = Icons.Rounded.Tune,
        testTag = "tab_features"
    ),
    SYSTEM(
        index = 4,
        labelRes = R.string.tab_system,
        icon = Icons.Rounded.Settings,
        testTag = "tab_system"
    )
}

@Composable
fun SlidingPillTabBar(
    tabs: List<SettingsTabGroup>,
    pagerState: PagerState,
    accentColor: Color,
    badgeColors: Map<SettingsTabGroup, Color?>,
    onSelectTab: (SettingsTabGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val tabBounds = remember { mutableStateMapOf<Int, Pair<Int, Int>>() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sliding_pill_tab_bar"),
        shape = RoundedCornerShape(999.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianOutline)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            val minTrackWidth = maxWidth
            val viewportWidthPx = with(density) { maxWidth.roundToPx() }

            LaunchedEffect(pagerState.currentPage, tabBounds[pagerState.currentPage], viewportWidthPx) {
                val bound = tabBounds[pagerState.currentPage] ?: return@LaunchedEffect
                if (viewportWidthPx > 0 && scrollState.maxValue > 0) {
                    val tabCenter = bound.first + bound.second / 2
                    val desiredScroll = (tabCenter - viewportWidthPx / 2).coerceIn(0, scrollState.maxValue)
                    scrollState.animateScrollTo(desiredScroll)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .horizontalScroll(scrollState)
            ) {
                val exactPage = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                    .coerceIn(0f, (tabs.size - 1).coerceAtLeast(0).toFloat())
                val leftIdx = floor(exactPage).toInt()
                val rightIdx = ceil(exactPage).toInt()
                val fraction = exactPage - leftIdx
                val leftBound = tabBounds[leftIdx]
                val rightBound = tabBounds[rightIdx]

                if (leftBound != null && rightBound != null) {
                    val pillX = lerp(leftBound.first.toFloat(), rightBound.first.toFloat(), fraction).roundToInt()
                    val pillWidthPx = lerp(leftBound.second.toFloat(), rightBound.second.toFloat(), fraction).roundToInt()
                    val pillWidthDp by animateDpAsState(
                        targetValue = with(density) { pillWidthPx.toDp() },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessHigh
                        ),
                        label = "slidingPillWidth"
                    )

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(pillX, 0) }
                            .width(pillWidthDp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = 0.28f),
                                        accentColor.copy(alpha = 0.14f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = accentColor.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(999.dp)
                            )
                    )
                }

                Row(
                    modifier = Modifier.widthIn(min = minTrackWidth),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val isSelected = pagerState.currentPage == tab.index
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "tabTextColor"
                        )
                        val iconColor by animateColorAsState(
                            targetValue = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "tabIconColor"
                        )
                        val badgeColor = badgeColors[tab]

                        Row(
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    val x = coords.positionInParent().x.roundToInt()
                                    val w = coords.size.width
                                    if (tabBounds[tab.index] != (x to w)) {
                                        tabBounds[tab.index] = x to w
                                    }
                                }
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(
                                    role = Role.Tab,
                                    onClick = { onSelectTab(tab) }
                                )
                                .testTag(tab.testTag)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = iconColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(tab.labelRes),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (badgeColor != null) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ModulesAndMediaCard(
    settings: IslandSettings,
    onToggleRobotCompanion: (Boolean) -> Unit,
    onToggleRobitVoice: (Boolean) -> Unit,
    onToggleShowNotifications: (Boolean) -> Unit,
    onToggleShowMedia: (Boolean) -> Unit,
    onToggleShowCharging: (Boolean) -> Unit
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
                        .background(ElectricCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.section_features_modules),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.features_modules_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SettingsFeatureSwitchRow(
                icon = Icons.Rounded.SmartToy,
                title = stringResource(R.string.feature_robot_companion),
                subtitle = stringResource(R.string.feature_robot_companion_desc),
                checked = settings.robotCompanionEnabled,
                testTag = "switch_feature_robot_companion",
                onCheckedChange = onToggleRobotCompanion
            )

            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.6f))

            SettingsFeatureSwitchRow(
                icon = Icons.Rounded.RecordVoiceOver,
                title = stringResource(R.string.feature_robit_voice),
                subtitle = stringResource(R.string.feature_robit_voice_desc),
                checked = settings.robitVoiceEnabled,
                testTag = "switch_feature_robit_voice",
                onCheckedChange = onToggleRobitVoice
            )

            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.6f))

            SettingsFeatureSwitchRow(
                icon = Icons.Rounded.NotificationsActive,
                title = stringResource(R.string.feature_notifications),
                subtitle = stringResource(R.string.feature_notifications_desc),
                checked = settings.showNotifications,
                testTag = "switch_feature_notifications",
                onCheckedChange = onToggleShowNotifications
            )

            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.6f))

            SettingsFeatureSwitchRow(
                icon = Icons.Rounded.MusicNote,
                title = stringResource(R.string.feature_media),
                subtitle = stringResource(R.string.feature_media_desc),
                checked = settings.showMediaControls,
                testTag = "switch_feature_media",
                onCheckedChange = onToggleShowMedia
            )

            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.6f))

            SettingsFeatureSwitchRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = stringResource(R.string.feature_charging),
                subtitle = stringResource(R.string.feature_charging_desc),
                checked = settings.showChargingIndicator,
                testTag = "switch_feature_charging",
                onCheckedChange = onToggleShowCharging
            )
        }
    }
}

@Composable
fun BehaviorAndGesturesCard(
    settings: IslandSettings,
    onToggleGestures: (Boolean) -> Unit,
    onToggleDragMode: (Boolean) -> Unit,
    onToggleAutoHideFullscreen: (Boolean) -> Unit,
    onToggleAutoHideIdle: (Boolean) -> Unit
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
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = EmeraldGlow,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.section_features_behavior),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.features_behavior_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SettingsFeatureSwitchRow(
                icon = Icons.Rounded.TouchApp,
                title = stringResource(R.string.feature_gestures),
                subtitle = stringResource(R.string.feature_gestures_desc),
                checked = settings.gestureControlsEnabled,
                testTag = "switch_feature_gestures",
                onCheckedChange = onToggleGestures
            )

            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.6f))

            SettingsFeatureSwitchRow(
                icon = Icons.Rounded.OpenWith,
                title = stringResource(R.string.feature_drag_mode),
                subtitle = stringResource(R.string.feature_drag_mode_desc),
                checked = settings.dragToRepositionEnabled,
                testTag = "switch_feature_drag_mode",
                onCheckedChange = onToggleDragMode
            )

            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.6f))

            SettingsFeatureSwitchRow(
                icon = Icons.Rounded.FullscreenExit,
                title = stringResource(R.string.feature_auto_hide_fullscreen),
                subtitle = stringResource(R.string.feature_auto_hide_fullscreen_desc),
                checked = settings.autoHideFullscreenEnabled,
                testTag = "switch_feature_autohide_fullscreen",
                onCheckedChange = onToggleAutoHideFullscreen
            )

            HorizontalDivider(color = ObsidianOutline.copy(alpha = 0.6f))

            SettingsFeatureSwitchRow(
                icon = Icons.Rounded.VisibilityOff,
                title = stringResource(R.string.feature_auto_hide),
                subtitle = stringResource(R.string.feature_auto_hide_desc),
                checked = settings.autoHideWhenIdle,
                testTag = "switch_feature_autohide",
                onCheckedChange = onToggleAutoHideIdle
            )
        }
    }
}

@Composable
fun SettingsFeatureSwitchRow(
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
