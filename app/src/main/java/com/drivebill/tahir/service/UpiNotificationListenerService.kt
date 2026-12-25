package com.drivebill.tahir.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class UpiNotificationListenerService : NotificationListenerService() {
    private val upiPackages = setOf(
        "com.google.android.apps.nbu.paisa.user",
        "com.phonepe.app",
        "com.phonepe.app.business",
        "net.one97.paytm",
        "com.paytm.business",
        "in.org.npci.upiapp",
        "in.amazon.mShop.android.shopping"
    )
    private val amountRegex = Regex("(?:₹|Rs\\.?|INR)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg !in upiPackages) return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()
        val full = "$title $text"
        val lower = full.lowercase()
        if (!lower.contains("received") && !lower.contains("credited") && !lower.contains("paid you")) return
        val match = amountRegex.find(full) ?: return
        val amt = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return
        if (amt > 0.0) {
            UpiPaymentBus.emit(UpiIncomingEvent(amount = amt, sourceApp = pkg, rawText = full))
        }
    }
}
