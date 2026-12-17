package com.example.dynamicisland.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.dynamicisland.data.IslandPreferencesRepository
import com.example.dynamicisland.util.PermissionHelper
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val buildNumber: Int,
    val commitSha: String,
    val branch: String,
    val publishedAt: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val releaseNotesTitle: String,
    val changelog: List<String>,
    val rawNotes: String
)

sealed interface AppUpdateStatus {
    data object Idle : AppUpdateStatus

    data object Checking : AppUpdateStatus

    data class UpToDate(
        val currentVersionName: String,
        val currentVersionCode: Int,
        val repoSlug: String,
        val checkedAtMillis: Long
    ) : AppUpdateStatus

    data class UpdateAvailable(
        val info: AppUpdateInfo,
        val repoSlug: String,
        val isDownloading: Boolean = false,
        val downloadProgress: Int = 0,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L
    ) : AppUpdateStatus

    data class ReadyToInstall(
        val info: AppUpdateInfo,
        val apkFilePath: String,
        val needsInstallPermission: Boolean
    ) : AppUpdateStatus

    data class Error(
        val message: String,
        val repoSlug: String
    ) : AppUpdateStatus
}

/**
 * Checks GitHub Actions release metadata (`update-info.json` + GitHub Releases API fallback),
 * posts a system update notification with release changelog details, downloads the new APK
 * into cache with live progress, and launches Android's in-place Package Installer.
 */
object AppUpdateManager {

    private const val UPDATE_CHANNEL_ID = "robit_island_updates"
    private const val UPDATE_NOTIF_ID = 4901
    private const val TAG_LATEST_DEBUG = "latest-debug"

    private val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _status = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
    val status: StateFlow<AppUpdateStatus> = _status.asStateFlow()

    private var activeDownloadJob: Job? = null
    private var lastNotifiedVersionCode: Int = 0
    @Volatile
    private var lastCheckedAtMs: Long = 0L

    fun normalizeRepoSlug(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removeSuffix(".git")
            .trim('/')
        val parts = cleaned.split('/').filter { it.isNotBlank() }
        if (parts.size != 2) return ""
        val owner = parts[0]
        val repo = parts[1]
        val validRegex = Regex("^[A-Za-z0-9._-]+$")
        return if (validRegex.matches(owner) && validRegex.matches(repo)) "$owner/$repo" else ""
    }

    fun resolveRepoSlug(context: Context): String {
        val override = IslandPreferencesRepository.getInstance(context).settings.value.githubRepoOverride
        val normalizedOverride = normalizeRepoSlug(override)
        if (normalizedOverride.isNotEmpty()) return normalizedOverride
        return normalizeRepoSlug(BuildConfig.GITHUB_REPOSITORY)
    }

    suspend fun checkForUpdatesIfStale(
        context: Context,
        minIntervalMs: Long = 5 * 60 * 1000L
    ): AppUpdateStatus {
        val current = _status.value
        if (current is AppUpdateStatus.Checking ||
            current is AppUpdateStatus.ReadyToInstall ||
            (current is AppUpdateStatus.UpdateAvailable && current.isDownloading)
        ) {
            return current
        }
        val elapsed = System.currentTimeMillis() - lastCheckedAtMs
        if (lastCheckedAtMs > 0L && elapsed < minIntervalMs && current !is AppUpdateStatus.Error) {
            return current
        }
        return checkForUpdates(
            context = context,
            userInitiated = false,
            notifyIfFound = true
        )
    }

