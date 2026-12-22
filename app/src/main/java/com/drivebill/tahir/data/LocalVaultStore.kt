package com.drivebill.tahir.data

import android.content.Context
import android.net.Uri
import com.drivebill.tahir.security.DriveBillCryptoVault
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LocalVaultStore(private val context: Context) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val prefs = context.getSharedPreferences("drivebill_v2_prefs", Context.MODE_PRIVATE)

    val rootDir: File get() = File(context.filesDir, "DriveBill_Vault").apply { if (!exists()) mkdirs() }
    val exportsDir: File get() = File(rootDir, "Exports").apply { if (!exists()) mkdirs() }
    val mediaDir: File get() = File(rootDir, "Media").apply { if (!exists()) mkdirs() }
    val databaseFile: File get() = File(rootDir, "database.enc")

    fun loadDatabase(): DriveBillDatabase {
        return try {
            if (databaseFile.exists()) {
                val plain = DriveBillCryptoVault.decrypt(databaseFile.readText(Charsets.UTF_8))
                gson.fromJson(plain, DriveBillDatabase::class.java) ?: seedDatabase()
            } else {
                seedDatabase().also { saveDatabase(it) }
            }
        } catch (_: Exception) {
            seedDatabase()
        }
    }

    fun saveDatabase(db: DriveBillDatabase) {
        val stamped = db.copy(lastUpdatedMillis = System.currentTimeMillis())
        val json = gson.toJson(stamped)
        val encrypted = try { DriveBillCryptoVault.encrypt(json) } catch (_: Exception) { json }
        val tmp = File(rootDir, "database.enc.tmp")
        tmp.writeText(encrypted, Charsets.UTF_8)
        tmp.renameTo(databaseFile)
    }

    fun toJson(obj: Any): String = gson.toJson(obj)

    fun saveImageFromUri(uri: Uri, prefix: String): File? {
        return try {
            val dest = File(mediaDir, "${prefix}_${System.currentTimeMillis()}.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            dest
        } catch (_: Exception) {
            null
        }
    }

    fun clearExportsCache(): Int {
        var deleted = 0
        exportsDir.listFiles()?.forEach { if (it.isFile && it.delete()) deleted++ }
        return deleted
    }

    fun wipeAllLocal() {
        clearExportsCache()
        mediaDir.listFiles()?.forEach { if (it.isFile) it.delete() }
        if (databaseFile.exists()) databaseFile.delete()
    }

    fun getLastSyncLabel(): String = prefs.getString("last_sync", "Not synced") ?: "Not synced"

    fun saveAuthSession(email: String, name: String, refreshToken: String) {
        val raw = "$email|||$name|||$refreshToken"
        val enc = try { DriveBillCryptoVault.encrypt(raw) } catch (_: Exception) { raw }
        prefs.edit().putString("auth_session_enc", enc).apply()
    }

    fun loadAuthSession(): Triple<String, String, String>? {
        val enc = prefs.getString("auth_session_enc", null) ?: return null
        val plain = try { DriveBillCryptoVault.decrypt(enc) } catch (_: Exception) { enc }
        val parts = plain.split("|||")
        return if (parts.size == 3 && parts[0].isNotBlank()) Triple(parts[0], parts[1], parts[2]) else null
    }

    fun clearAuthSession() {
        prefs.edit().remove("auth_session_enc").apply()
    }

    fun markSyncedNow() {
        val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        prefs.edit().putString("last_sync", fmt.format(Date())).apply()
    }

    private fun seedDatabase(): DriveBillDatabase {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return DriveBillDatabase(
            business = BusinessProfile(
                shopName = "DriveBill Store",
                phone = "+91 98300 11223",
                gstin = "19AABCD1234F1Z5",
                address = "Station Road, West Bengal"
            ),
            customers = listOf(
                Customer("cust_1", "Rahim Textiles", "+91 9831122334", "Barasat, WB", "Rahim_Textiles"),
                Customer("cust_2", "Sharma Grocers", "+91 9748811229", "Kolkata, WB", "Sharma_Grocers")
            ),
            products = listOf(
                Product("prod_1", "Cotton Formal Shirt", "SH-101", "Pcs", "Premium 40s Poplin", 620.0, 900.0, 12.0, 42, false),
                Product("prod_2", "Linen Trouser", "TR-204", "Pcs", "Slim Fit", 820.0, 1150.0, 12.0, 28, false)
            ),
            invoices = listOf(
                Invoice(
                    id = "inv_1001",
                    number = "DB-1001",
                    date = today,
                    isWalkIn = false,
                    customerId = "cust_1",
                    customerName = "Rahim Textiles",
                    customerPhone = "+91 9831122334",
                    folderPath = "/Regular_Clients/Rahim_Textiles",
                    items = listOf(InvoiceLineItem("prod_1", "Cotton Formal Shirt", "Premium 40s Poplin", "Pcs", 2, 620.0, 900.0, 12.0)),
                    isGstBill = true,
                    brandedStyle = true,
                    subtotal = 1800.0,
                    gstAmount = 216.0,
                    total = 2016.0,
                    paid = 2016.0,
                    payMode = "UPI"
                )
            )
        )
    }
}
