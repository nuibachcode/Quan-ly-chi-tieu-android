package com.example.smartspend.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.smartspend.utils.ReminderScheduler

/**
 * Đặt lại báo thức nhắc nhở sau khi khởi động lại thiết bị.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val prefs = context.getSharedPreferences("smart_spend_prefs", Context.MODE_PRIVATE)
            if (prefs.getBoolean("daily_reminder", false)) {
                ReminderScheduler.scheduleDailyReminder(context, 20, 0)
            }
        }
    }
}