    suspend fun checkForUpdates(
        context: Context,
        userInitiated: Boolean = false,
        notifyIfFound: Boolean = true
    ): AppUpdateStatus {
        val appContext = context.applicationContext
        val currentState = _status.value
        if (currentState is AppUpdateStatus.UpdateAvailable && currentState.isDownloading) {
            return currentState
        }

        val repo = resolveRepoSlug(appContext)
        if (repo.isEmpty()) {
            if (userInitiated) {
                val err = AppUpdateStatus.Error(
                    message = "Repository GitHub belum terhubung. Build via GitHub Actions atau isi owner/repo terlebih dahulu.",
                    repoSlug = ""
                )
                _status.value = err
                return err
            }
            return _status.value
        }

        _status.value = AppUpdateStatus.Checking

        return withContext(Dispatchers.IO) {
            val result = runCatching {
                fetchRemoteReleaseInfo(repo)
            }

            result.fold(
                onSuccess = { remoteInfo ->
                    lastCheckedAtMs = System.currentTimeMillis()
                    if (remoteInfo == null) {
                        val upToDate = AppUpdateStatus.UpToDate(
                            currentVersionName = BuildConfig.VERSION_NAME,
                            currentVersionCode = BuildConfig.VERSION_CODE,
                            repoSlug = repo,
                            checkedAtMillis = System.currentTimeMillis()
                        )
                        _status.value = upToDate
                        upToDate
                    } else if (isRemoteNewer(remoteInfo)) {
                        val available = AppUpdateStatus.UpdateAvailable(
                            info = remoteInfo,
                            repoSlug = repo
                        )
                        _status.value = available
                        if (notifyIfFound && remoteInfo.versionCode > lastNotifiedVersionCode) {
                            lastNotifiedVersionCode = remoteInfo.versionCode
                            postUpdateNotification(appContext, remoteInfo)
                        }
                        available
                    } else {
                        val upToDate = AppUpdateStatus.UpToDate(
                            currentVersionName = BuildConfig.VERSION_NAME,
                            currentVersionCode = BuildConfig.VERSION_CODE,
                            repoSlug = repo,
                            checkedAtMillis = System.currentTimeMillis()
                        )
                        _status.value = upToDate
                        upToDate
                    }
                },
                onFailure = { error ->
                    val err = AppUpdateStatus.Error(
                        message = error.message ?: "Gagal memeriksa pembaruan dari GitHub.",
                        repoSlug = repo
                    )
                    if (userInitiated || _status.value !is AppUpdateStatus.UpdateAvailable) {
                        _status.value = err
                    }
                    _status.value
                }
            )
        }
    }

    fun startDownloadAndInstall(context: Context, info: AppUpdateInfo) {
        val appContext = context.applicationContext
        if (activeDownloadJob?.isActive == true) return
        val repo = resolveRepoSlug(appContext)

        activeDownloadJob = managerScope.launch {
            _status.value = AppUpdateStatus.UpdateAvailable(
                info = info,
                repoSlug = repo,
                isDownloading = true,
                downloadProgress = 0,
                downloadedBytes = 0L,
                totalBytes = info.apkSizeBytes
            )

            val downloadResult = withContext(Dispatchers.IO) {
                runCatching { downloadApkToCache(appContext, info, repo) }
            }

            downloadResult.fold(
                onSuccess = { apkFile ->
                    val hasInstallPerm = canInstallPackages(appContext)
                    _status.value = AppUpdateStatus.ReadyToInstall(
                        info = info,
                        apkFilePath = apkFile.absolutePath,
                        needsInstallPermission = !hasInstallPerm
                    )
                    if (hasInstallPerm) {
                        launchApkInstaller(appContext, apkFile)
                    }
                },
                onFailure = { err ->
                    _status.value = AppUpdateStatus.Error(
                        message = "Gagal mengunduh update APK: ${err.message ?: "Koneksi terputus"}",
                        repoSlug = repo
                    )
                }
            )
        }
    }

    fun retryInstallIfReady(
        context: Context,
        onlyAfterPermissionGrant: Boolean = false
    ): Boolean {
        val current = _status.value as? AppUpdateStatus.ReadyToInstall ?: return false
        if (onlyAfterPermissionGrant && !current.needsInstallPermission) return false
        val apkFile = File(current.apkFilePath)
        if (!apkFile.exists() || apkFile.length() < 64_000L) return false
        if (!canInstallPackages(context)) return false

        _status.value = current.copy(needsInstallPermission = false)
        launchApkInstaller(context, apkFile)
        return true
    }

