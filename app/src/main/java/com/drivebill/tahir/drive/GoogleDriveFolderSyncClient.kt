package com.drivebill.tahir.drive

import com.drivebill.tahir.data.DriveBillDatabase
import com.drivebill.tahir.data.Invoice
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

    private suspend fun findFolder(token: String, name: String, parentId: String? = null): String? = withContext(Dispatchers.IO) {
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
            null
        }
    }

    private suspend fun findOrCreateFolder(token: String, name: String, parentId: String? = null): String? = withContext(Dispatchers.IO) {
        val existing = findFolder(token, name, parentId)
        if (existing != null) return@withContext existing
        val safeName = name.replace("'", "")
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

    private suspend fun deleteDriveItemById(token: String, fileId: String): Boolean = withContext(Dispatchers.IO) {
        val delReq = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId")
            .addHeader("Authorization", "Bearer $token")
            .delete()
            .build()
        http.newCall(delReq).execute().use { it.isSuccessful }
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
                val safeClientFolder = latestInvoice.folderPath.substringAfterLast("/").ifBlank {
                    latestInvoice.customerName.trim().replace(Regex("[^A-Za-z0-9_ -]"), "").replace(" ", "_").ifBlank { "Client" }
                }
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

    suspend fun renameClientFolder(token: String, rootName: String, oldFolderName: String, newFolderName: String): Boolean = withContext(Dispatchers.IO) {
        if (oldFolderName == newFolderName) return@withContext true
        val rootId = findFolder(token, rootName) ?: return@withContext false
        val clientsRootId = findFolder(token, "Regular_Clients", rootId) ?: return@withContext false
        val oldId = findFolder(token, oldFolderName, clientsRootId) ?: return@withContext ensureClientFolder(token, rootName, newFolderName)
        val metaJson = gson.toJson(mapOf("name" to newFolderName.replace("'", "")))
        val patchReq = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$oldId")
            .addHeader("Authorization", "Bearer $token")
            .patch(metaJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        http.newCall(patchReq).execute().use { it.isSuccessful }
    }

    suspend fun deleteClientFolder(token: String, rootName: String, clientFolderName: String): Boolean = withContext(Dispatchers.IO) {
        val rootId = findFolder(token, rootName) ?: return@withContext true
        val clientsRootId = findFolder(token, "Regular_Clients", rootId) ?: return@withContext true
        val folderId = findFolder(token, clientFolderName, clientsRootId) ?: return@withContext true
        deleteDriveItemById(token, folderId)
    }

    suspend fun deleteBillFile(token: String, rootName: String, invoice: Invoice): Boolean = withContext(Dispatchers.IO) {
        val rootId = findFolder(token, rootName) ?: return@withContext true
        val parentFolderId = if (invoice.isWalkIn) {
            findFolder(token, "WalkIn_Direct_Bills", rootId)
        } else {
            val clientsRootId = findFolder(token, "Regular_Clients", rootId) ?: return@withContext true
            val folderName = invoice.folderPath.substringAfterLast("/").ifBlank {
                invoice.customerName.trim().replace(Regex("[^A-Za-z0-9_ -]"), "").replace(" ", "_").ifBlank { "Client" }
            }
            findFolder(token, folderName, clientsRootId)
        } ?: return@withContext true

        val billFileName = "${invoice.number}_${invoice.date}.json".replace("'", "")
        val q = URLEncoder.encode("name='$billFileName' and '$parentFolderId' in parents and trashed=false", "UTF-8")
        val findReq = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id)")
            .addHeader("Authorization", "Bearer $token")
            .build()
        var fileId: String? = null
        http.newCall(findReq).execute().use { res ->
            if (res.isSuccessful) {
                val files = JsonParser.parseString(res.body?.string() ?: "{}").asJsonObject.getAsJsonArray("files")
                if (files != null && files.size() > 0) {
                    fileId = files[0].asJsonObject.get("id").asString
                }
            }
        }
        val id = fileId ?: return@withContext true
        deleteDriveItemById(token, id)
    }

    suspend fun deleteDriveRootFolder(token: String, rootName: String): Boolean = withContext(Dispatchers.IO) {
        val id = findFolder(token, rootName) ?: return@withContext true
        deleteDriveItemById(token, id)
    }

    suspend fun restoreMasterBackupFromDrive(token: String, rootName: String = "DriveBill_Data"): DriveBillDatabase? = withContext(Dispatchers.IO) {
        runCatching {
            val rootId = findFolder(token, rootName) ?: return@withContext null
            val stockFolderId = findFolder(token, "Stock_And_Settings", rootId) ?: return@withContext null
            val q = URLEncoder.encode("name='master_backup.json' and '$stockFolderId' in parents and trashed=false", "UTF-8")
            val findReq = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id,name)")
                .addHeader("Authorization", "Bearer $token")
                .build()
            var fileId: String? = null
            http.newCall(findReq).execute().use { res ->
                if (res.isSuccessful) {
                    val files = JsonParser.parseString(res.body?.string() ?: "{}").asJsonObject.getAsJsonArray("files")
                    if (files != null && files.size() > 0) {
                        fileId = files[0].asJsonObject.get("id").asString
                    }
                }
            }
            val id = fileId ?: return@withContext null
            val dlReq = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$id?alt=media")
                .addHeader("Authorization", "Bearer $token")
                .build()
            http.newCall(dlReq).execute().use { res ->
                if (!res.isSuccessful) return@withContext null
                val json = res.body?.string().orEmpty()
                if (json.isBlank()) return@withContext null
                gson.fromJson(json, DriveBillDatabase::class.java)
            }
        }.getOrNull()
    }

    private suspend fun listChildren(token: String, parentId: String, mimeFilter: String? = null): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val filter = if (mimeFilter != null) " and mimeType='$mimeFilter'" else ""
        val q = URLEncoder.encode("'$parentId' in parents and trashed=false$filter", "UTF-8")
        val req = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?q=$q&pageSize=1000&fields=files(id,name,mimeType)")
            .addHeader("Authorization", "Bearer $token")
            .build()
        val out = mutableListOf<Pair<String, String>>()
        runCatching {
            http.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val arr = JsonParser.parseString(res.body?.string() ?: "{}").asJsonObject.getAsJsonArray("files")
                    arr?.forEach { elem ->
                        val o = elem.asJsonObject
                        val id = o.get("id")?.asString.orEmpty()
                        val name = o.get("name")?.asString.orEmpty()
                        if (id.isNotBlank() && name.isNotBlank()) out.add(id to name)
                    }
                }
            }
        }
        out
    }

    private suspend fun downloadTextById(token: String, fileId: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                .addHeader("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { res ->
                if (res.isSuccessful) res.body?.string() else null
            }
        }.getOrNull()
    }

    suspend fun rebuildDatabaseFromDriveFolders(token: String, baseDb: DriveBillDatabase): DriveBillDatabase? = withContext(Dispatchers.IO) {
        runCatching {
            val rootId = findFolder(token, baseDb.business.driveRootFolder) ?: return@withContext null
            val recoveredInvoices = linkedMapOf<String, Invoice>()
            val recoveredCustomers = linkedMapOf<String, com.drivebill.tahir.data.Customer>()
            var recoveredProducts = baseDb.products
            var recoveredBusiness = baseDb.business

            // Seed with existing local records
            baseDb.customers.forEach { if (it.id.isNotBlank()) recoveredCustomers[it.id] = it }
            baseDb.invoices.forEach { if (it.id.isNotBlank()) recoveredInvoices[it.id] = it }

            // 1. Try Stock_And_Settings/stock_and_profile.json (only adopt non-empty data)
            findFolder(token, "Stock_And_Settings", rootId)?.let { stockFolderId ->
                val files = listChildren(token, stockFolderId)
                files.firstOrNull { it.second == "stock_and_profile.json" }?.let { (fid, _) ->
                    downloadTextById(token, fid)?.let { raw ->
                        runCatching {
                            val obj = JsonParser.parseString(raw).asJsonObject
                            obj.getAsJsonArray("products")?.let { pArr ->
                                if (pArr.size() > 0 && recoveredProducts.isEmpty()) {
                                    recoveredProducts = pArr.mapNotNull { runCatching { gson.fromJson(it, com.drivebill.tahir.data.Product::class.java) }.getOrNull() }
                                }
                            }
                            obj.getAsJsonArray("customers")?.let { cArr ->
                                cArr.forEach { ce ->
                                    runCatching { gson.fromJson(ce, com.drivebill.tahir.data.Customer::class.java) }.getOrNull()?.let { c ->
                                        if (c.id.isNotBlank()) recoveredCustomers.putIfAbsent(c.id, c)
                                    }
                                }
                            }
                            obj.getAsJsonObject("business")?.let { bObj ->
                                runCatching { gson.fromJson(bObj, com.drivebill.tahir.data.BusinessProfile::class.java) }.getOrNull()?.let { b ->
                                    if (recoveredBusiness.shopName == "My Shop" && b.shopName.isNotBlank()) {
                                        recoveredBusiness = b
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Scan WalkIn_Direct_Bills/ for every individual invoice JSON
            findFolder(token, "WalkIn_Direct_Bills", rootId)?.let { walkInId ->
                listChildren(token, walkInId).filter { it.second.endsWith(".json", ignoreCase = true) }.forEach { (fid, _) ->
                    downloadTextById(token, fid)?.let { raw ->
                        runCatching { gson.fromJson(raw, Invoice::class.java) }.getOrNull()?.let { inv ->
                            if (inv.id.isNotBlank() && inv.number.isNotBlank()) {
                                recoveredInvoices[inv.id] = inv
                            }
                        }
                    }
                }
            }

            // 3. Scan Regular_Clients/<ClientFolder>/ for every client's invoices & rebuild missing customers
            findFolder(token, "Regular_Clients", rootId)?.let { clientsRootId ->
                val folders = listChildren(token, clientsRootId, "application/vnd.google-apps.folder")
                for ((folderId, folderName) in folders) {
                    val files = listChildren(token, folderId).filter { it.second.endsWith(".json", ignoreCase = true) }
                    for ((fid, _) in files) {
                        downloadTextById(token, fid)?.let { raw ->
                            runCatching { gson.fromJson(raw, Invoice::class.java) }.getOrNull()?.let { inv ->
                                if (inv.id.isNotBlank() && inv.number.isNotBlank()) {
                                    recoveredInvoices[inv.id] = inv
                                    val cid = inv.customerId.ifBlank { "cust_${folderName.lowercase()}" }
                                    if (!recoveredCustomers.containsKey(cid)) {
                                        recoveredCustomers[cid] = com.drivebill.tahir.data.Customer(
                                            id = cid,
                                            name = inv.customerName.ifBlank { folderName.replace("_", " ") },
                                            phone = inv.customerPhone,
                                            folderName = folderName
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val finalInvoices = recoveredInvoices.values.sortedByDescending { it.createdAtMillis }
            if (finalInvoices.isEmpty() && recoveredCustomers.isEmpty() && recoveredProducts.isEmpty()) {
                return@withContext null
            }

            DriveBillDatabase(
                business = recoveredBusiness,
                customers = recoveredCustomers.values.toList(),
                products = recoveredProducts,
                invoices = finalInvoices,
                lastUpdatedMillis = System.currentTimeMillis()
            )
        }.getOrNull()
    }
}
