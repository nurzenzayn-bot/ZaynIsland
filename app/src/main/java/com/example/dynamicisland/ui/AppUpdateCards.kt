package com.example.dynamicisland.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.dynamicisland.update.AppUpdateInfo
import com.example.dynamicisland.update.AppUpdateManager
import com.example.dynamicisland.update.AppUpdateStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
fun AppUpdateAvailableBanner(
    updateStatus: AppUpdateStatus,
    onOpenDetails: () -> Unit,
    onDownloadAndInstall: (AppUpdateInfo) -> Unit,
    onGrantInstallPermission: () -> Unit,
    onRetryInstall: () -> Unit
) {
    val showBanner = updateStatus is AppUpdateStatus.UpdateAvailable ||
        updateStatus is AppUpdateStatus.ReadyToInstall

    AnimatedVisibility(visible = showBanner) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("banner_update_available"),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (updateStatus) {
                    is AppUpdateStatus.UpdateAvailable -> {
                        val info = updateStatus.info
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Update Tersedia • v${info.versionName} (Build #${info.buildNumber})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = info.changelog.firstOrNull().orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (updateStatus.isDownloading) {
                            LinearProgressIndicator(
                                progress = { (updateStatus.downloadProgress / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.secondary,
                                trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.16f)
                            )
                            Text(
                                text = "Mengunduh update… ${updateStatus.downloadProgress}% (${formatMb(updateStatus.downloadedBytes)})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onOpenDetails,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_banner_view_changelog"),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                ) {
                                    Text(text = "Detail Perubahan")
                                }
                                Button(
                                    onClick = { onDownloadAndInstall(info) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_banner_download_update"),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = "Update", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    is AppUpdateStatus.ReadyToInstall -> {
                        Text(
                            text = if (updateStatus.needsInstallPermission) {
                                "Update v${updateStatus.info.versionName} siap — izinkan instalasi aplikasi"
                            } else {
                                "APK Update v${updateStatus.info.versionName} selesai diunduh"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = if (updateStatus.needsInstallPermission) {
                                onGrantInstallPermission
                            } else {
                                onRetryInstall
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_banner_install_ready"),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (updateStatus.needsInstallPermission) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                contentColor = if (updateStatus.needsInstallPermission) {
                                    MaterialTheme.colorScheme.onTertiary
                                } else {
                                    MaterialTheme.colorScheme.onSecondary
                                }
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.InstallMobile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (updateStatus.needsInstallPermission) {
                                    stringResource(R.string.update_btn_grant_install_perm)
                                } else {
                                    stringResource(R.string.update_btn_install_apk)
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppUpdateCard(
    updateStatus: AppUpdateStatus,
    autoCheckEnabled: Boolean,
    githubRepoOverride: String,
    onToggleAutoCheck: (Boolean) -> Unit,
    onSaveRepoOverride: (String) -> Unit,
    onCheckNow: () -> Unit,
    onDownloadAndInstall: (AppUpdateInfo) -> Unit,
    onGrantInstallPermission: () -> Unit,
    onRetryInstall: () -> Unit,
    onOpenDialog: () -> Unit
) {
    val builtInRepo = BuildConfig.GITHUB_REPOSITORY.trim()
    val effectiveRepo = remember(githubRepoOverride, builtInRepo) {
        AppUpdateManager.normalizeRepoSlug(githubRepoOverride).ifBlank { builtInRepo }
    }
    var repoInput by remember(githubRepoOverride, builtInRepo) {
        mutableStateOf(githubRepoOverride.ifBlank { builtInRepo })
    }
    var showRepoEditor by remember(effectiveRepo) { mutableStateOf(effectiveRepo.isEmpty()) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.section_app_update),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val buildLabel = if (BuildConfig.CI_BUILD_NUMBER > 0) {
                            "v${BuildConfig.VERSION_NAME} • Build #${BuildConfig.CI_BUILD_NUMBER}"
                        } else {
                            "v${BuildConfig.VERSION_NAME} • Code ${BuildConfig.VERSION_CODE}"
                        }
                        Text(
                            text = "Terpasang: $buildLabel",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                FilledTonalButton(
                    onClick = { showRepoEditor = !showRepoEditor },
                    modifier = Modifier.testTag("btn_toggle_repo_editor"),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = if (showRepoEditor) "Tutup" else "Atur Repo",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Text(
                text = stringResource(R.string.app_update_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAutoCheck(!autoCheckEnabled) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (autoCheckEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.feature_auto_update_check),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.feature_auto_update_check_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    ExpressiveSwitch(
                        checked = autoCheckEnabled,
                        onCheckedChange = onToggleAutoCheck,
                        modifier = Modifier.testTag("switch_auto_check_updates")
                    )
                }
            }

            AnimatedVisibility(visible = showRepoEditor) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        singleLine = true,
                        label = { Text("Repository GitHub (owner/repo)") },
                        placeholder = { Text(stringResource(R.string.update_repo_hint)) },
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("et_github_repo_override")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                onSaveRepoOverride(repoInput)
                                onCheckNow()
                            },
                            modifier = Modifier.testTag("btn_save_repo_and_check"),
                            shape = CircleShape
                        ) {
                            Text("Simpan & Cek")
                        }
                        if (githubRepoOverride.isNotBlank() && builtInRepo.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    repoInput = builtInRepo
                                    onSaveRepoOverride("")
                                }
                            ) {
                                Text("Pakai Default CI")
                            }
                        }
                    }
                }
            }

            if (effectiveRepo.isNotEmpty() && !showRepoEditor) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = "Sumber rilis: github.com/$effectiveRepo",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Live status panel
            when (updateStatus) {
                AppUpdateStatus.Idle -> {
                    Text(
                        text = if (effectiveRepo.isEmpty()) {
                            "Otomatis aktif saat APK dibuild oleh GitHub Actions, atau atur owner/repo secara manual."
                        } else {
                            "Siap memeriksa rilis terbaru dari GitHub Actions."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AppUpdateStatus.Checking -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.update_status_checking),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                is AppUpdateStatus.UpToDate -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${stringResource(R.string.update_status_up_to_date)} (v${updateStatus.currentVersionName})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                is AppUpdateStatus.UpdateAvailable -> {
                    val info = updateStatus.info
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "v${info.versionName} • Build #${info.buildNumber}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                if (info.apkSizeBytes > 0L) {
                                    Text(
                                        text = formatMb(info.apkSizeBytes),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.update_whats_new_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            info.changelog.take(5).forEach { item ->
                                Text(
                                    text = "• $item",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f)
                                )
                            }

                            if (updateStatus.isDownloading) {
                                LinearProgressIndicator(
                                    progress = { (updateStatus.downloadProgress / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape),
                                    color = MaterialTheme.colorScheme.secondary,
                                    trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.16f)
                                )
                                Text(
                                    text = "Mengunduh ${updateStatus.downloadProgress}% (${formatMb(updateStatus.downloadedBytes)})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onDownloadAndInstall(info) },
                                        modifier = Modifier.testTag("btn_update_download_card"),
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.secondary,
                                            contentColor = MaterialTheme.colorScheme.onSecondary
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudDownload,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(text = stringResource(R.string.update_btn_download_install))
                                    }
                                    FilledTonalButton(
                                        onClick = onOpenDialog,
                                        modifier = Modifier.testTag("btn_update_open_modal_card"),
                                        shape = CircleShape,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        )
                                    ) {
                                        Text(text = "Rincian Lengkap")
                                    }
                                }
                            }
                        }
                    }
                }

                is AppUpdateStatus.ReadyToInstall -> {
                    Button(
                        onClick = if (updateStatus.needsInstallPermission) {
                            onGrantInstallPermission
                        } else {
                            onRetryInstall
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("btn_card_install_ready"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (updateStatus.needsInstallPermission) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            contentColor = if (updateStatus.needsInstallPermission) {
                                MaterialTheme.colorScheme.onTertiary
                            } else {
                                MaterialTheme.colorScheme.onSecondary
                            }
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.InstallMobile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (updateStatus.needsInstallPermission) {
                                stringResource(R.string.update_btn_grant_install_perm)
                            } else {
                                stringResource(R.string.update_btn_install_apk)
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                is AppUpdateStatus.Error -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = updateStatus.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = onCheckNow,
                enabled = updateStatus !is AppUpdateStatus.Checking &&
                    !(updateStatus is AppUpdateStatus.UpdateAvailable && updateStatus.isDownloading),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("btn_check_updates_now"),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.update_btn_check),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun AppUpdateModalDialog(
    updateStatus: AppUpdateStatus,
    onDismiss: (Int) -> Unit,
    onDownloadAndInstall: (AppUpdateInfo) -> Unit,
    onGrantInstallPermission: () -> Unit,
    onRetryInstall: () -> Unit
) {
    val info = when (updateStatus) {
        is AppUpdateStatus.UpdateAvailable -> updateStatus.info
        is AppUpdateStatus.ReadyToInstall -> updateStatus.info
        else -> return
    }

    AlertDialog(
        onDismissRequest = {
            if (updateStatus !is AppUpdateStatus.UpdateAvailable || !updateStatus.isDownloading) {
                onDismiss(info.versionCode)
            }
        },
        shape = RoundedCornerShape(32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
        },
        title = {
            Text(
                text = "${stringResource(R.string.update_dialog_title)} • v${info.versionName}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} → v${info.versionName} (Build #${info.buildNumber})",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val meta = buildList {
                            if (info.commitSha.isNotBlank()) add("commit ${info.commitSha}")
                            if (info.apkSizeBytes > 0L) add(formatMb(info.apkSizeBytes))
                        }.joinToString(" • ")
                        if (meta.isNotEmpty()) {
                            Text(
                                text = meta,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.update_whats_new_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                info.changelog.forEach { change ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "•",
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = change,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (updateStatus is AppUpdateStatus.UpdateAvailable && updateStatus.isDownloading) {
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (updateStatus.downloadProgress / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                    Text(
                        text = "Mengunduh APK… ${updateStatus.downloadProgress}% (${formatMb(updateStatus.downloadedBytes)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                if (updateStatus is AppUpdateStatus.ReadyToInstall && updateStatus.needsInstallPermission) {
                    Text(
                        text = "Aktifkan izin \"Pasang aplikasi dari sumber ini\" agar Robit Island bisa memperbarui aplikasi langsung.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        },
        confirmButton = {
            when (updateStatus) {
                is AppUpdateStatus.UpdateAvailable -> {
                    Button(
                        onClick = { onDownloadAndInstall(info) },
                        enabled = !updateStatus.isDownloading,
                        modifier = Modifier.testTag("btn_dialog_download_install"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        )
                    ) {
                        Text(
                            text = if (updateStatus.isDownloading) {
                                "Mengunduh…"
                            } else {
                                stringResource(R.string.update_btn_download_install)
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                is AppUpdateStatus.ReadyToInstall -> {
                    Button(
                        onClick = if (updateStatus.needsInstallPermission) {
                            onGrantInstallPermission
                        } else {
                            onRetryInstall
                        },
                        modifier = Modifier.testTag("btn_dialog_install_ready"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (updateStatus.needsInstallPermission) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            contentColor = if (updateStatus.needsInstallPermission) {
                                MaterialTheme.colorScheme.onTertiary
                            } else {
                                MaterialTheme.colorScheme.onSecondary
                            }
                        )
                    ) {
                        Text(
                            text = if (updateStatus.needsInstallPermission) {
                                stringResource(R.string.update_btn_grant_install_perm)
                            } else {
                                stringResource(R.string.update_btn_install_apk)
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                else -> Unit
            }
        },
        dismissButton = {
            if (updateStatus !is AppUpdateStatus.UpdateAvailable || !updateStatus.isDownloading) {
                TextButton(
                    onClick = { onDismiss(info.versionCode) },
                    modifier = Modifier.testTag("btn_dialog_update_later"),
                    shape = CircleShape
                ) {
                    Text(text = stringResource(R.string.update_btn_later))
                }
            }
        }
    )
}

private fun formatMb(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
