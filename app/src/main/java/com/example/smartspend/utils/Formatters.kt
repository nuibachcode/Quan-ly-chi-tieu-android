package com.example.smartspend.utils

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {

    private val locale = Locale.US
    private val moneyFormat = DecimalFormat("#,###", DecimalFormatSymbols(locale))
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy", locale)
    private val dateTimeFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", locale)
    private val monthFormat = SimpleDateFormat("'Tháng' MM, yyyy", locale)

    fun money(value: Double): String = moneyFormat.format(value)

    fun moneyWithUnit(value: Double): String = "${moneyFormat.format(value)} đ"

    fun date(millis: Long): String = dateFormat.format(Date(millis))

    fun dateTime(millis: Long): String = dateTimeFormat.format(Date(millis))

    fun monthYear(millis: Long = System.currentTimeMillis()): String = monthFormat.format(Date(millis))
}
