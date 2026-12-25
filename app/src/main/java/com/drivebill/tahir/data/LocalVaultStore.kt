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

data class SavedAuthSession(
    val email: String = "",
    val displayName: String = "",
    val accessToken: String = "",
    val refreshToken: String = ""
)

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
        val enc = try { DriveBillCryptoVault.encrypt(json) } catch (_: Exception) { json }
        databaseFile.writeText(enc, Charsets.UTF_8)
    }

    fun saveImageFromUri(uri: Uri, prefix: String): File? {
        return try {
            val out = File(mediaDir, "${prefix}_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(out).use { output -> input.copyTo(output) }
            }
            out
        } catch (_: Exception) {
            null
        }
    }

    fun clearExportsCache(): Int {
        val files = exportsDir.listFiles() ?: return 0
        var deleted = 0
        files.forEach { if (it.delete()) deleted++ }
        return deleted
    }

    fun getLastSyncLabel(): String = prefs.getString("last_sync", "Local Ready") ?: "Local Ready"

    fun saveAuthSession(email: String, name: String, accessToken: String?, refreshToken: String) {
        val existing = loadAuthSession()
        val finalRefresh = refreshToken.ifBlank { existing?.refreshToken.orEmpty() }
        val finalAccess = accessToken?.ifBlank { existing?.accessToken.orEmpty() } ?: existing?.accessToken.orEmpty()
        val session = SavedAuthSession(
            email = email.trim(),
            displayName = name.ifBlank { existing?.displayName.orEmpty() },
            accessToken = finalAccess,
            refreshToken = finalRefresh
        )
        val raw = gson.toJson(session)
        val enc = try { DriveBillCryptoVault.encrypt(raw) } catch (_: Exception) { raw }
        prefs.edit()
            .putString("auth_session_v21", enc)
            .putString("auth_email_plain", session.email)
            .putString("auth_name_plain", session.displayName)
            .apply()
    }

    fun loadAuthSession(): SavedAuthSession? {
        val enc = prefs.getString("auth_session_v21", null)
        if (!enc.isNullOrBlank()) {
            val plain = try { DriveBillCryptoVault.decrypt(enc) } catch (_: Exception) { enc }
            val parsed = runCatching { gson.fromJson(plain, SavedAuthSession::class.java) }.getOrNull()
            if (parsed != null && parsed.email.isNotBlank()) return parsed
        }
        // Fallback to plain email/name if keystore rotated so user NEVER gets auto-logged out
        val fallbackEmail = prefs.getString("auth_email_plain", null)
        if (!fallbackEmail.isNullOrBlank()) {
            val fallbackName = prefs.getString("auth_name_plain", "") ?: ""
            return SavedAuthSession(email = fallbackEmail, displayName = fallbackName)
        }
        return null
    }

    fun saveCachedSubscription(sub: UserSubscription) {
        if (sub.email.isBlank()) return
        val raw = gson.toJson(sub)
        val enc = try { DriveBillCryptoVault.encrypt(raw) } catch (_: Exception) { raw }
        prefs.edit().putString("cached_sub_v21", enc).apply()
    }

    fun loadCachedSubscription(): UserSubscription {
        val enc = prefs.getString("cached_sub_v21", null) ?: return UserSubscription()
        val plain = try { DriveBillCryptoVault.decrypt(enc) } catch (_: Exception) { enc }
        return runCatching { gson.fromJson(plain, UserSubscription::class.java) }.getOrNull() ?: UserSubscription()
    }

    fun clearAuthSession() {
        prefs.edit()
            .remove("auth_session_v21")
            .remove("auth_email_plain")
            .remove("auth_name_plain")
            .remove("auth_session_enc")
            .remove("cached_sub_v21")
            .apply()
    }

    fun markSyncedNow() {
        val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        prefs.edit().putString("last_sync", fmt.format(Date())).apply()
    }

    private fun seedDatabase(): DriveBillDatabase {
        return DriveBillDatabase(
            business = BusinessProfile(
                shopName = "My Shop",
                phone = "",
                gstin = "",
                address = ""
            ),
            customers = emptyList(),
            products = emptyList(),
            invoices = emptyList()
        )
    }
}
