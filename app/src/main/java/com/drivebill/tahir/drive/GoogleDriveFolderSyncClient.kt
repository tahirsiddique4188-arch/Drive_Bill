package com.drivebill.tahir.drive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.drivebill.tahir.data.DriveBillDatabase
import com.drivebill.tahir.data.Invoice
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class GoogleDriveFolderSyncClient {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private suspend fun findOrCreateFolder(token: String, name: String, parentId: String? = null): String? = withContext(Dispatchers.IO) {
        val safeName = name.replace("'", "")
        val parentClause = if (parentId != null) " and '$parentId' in parents" else ""
        val q = URLEncoder.encode("mimeType='application/vnd.google-apps.folder' and name='$safeName' and trashed=false$parentClause", "UTF-8")
        val searchReq = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id,name)")
            .addHeader("Authorization", "Bearer $token")
            .build()
        http.newCall(searchReq).execute().use { res ->
            if (res.isSuccessful) {
                val files = JsonParser.parseString(res.body?.string() ?: "{}").asJsonObject.getAsJsonArray("files")
                if (files != null && files.size() > 0) {
                    return@withContext files[0].asJsonObject.get("id").asString
                }
            }
        }
        val meta = mutableMapOf<String, Any>("name" to safeName, "mimeType" to "application/vnd.google-apps.folder")
        if (parentId != null) meta["parents"] = listOf(parentId)
        val createReq = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?fields=id")
            .addHeader("Authorization", "Bearer $token")
            .post(gson.toJson(meta).toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        http.newCall(createReq).execute().use { res ->
            if (res.isSuccessful) {
                JsonParser.parseString(res.body?.string() ?: "{}").asJsonObject.get("id")?.asString
            } else null
        }
    }

    private suspend fun upsertTextFile(token: String, parentId: String, fileName: String, jsonText: String): Boolean = withContext(Dispatchers.IO) {
        val safeName = fileName.replace("'", "")
        val q = URLEncoder.encode("name='$safeName' and '$parentId' in parents and trashed=false", "UTF-8")
        var existingId: String? = null
        val findReq = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id)")
            .addHeader("Authorization", "Bearer $token")
            .build()
        http.newCall(findReq).execute().use { res ->
            if (res.isSuccessful) {
                val files = JsonParser.parseString(res.body?.string() ?: "{}").asJsonObject.getAsJsonArray("files")
                if (files != null && files.size() > 0) {
                    existingId = files[0].asJsonObject.get("id").asString
                }
            }
        }
        if (existingId != null) {
            val updateReq = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files/$existingId?uploadType=media")
                .addHeader("Authorization", "Bearer $token")
                .patch(jsonText.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            http.newCall(updateReq).execute().use { it.isSuccessful }
        } else {
            val boundary = "drivebill_boundary_${System.currentTimeMillis()}"
            val metaJson = gson.toJson(mapOf("name" to safeName, "parents" to listOf(parentId), "mimeType" to "application/json"))
            val crlf = "\r\n"
            val bodyStr = buildString {
                append("--").append(boundary).append(crlf)
                append("Content-Type: application/json; charset=UTF-8").append(crlf).append(crlf)
                append(metaJson).append(crlf)
                append("--").append(boundary).append(crlf)
                append("Content-Type: application/json").append(crlf).append(crlf)
                append(jsonText).append(crlf)
                append("--").append(boundary).append("--")
            }
            val uploadReq = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
                .addHeader("Authorization", "Bearer $token")
                .post(bodyStr.toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
                .build()
            http.newCall(uploadReq).execute().use { it.isSuccessful }
        }
    }

    suspend fun syncFullVaultAndInvoice(token: String, db: DriveBillDatabase, latestInvoice: Invoice? = null): Boolean {
        val rootId = findOrCreateFolder(token, db.business.driveRootFolder) ?: return false
        val stockFolderId = findOrCreateFolder(token, "Stock_And_Settings", rootId) ?: return false
        val walkInFolderId = findOrCreateFolder(token, "WalkIn_Direct_Bills", rootId) ?: return false
        val clientsRootId = findOrCreateFolder(token, "Regular_Clients", rootId) ?: return false

        upsertTextFile(token, stockFolderId, "stock_and_profile.json", gson.toJson(mapOf("business" to db.business, "products" to db.products, "customers" to db.customers)))
        upsertTextFile(token, stockFolderId, "master_backup.json", gson.toJson(db))

        if (latestInvoice != null) {
            val billFileName = "${latestInvoice.number}_${latestInvoice.date}.json"
            if (latestInvoice.isWalkIn) {
                upsertTextFile(token, walkInFolderId, billFileName, gson.toJson(latestInvoice))
            } else {
                val safeClientFolder = latestInvoice.customerName.trim().replace(Regex("[^A-Za-z0-9_ -]"), "").replace(" ", "_").ifBlank { "Client" }
                val clientFolderId = findOrCreateFolder(token, safeClientFolder, clientsRootId)
                if (clientFolderId != null) {
                    upsertTextFile(token, clientFolderId, billFileName, gson.toJson(latestInvoice))
                }
            }
        }
        return true
    }

    suspend fun ensureClientFolder(token: String, rootName: String, clientFolderName: String): Boolean {
        val rootId = findOrCreateFolder(token, rootName) ?: return false
        val clientsRootId = findOrCreateFolder(token, "Regular_Clients", rootId) ?: return false
        return findOrCreateFolder(token, clientFolderName, clientsRootId) != null
    }

    suspend fun deleteDriveRootFolder(token: String, rootName: String): Boolean = withContext(Dispatchers.IO) {
        val safeName = rootName.replace("'", "")
        val q = URLEncoder.encode("mimeType='application/vnd.google-apps.folder' and name='$safeName' and trashed=false", "UTF-8")
        val searchReq = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id)")
            .addHeader("Authorization", "Bearer $token")
            .build()
        var rootId: String? = null
        http.newCall(searchReq).execute().use { res ->
            if (res.isSuccessful) {
                val files = JsonParser.parseString(res.body?.string() ?: "{}").asJsonObject.getAsJsonArray("files")
                if (files != null && files.size() > 0) rootId = files[0].asJsonObject.get("id").asString
            }
        }
        val id = rootId ?: return@withContext true
        val delReq = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$id")
            .addHeader("Authorization", "Bearer $token")
            .delete()
            .build()
        http.newCall(delReq).execute().use { it.isSuccessful }
    }
}
