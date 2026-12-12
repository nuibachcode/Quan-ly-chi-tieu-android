package com.example.smartspend.data.repository

import com.example.smartspend.data.local.entity.BudgetEntity
import com.example.smartspend.data.local.entity.CategoryEntity
import com.example.smartspend.data.local.entity.DebtEntity
import com.example.smartspend.data.local.entity.DebtType
import com.example.smartspend.data.local.entity.RecurringTransactionEntity
import com.example.smartspend.data.local.entity.SavingsGoalEntity
import com.example.smartspend.data.local.entity.TransactionEntity
import com.example.smartspend.data.local.entity.TransactionType.EXPENSE
import com.example.smartspend.data.local.entity.TransactionType.INCOME
import com.example.smartspend.data.local.entity.WalletEntity
import com.example.smartspend.utils.DateUtils

/** Danh mục mặc định và dữ liệu mẫu để trình diễn ứng dụng. */
internal object SampleData {

    private const val DAY_MS = 24 * 60 * 60 * 1000L

    private const val FOOD = 1L
    private const val TRANSPORT = 2L
    private const val SHOPPING = 3L
    private const val BILLS = 4L
    private const val FUN = 5L
    private const val HEALTH = 6L
    private const val SALARY = 7L
    private const val BONUS = 8L
    private const val INVESTMENT = 9L

    private const val CASH = 1L
    private const val BANK = 2L
    private const val MOMO = 3L

    val defaultCategories = listOf(
        CategoryEntity(FOOD, "Ăn uống", EXPENSE, "Restaurant", "#FF7043", isDefault = true),
        CategoryEntity(TRANSPORT, "Đi lại / Xăng xe", EXPENSE, "DirectionsCar", "#42A5F5", isDefault = true),
        CategoryEntity(SHOPPING, "Mua sắm", EXPENSE, "ShoppingCart", "#AB47BC", isDefault = true),
        CategoryEntity(BILLS, "Hóa đơn & Tiện ích", EXPENSE, "ReceiptLong", "#FFA726", isDefault = true),
        CategoryEntity(FUN, "Giải trí", EXPENSE, "SportsEsports", "#EC407A", isDefault = true),
        CategoryEntity(HEALTH, "Y tế & Sức khỏe", EXPENSE, "LocalHospital", "#26A69A", isDefault = true),
        CategoryEntity(SALARY, "Tiền lương", INCOME, "Payments", "#2E7D32", isDefault = true),
        CategoryEntity(BONUS, "Thưởng & Quà", INCOME, "CardGiftcard", "#66BB6A", isDefault = true),
        CategoryEntity(INVESTMENT, "Đầu tư / Lãi", INCOME, "TrendingUp", "#26C6DA", isDefault = true)
    )

    val wallets = listOf(
        WalletEntity(CASH, "Tiền mặt", 3_500_000.0, "Payments", "#0E7C66"),
        WalletEntity(BANK, "Tài khoản Ngân hàng", 25_800_000.0, "CreditCard", "#1E88E5"),
        WalletEntity(MOMO, "Ví MoMo", 2_450_000.0, "AccountBalanceWallet", "#D81B60")
    )

    val budgets = listOf(
        BudgetEntity(categoryId = FOOD, limitAmount = 5_000_000.0),
        BudgetEntity(categoryId = SHOPPING, limitAmount = 3_000_000.0),
        BudgetEntity(categoryId = BILLS, limitAmount = 2_000_000.0),
        BudgetEntity(categoryId = FUN, limitAmount = 1_500_000.0)
    )

