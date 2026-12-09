package com.example.smartspend.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.smartspend.MainActivity
import com.example.smartspend.R

class DailyReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val channelId = "smartspend_daily_reminder"
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Tạo Notification Channel (minSdk 26 nên luôn có API này)
        val channel = NotificationChannel(
            channelId,
            "Nhắc nhở ghi chép chi tiêu",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Nhắc nhở ghi nhận thu chi mỗi ngày"
        }
        notificationManager.createNotificationChannel(channel)

        // Intent mở app khi bấm vào thông báo
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF0E7C66.toInt())
            .setContentTitle("SmartSpend: Bạn đã ghi chép hôm nay chưa? 📝")
            .setContentText("Dành 1 phút để ghi nhận các khoản thu/chi hôm nay để quản lý tài chính hiệu quả hơn nhé!")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(1001, notification)
    }
}
