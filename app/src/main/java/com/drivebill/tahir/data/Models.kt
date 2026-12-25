package com.drivebill.tahir.data

data class BusinessProfile(
    val shopName: String = "My Shop",
    val phone: String = "",
    val gstin: String = "",
    val address: String = "",
    val upiId: String = "",
    val paymentQrUrl: String = "",
    val qrSourceMode: String = "AUTO", // "AUTO", "UPI", or "URL"
    val billTemplateId: String = "modern_navy",
    val logoPath: String? = null,
    val signaturePath: String? = null,
    val billDescription: String = "Thank you for your business. Goods once sold will not be returned.",
    val brandedBillDefault: Boolean = true,
    val defaultBillFormat: String = "IMAGE", // "PDF" or "IMAGE"
    val gstEnabledByDefault: Boolean = true,
    val invoicePrefix: String = "DB-",
    val nextInvoiceNumber: Int = 1001,
    val driveRootFolder: String = "DriveBill_Data",
    val dueAutoSendEnabled: Boolean = true,
    val dueReminderIntervalDays: Int = 7,
    val dueReminderHour: Int = 10,
    val dueReminderMinute: Int = 0,
    val dueReminderTemplate: String = "Hello {name}, friendly payment reminder from {shop}. Your pending balance is Rs {amount}.{upi} Thank you!",
    val qrStandeeDesignId: String = "obsidian_gold",
    val customQrPhotoPath: String? = null
) {
    fun formatDueReminder(customerName: String, dueAmount: Double): String {
        val upiPart = if (upiId.isNotBlank()) " UPI ID: $upiId" else ""
        val tpl = dueReminderTemplate.ifBlank {
            "Hello {name}, friendly payment reminder from {shop}. Your pending balance is Rs {amount}.{upi} Thank you!"
        }
        return tpl
            .replace("{name}", customerName)
            .replace("{shop}", shopName.ifBlank { "Our Shop" })
            .replace("{amount}", "%.2f".format(dueAmount))
            .replace("{upi}", upiPart)
    }
}

data class Customer(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val folderName: String = "",
    val lastReminderMillis: Long = 0L
)

data class Product(
    val id: String = "",
    val name: String = "",
    val sku: String = "",
    val unit: String = "Pcs",
    val description: String = "",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val gstRate: Double = 12.0,
    val stock: Int = 0,
    val hasImage: Boolean = false,
    val localImagePath: String? = null
)

data class InvoiceLineItem(
    val productId: String = "",
    val name: String = "",
    val description: String = "",
    val unit: String = "Pcs",
    val qty: Int = 1,
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val gstRate: Double = 0.0
)

data class Invoice(
    val id: String = "",
    val number: String = "",
    val date: String = "",
    val isWalkIn: Boolean = true,
    val customerId: String = "",
    val customerName: String = "Walk-In Customer",
    val customerPhone: String = "",
    val folderPath: String = "/WalkIn_Direct_Bills",
    val items: List<InvoiceLineItem> = emptyList(),
    val isGstBill: Boolean = true,
    val brandedStyle: Boolean = true,
    val subtotal: Double = 0.0,
    val gstAmount: Double = 0.0,
    val total: Double = 0.0,
    val paid: Double = 0.0,
    val payMode: String = "UPI",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val dueAmount: Double get() = (total - paid).coerceAtLeast(0.0)
}

data class DriveBillDatabase(
    val business: BusinessProfile = BusinessProfile(),
    val customers: List<Customer> = emptyList(),
    val products: List<Product> = emptyList(),
    val invoices: List<Invoice> = emptyList(),
    val lastUpdatedMillis: Long = System.currentTimeMillis()
)

data class SubscriptionPlan(
    val id: String = "",
    val name: String = "",
    val priceInr: Int = 49,
    val durationDays: Int = 30,
    val badge: String = "",
    val description: String = "",
    val active: Boolean = true
) {
    val isLifetimePlan: Boolean get() = durationDays >= 36500 || id.contains("lifetime", ignoreCase = true)
}

data class UserSubscription(
    val email: String = "",
    val displayName: String = "",
    val planId: String = "",
    val planName: String = "",
    val status: String = "NONE", // NONE, TRIAL, ACTIVE, LIFETIME, EXPIRED
    val expiryMillis: Long = 0L,
    val lastOrderId: String = "",
    val referralCode: String = "",
    val referredByCode: String = "",
    val referredByEmailKey: String = "",
    val verifiedReferrals: Int = 0,
    val paidReferrals: Int = 0,
    val trialUsed: Boolean = false
) {
    fun isLifetime(): Boolean = status == "LIFETIME" || planId.contains("lifetime", ignoreCase = true)

    fun isCurrentlyActive(now: Long = System.currentTimeMillis()): Boolean {
        if (status == "LIFETIME") return true
        return (status == "ACTIVE" || status == "TRIAL") && expiryMillis > now
    }

    fun daysLeft(now: Long = System.currentTimeMillis()): Int {
        if (isLifetime()) return 36500
        if (expiryMillis <= now) return 0
        return ((expiryMillis - now) / 86_400_000L).toInt().coerceAtLeast(1)
    }
}

data class PendingPayment(
    val orderId: String = "",
    val userEmail: String = "",
    val userEmailKey: String = "",
    val userName: String = "",
    val planId: String = "",
    val planName: String = "",
    val durationDays: Int = 30,
    val baseAmount: Int = 0,
    val uniqueAmount: Double = 0.0,
    val status: String = "PENDING", // PENDING, VERIFIED, REJECTED
    val createdAt: Long = System.currentTimeMillis()
)

data class SupportConfig(
    val adminUpiId: String = "",
    val adminMerchantName: String = "DriveBill Pro",
    val whatsappNumber: String = "",
    val telegramUsername: String = "",
    val phoneNumber: String = "",
    val freeTrialDays: Int = 7,
    val referralTargetActive: Int = 100,
    val referralTargetPaid: Int = 15,
    val oauthClientId: String = "",
    val oauthClientSecret: String = "",
    val cloudServerUrl: String = "https://drive-bill-payment-getway.onrender.com",
    val omniPayBaseUrl: String = "https://omnipay-gateway-pro.onrender.com",
    val omniPayApiKey: String = ""
)

data class ReferralRecord(
    val referredEmail: String = "",
    val referredName: String = "",
    val status: String = "JOINED", // JOINED, VERIFIED, PAID
    val billsCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

data class OtaReleaseInfo(
    val tagName: String = "",
    val apkDownloadUrl: String = "",
    val releaseNotes: String = "",
    val hasUpdate: Boolean = false
)
