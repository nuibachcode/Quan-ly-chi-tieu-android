package com.example.smartspend.utils

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

/**
 * Mọi phép tính ngày tháng của ứng dụng nằm ở đây để các màn hình dùng chung một định nghĩa.
 * Khoảng thời gian luôn là nửa mở: [bắt đầu, kết thúc).
 */
object DateUtils {

    private fun dateOf(millis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    private fun LocalDate.startMillis(zone: ZoneId): Long =
        atStartOfDay(zone).toInstant().toEpochMilli()

    fun startOfDay(
        millis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long = dateOf(millis, zone).startMillis(zone)

    fun startOfNextDay(
        millis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long = dateOf(millis, zone).plusDays(1).startMillis(zone)

    /** Tuần bắt đầu từ thứ Hai theo thói quen ở Việt Nam. */
    fun startOfWeek(
        millis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long = dateOf(millis, zone)
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        .startMillis(zone)

    /** Đầu tháng chứa [millis], có thể dịch đi [offset] tháng. */
    fun startOfMonth(
        millis: Long = System.currentTimeMillis(),
        offset: Int = 0,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long = dateOf(millis, zone).withDayOfMonth(1).plusMonths(offset.toLong()).startMillis(zone)

    /**
     * Material DatePicker làm việc với mốc 00:00 UTC, không phải giờ địa phương.
     * Nếu truyền thẳng millis địa phương, giao dịch lúc 00:00 - 06:59 ở Việt Nam (UTC+7)
     * sẽ bị hiển thị lùi một ngày.
     */
    fun localToPickerUtc(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        dateOf(millis, zone).startMillis(ZoneOffset.UTC)

    /** Đổi ngày người dùng chọn (00:00 UTC) về giờ địa phương, giữ giờ phút của [timeSource]. */
    fun pickerUtcToLocal(
        pickerUtc: Long,
        timeSource: Long?,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val date = dateOf(pickerUtc, ZoneOffset.UTC)
        val time = timeSource?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() }
            ?: LocalTime.MIDNIGHT
        return date.atTime(time).atZone(zone).toInstant().toEpochMilli()
    }
}
