package com.drivebill.tahir.firebase

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.drivebill.tahir.data.PendingPayment
import com.drivebill.tahir.data.SubscriptionPlan
import com.drivebill.tahir.data.SupportConfig
import com.drivebill.tahir.data.UserSubscription
import com.google.gson.Gson
import com.google.gson.JsonParser
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlin.random.Random

class FirebaseRtdbClient {
    companion object {
        const val DB_BASE_URL = "https://zeta-edd06-default-rtdb.firebaseio.com"

        fun emailToKey(email: String): String {
            return email.lowercase().replace(".", "_dot_").replace("@", "_at_").replace(Regex("[^a-z0-9_]"), "_")
        }
    }

    private val gson = Gson()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchSupportConfig(): SupportConfig = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$DB_BASE_URL/drivebill/config/support.json").get().build()
            http.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.isSuccessful && body.isNotBlank() && body != "null") {
                    gson.fromJson(body, SupportConfig::class.java) ?: SupportConfig()
                } else {
                    SupportConfig()
                }
            }
        } catch (_: Exception) {
            SupportConfig()
        }
    }

    suspend fun fetchDynamicPlans(): List<SubscriptionPlan> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$DB_BASE_URL/drivebill/plans.json").get().build()
            http.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful || body.isBlank() || body == "null") {
                    return@withContext defaultFallbackPlans()
                }
                val root = JsonParser.parseString(body)
                val list = mutableListOf<SubscriptionPlan>()
                if (root.isJsonObject) {
                    root.asJsonObject.entrySet().forEach { (_, v) ->
                        runCatching { gson.fromJson(v, SubscriptionPlan::class.java) }.getOrNull()?.let {
                            if (it.active) list.add(it)
                        }
                    }
                } else if (root.isJsonArray) {
                    root.asJsonArray.forEach { v ->
                        runCatching { gson.fromJson(v, SubscriptionPlan::class.java) }.getOrNull()?.let {
                            if (it.active) list.add(it)
                        }
                    }
                }
                if (list.isEmpty()) defaultFallbackPlans() else list.sortedBy { it.priceInr }
            }
        } catch (_: Exception) {
            defaultFallbackPlans()
        }
    }

    suspend fun fetchUserSubscription(email: String, displayName: String, freeTrialDays: Int): UserSubscription = withContext(Dispatchers.IO) {
        val key = emailToKey(email)
        try {
            val req = Request.Builder().url("$DB_BASE_URL/drivebill/users/$key.json").get().build()
            http.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.isSuccessful && body.isNotBlank() && body != "null") {
                    val sub = gson.fromJson(body, UserSubscription::class.java)
                    if (sub != null) return@withContext sub
                }
            }
            val initial = if (freeTrialDays > 0) {
                UserSubscription(
                    email = email,
                    displayName = displayName,
                    planId = "trial",
                    planName = "$freeTrialDays-Day Free Trial",
                    status = "TRIAL",
                    expiryMillis = System.currentTimeMillis() + freeTrialDays * 86_400_000L
                )
            } else {
                UserSubscription(email = email, displayName = displayName, status = "NONE")
            }
            val putReq = Request.Builder()
                .url("$DB_BASE_URL/drivebill/users/$key.json")
                .put(gson.toJson(initial).toRequestBody(jsonType))
                .build()
            http.newCall(putReq).execute().close()
            initial
        } catch (_: Exception) {
            UserSubscription(email = email, displayName = displayName, status = "NONE")
        }
    }

    suspend fun createPendingPlanOrder(
        email: String,
        displayName: String,
        plan: SubscriptionPlan
    ): PendingPayment = withContext(Dispatchers.IO) {
        val orderId = "ORD${System.currentTimeMillis().toString().takeLast(6)}${Random.nextInt(10, 99)}"
        // Add unique paise (.01 to .99) so Admin UPI Listener can 100% uniquely match exact payment even without order note
        val paise = Random.nextInt(1, 99)
        val uniqueAmt = ((plan.priceInr * 100 + paise) / 100.0 * 100.0).roundToInt() / 100.0
        val payment = PendingPayment(
            orderId = orderId,
            userEmail = email,
            userEmailKey = emailToKey(email),
            userName = displayName,
            planId = plan.id,
            planName = plan.name,
            durationDays = plan.durationDays,
            baseAmount = plan.priceInr,
            uniqueAmount = uniqueAmt,
            status = "PENDING",
            createdAt = System.currentTimeMillis()
        )
        runCatching {
            val req = Request.Builder()
                .url("$DB_BASE_URL/drivebill/pending_payments/$orderId.json")
                .put(gson.toJson(payment).toRequestBody(jsonType))
                .build()
            http.newCall(req).execute().close()
        }
        payment
    }

    private fun defaultFallbackPlans(): List<SubscriptionPlan> = listOf(
        SubscriptionPlan("monthly", "Monthly Pro", 99, 30, "", "Full Drive sync, Client Folders & WhatsApp Auto-Send", true),
        SubscriptionPlan("yearly", "Yearly Pro", 799, 365, "Popular", "Save 33% · Unlimited Bills & Priority OTA Updates", true),
        SubscriptionPlan("lifetime", "Lifetime Pro", 1999, 36500, "Best Value", "One-time payment · All Future Pro Features", true)
    )
}
