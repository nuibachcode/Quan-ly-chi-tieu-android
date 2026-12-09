package com.example.smartspend.data.repository

import androidx.room.withTransaction
import com.example.smartspend.data.local.AppDatabase
import com.example.smartspend.data.local.entity.BudgetEntity
import com.example.smartspend.data.local.entity.BudgetWithProgress
import com.example.smartspend.data.local.entity.CategoryEntity
import com.example.smartspend.data.local.entity.DebtEntity
import com.example.smartspend.data.local.entity.DebtType
import com.example.smartspend.data.local.entity.RecurringTransactionEntity
import com.example.smartspend.data.local.entity.SavingsGoalEntity
import com.example.smartspend.data.local.entity.TransactionEntity
import com.example.smartspend.data.local.entity.TransactionType
import com.example.smartspend.data.local.entity.TransactionWithDetails
import com.example.smartspend.data.local.entity.WalletEntity
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class ExpenseRepository(private val db: AppDatabase) {

    private val transactionDao = db.transactionDao()
    private val categoryDao = db.categoryDao()
    private val walletDao = db.walletDao()
    private val budgetDao = db.budgetDao()
    private val savingsGoalDao = db.savingsGoalDao()
    private val recurringDao = db.recurringTransactionDao()
    private val debtDao = db.debtDao()

    val allTransactions: Flow<List<TransactionWithDetails>> =
        transactionDao.getAllTransactionsWithDetails()

    val allCategories: Flow<List<CategoryEntity>> =
        categoryDao.getAllCategories()

    val allWallets: Flow<List<WalletEntity>> =
        walletDao.getAllWallets()

    val allSavingsGoals: Flow<List<SavingsGoalEntity>> =
        savingsGoalDao.getAllGoals()

    val allRecurringTransactions: Flow<List<RecurringTransactionEntity>> =
        recurringDao.getAllRecurring()

    val allDebts: Flow<List<DebtEntity>> =
        debtDao.getAllDebts()

    fun getBudgetsWithProgress(startOfMonth: Long, endOfMonth: Long): Flow<List<BudgetWithProgress>> =
        budgetDao.getBudgetsWithProgress(startOfMonth, endOfMonth)

    fun getCategoriesByType(type: TransactionType): Flow<List<CategoryEntity>> =
        categoryDao.getCategoriesByType(type)

    fun getTotalIncome(startTime: Long, endTime: Long): Flow<Double?> =
        transactionDao.getTotalIncome(startTime, endTime)

    fun getTotalExpense(startTime: Long, endTime: Long): Flow<Double?> =
        transactionDao.getTotalExpense(startTime, endTime)

    suspend fun insertTransaction(
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        walletId: Long,
        note: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        db.withTransaction {
            val transaction = TransactionEntity(
                amount = amount,
                type = type,
                categoryId = categoryId,
                walletId = walletId,
                timestamp = timestamp,
                note = note
            )
            transactionDao.insertTransaction(transaction)
            adjustWalletForTransaction(transaction)
        }
    }

    suspend fun updateTransaction(
        oldTransaction: TransactionWithDetails,
        newAmount: Double,
        newType: TransactionType,
        newCategoryId: Long,
        newWalletId: Long,
        newNote: String,
        newTimestamp: Long = oldTransaction.timestamp
    ) {
        if (oldTransaction.isTransfer) return
        db.withTransaction {
            // Hoàn lại số dư ví cũ như thể đã hủy giao dịch cũ
            walletDao.adjustBalance(oldTransaction.walletId, rollbackAmount(oldTransaction))

            val updatedEntity = TransactionEntity(
                id = oldTransaction.id,
                amount = newAmount,
                type = newType,
                categoryId = newCategoryId,
                walletId = newWalletId,
                timestamp = newTimestamp,
                note = newNote,
                receiptImagePath = oldTransaction.receiptImagePath,
                isTransfer = false
            )
            transactionDao.updateTransaction(updatedEntity)
            walletDao.adjustBalance(newWalletId, applyAmount(updatedEntity))
        }
    }

    suspend fun deleteTransaction(transaction: TransactionWithDetails) {
        if (transaction.isTransfer) return
        db.withTransaction {
            val entity = TransactionEntity(
                id = transaction.id,
                amount = transaction.amount,
                type = transaction.type,
                categoryId = transaction.categoryId,
                walletId = transaction.walletId,
                timestamp = transaction.timestamp,
                note = transaction.note,
                receiptImagePath = transaction.receiptImagePath,
                isTransfer = transaction.isTransfer
            )
            transactionDao.deleteTransaction(entity)
            walletDao.adjustBalance(transaction.walletId, rollbackAmount(transaction))
        }
    }

    suspend fun transferBetweenWallets(
        fromWalletId: Long,
        toWalletId: Long,
        amount: Double,
        note: String
    ) {
        if (fromWalletId == toWalletId || amount <= 0.0) return
        db.withTransaction {
            val source = walletDao.getWalletById(fromWalletId)
                ?: throw IllegalArgumentException("Không tìm thấy ví nguồn")
            if (source.balance < amount) {
                throw IllegalArgumentException("Số dư ví ${source.name} không đủ")
            }
            val target = walletDao.getWalletById(toWalletId)
                ?: throw IllegalArgumentException("Không tìm thấy ví đích")

            val expenseCategory = ensureSystemCategory("Chuyển tiền", TransactionType.EXPENSE)
            val incomeCategory = ensureSystemCategory("Nhận chuyển tiền", TransactionType.INCOME)

            val timestamp = System.currentTimeMillis()
            val transferNote = note.ifBlank { "Chuyển tiền giữa các ví" }

            transactionDao.insertTransaction(
                TransactionEntity(
                    amount = amount,
                    type = TransactionType.EXPENSE,
                    categoryId = expenseCategory.id,
                    walletId = fromWalletId,
                    timestamp = timestamp,
                    note = "Chuyển đến ${target.name} • $transferNote",
                    isTransfer = true
                )
            )
            transactionDao.insertTransaction(
                TransactionEntity(
                    amount = amount,
                    type = TransactionType.INCOME,
                    categoryId = incomeCategory.id,
                    walletId = toWalletId,
                    timestamp = timestamp + 1,
                    note = "Nhận từ ${source.name} • $transferNote",
                    isTransfer = true
                )
            )
            walletDao.adjustBalance(fromWalletId, -amount)
            walletDao.adjustBalance(toWalletId, amount)
        }
    }

    suspend fun setBudget(categoryId: Long, limitAmount: Double) {
        db.withTransaction {
            budgetDao.insertOrUpdateBudget(
                BudgetEntity(categoryId = categoryId, limitAmount = limitAmount)
            )
        }
    }

    suspend fun deleteBudget(categoryId: Long) {
        budgetDao.deleteBudgetByCategoryId(categoryId)
    }

    suspend fun addWallet(name: String, initialBalance: Double) {
        walletDao.insertWallet(
            WalletEntity(
                name = name,
                balance = initialBalance,
                iconName = "CreditCard",
                colorHex = "#1E88E5"
            )
        )
    }

    suspend fun addCategory(name: String, type: TransactionType, iconName: String, colorHex: String) {
        categoryDao.insertCategory(
            CategoryEntity(
                name = name,
                type = type,
                iconName = iconName,
                colorHex = colorHex,
                isDefault = false
            )
        )
    }

    // ---------------------- Mục tiêu tiết kiệm (FR17) ----------------------

    suspend fun addSavingsGoal(
        name: String,
        targetAmount: Double,
        deadline: Long?,
        iconName: String = "Savings",
        colorHex: String = "#0E7C66"
    ) {
        savingsGoalDao.insertGoal(
            SavingsGoalEntity(
                name = name,
                targetAmount = targetAmount,
                deadline = deadline,
                iconName = iconName,
                colorHex = colorHex
            )
        )
    }

    suspend fun updateSavingsGoal(goal: SavingsGoalEntity) {
        savingsGoalDao.updateGoal(goal)
    }

    suspend fun contributeToGoal(goal: SavingsGoalEntity, amount: Double) {
        if (amount <= 0) return
        savingsGoalDao.updateGoal(
            goal.copy(savedAmount = (goal.savedAmount + amount).coerceAtMost(goal.targetAmount))
        )
    }

    suspend fun deleteSavingsGoal(goal: SavingsGoalEntity) {
        savingsGoalDao.deleteGoal(goal)
    }

    // ---------------------- Giao dịch định kỳ (FR18) ----------------------

    suspend fun addRecurringTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        walletId: Long,
        note: String,
        dayOfMonth: Int
    ) {
        recurringDao.insertRecurring(
            RecurringTransactionEntity(
                title = title,
                amount = amount,
                type = type,
                categoryId = categoryId,
                walletId = walletId,
                note = note,
                dayOfMonth = dayOfMonth.coerceIn(1, 31),
                lastAppliedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleRecurring(recurring: RecurringTransactionEntity, enabled: Boolean) {
        recurringDao.updateRecurring(recurring.copy(isEnabled = enabled))
    }

    suspend fun deleteRecurring(recurring: RecurringTransactionEntity) {
        recurringDao.deleteRecurring(recurring)
    }

    /**
     * Tự động ghi nhận các giao dịch định kỳ đã tới ngày hẹn trong tháng.
     * Mỗi giao dịch chỉ được tạo tối đa một lần trong một tháng.
     */
    suspend fun applyDueRecurringTransactions(): Int = db.withTransaction {
        val now = Calendar.getInstance()
        val startOfMonth = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val currentDay = now.get(Calendar.DAY_OF_MONTH)
        val maxDay = now.getActualMaximum(Calendar.DAY_OF_MONTH)

        var appliedCount = 0
        recurringDao.getEnabledRecurringOnce().forEach { recurring ->
            val targetDay = recurring.dayOfMonth.coerceAtMost(maxDay)
            val appliedThisMonth = recurring.lastAppliedAt?.let { it >= startOfMonth } ?: false
            if (!appliedThisMonth && currentDay >= targetDay) {
                    val transaction = TransactionEntity(
                        amount = recurring.amount,
                        type = recurring.type,
                        categoryId = recurring.categoryId,
                        walletId = recurring.walletId,
                        timestamp = Calendar.getInstance().apply {
                            set(Calendar.DAY_OF_MONTH, targetDay)
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 1)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis,
                        note = recurring.note.ifBlank { recurring.title }
                    )
                transactionDao.insertTransaction(transaction)
                adjustWalletForTransaction(transaction)
                recurringDao.updateRecurring(recurring.copy(lastAppliedAt = System.currentTimeMillis()))
                appliedCount++
            }
        }
        appliedCount
    }

    // ---------------------- Sổ nợ (FR19) ----------------------

    suspend fun addDebt(
        personName: String,
        amount: Double,
        type: DebtType,
        dueDate: Long?,
        note: String
    ) {
        debtDao.insertDebt(
            DebtEntity(
                personName = personName,
                amount = amount,
                type = type,
                dueDate = dueDate,
                note = note
            )
        )
    }

    suspend fun setDebtSettled(debt: DebtEntity, settled: Boolean) {
        debtDao.updateDebt(debt.copy(isSettled = settled))
    }

    suspend fun deleteDebt(debt: DebtEntity) {
        debtDao.deleteDebt(debt)
    }

    // ---------------------- Dữ liệu mẫu & tiện ích ----------------------

    suspend fun ensureSystemCategories() {
        ensureSystemCategory("Chuyển tiền", TransactionType.EXPENSE)
        ensureSystemCategory("Nhận chuyển tiền", TransactionType.INCOME)
    }

    private suspend fun ensureSystemCategory(name: String, type: TransactionType): CategoryEntity {
        categoryDao.getCategoryByNameAndType(name, type)?.let { return it }
        val id = categoryDao.insertCategory(
            CategoryEntity(
                name = name,
                type = type,
                iconName = "SwapHoriz",
                colorHex = "#607D8B",
                isDefault = true,
                isSystem = true
            )
        )
        return CategoryEntity(
            id = id,
            name = name,
            type = type,
            iconName = "SwapHoriz",
            colorHex = "#607D8B",
            isDefault = true,
            isSystem = true
        )
    }

    suspend fun seedSampleDataIfEmpty() = db.withTransaction {
        if (walletDao.getWalletCount() == 0) {
            walletDao.insertWallet(
                WalletEntity(name = "Tiền mặt", balance = 3_500_000.0, iconName = "Payments", colorHex = "#0E7C66")
            )
            walletDao.insertWallet(
                WalletEntity(name = "Tài khoản Ngân hàng", balance = 25_800_000.0, iconName = "CreditCard", colorHex = "#1E88E5")
            )
            walletDao.insertWallet(
                WalletEntity(name = "Ví MoMo", balance = 2_450_000.0, iconName = "AccountBalanceWallet", colorHex = "#D81B60")
            )
        }

        if (categoryDao.getCategoryCount() == 0) {
            categoryDao.insertAll(defaultCategories())
        }

        ensureSystemCategories()

        if (transactionDao.getTransactionCount() == 0) {
            val now = System.currentTimeMillis()
            val dayMs = 24 * 60 * 60 * 1000L

            val wallets = walletDao.getAllWalletsOnce()
            val walletCash = wallets.find { it.name.contains("Tiền mặt") } ?: wallets.firstOrNull()
            val walletBank = wallets.find { it.name.contains("Ngân hàng") } ?: wallets.firstOrNull()
            val walletMomo = wallets.find { it.name.contains("MoMo") } ?: wallets.firstOrNull()

            val categories = categoryDao.getAllCategoriesOnce()
            val catAnUong = categories.find { it.name == "Ăn uống" } ?: categories.firstOrNull()
            val catDiLai = categories.find { it.name.contains("Đi lại") } ?: categories.firstOrNull()
            val catMuaSam = categories.find { it.name == "Mua sắm" } ?: categories.firstOrNull()
            val catHoaDon = categories.find { it.name.contains("Hóa đơn") } ?: categories.firstOrNull()
            val catGiaiTri = categories.find { it.name == "Giải trí" } ?: categories.firstOrNull()
            val catYTe = categories.find { it.name.contains("Y tế") } ?: categories.firstOrNull()
            val catLuong = categories.find { it.name == "Tiền lương" } ?: categories.firstOrNull()
            val catThuong = categories.find { it.name.contains("Thưởng") } ?: categories.firstOrNull()

            if (walletCash != null && walletBank != null && walletMomo != null &&
                catAnUong != null && catDiLai != null && catMuaSam != null &&
                catHoaDon != null && catGiaiTri != null && catYTe != null &&
                catLuong != null && catThuong != null) {

                val sampleTransactions = listOf(
                    TransactionEntity(amount = 25_000_000.0, type = TransactionType.INCOME, categoryId = catLuong.id, walletId = walletBank.id, timestamp = now - 10 * dayMs, note = "Lương công ty"),
                    TransactionEntity(amount = 3_500_000.0, type = TransactionType.INCOME, categoryId = catThuong.id, walletId = walletBank.id, timestamp = now - 5 * dayMs, note = "Thưởng KPI quý"),
                    TransactionEntity(amount = 350_000.0, type = TransactionType.EXPENSE, categoryId = catAnUong.id, walletId = walletCash.id, timestamp = now - 1 * dayMs, note = "Nhà hàng Phố Ngon"),
                    TransactionEntity(amount = 90_000.0, type = TransactionType.EXPENSE, categoryId = catDiLai.id, walletId = walletCash.id, timestamp = now - 2 * dayMs, note = "Cây xăng Petrolimex"),
                    TransactionEntity(amount = 850_000.0, type = TransactionType.EXPENSE, categoryId = catHoaDon.id, walletId = walletBank.id, timestamp = now - 3 * dayMs, note = "Điện EVN & Internet"),
                    TransactionEntity(amount = 620_000.0, type = TransactionType.EXPENSE, categoryId = catMuaSam.id, walletId = walletMomo.id, timestamp = now - 4 * dayMs, note = "Đồ thời trang Shopee"),
                    TransactionEntity(amount = 240_000.0, type = TransactionType.EXPENSE, categoryId = catGiaiTri.id, walletId = walletMomo.id, timestamp = now - 6 * dayMs, note = "Vé xem phim CGV"),
                    TransactionEntity(amount = 45_000.0, type = TransactionType.EXPENSE, categoryId = catAnUong.id, walletId = walletCash.id, timestamp = now, note = "Highlands Coffee"),
                    TransactionEntity(amount = 320_000.0, type = TransactionType.EXPENSE, categoryId = catYTe.id, walletId = walletBank.id, timestamp = now - 7 * dayMs, note = "Nhà thuốc Pharmacity"),
                    TransactionEntity(amount = 580_000.0, type = TransactionType.EXPENSE, categoryId = catMuaSam.id, walletId = walletMomo.id, timestamp = now - 8 * dayMs, note = "Thực phẩm WinMart")
                )
                sampleTransactions.forEach { transaction ->
                    transactionDao.insertTransaction(transaction)
                    adjustWalletForTransaction(transaction)
                }

                budgetDao.insertOrUpdateBudget(BudgetEntity(categoryId = catAnUong.id, limitAmount = 5_000_000.0))
                budgetDao.insertOrUpdateBudget(BudgetEntity(categoryId = catMuaSam.id, limitAmount = 3_000_000.0))
                budgetDao.insertOrUpdateBudget(BudgetEntity(categoryId = catHoaDon.id, limitAmount = 2_000_000.0))
                budgetDao.insertOrUpdateBudget(BudgetEntity(categoryId = catGiaiTri.id, limitAmount = 1_500_000.0))

                savingsGoalDao.insertGoal(
                    SavingsGoalEntity(
                        name = "Mua laptop mới",
                        targetAmount = 25_000_000.0,
                        savedAmount = 8_000_000.0,
                        deadline = now + 120 * dayMs,
                        iconName = "Laptop",
                        colorHex = "#1E88E5"
                    )
                )
                savingsGoalDao.insertGoal(
                    SavingsGoalEntity(
                        name = "Quỹ du lịch",
                        targetAmount = 10_000_000.0,
                        savedAmount = 2_500_000.0,
                        deadline = now + 200 * dayMs,
                        iconName = "Flight",
                        colorHex = "#FF7043"
                    )
                )

                recurringDao.insertRecurring(
                    RecurringTransactionEntity(
                        title = "Tiền trọ",
                        amount = 3_500_000.0,
                        type = TransactionType.EXPENSE,
                        categoryId = catHoaDon.id,
                        walletId = walletBank.id,
                        note = "Tiền trọ hàng tháng",
                        dayOfMonth = 5,
                        lastAppliedAt = now
                    )
                )
                recurringDao.insertRecurring(
                    RecurringTransactionEntity(
                        title = "Internet",
                        amount = 220_000.0,
                        type = TransactionType.EXPENSE,
                        categoryId = catHoaDon.id,
                        walletId = walletBank.id,
                        note = "Cước Internet hàng tháng",
                        dayOfMonth = 10,
                        lastAppliedAt = now
                    )
                )

                debtDao.insertDebt(
                    DebtEntity(
                        personName = "Minh",
                        amount = 500_000.0,
                        type = DebtType.LENT,
                        dueDate = now + 10 * dayMs,
                        note = "Cho vay tiền ăn trưa"
                    )
                )
                debtDao.insertDebt(
                    DebtEntity(
                        personName = "Chị Lan",
                        amount = 1_000_000.0,
                        type = DebtType.BORROWED,
                        dueDate = now + 20 * dayMs,
                        note = "Vay mua quà tặng"
                    )
                )
            }
        }
    }

    /** Khôi phục dữ liệu mẫu (FR12 - khôi phục dữ liệu). */
    suspend fun resetToSampleData() {
        db.withTransaction {
            transactionDao.deleteAllTransactions()
            budgetDao.deleteAllBudgets()
            recurringDao.deleteAllRecurring()
            savingsGoalDao.deleteAllGoals()
            debtDao.deleteAllDebts()
            walletDao.deleteAllWallets()
            categoryDao.deleteAllCategories()
        }
        seedSampleDataIfEmpty()
    }

    private suspend fun adjustWalletForTransaction(transaction: TransactionEntity) {
        walletDao.adjustBalance(transaction.walletId, applyAmount(transaction))
    }

    private fun defaultCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(id = 1, name = "Ăn uống", type = TransactionType.EXPENSE, iconName = "Restaurant", colorHex = "#FF7043", isDefault = true),
        CategoryEntity(id = 2, name = "Đi lại / Xăng xe", type = TransactionType.EXPENSE, iconName = "DirectionsCar", colorHex = "#42A5F5", isDefault = true),
        CategoryEntity(id = 3, name = "Mua sắm", type = TransactionType.EXPENSE, iconName = "ShoppingCart", colorHex = "#AB47BC", isDefault = true),
        CategoryEntity(id = 4, name = "Hóa đơn & Tiện ích", type = TransactionType.EXPENSE, iconName = "ReceiptLong", colorHex = "#FFA726", isDefault = true),
        CategoryEntity(id = 5, name = "Giải trí", type = TransactionType.EXPENSE, iconName = "SportsEsports", colorHex = "#EC407A", isDefault = true),
        CategoryEntity(id = 6, name = "Y tế & Sức khỏe", type = TransactionType.EXPENSE, iconName = "LocalHospital", colorHex = "#26A69A", isDefault = true),
        CategoryEntity(id = 7, name = "Tiền lương", type = TransactionType.INCOME, iconName = "Payments", colorHex = "#2E7D32", isDefault = true),
        CategoryEntity(id = 8, name = "Thưởng & Quà", type = TransactionType.INCOME, iconName = "CardGiftcard", colorHex = "#66BB6A", isDefault = true),
        CategoryEntity(id = 9, name = "Đầu tư / Lãi", type = TransactionType.INCOME, iconName = "TrendingUp", colorHex = "#26C6DA", isDefault = true)
    )

    private fun rollbackAmount(transaction: TransactionWithDetails): Double =
        if (transaction.type == TransactionType.INCOME) -transaction.amount else transaction.amount

    private fun applyAmount(transaction: TransactionEntity): Double =
        if (transaction.type == TransactionType.INCOME) transaction.amount else -transaction.amount
}
