package com.example.smartspend.utils

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Định dạng tiền và ngày dùng chung.
 * DateTimeFormatter an toàn đa luồng; DecimalFormat thì không (widget và CSV chạy ở luồng nền)
 * nên được tạo riêng cho mỗi luồng.
 */
object Formatters {

    private val locale = Locale.US
    private val moneyFormat = object : ThreadLocal<DecimalFormat>() {
        override fun initialValue() = DecimalFormat("#,###", DecimalFormatSymbols(locale))
    }
    private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy", locale)
    private val dateTimeFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", locale)
    private val monthFormat = DateTimeFormatter.ofPattern("'Tháng' MM, yyyy", locale)
    private val shortMonthFormat = DateTimeFormatter.ofPattern("'T'M", locale)

    fun money(value: Double): String = moneyFormat.get()!!.format(value)

    fun moneyWithUnit(value: Double): String = "${money(value)} đ"

    /** Dạng rút gọn cho trục biểu đồ: 12,5tr, 800k. */
    fun compactMoney(value: Double): String = when {
        value >= 1_000_000_000 -> "${trim(value / 1_000_000_000)} tỷ"
        value >= 1_000_000 -> "${trim(value / 1_000_000)}tr"
        value >= 1_000 -> "${trim(value / 1_000)}k"
        else -> money(value)
    }

    fun date(millis: Long): String = dateFormat.format(local(millis))

    fun dateTime(millis: Long): String = dateTimeFormat.format(local(millis))

    fun monthYear(millis: Long = System.currentTimeMillis()): String = monthFormat.format(local(millis))

    fun shortMonth(millis: Long): String = shortMonthFormat.format(local(millis))

    private fun local(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())

    private fun trim(value: Double): String =
        String.format(locale, "%.1f", value).removeSuffix(".0").replace('.', ',')
}
