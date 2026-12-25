package com.drivebill.tahir.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object OmniPayClient {

    suspend fun createOrderAndPay(
        context: Context,
        baseUrl: String,
        apiKey: String,
        userEmail: String,
        amount: Double,
        planId: String = "pro",
        planDays: Int = 30
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { "https://omnipay-gateway-pro.onrender.com" }
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) error("OmniPay API key is not configured in Admin Panel")

            val conn = (URL("$cleanBase/api/v1/orders/create").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 25_000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("X-API-Key", cleanKey)
                doOutput = true
            }
            val body = JSONObject()
                .put("amount", amount)
                .put("userId", userEmail)
                .put("planId", planId)
                .put("planDays", planDays)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val raw = (if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            val json = JSONObject(raw)
            if (!json.optBoolean("ok")) error(json.optString("error", "Order failed (${conn.responseCode})"))

            val checkoutUrl = json.getJSONObject("order").getString("checkoutUrl")
            withContext(Dispatchers.Main) {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(checkoutUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
            checkoutUrl
        }
    }

    suspend fun verifySubscription(
        baseUrl: String,
        apiKey: String,
        userEmail: String
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank() || userEmail.isBlank()) return@withContext false
        val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { "https://omnipay-gateway-pro.onrender.com" }
        runCatching {
            val conn = (URL("$cleanBase/api/v1/subscriptions/verify").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("X-API-Key", cleanKey)
                doOutput = true
            }
            val body = JSONObject().put("userId", userEmail)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val raw = conn.inputStream.bufferedReader().readText()
            val json = JSONObject(raw)
            json.optBoolean("unlocked", false)
        }.getOrDefault(false)
    }
}
