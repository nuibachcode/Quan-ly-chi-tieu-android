package com.example.smartspend.domain

import java.time.Instant
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/** Tính các kỳ đã tới hạn của một giao dịch định kỳ hàng tháng. */
object RecurringSchedule {

    private val APPLY_TIME: LocalTime = LocalTime.of(0, 1)

    /**
     * Trả về mọi kỳ nằm trong khoảng ([lastAppliedAt], [now]].
     *
     * Nhờ duyệt từng tháng, ứng dụng ghi bù được các tháng người dùng không mở app.
     * Ngày 29 - 31 được đưa về ngày cuối cùng của những tháng ngắn hơn.
     */
    fun dueDates(
        dayOfMonth: Int,
        lastAppliedAt: Long?,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<Long> {
        val currentMonth = YearMonth.from(Instant.ofEpochMilli(now).atZone(zone))
        val from = lastAppliedAt
            ?: (currentMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1)
        var month = YearMonth.from(Instant.ofEpochMilli(from).atZone(zone))

        val result = mutableListOf<Long>()
        while (!month.isAfter(currentMonth)) {
            val day = dayOfMonth.coerceIn(1, month.lengthOfMonth())
            val due = month.atDay(day).atTime(APPLY_TIME).atZone(zone).toInstant().toEpochMilli()
            if (due in (from + 1)..now) result += due
            month = month.plusMonths(1)
        }
        return result
    }
}
