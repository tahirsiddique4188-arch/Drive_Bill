package com.drivebill.tahir.ota

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Intent
import androidx.core.content.FileProvider
import com.drivebill.tahir.BuildConfig
import com.drivebill.tahir.data.OtaReleaseInfo
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

object DriveBillUpdater {
    private const val UPDATE_JSON_URL = "https://github.com/tahirsiddique4188-arch/Drive_Bill/releases/download/latest/update.json"
    private const val RELEASES_API = "https://api.github.com/repos/tahirsiddique4188-arch/Drive_Bill/releases/latest"

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun checkForUpdate(): OtaReleaseInfo = withContext(Dispatchers.IO) {
        try {
            runCatching {
                val uReq = Request.Builder().url(UPDATE_JSON_URL).build()
                http.newCall(uReq).execute().use { res ->
                    if (res.isSuccessful) {
                        val obj = JsonParser.parseString(res.body?.string() ?: "{}").asJsonObject
                        val vc = obj.get("versionCode")?.asInt ?: 0
                        val vn = obj.get("versionName")?.asString.orEmpty()
                        val apkUrl = obj.get("apkUrl")?.asString.orEmpty()
                        val notes = obj.get("notes")?.asString.orEmpty()
                        if (vc > BuildConfig.VERSION_CODE && apkUrl.isNotBlank()) {
                            return@withContext OtaReleaseInfo(tagName = vn, apkDownloadUrl = apkUrl, releaseNotes = notes, hasUpdate = true)
                        }
                    }
                }
            }
            val req = Request.Builder()
                .url(RELEASES_API)
                .addHeader("Accept", "application/vnd.github+json")
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext OtaReleaseInfo()
                val obj = JsonParser.parseString(res.body?.string() ?: "{}").asJsonObject
                val tag = obj.get("tag_name")?.asString?.removePrefix("v") ?: ""
                val notes = obj.get("body")?.asString ?: ""
                var apkUrl = ""
                obj.getAsJsonArray("assets")?.forEach { elem ->
                    val asset = elem.asJsonObject
                    val name = asset.get("name")?.asString.orEmpty()
                    if (name.endsWith(".apk", ignoreCase = true) && apkUrl.isBlank()) {
                        apkUrl = asset.get("browser_download_url")?.asString.orEmpty()
                    }
                }
                val isNewer = tag.isNotBlank() && tag != BuildConfig.VERSION_NAME && apkUrl.isNotBlank()
                OtaReleaseInfo(tagName = tag, apkDownloadUrl = apkUrl, releaseNotes = notes, hasUpdate = isNewer)
            }
        } catch (_: Exception) {
            OtaReleaseInfo()
        }
    }

    suspend fun downloadAndInstallApk(context: Context, apkUrl: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val outFile = File(context.cacheDir, "drivebill_ota_update.apk")
            val req = Request.Builder().url(apkUrl).build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext false
                res.body?.byteStream()?.use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                }
            }
            val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
