package com.drivebill.tahir.firebase

import com.drivebill.tahir.data.PendingPayment
import com.drivebill.tahir.data.ReferralRecord
import com.drivebill.tahir.data.SubscriptionPlan
import com.drivebill.tahir.data.SupportConfig
import com.drivebill.tahir.data.UserSubscription
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

class FirebaseRtdbClient {
    companion object {
        const val DB_BASE_URL = "https://zeta-edd06-default-rtdb.firebaseio.com"

        fun emailToKey(email: String): String {
            return email.lowercase().replace(".", "_dot_").replace("@", "_at_").replace(Regex("[^a-z0-9_]"), "_")
        }

        fun generateReferralCode(email: String): String {
            val prefix = email.substringBefore("@").uppercase().filter { it.isLetterOrDigit() }.take(4).ifBlank { "USER" }
            val hash = (abs(email.lowercase().hashCode()) % 9000 + 1000).toString()
            return "DB-$prefix$hash"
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

    suspend fun fetchUserSubscription(email: String, displayName: String, freeTrialDays: Int): UserSubscription? = withContext(Dispatchers.IO) {
        val key = emailToKey(email)
        val myCode = generateReferralCode(email)
        try {
            val req = Request.Builder().url("$DB_BASE_URL/drivebill/users/$key.json").get().build()
            http.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.isSuccessful && body.isNotBlank() && body != "null") {
                    val existing = gson.fromJson(body, UserSubscription::class.java)
                    if (existing != null) {
                        val ensured = if (existing.referralCode.isBlank()) {
                            existing.copy(referralCode = myCode).also {
                                saveUserAndCode(key, it)
                            }
                        } else existing
                        return@withContext ensured
                    }
                }
            }
            val initial = UserSubscription(
                email = email,
                displayName = displayName,
                status = "NONE",
                referralCode = myCode,
                trialUsed = false
            )
            saveUserAndCode(key, initial)
            initial
        } catch (_: Exception) {
            null
        }
    }

    suspend fun activateFreeTrial(email: String, displayName: String, current: UserSubscription, trialDays: Int): UserSubscription = withContext(Dispatchers.IO) {
        val days = trialDays.coerceAtLeast(1)
        val key = emailToKey(email)
        val myCode = current.referralCode.ifBlank { generateReferralCode(email) }
        val updated = current.copy(
            email = email,
            displayName = displayName,
            planId = "trial_${days}d",
            planName = "$days-Day Free Trial",
            status = "TRIAL",
            expiryMillis = System.currentTimeMillis() + days * 86_400_000L,
            referralCode = myCode,
            trialUsed = true
        )
        saveUserAndCode(key, updated)
        updated
    }

    suspend fun applyReferralCode(myEmail: String, myName: String, current: UserSubscription, rawCode: String): Result<UserSubscription> = withContext(Dispatchers.IO) {
        val code = rawCode.trim().uppercase()
        if (code.isBlank()) return@withContext Result.failure(Exception("Enter a valid referral code"))
        if (code == current.referralCode.uppercase()) return@withContext Result.failure(Exception("You cannot use your own referral code"))
        if (current.referredByCode.isNotBlank()) return@withContext Result.failure(Exception("Referral code already applied"))

        try {
            val lookupReq = Request.Builder().url("$DB_BASE_URL/drivebill/ref_codes/$code.json").get().build()
            val referrerKey = http.newCall(lookupReq).execute().use { res ->
                val b = res.body?.string().orEmpty().trim().trim('"')
                if (res.isSuccessful && b.isNotBlank() && b != "null") b else null
            } ?: return@withContext Result.failure(Exception("Referral code not found"))

            val myKey = emailToKey(myEmail)
            if (referrerKey == myKey) return@withContext Result.failure(Exception("You cannot refer yourself"))

            val updated = current.copy(
                referredByCode = code,
                referredByEmailKey = referrerKey
            )
            saveUserAndCode(myKey, updated)

            val rec = ReferralRecord(
                referredEmail = myEmail,
                referredName = myName.ifBlank { myEmail },
                status = "JOINED",
                billsCount = 0,
                createdAt = System.currentTimeMillis()
            )
            val putRec = Request.Builder()
                .url("$DB_BASE_URL/drivebill/referrals/$referrerKey/$myKey.json")
                .put(gson.toJson(rec).toRequestBody(jsonType))
                .build()
            http.newCall(putRec).execute().close()
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Failed to apply referral code"))
        }
    }

