package com.drivebill.tahir.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class WhatsAppAutoSendService : AccessibilityService() {

    companion object {
        @Volatile
        private var armedUntilMillis: Long = 0L

        fun armAutoSend(windowMillis: Long = 14_000L) {
            armedUntilMillis = System.currentTimeMillis() + windowMillis
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (System.currentTimeMillis() > armedUntilMillis) return
        val root = rootInActiveWindow ?: return

        val candidateIds = listOf(
            "com.whatsapp:id/send",
            "com.whatsapp.w4b:id/send"
        )
        for (id in candidateIds) {
            val nodes = root.findAccessibilityNodeInfosByViewId(id)
            val btn = nodes?.firstOrNull { it.isVisibleToUser && it.isClickable }
            if (btn != null) {
                btn.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                armedUntilMillis = 0L
                return
            }
        }
        val byText = root.findAccessibilityNodeInfosByText("Send")
        val fallback = byText?.firstOrNull {
            it.isVisibleToUser && it.isClickable && it.contentDescription?.toString()?.equals("Send", ignoreCase = true) == true
        }
        if (fallback != null) {
            fallback.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            armedUntilMillis = 0L
        }
    }

    override fun onInterrupt() {}
}
