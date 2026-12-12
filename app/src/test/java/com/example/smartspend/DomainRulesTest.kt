package com.example.smartspend

import com.example.smartspend.data.local.entity.TransactionType
import com.example.smartspend.data.local.entity.TransactionWithDetails
import com.example.smartspend.domain.FinanceRules
import com.example.smartspend.domain.InsightLevel
import com.example.smartspend.domain.ReceiptParser
import com.example.smartspend.domain.RecurringSchedule
import com.example.smartspend.domain.TextFragment
import com.example.smartspend.ui.components.ThousandsTransformation
import com.example.smartspend.ui.components.addToMoneyInput
import com.example.smartspend.ui.components.sanitizeMoneyInput
import com.example.smartspend.utils.CsvExporter
import com.example.smartspend.utils.DateUtils
import com.example.smartspend.utils.PinManager
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class DomainRulesTest {

    private val vn = ZoneId.of("Asia/Ho_Chi_Minh")

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(vn).toInstant().toEpochMilli()

    private fun tx(
        amount: Double,
        time: String,
        type: TransactionType = TransactionType.EXPENSE,
        categoryId: Long = 1,
        isTransfer: Boolean = false,
        note: String = ""
    ) = TransactionWithDetails(
        id = 1, amount = amount, type = type, categoryId = categoryId, categoryName = "Ăn uống",
        categoryIcon = "", categoryColor = "#FF7043", walletId = 1, walletName = "Tiền mặt",
        timestamp = at(time), note = note, receiptImagePath = null, isTransfer = isTransfer
    )

    // ----- Ngày tháng -----

    @Test
    fun `early morning transaction keeps its local date in the picker`() {
        val early = at("2026-03-10T02:30:00")
        val picker = DateUtils.localToPickerUtc(early, vn)
        assertEquals(LocalDate.of(2026, 3, 10).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), picker)
        assertEquals(early, DateUtils.pickerUtcToLocal(picker, early, vn))
    }

    @Test
    fun `week starts on monday even when today is sunday`() {
        // 15/03/2026 là Chủ nhật
        assertEquals(at("2026-03-09T00:00:00"), DateUtils.startOfWeek(at("2026-03-15T20:00:00"), vn))
    }

    @Test
    fun `month offset crosses year boundary`() {
        assertEquals(at("2025-12-01T00:00:00"), DateUtils.startOfMonth(at("2026-01-31T10:00:00"), -1, vn))
    }

    // ----- Giao dịch định kỳ -----

    @Test
    fun `recurring created before its day is applied in the same month`() {
        val created = at("2026-03-01T00:00:00") - 1
        assertTrue(RecurringSchedule.dueDates(5, created, at("2026-03-04T12:00:00"), vn).isEmpty())
        assertEquals(
            listOf(at("2026-03-05T00:01:00")),
            RecurringSchedule.dueDates(5, created, at("2026-03-05T08:00:00"), vn)
        )
    }

    @Test
    fun `recurring created after its day waits for next month`() {
        val created = at("2026-03-10T00:00:00") - 1
        assertTrue(RecurringSchedule.dueDates(5, created, at("2026-03-31T23:00:00"), vn).isEmpty())
    }

    @Test
    fun `missed months are backfilled and short months use their last day`() {
        val last = at("2026-01-31T00:01:00")
        assertEquals(
            listOf(at("2026-02-28T00:01:00"), at("2026-03-31T00:01:00")),
            RecurringSchedule.dueDates(31, last, at("2026-04-02T09:00:00"), vn)
        )
    }

    @Test
    fun `recurring is never applied twice for the same day`() {
        val now = at("2026-03-05T08:00:00")
        val due = RecurringSchedule.dueDates(5, at("2026-02-05T00:01:00"), now, vn).single()
        assertTrue(RecurringSchedule.dueDates(5, due, now, vn).isEmpty())
    }

    // ----- Thống kê & dự báo -----

    @Test
    fun `month summary ignores internal transfers and other months`() {
        val summary = FinanceRules.summarizeMonth(
            listOf(
                tx(100.0, "2026-03-01T00:00:00"),
                tx(50.0, "2026-03-31T23:59:59", categoryId = 2),
                tx(999.0, "2026-03-15T10:00:00", isTransfer = true),
                tx(999.0, "2026-04-01T00:00:00"),
                tx(400.0, "2026-03-05T10:00:00", TransactionType.INCOME)
            ),
            at("2026-03-01T00:00:00"), vn
        )
        assertEquals(150.0, summary.expense, 0.0)
        assertEquals(400.0, summary.income, 0.0)
        // Hai danh mục trùng tên nhưng khác id không bị gộp
        assertEquals(listOf(1L, 2L), summary.expenseByCategory.map { it.categoryId })
    }

    @Test
    fun `trend covers consecutive months including empty ones`() {
        val trend = FinanceRules.monthlyTrend(listOf(tx(10.0, "2025-12-20T10:00:00")), at("2026-02-01T00:00:00"), 3, vn)
        assertEquals(listOf(10.0, 0.0, 0.0), trend.map { it.expense })
    }

    @Test
    fun `no projection from the first days of month`() {
        assertNull(FinanceRules.projectExpense(3_500_000.0, 1, 31))
        assertEquals(3_000_000.0, FinanceRules.projectExpense(1_000_000.0, 10, 30)!!, 0.0)
        // Trả tiền trọ ngày 1 không được báo động giả
        assertEquals(
            InsightLevel.POSITIVE,
            FinanceRules.insight(10_000_000.0, 3_500_000.0, emptyList(), 1, 31)!!.level
        )
    }

    @Test
    fun `insight message shows currency unit once`() {
        val message = FinanceRules.insight(10_000_000.0, 1_000_000.0, emptyList(), 10, 30)!!.message
        assertFalse(message.contains("đ đ"))
        assertTrue(message.contains("1,000,000 đ"))
    }

    // ----- Hóa đơn -----

    @Test
    fun `receipt total is not confused with cash given`() {
        val result = ReceiptParser.parse(
            """
            WinMart+ Nguyễn Trãi
            MST: 0104918404
            Sữa tươi 35.000
            Tổng cộng: 125.000
            Tiền mặt 200.000
            Tiền thừa 75.000
            """.trimIndent()
        )
        assertEquals(125_000.0, result.amount!!, 0.0)
        assertEquals("Mua sắm", result.suggestedCategoryName)
        assertEquals("WinMart+ Nguyễn Trãi", result.note)
    }

    @Test
    fun `receipt total line may mention vat`() {
        assertEquals(88_000.0, ReceiptParser.parse("Quán ăn A\nTổng cộng (gồm VAT) 88,000").amount!!, 0.0)
    }

    @Test
    fun `receipt columns are merged into rows`() {
        val text = ReceiptParser.mergeRows(
            listOf(
                TextFragment("Tổng cộng", left = 10, top = 100, bottom = 120),
                TextFragment("Cà phê sữa", left = 10, top = 50, bottom = 70),
                TextFragment("45.000", left = 300, top = 103, bottom = 122),
                TextFragment("29.000", left = 300, top = 52, bottom = 71)
            )
        )
        assertEquals("Cà phê sữa 29.000\nTổng cộng 45.000", text)
        assertEquals(45_000.0, ReceiptParser.parse(text).amount!!, 0.0)
    }

    @Test
    fun `receipt ignores phone number and partial keywords`() {
        val result = ReceiptParser.parse("Beer Garden\nHotline 0912345678\n15/03/2026 19:30\nBia 60.000")
        assertEquals(60_000.0, result.amount!!, 0.0)
        assertNull(result.suggestedCategoryName)
        assertNull(ReceiptParser.parse("không có số").amount)
    }

    // ----- Nhập tiền -----

    @Test
    fun `money input accepts digits only and has a limit`() {
        assertEquals("1250000", sanitizeMoneyInput("1,250,000"))
        assertEquals("5", sanitizeMoneyInput("005"))
        assertNull(sanitizeMoneyInput("1234567890123"))
        assertEquals("150000", addToMoneyInput("100000", 50_000))
        assertEquals("999999999999", addToMoneyInput("999999999999", 50_000))
    }

    @Test
    fun `thousands separator keeps cursor mapping valid`() {
        for (raw in listOf("", "1", "123", "1234", "123456", "1234567")) {
            val result = ThousandsTransformation.filter(AnnotatedString(raw))
            for (offset in 0..raw.length) {
                val mapped = result.offsetMapping.originalToTransformed(offset)
                assertTrue(mapped in 0..result.text.length)
                assertEquals(offset, result.offsetMapping.transformedToOriginal(mapped))
            }
            assertEquals(result.text.length, result.offsetMapping.originalToTransformed(raw.length))
        }
        assertEquals("1,234,567", ThousandsTransformation.filter(AnnotatedString("1234567")).text.text)
    }

    // ----- CSV & khóa -----

    @Test
    fun `csv escapes quotes and neutralizes formulas`() {
        val csv = CsvExporter.buildCsv(listOf(tx(1000.0, "2026-03-01T10:00:00", note = "=HYPERLINK(\"x\")\nabc")))
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"x\"\") abc\""))
        assertEquals(3, csv.split("\r\n").size)
    }

    @Test
    fun `lockout doubles and is capped`() {
        assertEquals(0L, PinManager.lockoutDuration(4))
        assertEquals(30_000L, PinManager.lockoutDuration(5))
        assertEquals(60_000L, PinManager.lockoutDuration(6))
        assertEquals(30 * 60_000L, PinManager.lockoutDuration(100))
    }
}
