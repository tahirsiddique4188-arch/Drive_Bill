package com.drivebill.tahir.data

data class BusinessProfile(
    val shopName: String = "DriveBill Store",
    val phone: String = "+91 98300 00000",
    val gstin: String = "19AABCD1234F1Z5",
    val address: String = "Station Road, West Bengal",
    val upiId: String = "",
    val logoPath: String? = null,
    val signaturePath: String? = null,
    val billDescription: String = "Thank you for your business. Goods once sold will not be returned.",
    val brandedBillDefault: Boolean = true,
    val defaultBillFormat: String = "PDF", // "PDF" or "IMAGE"
    val gstEnabledByDefault: Boolean = true,
    val invoicePrefix: String = "DB-",
    val nextInvoiceNumber: Int = 1001,
    val driveRootFolder: String = "DriveBill_Data"
)

data class Customer(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val folderName: String = ""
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
    val priceInr: Int = 99,
    val durationDays: Int = 30,
    val badge: String = "",
    val description: String = "",
    val active: Boolean = true
)

data class UserSubscription(
    val email: String = "",
    val displayName: String = "",
    val planId: String = "",
    val planName: String = "",
    val status: String = "NONE", // NONE, TRIAL, ACTIVE, EXPIRED
    val expiryMillis: Long = 0L,
    val lastOrderId: String = ""
) {
    fun isCurrentlyActive(now: Long = System.currentTimeMillis()): Boolean {
        return (status == "ACTIVE" || status == "TRIAL") && expiryMillis > now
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
    val freeTrialDays: Int = 0,
    val oauthClientId: String = "",
    val oauthClientSecret: String = ""
)

data class OtaReleaseInfo(
    val tagName: String = "",
    val apkDownloadUrl: String = "",
    val releaseNotes: String = "",
    val hasUpdate: Boolean = false
)