    suspend fun reportBillCreatedForReferral(
        myEmail: String,
        myName: String,
        mySub: UserSubscription,
        totalBills: Int,
        config: SupportConfig
    ) = withContext(Dispatchers.IO) {
        val referrerKey = mySub.referredByEmailKey
        if (referrerKey.isBlank()) return@withContext
        val myKey = emailToKey(myEmail)
        runCatching {
            val recUrl = "$DB_BASE_URL/drivebill/referrals/$referrerKey/$myKey.json"
            val existingRec = http.newCall(Request.Builder().url(recUrl).get().build()).execute().use { res ->
                val b = res.body?.string().orEmpty()
                if (res.isSuccessful && b.isNotBlank() && b != "null") gson.fromJson(b, ReferralRecord::class.java) else null
            }
            val alreadyVerified = existingRec?.status == "VERIFIED" || existingRec?.status == "PAID"
            val newStatus = when {
                existingRec?.status == "PAID" -> "PAID"
                totalBills >= 3 -> "VERIFIED"
                else -> "JOINED"
            }
            val updatedRec = ReferralRecord(
                referredEmail = myEmail,
                referredName = myName.ifBlank { myEmail },
                status = newStatus,
                billsCount = totalBills,
                createdAt = existingRec?.createdAt ?: System.currentTimeMillis()
            )
            http.newCall(Request.Builder().url(recUrl).put(gson.toJson(updatedRec).toRequestBody(jsonType)).build()).execute().close()

            if (!alreadyVerified && newStatus == "VERIFIED") {
                incrementReferrerCountAndCheckLifetime(referrerKey, isPaid = false, config = config)
            }
        }
    }

    private fun incrementReferrerCountAndCheckLifetime(referrerKey: String, isPaid: Boolean, config: SupportConfig) {
        val url = "$DB_BASE_URL/drivebill/users/$referrerKey.json"
        val refUser = http.newCall(Request.Builder().url(url).get().build()).execute().use { res ->
            val b = res.body?.string().orEmpty()
            if (res.isSuccessful && b.isNotBlank() && b != "null") gson.fromJson(b, UserSubscription::class.java) else null
        } ?: return

        val newVerified = refUser.verifiedReferrals + if (!isPaid) 1 else 0
        val newPaid = refUser.paidReferrals + if (isPaid) 1 else 0
        val earnedLifetime = newVerified >= config.referralTargetActive.coerceAtLeast(1) ||
            newPaid >= config.referralTargetPaid.coerceAtLeast(1)

        val updated = if (earnedLifetime && !refUser.isLifetime()) {
            refUser.copy(
                verifiedReferrals = newVerified,
                paidReferrals = newPaid,
                planId = "lifetime_ref_reward",
                planName = "Lifetime (Referral Reward)",
                status = "LIFETIME",
                expiryMillis = System.currentTimeMillis() + 36500L * 86_400_000L
            )
        } else {
            refUser.copy(verifiedReferrals = newVerified, paidReferrals = newPaid)
        }
        http.newCall(Request.Builder().url(url).put(gson.toJson(updated).toRequestBody(jsonType)).build()).execute().close()
    }

    private fun saveUserAndCode(key: String, sub: UserSubscription) {
        runCatching {
            val putReq = Request.Builder()
                .url("$DB_BASE_URL/drivebill/users/$key.json")
                .put(gson.toJson(sub).toRequestBody(jsonType))
                .build()
            http.newCall(putReq).execute().close()

            if (sub.referralCode.isNotBlank()) {
                val codeReq = Request.Builder()
                    .url("$DB_BASE_URL/drivebill/ref_codes/${sub.referralCode.uppercase()}.json")
                    .put(gson.toJson(key).toRequestBody(jsonType))
                    .build()
                http.newCall(codeReq).execute().close()
            }
        }
    }

    suspend fun createPendingPlanOrder(
        email: String,
        displayName: String,
        plan: SubscriptionPlan
    ): PendingPayment = withContext(Dispatchers.IO) {
        val orderId = "ORD${System.currentTimeMillis().toString().takeLast(6)}${Random.nextInt(10, 99)}"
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
        SubscriptionPlan("starter_1m", "1 Month Starter", 49, 30, "STARTER", "Unlimited bills, Drive sync & WhatsApp send", true),
        SubscriptionPlan("saver_3m", "3 Months Saver", 129, 90, "SAVE 12%", "All Pro features with 3-month validity", true),
        SubscriptionPlan("growth_6m", "6 Months Growth", 239, 180, "POPULAR", "Best for growing shops, save Rs 55", true),
        SubscriptionPlan("pro_1y", "1 Year Pro", 399, 365, "BEST VALUE", "Full year billing, HD PDF & auto backup", true),
        SubscriptionPlan("lifetime", "Lifetime Access", 1999, 36500, "ONE TIME", "Pay once, zero renewals, lifetime updates", true)
    )
}
