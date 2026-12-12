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
import com.example.smartspend.domain.BusinessException
import com.example.smartspend.domain.RecurringSchedule
import com.example.smartspend.utils.DateUtils
import com.example.smartspend.utils.Formatters
import java.util.UUID
import kotlinx.coroutines.flow.Flow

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

    fun getTotalIncome(startTime: Long, endTime: Long): Flow<Double?> =
        transactionDao.getTotalIncome(startTime, endTime)

    fun getTotalExpense(startTime: Long, endTime: Long): Flow<Double?> =
        transactionDao.getTotalExpense(startTime, endTime)

    // ---------------------- Giao dịch (FR01) ----------------------

    suspend fun insertTransaction(
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        walletId: Long,
        note: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        requirePositive(amount)
        db.withTransaction {
            if (type == TransactionType.EXPENSE) requireBalance(walletId, amount)
            record(
                TransactionEntity(
                    amount = amount,
                    type = type,
                    categoryId = categoryId,
                    walletId = walletId,
                    timestamp = timestamp,
                    note = note
                )
            )
        }
    }

    suspend fun updateTransaction(
        id: Long,
        newAmount: Double,
        newType: TransactionType,
        newCategoryId: Long,
        newWalletId: Long,
        newNote: String,
        newTimestamp: Long
    ) {
        requirePositive(newAmount)
        db.withTransaction {
            // Đọc lại từ DB: dữ liệu trên màn hình có thể đã cũ
            val current = transactionDao.getById(id)
                ?: throw BusinessException("Giao dịch không còn tồn tại")
            if (current.isTransfer) throw BusinessException("Không thể sửa giao dịch nội bộ")

            // Hoàn số dư của giao dịch cũ trước, rồi mới kiểm tra và áp dụng giao dịch mới
            walletDao.adjustBalance(current.walletId, -current.signedAmount())
            if (newType == TransactionType.EXPENSE) requireBalance(newWalletId, newAmount)

            val updated = current.copy(
                amount = newAmount,
                type = newType,
                categoryId = newCategoryId,
                walletId = newWalletId,
                timestamp = newTimestamp,
                note = newNote
            )
            transactionDao.updateTransaction(updated)
            walletDao.adjustBalance(newWalletId, updated.signedAmount())
        }
    }

    /** Xóa giao dịch và hoàn số dư. Giao dịch chuyển ví được xóa cả hai chiều. */
    suspend fun deleteTransaction(id: Long) {
        db.withTransaction {
            // Nếu đã bị xóa (ví dụ bấm hai lần) thì dừng, tránh hoàn tiền hai lần
            val target = transactionDao.getById(id) ?: return@withTransaction
            val rows = when {
                !target.isTransfer -> listOf(target)
                target.transferGroupId != null -> transactionDao.getByTransferGroup(target.transferGroupId)
                else -> throw BusinessException(
                    "Khoản này thuộc mục tiêu tiết kiệm hoặc sổ nợ, hãy xử lý tại tab Kế hoạch"
                )
            }
            rows.forEach { row ->
                transactionDao.deleteTransaction(row)
                walletDao.adjustBalance(row.walletId, -row.signedAmount())
            }
        }
    }

    // ---------------------- Ví (FR02, FR03) ----------------------

    suspend fun transferBetweenWallets(
        fromWalletId: Long,
        toWalletId: Long,
        amount: Double,
        note: String
    ) {
        requirePositive(amount)
        if (fromWalletId == toWalletId) throw BusinessException("Ví nguồn và ví đích phải khác nhau")
        db.withTransaction {
            val source = requireBalance(fromWalletId, amount)
            val target = walletDao.getWalletById(toWalletId)
                ?: throw BusinessException("Không tìm thấy ví đích")
            val groupId = UUID.randomUUID().toString()
            val timestamp = System.currentTimeMillis()
            val suffix = if (note.isBlank()) "" else " • $note"

            recordInternal(
                SystemCategory.TRANSFER_OUT, source.id, amount,
                "Chuyển đến ${target.name}$suffix", groupId, timestamp
            )
            recordInternal(
                SystemCategory.TRANSFER_IN, target.id, amount,
                "Nhận từ ${source.name}$suffix", groupId, timestamp + 1
            )
        }
    }

    suspend fun addWallet(name: String, initialBalance: Double) {
        db.withTransaction {
            requireUniqueWalletName(name, exceptId = null)
            walletDao.insertWallet(
                WalletEntity(name = name, balance = initialBalance, iconName = "CreditCard", colorHex = "#1E88E5")
            )
        }
    }

    suspend fun renameWallet(walletId: Long, name: String) {
        db.withTransaction {
            requireUniqueWalletName(name, exceptId = walletId)
            val wallet = walletDao.getWalletById(walletId) ?: return@withTransaction
            walletDao.updateWallet(wallet.copy(name = name))
        }
    }

    suspend fun countWalletTransactions(walletId: Long): Int = transactionDao.countByWallet(walletId)

    /** Xóa ví; khóa ngoại CASCADE xóa luôn giao dịch và khoản định kỳ của ví đó. */
    suspend fun deleteWallet(walletId: Long) {
        db.withTransaction {
            val wallet = walletDao.getWalletById(walletId) ?: return@withTransaction
            if (walletDao.getWalletCount() <= 1) throw BusinessException("Cần giữ lại ít nhất một ví")
            debtDao.unlinkWallet(walletId)
            walletDao.deleteWallet(wallet)
        }
    }

    private suspend fun requireUniqueWalletName(name: String, exceptId: Long?) {
        if (name.isBlank()) throw BusinessException("Vui lòng nhập tên ví")
        if (walletDao.getAllWalletsOnce().any { it.id != exceptId && it.name.equals(name, ignoreCase = true) }) {
            throw BusinessException("Đã có ví tên '$name'")
        }
    }

    // ---------------------- Ngân sách & danh mục (FR06) ----------------------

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

    suspend fun addCategory(name: String, type: TransactionType, iconName: String, colorHex: String) {
        db.withTransaction {
            if (categoryDao.getAllCategoriesOnce().any { it.type == type && it.name.equals(name, ignoreCase = true) }) {
                throw BusinessException("Đã có danh mục '$name'")
            }
            categoryDao.insertCategory(
                CategoryEntity(name = name, type = type, iconName = iconName, colorHex = colorHex, isDefault = false)
            )
        }
    }

    /** Chỉ xóa danh mục tự tạo và chưa được dùng, để CASCADE không cuốn theo lịch sử giao dịch. */
    suspend fun deleteCategory(category: CategoryEntity) {
        if (category.isDefault || category.isSystem) throw BusinessException("Không thể xóa danh mục mặc định")
        db.withTransaction {
            val used = transactionDao.countByCategory(category.id) + recurringDao.countByCategory(category.id)
            if (used > 0) {
                throw BusinessException("Danh mục '${category.name}' đang được $used giao dịch sử dụng")
            }
            categoryDao.deleteCategory(category)
        }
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

    /**
     * Nạp tiền cho mục tiêu. Nếu chọn ví, tiền được trừ khỏi ví thật sự;
     * [walletId] = null nghĩa là tiền đến từ bên ngoài ứng dụng.
     * @return số tiền thực nạp, không vượt quá phần còn thiếu.
     */
    suspend fun contributeToGoal(goalId: Long, amount: Double, walletId: Long?): Double {
        requirePositive(amount)
        return db.withTransaction {
            val goal = savingsGoalDao.getById(goalId) ?: throw BusinessException("Mục tiêu không còn tồn tại")
            val accepted = amount.coerceAtMost(goal.targetAmount - goal.savedAmount)
            if (accepted <= 0) throw BusinessException("Mục tiêu đã hoàn thành")
            if (walletId != null) {
                requireBalance(walletId, accepted)
                recordInternal(SystemCategory.SAVING_OUT, walletId, accepted, "Nạp mục tiêu ${goal.name}")
            }
            savingsGoalDao.updateGoal(goal.copy(savedAmount = goal.savedAmount + accepted))
            accepted
        }
    }

    /** Xóa mục tiêu; nếu chọn ví thì số tiền đã tích lũy được chuyển về ví đó. */
    suspend fun deleteSavingsGoal(goalId: Long, refundWalletId: Long?) {
        db.withTransaction {
            val goal = savingsGoalDao.getById(goalId) ?: return@withTransaction
            if (refundWalletId != null && goal.savedAmount > 0) {
                recordInternal(SystemCategory.SAVING_IN, refundWalletId, goal.savedAmount, "Rút từ mục tiêu ${goal.name}")
            }
            savingsGoalDao.deleteGoal(goal)
        }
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
        requirePositive(amount)
        recurringDao.insertRecurring(
            RecurringTransactionEntity(
                title = title,
                amount = amount,
                type = type,
                categoryId = categoryId,
                walletId = walletId,
                note = note,
                dayOfMonth = dayOfMonth.coerceIn(1, 31),
                // Tính từ đầu hôm nay: kỳ của hôm nay và sau này được ghi, các ngày đã qua thì không
                lastAppliedAt = DateUtils.startOfDay() - 1
            )
        )
    }

    suspend fun toggleRecurring(recurring: RecurringTransactionEntity, enabled: Boolean) {
        // Khi bật lại, bỏ qua các kỳ rơi vào thời gian đang tắt
        val lastApplied = if (enabled && !recurring.isEnabled) {
            maxOf(recurring.lastAppliedAt ?: 0L, DateUtils.startOfDay() - 1)
        } else {
            recurring.lastAppliedAt
        }
        recurringDao.updateRecurring(recurring.copy(isEnabled = enabled, lastAppliedAt = lastApplied))
    }

    suspend fun deleteRecurring(recurring: RecurringTransactionEntity) {
        recurringDao.deleteRecurring(recurring)
    }

    /**
     * Ghi nhận mọi kỳ đã tới hạn, kể cả các tháng người dùng không mở ứng dụng.
     * Chạy trong một transaction nên gọi đồng thời nhiều lần cũng không ghi trùng.
     * Khoản định kỳ là khoản chắc chắn phát sinh nên không bị chặn khi ví thiếu tiền.
     */
    suspend fun applyDueRecurringTransactions(now: Long = System.currentTimeMillis()): Int = db.withTransaction {
        var appliedCount = 0
        recurringDao.getEnabledRecurringOnce().forEach { recurring ->
            val dueDates = RecurringSchedule.dueDates(recurring.dayOfMonth, recurring.lastAppliedAt, now)
            dueDates.forEach { due ->
                record(
                    TransactionEntity(
                        amount = recurring.amount,
                        type = recurring.type,
                        categoryId = recurring.categoryId,
                        walletId = recurring.walletId,
                        timestamp = due,
                        note = recurring.note.ifBlank { recurring.title }
                    )
                )
            }
            if (dueDates.isNotEmpty()) {
                recurringDao.updateRecurring(recurring.copy(lastAppliedAt = dueDates.last()))
                appliedCount += dueDates.size
            }
        }
        appliedCount
    }

    // ---------------------- Sổ nợ (FR19) ----------------------

    /** Thêm khoản nợ. Nếu chọn ví: cho vay sẽ trừ tiền, đi vay sẽ cộng tiền vào ví. */
    suspend fun addDebt(
        personName: String,
        amount: Double,
        type: DebtType,
        dueDate: Long?,
        note: String,
        walletId: Long?
    ) {
        requirePositive(amount)
        db.withTransaction {
            val debt = DebtEntity(
                personName = personName,
                amount = amount,
                type = type,
                dueDate = dueDate,
                note = note,
                walletId = walletId
            )
            debtDao.insertDebt(debt)
            moveDebtMoney(debt, opening = true)
        }
    }

    suspend fun setDebtSettled(debtId: Long, settled: Boolean) {
        db.withTransaction {
            val debt = debtDao.getById(debtId) ?: return@withTransaction
            if (debt.isSettled == settled) return@withTransaction
            debtDao.updateDebt(debt.copy(isSettled = settled))
            moveDebtMoney(debt, opening = !settled)
        }
    }

    /** Xóa khoản chưa trả được xem như hủy khoản vay: tiền quay về trạng thái trước khi vay. */
    suspend fun deleteDebt(debtId: Long) {
        db.withTransaction {
            val debt = debtDao.getById(debtId) ?: return@withTransaction
            if (!debt.isSettled) moveDebtMoney(debt, opening = false)
            debtDao.deleteDebt(debt)
        }
    }

    /** [opening] = true: lúc giao tiền vay; false: lúc hoàn trả. */
    private suspend fun moveDebtMoney(debt: DebtEntity, opening: Boolean) {
        val walletId = debt.walletId ?: return
        val category = when (debt.type) {
            DebtType.LENT -> if (opening) SystemCategory.LEND else SystemCategory.COLLECT
            DebtType.BORROWED -> if (opening) SystemCategory.BORROW else SystemCategory.REPAY
        }
        if (category.type == TransactionType.EXPENSE) requireBalance(walletId, debt.amount)
        recordInternal(category, walletId, debt.amount, "${category.label}: ${debt.personName}")
    }

    // ---------------------- Dữ liệu mẫu & tiện ích ----------------------

    /**
     * Chỉ tạo dữ liệu mẫu khi cơ sở dữ liệu hoàn toàn mới. Không dựa vào số giao dịch,
     * vì người dùng xóa hết giao dịch không có nghĩa là muốn nhận lại dữ liệu mẫu.
     */
    suspend fun seedSampleDataIfEmpty() {
        db.withTransaction {
            if (walletDao.getWalletCount() == 0 && categoryDao.getCategoryCount() == 0) insertSampleData()
        }
    }

    /** Khôi phục dữ liệu mẫu (FR12). Xóa và tạo lại trong cùng một transaction. */
    suspend fun resetToSampleData() {
        db.withTransaction {
            deleteEverything()
            insertSampleData()
        }
    }

    /** Xóa dữ liệu mẫu để bắt đầu dùng thật: chỉ giữ danh mục mặc định và một ví trống. */
    suspend fun startFresh() {
        db.withTransaction {
            deleteEverything()
            categoryDao.insertAll(SampleData.defaultCategories)
            walletDao.insertWallet(WalletEntity(name = "Tiền mặt", iconName = "Payments", colorHex = "#0E7C66"))
        }
    }

    private suspend fun insertSampleData() {
        val now = System.currentTimeMillis()
        categoryDao.insertAll(SampleData.defaultCategories)
        SampleData.wallets.forEach { walletDao.insertWallet(it) }
        SampleData.transactions(now).forEach { record(it) }
        SampleData.budgets.forEach { budgetDao.insertOrUpdateBudget(it) }
        SampleData.goals(now).forEach { savingsGoalDao.insertGoal(it) }
        SampleData.recurring(now).forEach { recurringDao.insertRecurring(it) }
        SampleData.debts(now).forEach { debtDao.insertDebt(it) }
    }

    private suspend fun deleteEverything() {
        transactionDao.deleteAllTransactions()
        budgetDao.deleteAllBudgets()
        recurringDao.deleteAllRecurring()
        savingsGoalDao.deleteAllGoals()
        debtDao.deleteAllDebts()
        walletDao.deleteAllWallets()
        categoryDao.deleteAllCategories()
    }

    // ---------------------- Nội bộ ----------------------

    /** Danh mục do ứng dụng tự quản lý cho các dòng tiền không phải thu/chi thật. */
    private enum class SystemCategory(val label: String, val type: TransactionType, val iconName: String) {
        TRANSFER_OUT("Chuyển tiền", TransactionType.EXPENSE, "SwapHoriz"),
        TRANSFER_IN("Nhận chuyển tiền", TransactionType.INCOME, "SwapHoriz"),
        SAVING_OUT("Nạp tiết kiệm", TransactionType.EXPENSE, "Savings"),
        SAVING_IN("Rút tiết kiệm", TransactionType.INCOME, "Savings"),
        LEND("Cho vay", TransactionType.EXPENSE, "Handshake"),
        COLLECT("Thu nợ", TransactionType.INCOME, "Handshake"),
        BORROW("Đi vay", TransactionType.INCOME, "Handshake"),
        REPAY("Trả nợ", TransactionType.EXPENSE, "Handshake")
    }

    private suspend fun systemCategoryId(category: SystemCategory): Long =
        categoryDao.getSystemCategory(category.label, category.type)?.id
            ?: categoryDao.insertCategory(
                CategoryEntity(
                    name = category.label,
                    type = category.type,
                    iconName = category.iconName,
                    colorHex = "#607D8B",
                    isDefault = true,
                    isSystem = true
                )
            )

    private suspend fun recordInternal(
        category: SystemCategory,
        walletId: Long,
        amount: Double,
        note: String,
        groupId: String? = null,
        timestamp: Long = System.currentTimeMillis()
    ) = record(
        TransactionEntity(
            amount = amount,
            type = category.type,
            categoryId = systemCategoryId(category),
            walletId = walletId,
            timestamp = timestamp,
            note = note,
            isTransfer = true,
            transferGroupId = groupId
        )
    )

    /** Điểm duy nhất ghi giao dịch mới, nên số dư ví luôn khớp với lịch sử. */
    private suspend fun record(transaction: TransactionEntity) {
        transactionDao.insertTransaction(transaction)
        walletDao.adjustBalance(transaction.walletId, transaction.signedAmount())
    }

    private fun TransactionEntity.signedAmount(): Double =
        if (type == TransactionType.INCOME) amount else -amount

    private suspend fun requireBalance(walletId: Long, amount: Double): WalletEntity {
        val wallet = walletDao.getWalletById(walletId) ?: throw BusinessException("Không tìm thấy ví")
        if (wallet.balance < amount) {
            throw BusinessException("Số dư ví '${wallet.name}' không đủ (${Formatters.moneyWithUnit(wallet.balance)})")
        }
        return wallet
    }

    private fun requirePositive(amount: Double) {
        if (amount <= 0) throw BusinessException("Số tiền phải lớn hơn 0")
    }
}
