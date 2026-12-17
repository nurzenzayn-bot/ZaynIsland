package com.example.dynamicisland.ui

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.draw.scale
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

/**
 * Android 16 Material 3 Expressive segmented group card shape:
 * generous 24.dp outer corners and crisp 6.dp inner corners between adjacent items.
 */
fun expressiveGroupItemShape(index: Int, count: Int): RoundedCornerShape {
    if (count <= 1) return RoundedCornerShape(24.dp)
    return when (index) {
        0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
        count - 1 -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        else -> RoundedCornerShape(6.dp)
    }
}

@Composable
fun ExpressiveSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize)
                )
            }
        } else {
            null
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            checkedIconColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = MaterialTheme.colorScheme.outline,
            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            uncheckedBorderColor = MaterialTheme.colorScheme.outline
        )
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
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shadowElevation = 10.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp)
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
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "slidingPillWidth"
                    )

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(pillX, 0) }
                            .width(pillWidthDp)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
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
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            label = "tabTextColor"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.12f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "tabIconScale"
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
                                .clip(CircleShape)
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
                                tint = contentColor,
                                modifier = Modifier
                                    .size(18.dp)
                                    .scale(iconScale)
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
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) accentColor else badgeColor)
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
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ExpressiveSectionHeader(
            icon = Icons.Rounded.Widgets,
            title = stringResource(R.string.section_features_modules),
            subtitle = stringResource(R.string.features_modules_subtitle),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            ExpressiveGroupedSwitchItem(
                index = 0,
                total = 5,
                icon = Icons.Rounded.SmartToy,
                title = stringResource(R.string.feature_robot_companion),
                subtitle = stringResource(R.string.feature_robot_companion_desc),
                checked = settings.robotCompanionEnabled,
                testTag = "switch_feature_robot_companion",
                onCheckedChange = onToggleRobotCompanion
            )
            ExpressiveGroupedSwitchItem(
                index = 1,
                total = 5,
                icon = Icons.Rounded.RecordVoiceOver,
                title = stringResource(R.string.feature_robit_voice),
                subtitle = stringResource(R.string.feature_robit_voice_desc),
                checked = settings.robitVoiceEnabled,
                testTag = "switch_feature_robit_voice",
                onCheckedChange = onToggleRobitVoice
            )
            ExpressiveGroupedSwitchItem(
                index = 2,
                total = 5,
                icon = Icons.Rounded.NotificationsActive,
                title = stringResource(R.string.feature_notifications),
                subtitle = stringResource(R.string.feature_notifications_desc),
                checked = settings.showNotifications,
                testTag = "switch_feature_notifications",
                onCheckedChange = onToggleShowNotifications
            )
            ExpressiveGroupedSwitchItem(
                index = 3,
                total = 5,
                icon = Icons.Rounded.MusicNote,
                title = stringResource(R.string.feature_media),
                subtitle = stringResource(R.string.feature_media_desc),
                checked = settings.showMediaControls,
                testTag = "switch_feature_media",
                onCheckedChange = onToggleShowMedia
            )
            ExpressiveGroupedSwitchItem(
                index = 4,
                total = 5,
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
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ExpressiveSectionHeader(
            icon = Icons.Rounded.TouchApp,
            title = stringResource(R.string.section_features_behavior),
            subtitle = stringResource(R.string.features_behavior_subtitle),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            ExpressiveGroupedSwitchItem(
                index = 0,
                total = 4,
                icon = Icons.Rounded.TouchApp,
                title = stringResource(R.string.feature_gestures),
                subtitle = stringResource(R.string.feature_gestures_desc),
                checked = settings.gestureControlsEnabled,
                testTag = "switch_feature_gestures",
                onCheckedChange = onToggleGestures
            )
            ExpressiveGroupedSwitchItem(
                index = 1,
                total = 4,
                icon = Icons.Rounded.OpenWith,
                title = stringResource(R.string.feature_drag_mode),
                subtitle = stringResource(R.string.feature_drag_mode_desc),
                checked = settings.dragToRepositionEnabled,
                testTag = "switch_feature_drag_mode",
                onCheckedChange = onToggleDragMode
            )
            ExpressiveGroupedSwitchItem(
                index = 2,
                total = 4,
                icon = Icons.Rounded.FullscreenExit,
                title = stringResource(R.string.feature_auto_hide_fullscreen),
                subtitle = stringResource(R.string.feature_auto_hide_fullscreen_desc),
                checked = settings.autoHideFullscreenEnabled,
                testTag = "switch_feature_autohide_fullscreen",
                onCheckedChange = onToggleAutoHideFullscreen
            )
            ExpressiveGroupedSwitchItem(
                index = 3,
                total = 4,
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
fun ExpressiveGroupedSwitchItem(
    index: Int,
    total: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = expressiveGroupItemShape(index, total),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        SettingsFeatureSwitchRow(
            icon = icon,
            title = title,
            subtitle = subtitle,
            checked = checked,
            testTag = testTag,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )
    }
}

@Composable
fun SettingsFeatureSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val iconCorner by animateDpAsState(
        targetValue = if (checked) 20.dp else 12.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "switchIconCorner"
    )
    val iconBg by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        label = "switchIconBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "switchIconTint"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .then(modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(iconCorner))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        ExpressiveSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
