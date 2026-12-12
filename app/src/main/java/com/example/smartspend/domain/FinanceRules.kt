package com.example.smartspend.domain

import com.example.smartspend.data.local.entity.BudgetWithProgress
import com.example.smartspend.data.local.entity.TransactionType
import com.example.smartspend.data.local.entity.TransactionWithDetails
import com.example.smartspend.utils.DateUtils
import com.example.smartspend.utils.Formatters
import java.time.ZoneId

enum class InsightLevel { POSITIVE, WARNING, DANGER }

data class SpendingInsight(
    val level: InsightLevel,
    val title: String,
    val message: String
)

data class CategoryTotal(
    val categoryId: Long,
    val name: String,
    val colorHex: String,
    val amount: Double
)

data class MonthSummary(
    val monthStart: Long,
    val income: Double,
    val expense: Double,
    val expenseByCategory: List<CategoryTotal>
) {
    val balance: Double get() = income - expense
}

/** Các quy tắc tài chính thuần Kotlin: không phụ thuộc Android nên kiểm thử được bằng JUnit. */
object FinanceRules {

    /**
     * Những ngày đầu tháng có quá ít dữ liệu: trả tiền trọ ngày 1 sẽ bị ngoại suy gấp 30 lần.
     * Vì vậy chỉ dự báo từ ngày này trở đi.
     */
    const val MIN_DAYS_FOR_PROJECTION = 7

    /** Dự báo tổng chi cả tháng theo tốc độ chi trung bình, hoặc null nếu chưa đủ dữ liệu. */
    fun projectExpense(expense: Double, dayOfMonth: Int, daysInMonth: Int): Double? =
        if (dayOfMonth < MIN_DAYS_FOR_PROJECTION) null else expense / dayOfMonth * daysInMonth

    fun insight(
        income: Double,
        expense: Double,
        budgets: List<BudgetWithProgress>,
        dayOfMonth: Int,
        daysInMonth: Int
    ): SpendingInsight? {
        if (income == 0.0 && expense == 0.0 && budgets.isEmpty()) return null

        val projected = projectExpense(expense, dayOfMonth, daysInMonth)
        val projectionText = projected
            ?.let { " Dự báo cả tháng khoảng ${Formatters.moneyWithUnit(it)}." }
            .orEmpty()
        val over = budgets.filter { it.isOverBudget }
        val warning = budgets.filter { it.isWarning }

        return when {
            over.isNotEmpty() -> SpendingInsight(
                InsightLevel.DANGER,
                "Đã vượt ${over.size} hạn mức",
                "Bạn đang chi quá hạn mức ở ${over.joinToString { it.categoryName }}. " +
                    "Hãy xem lại các khoản chi lớn trong tháng."
            )
            expense > income && income > 0 -> SpendingInsight(
                InsightLevel.DANGER,
                "Chi đã vượt thu",
                "Tháng này bạn đã chi nhiều hơn thu ${Formatters.moneyWithUnit(expense - income)}."
            )
            warning.isNotEmpty() -> SpendingInsight(
                InsightLevel.WARNING,
                "Sắp chạm hạn mức",
                "${warning.joinToString { it.categoryName }} đã dùng từ 80% hạn mức.$projectionText"
            )
            projected != null && income > 0 && projected > income -> SpendingInsight(
                InsightLevel.WARNING,
                "Dự báo chi vượt thu",
                "Với tốc độ hiện tại, cuối tháng bạn có thể chi khoảng " +
                    "${Formatters.moneyWithUnit(projected)}, cao hơn thu nhập " +
                    "${Formatters.moneyWithUnit(income)}."
            )
            else -> SpendingInsight(
                InsightLevel.POSITIVE,
                "Chi tiêu trong tầm kiểm soát",
                "Bạn đã chi ${Formatters.moneyWithUnit(expense)} trong tháng.$projectionText"
            )
        }
    }

    /** Tổng hợp một tháng. Giao dịch nội bộ (chuyển ví, tiết kiệm, vay nợ) không được tính. */
    fun summarizeMonth(
        transactions: List<TransactionWithDetails>,
        monthStart: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): MonthSummary {
        val monthEnd = DateUtils.startOfMonth(monthStart, offset = 1, zone = zone)
        val inMonth = transactions.filter {
            !it.isTransfer && it.timestamp >= monthStart && it.timestamp < monthEnd
        }
        val (expenses, incomes) = inMonth.partition { it.type == TransactionType.EXPENSE }
        return MonthSummary(
            monthStart = monthStart,
            income = incomes.sumOf { it.amount },
            expense = expenses.sumOf { it.amount },
            // Gom theo id vì hai danh mục khác nhau vẫn có thể trùng tên
            expenseByCategory = expenses.groupBy { it.categoryId }
                .map { (id, items) ->
                    val first = items.first()
                    CategoryTotal(id, first.categoryName, first.categoryColor, items.sumOf { it.amount })
                }
                .sortedByDescending { it.amount }
        )
    }

    /** Thu/chi của [months] tháng liên tiếp, kết thúc ở tháng [lastMonthStart]. */
    fun monthlyTrend(
        transactions: List<TransactionWithDetails>,
        lastMonthStart: Long,
        months: Int = 6,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<MonthSummary> = (months - 1 downTo 0).map { back ->
        summarizeMonth(
            transactions,
            DateUtils.startOfMonth(lastMonthStart, offset = -back, zone = zone),
            zone
        )
    }
}