    fun transactions(now: Long): List<TransactionEntity> = pastMonths(now) + listOf(
        TransactionEntity(amount = 25_000_000.0, type = INCOME, categoryId = SALARY, walletId = BANK, timestamp = now - 10 * DAY_MS, note = "Lương công ty"),
        TransactionEntity(amount = 3_500_000.0, type = INCOME, categoryId = BONUS, walletId = BANK, timestamp = now - 5 * DAY_MS, note = "Thưởng KPI quý"),
        TransactionEntity(amount = 350_000.0, type = EXPENSE, categoryId = FOOD, walletId = CASH, timestamp = now - 1 * DAY_MS, note = "Nhà hàng Phố Ngon"),
        TransactionEntity(amount = 90_000.0, type = EXPENSE, categoryId = TRANSPORT, walletId = CASH, timestamp = now - 2 * DAY_MS, note = "Cây xăng Petrolimex"),
        TransactionEntity(amount = 850_000.0, type = EXPENSE, categoryId = BILLS, walletId = BANK, timestamp = now - 3 * DAY_MS, note = "Điện EVN & Internet"),
        TransactionEntity(amount = 620_000.0, type = EXPENSE, categoryId = SHOPPING, walletId = MOMO, timestamp = now - 4 * DAY_MS, note = "Đồ thời trang Shopee"),
        TransactionEntity(amount = 240_000.0, type = EXPENSE, categoryId = FUN, walletId = MOMO, timestamp = now - 6 * DAY_MS, note = "Vé xem phim CGV"),
        TransactionEntity(amount = 45_000.0, type = EXPENSE, categoryId = FOOD, walletId = CASH, timestamp = now, note = "Highlands Coffee"),
        TransactionEntity(amount = 320_000.0, type = EXPENSE, categoryId = HEALTH, walletId = BANK, timestamp = now - 7 * DAY_MS, note = "Nhà thuốc Pharmacity"),
        TransactionEntity(amount = 580_000.0, type = EXPENSE, categoryId = SHOPPING, walletId = MOMO, timestamp = now - 8 * DAY_MS, note = "Thực phẩm WinMart")
    )

    /** Năm tháng trước đó, để biểu đồ xu hướng có dữ liệu minh họa. */
    private fun pastMonths(now: Long): List<TransactionEntity> {
        val monthlyExpenses = listOf(9_200_000.0, 11_500_000.0, 8_400_000.0, 12_800_000.0, 10_100_000.0)
        return monthlyExpenses.flatMapIndexed { index, total ->
            val month = DateUtils.startOfMonth(now, offset = index - monthlyExpenses.size)
            listOf(
                TransactionEntity(amount = 12_000_000.0, type = INCOME, categoryId = SALARY, walletId = BANK, timestamp = month + 4 * DAY_MS, note = "Lương công ty"),
                TransactionEntity(amount = total * 0.45, type = EXPENSE, categoryId = BILLS, walletId = BANK, timestamp = month + 5 * DAY_MS, note = "Tiền trọ & điện nước"),
                TransactionEntity(amount = total * 0.35, type = EXPENSE, categoryId = FOOD, walletId = BANK, timestamp = month + 14 * DAY_MS, note = "Ăn uống trong tháng"),
                TransactionEntity(amount = total * 0.20, type = EXPENSE, categoryId = SHOPPING, walletId = BANK, timestamp = month + 18 * DAY_MS, note = "Mua sắm")
            )
        }
    }

    fun goals(now: Long) = listOf(
        SavingsGoalEntity(name = "Mua laptop mới", targetAmount = 25_000_000.0, savedAmount = 8_000_000.0, deadline = now + 120 * DAY_MS, iconName = "Laptop", colorHex = "#1E88E5"),
        SavingsGoalEntity(name = "Quỹ du lịch", targetAmount = 10_000_000.0, savedAmount = 2_500_000.0, deadline = now + 200 * DAY_MS, iconName = "Flight", colorHex = "#FF7043")
    )

    fun recurring(now: Long) = listOf(
        RecurringTransactionEntity(title = "Tiền trọ", amount = 3_500_000.0, type = EXPENSE, categoryId = BILLS, walletId = BANK, note = "Tiền trọ hàng tháng", dayOfMonth = 5, lastAppliedAt = now),
        RecurringTransactionEntity(title = "Internet", amount = 220_000.0, type = EXPENSE, categoryId = BILLS, walletId = BANK, note = "Cước Internet hàng tháng", dayOfMonth = 10, lastAppliedAt = now)
    )

    fun debts(now: Long) = listOf(
        DebtEntity(personName = "Minh", amount = 500_000.0, type = DebtType.LENT, dueDate = now + 10 * DAY_MS, note = "Cho vay tiền ăn trưa"),
        DebtEntity(personName = "Chị Lan", amount = 1_000_000.0, type = DebtType.BORROWED, dueDate = now + 20 * DAY_MS, note = "Vay mua quà tặng")
    )
}
