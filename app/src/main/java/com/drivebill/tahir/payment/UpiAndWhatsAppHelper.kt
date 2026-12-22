package com.drivebill.tahir.payment

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.core.content.FileProvider
import com.drivebill.tahir.service.WhatsAppAutoSendService
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.net.URLEncoder

object UpiAndWhatsAppHelper {

    fun buildDynamicUpiUri(upiId: String, merchantName: String, amount: Double, note: String): String {
        val pa = URLEncoder.encode(upiId.trim(), "UTF-8")
        val pn = URLEncoder.encode(merchantName.ifBlank { "DriveBill" }, "UTF-8")
        val am = "%.2f".format(amount)
        val tn = URLEncoder.encode(note, "UTF-8")
        return "upi://pay?pa=$pa&pn=$pn&am=$am&cu=INR&tn=$tn"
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
