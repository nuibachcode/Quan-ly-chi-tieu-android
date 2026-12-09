package com.example.smartspend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.smartspend.data.local.entity.BudgetWithProgress
import com.example.smartspend.data.local.entity.CategoryEntity
import com.example.smartspend.data.local.entity.DebtEntity
import com.example.smartspend.data.local.entity.DebtType
import com.example.smartspend.data.local.entity.RecurringTransactionEntity
import com.example.smartspend.data.local.entity.SavingsGoalEntity
import com.example.smartspend.data.local.entity.TransactionType
import com.example.smartspend.data.local.entity.TransactionWithDetails
import com.example.smartspend.data.local.entity.WalletEntity
import com.example.smartspend.data.repository.ExpenseRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

enum class InsightLevel {
    POSITIVE,
    WARNING,
    DANGER
}

data class SpendingInsight(
    val level: InsightLevel,
    val title: String,
    val message: String
)

data class MonthlyOverview(
    val income: Double = 0.0,
    val expense: Double = 0.0,
    val projectedExpense: Double = 0.0
)

class ExpenseViewModel(
    private val repository: ExpenseRepository
) : ViewModel() {

    init {
        viewModelScope.launch {
            // Tạo dữ liệu mẫu an toàn (chỉ khi cơ sở dữ liệu thực sự trống)
            repository.seedSampleDataIfEmpty()
            // Tự động ghi nhận các giao dịch định kỳ đã tới hạn
            repository.applyDueRecurringTransactions()
        }
    }

    // Tính thời điểm đầu tháng hiện tại
    val startOfMonth: Long
        get() {
            val cal = Calendar.getInstance()
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

    val endOfMonth: Long
        get() {
            val cal = Calendar.getInstance()
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.add(Calendar.MONTH, 1)
            return cal.timeInMillis
        }

    val transactions: StateFlow<List<TransactionWithDetails>> =
        repository.allTransactions.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val wallets: StateFlow<List<WalletEntity>> =
        repository.allWallets.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val categories: StateFlow<List<CategoryEntity>> =
        repository.allCategories.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val budgets: StateFlow<List<BudgetWithProgress>> =
        repository.getBudgetsWithProgress(startOfMonth, endOfMonth).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val savingsGoals: StateFlow<List<SavingsGoalEntity>> =
        repository.allSavingsGoals.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val recurringTransactions: StateFlow<List<RecurringTransactionEntity>> =
        repository.allRecurringTransactions.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val debts: StateFlow<List<DebtEntity>> =
        repository.allDebts.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val totalBalance: StateFlow<Double> =
        repository.allWallets.map { list ->
            list.sumOf { it.balance }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0.0
        )

    val monthIncome: StateFlow<Double> =
        repository.getTotalIncome(startOfMonth, endOfMonth).map { it ?: 0.0 }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0.0
        )

    val monthExpense: StateFlow<Double> =
        repository.getTotalExpense(startOfMonth, endOfMonth).map { it ?: 0.0 }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0.0
        )

    /**
     * Cảnh báo chi tiêu dựa trên quy tắc nội bộ (FR15 - Smart Insights).
     * Kết hợp hạn mức ngân sách và dự báo chi tiêu theo tốc độ chi hiện tại.
     */
    val spendingInsight: StateFlow<SpendingInsight?> = combine(
        monthIncome,
        monthExpense,
        budgets
    ) { income, expense, budgetList ->
        if (income == 0.0 && expense == 0.0 && budgetList.isEmpty()) {
            return@combine null
        }

        val now = Calendar.getInstance()
        val day = now.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val daysInMonth = now.getActualMaximum(Calendar.DAY_OF_MONTH)
        val projected = expense / day * daysInMonth

        val overBudgets = budgetList.filter { it.isOverBudget }
        val warningBudgets = budgetList.filter { it.isWarning }

        when {
            overBudgets.isNotEmpty() -> SpendingInsight(
                level = InsightLevel.DANGER,
                title = "Đã vượt ${overBudgets.size} hạn mức",
                message = "Bạn đang chi quá hạn mức ở ${overBudgets.joinToString { it.categoryName }}. Hãy xem lại các khoản chi lớn trong tháng."
            )
            warningBudgets.isNotEmpty() -> SpendingInsight(
                level = InsightLevel.WARNING,
                title = "Sắp chạm hạn mức",
                message = "${warningBudgets.joinToString { it.categoryName }} đã dùng trên 80% hạn mức. Dự báo cuối tháng khoảng ${formatMoney(projected)} đ."
            )
            income > 0 && projected > income -> SpendingInsight(
                level = InsightLevel.WARNING,
                title = "Dự báo chi vượt thu",
                message = "Với tốc độ chi hiện tại, cuối tháng bạn có thể chi khoảng ${formatMoney(projected)} đ, cao hơn thu nhập ${formatMoney(income)} đ."
            )
            else -> SpendingInsight(
                level = InsightLevel.POSITIVE,
                title = "Chi tiêu trong tầm kiểm soát",
                message = "Bạn đã chi ${formatMoney(expense)} đ trong tháng. Dự báo cả tháng khoảng ${formatMoney(projected)} đ."
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    private fun formatMoney(value: Double): String {
        val formatter = java.text.DecimalFormat("#,###")
        return "${formatter.format(value)} đ"
    }

    // Bộ lọc thời gian (Time Filter)
    enum class TimeFilter(val label: String) {
        ALL("Tất cả"),
        TODAY("Hôm nay"),
        THIS_WEEK("Tuần này"),
        THIS_MONTH("Tháng này")
    }

    private val _selectedTimeFilter = MutableStateFlow(TimeFilter.THIS_MONTH)
    val selectedTimeFilter: StateFlow<TimeFilter> = _selectedTimeFilter.asStateFlow()

    fun setTimeFilter(filter: TimeFilter) {
        _selectedTimeFilter.value = filter
    }

    // Tìm kiếm giao dịch
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    val filteredTransactions: StateFlow<List<TransactionWithDetails>> =
        combine(transactions, _searchQuery, _selectedTimeFilter) { list, query, filter ->
            val timeFiltered = when (filter) {
                TimeFilter.ALL -> list
                TimeFilter.TODAY -> {
                    val startOfDay = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    list.filter { it.timestamp >= startOfDay }
                }
                TimeFilter.THIS_WEEK -> {
                    val startOfWeek = Calendar.getInstance().apply {
                        firstDayOfWeek = Calendar.MONDAY
                        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    list.filter { it.timestamp >= startOfWeek }
                }
                TimeFilter.THIS_MONTH -> {
                    list.filter { it.timestamp >= startOfMonth && it.timestamp < endOfMonth }
                }
            }

            if (query.isBlank()) {
                timeFiltered
            } else {
                val lower = query.lowercase().trim()
                timeFiltered.filter {
                    it.categoryName.lowercase().contains(lower) ||
                        it.note.lowercase().contains(lower) ||
                        it.walletName.lowercase().contains(lower)
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun addTransaction(
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        walletId: Long,
        note: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            repository.insertTransaction(
                amount = amount,
                type = type,
                categoryId = categoryId,
                walletId = walletId,
                note = note.trim(),
                timestamp = timestamp
            )
        }
    }

    fun updateTransaction(
        oldTransaction: TransactionWithDetails,
        newAmount: Double,
        newType: TransactionType,
        newCategoryId: Long,
        newWalletId: Long,
        newNote: String,
        newTimestamp: Long = oldTransaction.timestamp
    ) {
        viewModelScope.launch {
            repository.updateTransaction(
                oldTransaction = oldTransaction,
                newAmount = newAmount,
                newType = newType,
                newCategoryId = newCategoryId,
                newWalletId = newWalletId,
                newNote = newNote,
                newTimestamp = newTimestamp
            )
        }
    }

    fun deleteTransaction(transaction: TransactionWithDetails) {
        viewModelScope.launch {
            repository.deleteTransaction(transaction)
        }
    }

    fun setBudget(categoryId: Long, limitAmount: Double) {
        viewModelScope.launch {
            repository.setBudget(categoryId, limitAmount)
        }
    }

    fun deleteBudget(categoryId: Long) {
        viewModelScope.launch {
            repository.deleteBudget(categoryId)
        }
    }

    fun addWallet(name: String, initialBalance: Double) {
        viewModelScope.launch {
            repository.addWallet(name, initialBalance)
        }
    }

    fun transferBetweenWallets(
        fromWalletId: Long,
        toWalletId: Long,
        amount: Double,
        note: String
    ) {
        viewModelScope.launch {
            runCatching {
                repository.transferBetweenWallets(fromWalletId, toWalletId, amount, note)
            }
        }
    }

    fun addCategory(name: String, type: TransactionType, iconName: String, colorHex: String) {
        viewModelScope.launch {
            repository.addCategory(name, type, iconName, colorHex)
        }
    }

    // ----- Mục tiêu tiết kiệm -----
    fun addSavingsGoal(name: String, targetAmount: Double, deadline: Long?) {
        viewModelScope.launch {
            repository.addSavingsGoal(name, targetAmount, deadline)
        }
    }

    fun contributeToGoal(goal: SavingsGoalEntity, amount: Double) {
        viewModelScope.launch {
            repository.contributeToGoal(goal, amount)
        }
    }

    fun deleteSavingsGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            repository.deleteSavingsGoal(goal)
        }
    }

    // ----- Giao dịch định kỳ -----
    fun addRecurringTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        walletId: Long,
        note: String,
        dayOfMonth: Int
    ) {
        viewModelScope.launch {
            repository.addRecurringTransaction(
                title = title,
                amount = amount,
                type = type,
                categoryId = categoryId,
                walletId = walletId,
                note = note,
                dayOfMonth = dayOfMonth
            )
        }
    }

    fun toggleRecurring(recurring: RecurringTransactionEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleRecurring(recurring, enabled)
        }
    }

    fun deleteRecurring(recurring: RecurringTransactionEntity) {
        viewModelScope.launch {
            repository.deleteRecurring(recurring)
        }
    }

    // ----- Sổ nợ -----
    fun addDebt(
        personName: String,
        amount: Double,
        type: DebtType,
        dueDate: Long?,
        note: String
    ) {
        viewModelScope.launch {
            repository.addDebt(personName, amount, type, dueDate, note)
        }
    }

    fun setDebtSettled(debt: DebtEntity, settled: Boolean) {
        viewModelScope.launch {
            repository.setDebtSettled(debt, settled)
        }
    }

    fun deleteDebt(debt: DebtEntity) {
        viewModelScope.launch {
            repository.deleteDebt(debt)
        }
    }

    fun resetToSampleData() {
        viewModelScope.launch {
            repository.resetToSampleData()
        }
    }

    /** Gọi khi quay lại ứng dụng để không bỏ lỡ giao dịch định kỳ trong ngày. */
    fun applyDueRecurringTransactions() {
        viewModelScope.launch {
            repository.applyDueRecurringTransactions()
        }
    }
}

class ExpenseViewModelFactory(
    private val repository: ExpenseRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ExpenseViewModel::class.java)) {
            return ExpenseViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
