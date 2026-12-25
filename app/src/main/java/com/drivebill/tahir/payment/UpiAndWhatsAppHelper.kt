package com.drivebill.tahir.payment

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.drivebill.tahir.data.BusinessProfile
import com.drivebill.tahir.service.WhatsAppAutoSendService
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.net.URLEncoder
import java.util.Locale

data class ResolvedBillQr(
    val content: String,
    val displayLabel: String,
    val isUrl: Boolean
)

object UpiAndWhatsAppHelper {

    fun buildDynamicUpiUri(
        upiId: String,
        merchantName: String,
        amount: Double,
        note: String,
        transactionRef: String = ""
    ): String {
        // CRITICAL NPCI RULE: Never URL-encode '@' in 'pa' (VPA). Use %20 for spaces in 'pn' and 'tn'.
        val pa = upiId.trim().replace(" ", "")
        val pn = URLEncoder.encode(merchantName.ifBlank { "DriveBill" }.trim(), "UTF-8").replace("+", "%20")
        val am = String.format(Locale.US, "%.2f", amount)
        val tn = URLEncoder.encode(note.trim().ifBlank { "DriveBill Plan" }, "UTF-8").replace("+", "%20")
        val trPart = if (transactionRef.isNotBlank()) {
            "&tr=${URLEncoder.encode(transactionRef.trim(), "UTF-8")}"
        } else ""
        return "upi://pay?pa=$pa&pn=$pn&am=$am&cu=INR&tn=$tn$trPart"
    }

    fun resolveBillQrPayload(
        business: BusinessProfile,
        invoiceNumber: String,
        dueAmount: Double,
        isPaid: Boolean
    ): ResolvedBillQr? {
        val cleanUpi = business.upiId.trim()
        val cleanUrl = business.paymentQrUrl.trim()
        val mode = business.qrSourceMode.trim().uppercase(Locale.US)

        fun buildFromUrl(): ResolvedBillQr? {
            if (cleanUrl.isBlank()) return null
            val hostLabel = runCatching {
                val parsed = Uri.parse(cleanUrl)
                parsed.host?.removePrefix("www.")?.takeIf { it.isNotBlank() }
            }.getOrNull() ?: if (cleanUrl.startsWith("upi://", ignoreCase = true)) "Custom UPI Link" else "Payment Link"
            return ResolvedBillQr(
                content = cleanUrl,
                displayLabel = hostLabel.take(26),
                isUrl = true
            )
        }

        fun buildFromUpi(): ResolvedBillQr? {
            if (cleanUpi.isBlank()) return null
            val uri = if (!isPaid && dueAmount > 0.01) {
                buildDynamicUpiUri(
                    upiId = cleanUpi,
                    merchantName = business.shopName,
                    amount = dueAmount,
                    note = "Bill $invoiceNumber",
                    transactionRef = invoiceNumber
                )
            } else {
                val pa = cleanUpi.replace(" ", "")
                val pn = URLEncoder.encode(business.shopName.ifBlank { "DriveBill" }.trim(), "UTF-8").replace("+", "%20")
                "upi://pay?pa=$pa&pn=$pn&cu=INR"
            }
            return ResolvedBillQr(
                content = uri,
                displayLabel = cleanUpi.take(26),
                isUrl = false
            )
        }

        return when (mode) {
            "URL" -> buildFromUrl() ?: buildFromUpi()
            "UPI" -> buildFromUpi() ?: buildFromUrl()
            else -> buildFromUpi() ?: buildFromUrl()
        }
    }

    fun launchUpiApp(context: Context, upiUri: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiUri)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Pay via UPI App").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            Toast.makeText(context, "No UPI app found. Scan QR or copy UPI ID.", Toast.LENGTH_LONG).show()
            false
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    fun shareText(context: Context, text: String, title: String = "Share") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix[x, y]) Color.parseColor("#0B1938") else Color.WHITE)
            }
        }
        return bmp
    }

    fun sendFileToCustomerWhatsApp(context: Context, phoneRaw: String, file: File, mimeType: String, caption: String) {
        val digits = phoneRaw.filter { it.isDigit() }
        val jidPhone = if (digits.length == 10) "91$digits" else digits
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

        WhatsAppAutoSendService.armAutoSend()

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            if (jidPhone.isNotBlank()) {
                putExtra("jid", "$jidPhone@s.whatsapp.net")
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val targetPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            context.packageManager.getLaunchIntentForPackage(pkg) != null
        }
        if (targetPkg != null) {
            intent.setPackage(targetPkg)
            context.startActivity(intent)
        } else {
            context.startActivity(Intent.createChooser(intent, "Send Bill").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun sendDueReminderWhatsApp(context: Context, phoneRaw: String, message: String) {
        val digits = phoneRaw.filter { it.isDigit() }
        val normalized = if (digits.length == 10) "91$digits" else digits
        WhatsAppAutoSendService.armAutoSend()
        val url = "https://wa.me/$normalized?text=${URLEncoder.encode(message, "UTF-8")}"
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val targetPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
                context.packageManager.getLaunchIntentForPackage(pkg) != null
            }
            if (targetPkg != null) intent.setPackage(targetPkg)
            context.startActivity(intent)
        }
    }

    fun openWhatsAppChat(context: Context, phoneRaw: String, message: String) {
        val digits = phoneRaw.filter { it.isDigit() }
        val normalized = if (digits.length == 10) "91$digits" else digits
        val url = "https://wa.me/$normalized?text=${URLEncoder.encode(message, "UTF-8")}"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openTelegram(context: Context, usernameOrUrl: String) {
        val clean = usernameOrUrl.trim().removePrefix("@")
        val url = if (clean.startsWith("http")) clean else "https://t.me/$clean"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openPhoneDialer(context: Context, phone: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phone.trim()}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
