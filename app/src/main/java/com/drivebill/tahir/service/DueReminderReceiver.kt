package com.drivebill.tahir.service

import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.drivebill.tahir.MainActivity
import com.drivebill.tahir.R
import com.drivebill.tahir.data.LocalVaultStore
import java.util.Calendar

class DueReminderReceiver : BroadcastReceiver() {
    companion object {
        const val CHANNEL_ID = "drivebill_due_reminders"
        const val EXTRA_AUTO_SEND_QUEUE = "auto_send_due_queue"

        fun scheduleDailyCheck(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val biz = LocalVaultStore(context).loadDatabase().business
            val intent = Intent(context, DueReminderReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                7007,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, biz.dueReminderHour.coerceIn(0, 23))
                set(Calendar.MINUTE, biz.dueReminderMinute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            val triggerAt = cal.timeInMillis
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        // Always reschedule for the next day at the user's configured time
        scheduleDailyCheck(context)

        val store = LocalVaultStore(context)
        val db = store.loadDatabase()
        val biz = db.business
        val intervalMs = biz.dueReminderIntervalDays.coerceAtLeast(1) * 86_400_000L
        val now = System.currentTimeMillis()
        val dueClients = db.customers.filter { c ->
            val due = db.invoices.filter { it.customerId == c.id }.sumOf { it.dueAmount }
            due > 0.01 && (now - c.lastReminderMillis) >= intervalMs && c.phone.isNotBlank()
        }
        if (dueClients.isEmpty()) return

        val totalDue = dueClients.sumOf { c ->
            db.invoices.filter { it.customerId == c.id }.sumOf { it.dueAmount }
        }

        // If Auto-Send is ON and phone screen is unlocked, auto-launch the queue hands-free
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isLocked = km?.isKeyguardLocked ?: true
        if (biz.dueAutoSendEnabled && !isLocked) {
            runCatching {
                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    putExtra("open_tab", 1)
                    putExtra(EXTRA_AUTO_SEND_QUEUE, true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                context.startActivity(launchIntent)
            }
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "Scheduled Due Reminders", NotificationManager.IMPORTANCE_HIGH)
            nm.createNotificationChannel(ch)
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            putExtra("open_tab", 1)
            putExtra(EXTRA_AUTO_SEND_QUEUE, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val openPi = PendingIntent.getActivity(
            context,
            7008,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_drivebill_logo)
            .setContentTitle("${dueClients.size} Due Reminders Ready (${biz.dueReminderIntervalDays}-Day)")
            .setContentText("Total due: Rs ${"%.0f".format(totalDue)}. Tap to auto-send WhatsApp reminders.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()
        nm.notify(7009, notif)
    }
}
