package com.example.smartspend.ui.viewmodel

import android.util.Log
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
import com.example.smartspend.domain.BusinessException
import com.example.smartspend.domain.FinanceRules
import com.example.smartspend.domain.MonthSummary
import com.example.smartspend.domain.SpendingInsight
import com.example.smartspend.utils.DateUtils
import com.example.smartspend.utils.Formatters
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Dữ liệu cho màn hình Thống kê: tháng đang xem và xu hướng 6 tháng tính tới tháng đó. */
data class StatisticsState(
    val month: MonthSummary,
    val trend: List<MonthSummary>,
    val canGoNext: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseViewModel(
    private val repository: ExpenseRepository
) : ViewModel() {

    private val _messages = Channel<String>(Channel.BUFFERED)

    /** Thông báo một lần cho người dùng, kể cả lỗi nghiệp vụ từ repository. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    /** Ngày hiện tại; được làm mới khi quay lại ứng dụng để số liệu không kẹt ở ngày/tháng cũ. */
    private val today = MutableStateFlow(DateUtils.startOfDay())
    private val currentMonth: Flow<Long> = today.map { DateUtils.startOfMonth(it) }.distinctUntilChanged()

    init {
        // Chỉ tạo dữ liệu mẫu khi cơ sở dữ liệu hoàn toàn mới. Khoản định kỳ được ghi ở onAppResumed().
        launchAction { repository.seedSampleDataIfEmpty() }
    }

    private fun <T> Flow<T>.asState(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)

    val transactions: StateFlow<List<TransactionWithDetails>> = repository.allTransactions.asState(emptyList())
    val wallets: StateFlow<List<WalletEntity>> = repository.allWallets.asState(emptyList())
    val categories: StateFlow<List<CategoryEntity>> = repository.allCategories.asState(emptyList())
    val savingsGoals: StateFlow<List<SavingsGoalEntity>> = repository.allSavingsGoals.asState(emptyList())
    val recurringTransactions: StateFlow<List<RecurringTransactionEntity>> =
        repository.allRecurringTransactions.asState(emptyList())
    val debts: StateFlow<List<DebtEntity>> = repository.allDebts.asState(emptyList())

    val budgets: StateFlow<List<BudgetWithProgress>> = currentMonth
        .flatMapLatest { repository.getBudgetsWithProgress(it, nextMonth(it)) }
        .asState(emptyList())

    val totalBalance: StateFlow<Double> =
        repository.allWallets.map { list -> list.sumOf { it.balance } }.asState(0.0)

    val monthIncome: StateFlow<Double> = currentMonth
        .flatMapLatest { repository.getTotalIncome(it, nextMonth(it)) }
        .map { it ?: 0.0 }
        .asState(0.0)

    val monthExpense: StateFlow<Double> = currentMonth
        .flatMapLatest { repository.getTotalExpense(it, nextMonth(it)) }
        .map { it ?: 0.0 }
        .asState(0.0)

    /** Cảnh báo chi tiêu dựa trên quy tắc nội bộ (FR15), công thức nằm ở [FinanceRules]. */
    val spendingInsight: StateFlow<SpendingInsight?> =
        combine(monthIncome, monthExpense, budgets, today) { income, expense, budgetList, _ ->
            val date = LocalDate.now()
            FinanceRules.insight(income, expense, budgetList, date.dayOfMonth, date.lengthOfMonth())
        }.asState(null)

    private fun nextMonth(monthStart: Long) = DateUtils.startOfMonth(monthStart, offset = 1)

    // ----- Thống kê theo tháng -----

    private val statisticsOffset = MutableStateFlow(0)

    val statistics: StateFlow<StatisticsState?> =
        combine(repository.allTransactions, currentMonth, statisticsOffset) { list, month, offset ->
            val trend = FinanceRules.monthlyTrend(list, DateUtils.startOfMonth(month, offset = offset))
            StatisticsState(month = trend.last(), trend = trend, canGoNext = offset < 0)
        }.flowOn(Dispatchers.Default).asState(null)

    fun showPreviousMonth() = statisticsOffset.update { it - 1 }

    fun showNextMonth() = statisticsOffset.update { (it + 1).coerceAtMost(0) }

    // ----- Tìm kiếm & bộ lọc thời gian -----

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

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    val filteredTransactions: StateFlow<List<TransactionWithDetails>> =
        combine(transactions, _searchQuery, _selectedTimeFilter, today) { list, query, filter, day ->
            val from = when (filter) {
                TimeFilter.ALL -> Long.MIN_VALUE
                TimeFilter.TODAY -> day
                TimeFilter.THIS_WEEK -> DateUtils.startOfWeek(day)
                TimeFilter.THIS_MONTH -> DateUtils.startOfMonth(day)
            }
            val keyword = query.trim()
            list.filter { item ->
                item.timestamp >= from && (
                    keyword.isEmpty() ||
                        item.categoryName.contains(keyword, ignoreCase = true) ||
                        item.note.contains(keyword, ignoreCase = true) ||
                        item.walletName.contains(keyword, ignoreCase = true)
                    )
            }
        }.asState(emptyList())

    // ----- Thao tác ghi dữ liệu -----

    /**
     * Chạy một thao tác ghi. Thông báo thành công chỉ hiện khi dữ liệu đã ghi xong,
     * còn lỗi thì luôn tới được người dùng.
     */
    private fun launchAction(success: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                success?.let { _messages.send(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: BusinessException) {
                _messages.send(e.message.orEmpty())
            } catch (e: Exception) {
                Log.e("ExpenseViewModel", "Thao tác dữ liệu thất bại", e)
                _messages.send("Có lỗi xảy ra, dữ liệu chưa được thay đổi")
            }
        }
    }

    fun addTransaction(
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        walletId: Long,
        note: String,
        timestamp: Long,
        onFinished: (success: Boolean) -> Unit
    ) = launchAction("Đã thêm giao dịch!") {
        var success = false
        try {
            repository.insertTransaction(amount, type, categoryId, walletId, note.trim(), timestamp)
            success = true
        } finally {
            onFinished(success)
        }
        // Giao dịch của tháng cũ sẽ bị bộ lọc "Tháng này" giấu đi, nên chuyển sang "Tất cả"
        if (timestamp < DateUtils.startOfMonth()) setTimeFilter(TimeFilter.ALL)
    }

    fun updateTransaction(
        id: Long,
        newAmount: Double,
        newType: TransactionType,
        newCategoryId: Long,
        newWalletId: Long,
        newNote: String,
        newTimestamp: Long
    ) = launchAction("Đã cập nhật giao dịch!") {
        repository.updateTransaction(id, newAmount, newType, newCategoryId, newWalletId, newNote, newTimestamp)
    }

    fun deleteTransaction(transaction: TransactionWithDetails) =
        launchAction("Đã xóa giao dịch và hoàn số dư!") { repository.deleteTransaction(transaction.id) }

    fun setBudget(categoryId: Long, limitAmount: Double) =
        launchAction("Đã lưu hạn mức chi tiêu!") { repository.setBudget(categoryId, limitAmount) }

    fun deleteBudget(categoryId: Long) =
        launchAction("Đã xóa hạn mức") { repository.deleteBudget(categoryId) }

    // ----- Ví & danh mục -----

    fun addWallet(name: String, initialBalance: Double) =
        launchAction("Đã thêm ví '$name'!") { repository.addWallet(name, initialBalance) }

    fun renameWallet(walletId: Long, name: String) =
        launchAction("Đã đổi tên ví") { repository.renameWallet(walletId, name) }

    suspend fun countWalletTransactions(walletId: Long): Int = repository.countWalletTransactions(walletId)

    fun deleteWallet(wallet: WalletEntity) =
        launchAction("Đã xóa ví '${wallet.name}'") { repository.deleteWallet(wallet.id) }

    fun transferBetweenWallets(fromWalletId: Long, toWalletId: Long, amount: Double, note: String) =
        launchAction("Chuyển tiền thành công!") {
            repository.transferBetweenWallets(fromWalletId, toWalletId, amount, note)
        }

    fun addCategory(name: String, type: TransactionType, iconName: String, colorHex: String) =
        launchAction("Đã tạo danh mục '$name'!") { repository.addCategory(name, type, iconName, colorHex) }

    fun deleteCategory(category: CategoryEntity) =
        launchAction("Đã xóa danh mục '${category.name}'") { repository.deleteCategory(category) }

    // ----- Mục tiêu tiết kiệm -----

    fun addSavingsGoal(name: String, targetAmount: Double, deadline: Long?) =
        launchAction("Đã tạo mục tiêu '$name'!") { repository.addSavingsGoal(name, targetAmount, deadline) }

    fun contributeToGoal(goal: SavingsGoalEntity, amount: Double, walletId: Long?) = launchAction {
        val accepted = repository.contributeToGoal(goal.id, amount, walletId)
        _messages.send("Đã nạp ${Formatters.moneyWithUnit(accepted)} vào '${goal.name}'")
    }

    fun deleteSavingsGoal(goal: SavingsGoalEntity, refundWalletId: Long?) =
        launchAction("Đã xóa mục tiêu") { repository.deleteSavingsGoal(goal.id, refundWalletId) }

    // ----- Giao dịch định kỳ -----

    fun addRecurringTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        walletId: Long,
        note: String,
        dayOfMonth: Int
    ) = launchAction("Đã thêm giao dịch định kỳ!") {
        repository.addRecurringTransaction(title, amount, type, categoryId, walletId, note, dayOfMonth)
        repository.applyDueRecurringTransactions()
    }

    fun toggleRecurring(recurring: RecurringTransactionEntity, enabled: Boolean) =
        launchAction { repository.toggleRecurring(recurring, enabled) }

    fun deleteRecurring(recurring: RecurringTransactionEntity) =
        launchAction("Đã xóa khoản định kỳ") { repository.deleteRecurring(recurring) }

    // ----- Sổ nợ -----

    fun addDebt(
        personName: String,
        amount: Double,
        type: DebtType,
        dueDate: Long?,
        note: String,
        walletId: Long?
    ) = launchAction("Đã thêm khoản nợ!") {
        repository.addDebt(personName, amount, type, dueDate, note, walletId)
    }

    fun setDebtSettled(debt: DebtEntity, settled: Boolean) =
        launchAction { repository.setDebtSettled(debt.id, settled) }

    fun deleteDebt(debt: DebtEntity) =
        launchAction("Đã xóa khoản nợ") { repository.deleteDebt(debt.id) }

    // ----- Dữ liệu -----

    fun resetToSampleData() =
        launchAction("Đã khôi phục dữ liệu mẫu!") { repository.resetToSampleData() }

    fun startFresh() =
        launchAction("Đã xóa dữ liệu. Bắt đầu ghi chép thôi!") { repository.startFresh() }

    /** Gọi mỗi khi quay lại ứng dụng: cập nhật ngày hiện tại và ghi các khoản định kỳ tới hạn. */
    fun onAppResumed() {
        today.value = DateUtils.startOfDay()
        launchAction { repository.applyDueRecurringTransactions() }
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