    fun canInstallPackages(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun createInstallPermissionIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
        }.onFailure { err ->
            _status.value = AppUpdateStatus.Error(
                message = "Gagal membuka installer APK: ${err.message ?: "Periksa izin instalasi aplikasi tidak dikenal"}",
                repoSlug = resolveRepoSlug(context)
            )
        }
    }

    private fun isRemoteNewer(remote: AppUpdateInfo): Boolean {
        if (remote.versionCode > BuildConfig.VERSION_CODE) return true
        val localSha = BuildConfig.GIT_COMMIT_SHA.trim()
        val remoteSha = remote.commitSha.trim()
        if (remote.versionCode == BuildConfig.VERSION_CODE &&
            localSha.isNotEmpty() &&
            remoteSha.isNotEmpty() &&
            !localSha.equals(remoteSha, ignoreCase = true)
        ) {
            return true
        }
        return false
    }

    private fun fetchRemoteReleaseInfo(repo: String): AppUpdateInfo? {
        val manifestUrl =
            "https://github.com/$repo/releases/download/$TAG_LATEST_DEBUG/update-info.json?t=${System.currentTimeMillis()}"
        val manifestResponse = httpGetString(manifestUrl)
        if (manifestResponse.code in 200..299 && manifestResponse.body.isNotBlank()) {
            return parseManifestJson(manifestResponse.body, repo)
        }

        // Fallback to GitHub Releases REST API when update-info.json isn't published yet
        val apiUrl = "https://api.github.com/repos/$repo/releases/tags/$TAG_LATEST_DEBUG"
        val apiResponse = httpGetString(
            urlStr = apiUrl,
            extraHeaders = mapOf("Accept" to "application/vnd.github+json")
        )
        if (apiResponse.code == 404) {
            return null
        }
        if (apiResponse.code !in 200..299) {
            throw IllegalStateException("GitHub merespons HTTP ${apiResponse.code}")
        }
        return parseGitHubReleaseApi(apiResponse.body, repo)
    }

    private fun parseManifestJson(jsonStr: String, repo: String): AppUpdateInfo {
        val obj = JSONObject(jsonStr)
        val versionCode = obj.optInt("versionCode", 0)
        val buildNum = obj.optInt("buildNumber", (versionCode - 10).coerceAtLeast(0))
        val versionName = obj.optString("versionName", "2.1.$buildNum")
        val commitSha = obj.optString("commitSha", "")
        val branch = obj.optString("branch", "main")
        val publishedAt = obj.optString("publishedAt", "")
        val apkUrl = obj.optString("apkUrl").ifBlank {
            "https://github.com/$repo/releases/download/$TAG_LATEST_DEBUG/RobitIsland-debug.apk"
        }
        val apkSizeBytes = obj.optLong("apkSizeBytes", 0L)
        val title = obj.optString("releaseNotesTitle", "Robit Island v$versionName")
        val changelogArr = obj.optJSONArray("changelog") ?: JSONArray()
        val changelog = buildList {
            for (i in 0 until changelogArr.length()) {
                val item = changelogArr.optString(i).trim()
                if (item.isNotEmpty()) add(item)
            }
        }
        val rawNotes = obj.optString("rawNotes", "")

        return AppUpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            buildNumber = buildNum,
            commitSha = commitSha,
            branch = branch,
            publishedAt = publishedAt,
            apkUrl = apkUrl,
            apkSizeBytes = apkSizeBytes,
            releaseNotesTitle = title,
            changelog = if (changelog.isNotEmpty()) {
                changelog
            } else {
                listOf("Pembaruan build otomatis #$buildNum")
            },
            rawNotes = rawNotes
        )
    }

    private fun parseGitHubReleaseApi(jsonStr: String, repo: String): AppUpdateInfo? {
        val obj = JSONObject(jsonStr)
        val body = obj.optString("body", "")
        val publishedAt = obj.optString("published_at", "")
        val assets = obj.optJSONArray("assets") ?: JSONArray()

        var apkUrl = ""
        var apkSize = 0L
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            if (name.equals("RobitIsland-debug.apk", ignoreCase = true)) {
                apkUrl = asset.optString("browser_download_url", "")
                apkSize = asset.optLong("size", 0L)
                break
            }
            if (apkUrl.isBlank() && name.endsWith(".apk", ignoreCase = true)) {
                apkUrl = asset.optString("browser_download_url", "")
                apkSize = asset.optLong("size", 0L)
            }
        }
        if (apkUrl.isBlank()) {
            apkUrl = "https://github.com/$repo/releases/download/$TAG_LATEST_DEBUG/RobitIsland-debug.apk"
        }

        val buildMatch = Regex("""#(\d+)""").find(body)
        val buildNum = buildMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
        val commitMatch = Regex("""commit\s+`?([a-fA-F0-9]{6,12})`?""").find(body)
        val commitSha = commitMatch?.groupValues?.getOrNull(1).orEmpty()

        val bulletLines = body.lines()
            .map { it.trim() }
            .filter { it.startsWith("- ") || it.startsWith("* ") }
            .map { it.drop(2).trim() }
            .filter { it.isNotEmpty() }

        return AppUpdateInfo(
            versionCode = buildNum + 10,
            versionName = "2.1.$buildNum",
            buildNumber = buildNum,
            commitSha = commitSha,
            branch = "main",
            publishedAt = publishedAt,
            apkUrl = apkUrl,
            apkSizeBytes = apkSize,
            releaseNotesTitle = obj.optString("name", "Robit Island Build #$buildNum"),
            changelog = if (bulletLines.isNotEmpty()) {
                bulletLines
            } else {
                listOf(body.ifBlank { "Pembaruan build otomatis #$buildNum dari GitHub Actions" })
            },
            rawNotes = body
        )
    }

    private fun downloadApkToCache(
        context: Context,
        info: AppUpdateInfo,
        repo: String
    ): File {
        val updateDir = File(context.cacheDir, "updates").apply {
            if (exists()) {
                listFiles()?.forEach { it.delete() }
            }
            mkdirs()
        }
        val targetFile = File(updateDir, "RobitIsland-update.apk")

        val conn = openFollowedConnection(
            urlStr = info.apkUrl,
            extraHeaders = mapOf("Accept" to "application/vnd.android.package-archive")
        )
        try {
            val responseCode = conn.responseCode
            if (responseCode !in 200..299) {
                throw IllegalStateException("HTTP $responseCode saat mengunduh APK")
            }
            val contentLength = conn.contentLengthLong.takeIf { it > 0L } ?: info.apkSizeBytes

            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(8192)
                    var totalRead = 0L
                    var lastEmitTime = 0L

                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        totalRead += read

                        val now = System.currentTimeMillis()
                        if (now - lastEmitTime >= 150L) {
                            lastEmitTime = now
                            val pct = if (contentLength > 0L) {
                                ((totalRead * 100L) / contentLength).toInt().coerceIn(0, 99)
                            } else {
                                0
                            }
                            _status.value = AppUpdateStatus.UpdateAvailable(
                                info = info,
                                repoSlug = repo,
                                isDownloading = true,
                                downloadProgress = pct,
                                downloadedBytes = totalRead,
                                totalBytes = contentLength
                            )
                        }
                    }
                    output.flush()
                }
            }
        } finally {
            conn.disconnect()
        }

        if (!targetFile.exists() || targetFile.length() < 64_000L) {
            throw IllegalStateException("Berkas APK hasil unduhan tidak lengkap")
        }
        return targetFile
    }

    private data class HttpResponse(val code: Int, val body: String)

    private fun httpGetString(
        urlStr: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): HttpResponse {
        val conn = openFollowedConnection(urlStr, extraHeaders)
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            HttpResponse(code, body)
        } finally {
            conn.disconnect()
        }
    }

    private fun openFollowedConnection(
        urlStr: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): HttpURLConnection {
        var currentUrl = urlStr
        val initialHost = URL(urlStr).host
        repeat(6) {
            val parsedUrl = URL(currentUrl)
            val sameHost = parsedUrl.host.equals(initialHost, ignoreCase = true)
            val conn = (parsedUrl.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 20_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "RobitIsland-Android/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Cache-Control", "no-cache")
                if (sameHost) {
                    extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
                }
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect tanpa lokasi tujuan")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Terlalu banyak pengalihan URL")
    }

    private fun postUpdateNotification(context: Context, info: AppUpdateInfo) {
        if (!PermissionHelper.hasPostNotificationsPermission(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val channel = NotificationChannel(
            UPDATE_CHANNEL_ID,
            context.getString(R.string.update_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.update_channel_desc)
        }
        manager.createNotificationChannel(channel)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_UPDATE_DIALOG, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            UPDATE_NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val summaryLine = info.changelog.firstOrNull().orEmpty()
        val bigText = buildString {
            append("Versi ${info.versionName} (Build #${info.buildNumber}) siap dipasang langsung tanpa uninstall.\n\n")
            append("Yang diperbarui:\n")
            info.changelog.take(5).forEach { item ->
                append("• ").append(item).append('\n')
            }
        }.trim()

        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_island_status)
            .setContentTitle("${context.getString(R.string.update_notif_title)} (v${info.versionName})")
            .setContentText(summaryLine.ifBlank { "Ketuk untuk melihat perubahan & memasang update" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(UPDATE_NOTIF_ID, notification)
    }

    const val EXTRA_OPEN_UPDATE_DIALOG = "extra_open_update_dialog"
}
