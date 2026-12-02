package com.example.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private const val TAG = "AppUpdateRepository"
private const val LATEST_RELEASE_API_URL =
    "https://api.github.com/repos/Saurabhyadav91/OMNIX-AI/releases/latest"

data class AppReleaseInfo(
    val tagName: String,
    val title: String,
    val notes: String,
    val downloadUrl: String,
    val releasePageUrl: String,
    val buildNumber: Int,
    val publishedAtMillis: Long
)

sealed interface AppUpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : AppUpdateCheckResult
    data class UpToDate(val latestRelease: AppReleaseInfo?) : AppUpdateCheckResult
    data object NoReleasesYet : AppUpdateCheckResult
    data class Error(val message: String) : AppUpdateCheckResult
}

class AppUpdateRepository(context: Context) {

    private val appContext = context.applicationContext

    suspend fun checkForUpdates(): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(LATEST_RELEASE_API_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "OMNIX-Android/${BuildConfig.VERSION_NAME}")
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext AppUpdateCheckResult.NoReleasesYet
            }
            if (code !in 200..299) {
                return@withContext AppUpdateCheckResult.Error("GitHub API returned HTTP $code")
            }

            val bodyText = BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                reader.readText()
            }
            val json = JSONObject(bodyText)
            val tagName = json.optString("tag_name").trim()
            val htmlUrl = json.optString("html_url").trim()
                .ifEmpty { "https://github.com/Saurabhyadav91/OMNIX-AI/releases/latest" }
            val title = json.optString("name").trim().ifEmpty { tagName.ifEmpty { "OMNIX Update" } }
            val notes = json.optString("body").trim()
            val publishedAtMillis = parseIsoUtcMillis(json.optString("published_at"))

            var apkAssetUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    val downloadUrl = asset.optString("browser_download_url").trim()
                    if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotEmpty()) {
                        apkAssetUrl = downloadUrl
                        break
                    }
                }
            }

            val buildNumber = Regex("""-b(\d+)""").find(tagName)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val release = AppReleaseInfo(
                tagName = tagName,
                title = title,
                notes = notes,
                downloadUrl = apkAssetUrl ?: htmlUrl,
                releasePageUrl = htmlUrl,
                buildNumber = buildNumber,
                publishedAtMillis = publishedAtMillis
            )

            val hasUpdate = isReleaseNewer(release)
            if (hasUpdate) {
                AppUpdateCheckResult.UpdateAvailable(release)
            } else {
                AppUpdateCheckResult.UpToDate(release)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Update check failed", e)
            AppUpdateCheckResult.Error(e.localizedMessage ?: "Unable to check for updates.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun isReleaseNewer(release: AppReleaseInfo): Boolean {
        val localCiBuild = BuildConfig.CI_BUILD_NUMBER
        if (localCiBuild > 0 && release.buildNumber > 0) {
            return release.buildNumber > localCiBuild
        }
        val installedUpdateMillis = readInstalledUpdateMillis()
        if (release.publishedAtMillis > 0L && installedUpdateMillis > 0L) {
            return release.publishedAtMillis > (installedUpdateMillis + 5 * 60_000L)
        }
        return false
    }

    private fun readInstalledUpdateMillis(): Long {
        return try {
            val pm = appContext.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(appContext.packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(appContext.packageName, 0)
            }
            info.lastUpdateTime
        } catch (_: Exception) {
            0L
        }
    }

    private fun parseIsoUtcMillis(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        return try {
            val normalized = raw.trim().replace(Regex("""\.\d+Z$"""), "Z")
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            parser.parse(normalized)?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }
}
