package com.drivebill.tahir.ota

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.drivebill.tahir.BuildConfig
import com.drivebill.tahir.data.OtaReleaseInfo
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

object DriveBillUpdater {
    private const val UPDATE_JSON_URL = "https://github.com/tahirsiddique4188-arch/Drive_Bill/releases/download/latest/update.json"
    private const val RELEASES_API = "https://api.github.com/repos/tahirsiddique4188-arch/Drive_Bill/releases/latest"
    private const val USER_AGENT = "DriveBill-Updater/${BuildConfig.VERSION_NAME}"

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = remote.removePrefix("v").removePrefix("V").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val cParts = current.removePrefix("v").removePrefix("V").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val cv = cParts.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    suspend fun checkForUpdate(): OtaReleaseInfo = withContext(Dispatchers.IO) {
        try {
            // 1. Check direct update.json from GitHub latest release
            runCatching {
                val uReq = Request.Builder()
                    .url("$UPDATE_JSON_URL?t=${System.currentTimeMillis()}")
                    .addHeader("User-Agent", USER_AGENT)
                    .addHeader("Cache-Control", "no-cache")
                    .build()
                http.newCall(uReq).execute().use { res ->
                    if (res.isSuccessful) {
                        val obj = JsonParser.parseString(res.body?.string() ?: "{}").asJsonObject
                        val vc = obj.get("versionCode")?.asInt ?: 0
                        val vn = obj.get("versionName")?.asString.orEmpty()
                        val apkUrl = obj.get("apkUrl")?.asString.orEmpty().trim()
                        val notes = obj.get("notes")?.asString.orEmpty()
                        val hasNewer = (vc > BuildConfig.VERSION_CODE) || (vn.isNotBlank() && isNewerVersion(vn, BuildConfig.VERSION_NAME))
                        if (hasNewer && apkUrl.isNotBlank()) {
                            return@withContext OtaReleaseInfo(tagName = vn.ifBlank { "v$vc" }, apkDownloadUrl = apkUrl, releaseNotes = notes, hasUpdate = true)
                        }
                    }
                }
            }
            // 2. Fallback to GitHub Releases API
            val req = Request.Builder()
                .url(RELEASES_API)
                .addHeader("Accept", "application/vnd.github+json")
                .addHeader("User-Agent", USER_AGENT)
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext OtaReleaseInfo()
                val obj = JsonParser.parseString(res.body?.string() ?: "{}").asJsonObject
                val tag = obj.get("tag_name")?.asString?.removePrefix("v")?.removePrefix("V") ?: ""
                val notes = obj.get("body")?.asString ?: ""
                var apkUrl = ""
                obj.getAsJsonArray("assets")?.forEach { elem ->
                    val asset = elem.asJsonObject
                    val name = asset.get("name")?.asString.orEmpty()
                    if (name.endsWith(".apk", ignoreCase = true) && apkUrl.isBlank()) {
                        apkUrl = asset.get("browser_download_url")?.asString.orEmpty().trim()
                    }
                }
                val isNewer = tag.isNotBlank() && isNewerVersion(tag, BuildConfig.VERSION_NAME) && apkUrl.isNotBlank()
                OtaReleaseInfo(tagName = tag, apkDownloadUrl = apkUrl, releaseNotes = notes, hasUpdate = isNewer)
            }
        } catch (_: Exception) {
            OtaReleaseInfo()
        }
    }

    suspend fun downloadAndInstallApk(context: Context, apkUrl: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cleanUrl = apkUrl.trim()
        if (cleanUrl.isBlank()) return@withContext false to "Invalid update URL"

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                withContext(Dispatchers.Main) {
                    context.startActivity(permIntent)
                }
                return@withContext false to "Please allow 'Install unknown apps', then tap Install again."
            }

            val outFile = File(context.cacheDir, "drivebill_ota_update.apk")
            if (outFile.exists()) outFile.delete()
            val req = Request.Builder()
                .url(cleanUrl)
                .addHeader("User-Agent", USER_AGENT)
                .addHeader("Accept", "application/octet-stream,application/vnd.android.package-archive,*/*")
                .build()
            val code = http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use res.code
                val body = res.body ?: return@use -1
                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                }
                res.code
            }
            if (code !in 200..299 || !outFile.exists() || outFile.length() < 100_000L) {
                // Fallback: open direct download link in browser
                withContext(Dispatchers.Main) {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
                return@withContext false to "HTTP $code — Opening download in browser"
            }

            val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(installIntent)
            }
            true to "Update downloaded! Installing..."
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            false to "Download error (${e.message?.take(40) ?: "unknown"}) — opened in browser"
        }
    }
}
