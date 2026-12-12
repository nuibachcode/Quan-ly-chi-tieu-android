package com.example.smartspend.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.smartspend.MainActivity
import com.example.smartspend.R
import com.example.smartspend.data.local.AppDatabase
import com.example.smartspend.utils.DateUtils
import com.example.smartspend.utils.Formatters
import com.example.smartspend.utils.PinManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Widget màn hình chính (FR20): hiển thị tổng số dư, chi tiêu tháng
 * và mở nhanh màn hình thêm giao dịch.
 */
class SmartSpendWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val db = AppDatabase.getDatabase(context.applicationContext)
                val balance = db.walletDao().getTotalBalanceOnce()

                val monthExpense = db.transactionDao()
                    .getTotalExpenseOnce(DateUtils.startOfMonth(), DateUtils.startOfMonth(offset = 1)) ?: 0.0
                // Đã đặt khóa thì không để lộ số tiền ngoài màn hình chính
                val isProtected = PinManager(context).isEnabled
                fun display(value: Double) = if (isProtected) "••••••" else Formatters.moneyWithUnit(value)

                appWidgetIds.forEach { widgetId ->
                    val views = RemoteViews(context.packageName, R.layout.widget_smartspend)
                    views.setTextViewText(R.id.widget_balance, display(balance))
                    views.setTextViewText(
                        R.id.widget_month_expense,
                        "Chi tháng này: ${display(monthExpense)}"
                    )
                    views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context, false))
                    views.setOnClickPendingIntent(R.id.widget_add_button, openAppPendingIntent(context, true))
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun openAppPendingIntent(context: Context, openAdd: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (openAdd) {
                putExtra(MainActivity.EXTRA_OPEN_ADD_TRANSACTION, true)
            }
        }
        val requestCode = if (openAdd) 2002 else 2001
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        /** Gửi yêu cầu cập nhật widget ngay khi dữ liệu thay đổi. */
        fun refresh(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    android.content.ComponentName(context, SmartSpendWidgetProvider::class.java)
                )
                if (ids.isNotEmpty()) {
                    val intent = Intent(context, SmartSpendWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
