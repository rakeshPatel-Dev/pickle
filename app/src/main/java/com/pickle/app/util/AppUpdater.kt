package com.pickle.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.pickle.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object AppUpdater {
    data class ReleaseInfo(val version: String, val apkUrl: String)

    suspend fun checkForUpdate(): ReleaseInfo? = withContext(Dispatchers.IO) {
        checkViaReleaseRedirect() ?: checkViaApi()
    }

    // GitHub's unauthenticated API is rate-limited per IP; the release page redirect is not.
    private fun checkViaReleaseRedirect(): ReleaseInfo? = runCatching {
        val endpoint = "https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            requestMethod = "HEAD"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "Pickle-Android")
        }
        try {
            val location = conn.getHeaderField("Location") ?: return@runCatching null
            val tag = location.substringAfter("/tag/", missingDelimiterValue = "")
            val version = tag.trimStart('v', 'V')
            if (version.isBlank() || !isNewer(version, BuildConfig.VERSION_NAME)) return@runCatching null
            val apkUrl = "https://github.com/${BuildConfig.GITHUB_REPO}/releases/download/$tag/pickle-release.apk"
            ReleaseInfo(version, apkUrl)
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun checkViaApi(): ReleaseInfo? = runCatching {
        val endpoint = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest"
        val body = readUrl(endpoint, "application/vnd.github+json")
        val json = JSONObject(body)
        val tag = json.optString("tag_name")
        val version = tag.trimStart('v', 'V')
        if (version.isBlank() || !isNewer(version, BuildConfig.VERSION_NAME)) return@runCatching null
        val assets = json.optJSONArray("assets") ?: return@runCatching null
        var apkUrl: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            val name = asset.optString("name")
            if (name == "pickle-release.apk") {
                apkUrl = asset.optString("browser_download_url")
                break
            }
            if (apkUrl == null && name.endsWith(".apk", ignoreCase = true)) {
                apkUrl = asset.optString("browser_download_url")
            }
        }
        apkUrl?.takeIf { it.isNotBlank() }?.let { ReleaseInfo(version, it) }
    }.getOrNull()

    suspend fun downloadApk(context: Context, url: String): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apk = File(dir, "pickle-update.apk")
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "Pickle-Android")
        }
        try {
            if (conn.responseCode !in 200..299) error("Download failed: ${conn.responseCode}")
            conn.inputStream.use { input ->
                apk.outputStream().use { output -> input.copyTo(output) }
            }
        } finally {
            conn.disconnect()
        }
        apk
    }

    fun isNewer(remote: String, current: String): Boolean {
        val r = versionParts(remote)
        val c = versionParts(current)
        for (i in 0 until maxOf(r.size, c.size)) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
    }

    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun versionParts(value: String): List<Int> =
        value.trim().split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

    private fun readUrl(url: String, accept: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", "Pickle-Android")
        }
        try {
            if (conn.responseCode !in 200..299) error("GitHub returned ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}