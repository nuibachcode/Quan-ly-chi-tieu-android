package com.example.smartspend.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartspend.data.local.entity.CategoryEntity
import com.example.smartspend.data.local.entity.DebtEntity
import com.example.smartspend.data.local.entity.DebtType
import com.example.smartspend.data.local.entity.RecurringTransactionEntity
import com.example.smartspend.data.local.entity.SavingsGoalEntity
import com.example.smartspend.data.local.entity.TransactionType
import com.example.smartspend.data.local.entity.WalletEntity
import com.example.smartspend.ui.components.AnimatedMoney
import com.example.smartspend.ui.components.MoneyTextField
import com.example.smartspend.ui.components.WalletPicker
import com.example.smartspend.ui.components.addToMoneyInput
import com.example.smartspend.ui.components.animatedProgress
import com.example.smartspend.ui.components.rememberEntrance
import com.example.smartspend.ui.components.slideOnReorder
import com.example.smartspend.ui.theme.AccentAmber
import com.example.smartspend.ui.theme.AccentBlue
import com.example.smartspend.ui.theme.ExpenseRed
import com.example.smartspend.ui.theme.IncomeGreen
import com.example.smartspend.ui.theme.PrimaryGreen
import com.example.smartspend.ui.theme.PrimaryGreenDark
import com.example.smartspend.ui.theme.expenseColor
import com.example.smartspend.ui.theme.incomeColor
import com.example.smartspend.ui.viewmodel.ExpenseViewModel
import com.example.smartspend.utils.DateUtils
import com.example.smartspend.utils.Formatters

private enum class PlanTab(val label: String) {
    GOALS("Mục tiêu"),
    RECURRING("Định kỳ"),
    DEBTS("Sổ nợ")
}

@Composable
fun PlanScreen(
    viewModel: ExpenseViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val goals by viewModel.savingsGoals.collectAsState()
    val entrance = rememberEntrance(ready = goals.isNotEmpty())
    val recurring by viewModel.recurringTransactions.collectAsState()
    val debts by viewModel.debts.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val wallets by viewModel.wallets.collectAsState()

    var selectedTab by remember { mutableStateOf(PlanTab.GOALS) }

    var showAddGoal by remember { mutableStateOf(false) }
    var goalToContribute by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var goalToDelete by remember { mutableStateOf<SavingsGoalEntity?>(null) }

    var showAddRecurring by remember { mutableStateOf(false) }
    var recurringToDelete by remember { mutableStateOf<RecurringTransactionEntity?>(null) }

    var showAddDebt by remember { mutableStateOf(false) }
    var debtToDelete by remember { mutableStateOf<DebtEntity?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Kế hoạch tài chính",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Mục tiêu, giao dịch định kỳ và sổ nợ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalIconButton(
                    onClick = {
                        when (selectedTab) {
                            PlanTab.GOALS -> showAddGoal = true
                            PlanTab.RECURRING -> showAddRecurring = true
                            PlanTab.DEBTS -> showAddDebt = true
                        }
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Thêm mới")
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PlanTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                            .clickable { selectedTab = tab }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            PlanTab.GOALS -> {
                item { GoalsSummary(goals, entrance) }

                if (goals.isEmpty()) {
                    item { EmptyPlanCard("Chưa có mục tiêu tiết kiệm", "Bấm nút + để tạo mục tiêu đầu tiên của bạn.") }
                } else {
                    items(goals, key = { "goal-${it.id}" }) { goal ->
                        SavingsGoalCard(
                            goal = goal,
                            onContribute = { goalToContribute = goal },
                            onDelete = { goalToDelete = goal },
                            entrance = entrance,
                            modifier = slideOnReorder()
                        )
                    }
                }
            }

            PlanTab.RECURRING -> {
                item {
                    InfoBanner(
                        icon = Icons.Default.Autorenew,
                        title = "Tự động ghi nhận khi mở ứng dụng",
                        message = "Các khoản lặp lại sẽ được thêm vào giao dịch khi tới ngày hẹn trong tháng."
                    )
                }

                if (recurring.isEmpty()) {
                    item { EmptyPlanCard("Chưa có giao dịch định kỳ", "Thêm tiền trọ, internet hoặc lương hàng tháng để không bỏ sót.") }
                } else {
                    items(recurring, key = { "recurring-${it.id}" }) { item ->
                        RecurringCard(
                            recurring = item,
                            onToggle = { enabled -> viewModel.toggleRecurring(item, enabled) },
                            onDelete = { recurringToDelete = item },
                            modifier = slideOnReorder()
                        )
                    }
                }
            }

            PlanTab.DEBTS -> {
                item { DebtSummary(debts) }

                if (debts.isEmpty()) {
                    item { EmptyPlanCard("Sổ nợ đang trống", "Thêm khoản cho vay hoặc đi vay để theo dõi ngày trả nợ.") }
                } else {
                    items(debts, key = { "debt-${it.id}" }) { debt ->
                        DebtCard(
                            debt = debt,
                            walletName = wallets.firstOrNull { it.id == debt.walletId }?.name,
                            onToggleSettled = { viewModel.setDebtSettled(debt, !debt.isSettled) },
                            onDelete = { debtToDelete = debt },
                            modifier = slideOnReorder()
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(90.dp)) }
    }

    if (showAddGoal) {
        AddSavingsGoalDialog(
            onDismiss = { showAddGoal = false },
            onConfirm = { name, target, deadline ->
                viewModel.addSavingsGoal(name, target, deadline)
                showAddGoal = false
            }
        )
    }

    goalToContribute?.let { goal ->
        ContributeGoalDialog(
            goal = goal,
            wallets = wallets,
            onDismiss = { goalToContribute = null },
            onConfirm = { amount, walletId ->
                viewModel.contributeToGoal(goal, amount, walletId)
                goalToContribute = null
            }
        )
    }

    goalToDelete?.let { goal ->
        var refundWalletId by remember(goal.id) { mutableStateOf<Long?>(null) }
        ConfirmDeleteDialog(
            title = "Xóa mục tiêu?",
            message = "Mục tiêu '${goal.name}' đang có ${Formatters.moneyWithUnit(goal.savedAmount)} đã tiết kiệm.",
            onDismiss = { goalToDelete = null },
            onConfirm = {
                viewModel.deleteSavingsGoal(goal, refundWalletId)
                goalToDelete = null
            }
        ) {
            if (goal.savedAmount > 0) {
                WalletPicker(
                    title = "Chuyển số tiền này về",
                    wallets = wallets,
                    selectedId = refundWalletId,
                    onSelect = { refundWalletId = it },
                    noneLabel = "Không chuyển"
                )
            }
        }
    }

    if (showAddRecurring) {
        AddRecurringDialog(
            categories = categories,
            wallets = wallets,
            onDismiss = { showAddRecurring = false },
            onConfirm = { title, amount, type, categoryId, walletId, note, day ->
                viewModel.addRecurringTransaction(title, amount, type, categoryId, walletId, note, day)
                showAddRecurring = false
            }
        )
    }

    recurringToDelete?.let { item ->
        ConfirmDeleteDialog(
            title = "Xóa giao dịch định kỳ?",
            message = "'${item.title}' sẽ không còn được tự động ghi nhận hàng tháng.",
            onDismiss = { recurringToDelete = null },
            onConfirm = {
                viewModel.deleteRecurring(item)
                recurringToDelete = null
            }
        )
    }

    if (showAddDebt) {
        AddDebtDialog(
            wallets = wallets,
            onDismiss = { showAddDebt = false },
            onConfirm = { person, amount, type, dueDate, note, walletId ->
                viewModel.addDebt(person, amount, type, dueDate, note, walletId)
                showAddDebt = false
            }
        )
    }

    debtToDelete?.let { debt ->
        ConfirmDeleteDialog(
            title = "Xóa khoản nợ?",
            message = "Khoản nợ với '${debt.personName}' sẽ bị xóa khỏi sổ nợ." +
                if (debt.walletId != null && !debt.isSettled) " Số dư ví được đưa về như trước khi vay." else "",
            onDismiss = { debtToDelete = null },
            onConfirm = {
                viewModel.deleteDebt(debt)
                debtToDelete = null
            }
        )
    }
}

@Composable
private fun GoalsSummary(goals: List<SavingsGoalEntity>, entrance: () -> Float) {
    val totalSaved = goals.sumOf { it.savedAmount }
    val totalTarget = goals.sumOf { it.targetAmount }
    val progress = if (totalTarget > 0) (totalSaved / totalTarget).toFloat().coerceIn(0f, 1f) else 0f
    val completed = goals.count { it.isCompleted }

    Card(
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(PrimaryGreenDark, PrimaryGreen)
                    )
                )
                .padding(20.dp)
        ) {
            Text(
                text = "Tổng tiết kiệm cho mục tiêu",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            AnimatedMoney(value = totalSaved, fontSize = 27.sp, color = Color.White)
            Text(
                text = "Mục tiêu ${Formatters.moneyWithUnit(totalTarget)} • $completed hoàn thành",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = animatedProgress(progress, entrance),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(CircleShape),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.25f)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${(progress * 100).toInt()}% tổng tiến độ",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SavingsGoalCard(
    goal: SavingsGoalEntity,
    entrance: () -> Float,
    onContribute: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = parseColor(goal.colorHex)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = getCategoryIcon(goal.iconName),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(goal.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = goal.deadline?.let { "Hạn: ${Formatters.date(it)}" } ?: "Không đặt hạn",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (goal.isCompleted) {
                    Surface(
                        color = incomeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            "Hoàn thành",
                            color = incomeColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Xóa",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = animatedProgress(goal.progress, entrance),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(CircleShape),
                color = color,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${Formatters.moneyWithUnit(goal.savedAmount)} / ${Formatters.moneyWithUnit(goal.targetAmount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${(goal.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
            }

            if (!goal.isCompleted) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onContribute,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nạp thêm tiết kiệm")
                }
            }
        }
    }
}

@Composable
private fun RecurringCard(
    recurring: RecurringTransactionEntity,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isExpense = recurring.type == TransactionType.EXPENSE
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isExpense) expenseColor.copy(alpha = 0.12f) else incomeColor.copy(alpha = 0.12f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Autorenew,
                    contentDescription = null,
                    tint = if (isExpense) expenseColor else incomeColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(recurring.title, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Ngày ${recurring.dayOfMonth} hàng tháng • ${recurring.note.ifBlank { "Không ghi chú" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = "${if (isExpense) "-" else "+"}${Formatters.moneyWithUnit(recurring.amount)}",
                    fontWeight = FontWeight.Bold,
                    color = if (isExpense) expenseColor else incomeColor,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Switch(checked = recurring.isEnabled, onCheckedChange = onToggle)
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Xóa",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DebtSummary(debts: List<DebtEntity>) {
    val lent = debts.filter { !it.isSettled && it.type == DebtType.LENT }.sumOf { it.amount }
    val borrowed = debts.filter { !it.isSettled && it.type == DebtType.BORROWED }.sumOf { it.amount }
    val net = lent - borrowed

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DebtSummaryBox(
            title = "Người khác nợ bạn",
            amount = lent,
            color = incomeColor,
            icon = Icons.AutoMirrored.Filled.CallReceived,
            modifier = Modifier.weight(1f)
        )
        DebtSummaryBox(
            title = "Bạn đang nợ",
            amount = borrowed,
            color = expenseColor,
            icon = Icons.AutoMirrored.Filled.CallMade,
            modifier = Modifier.weight(1f)
        )
    }
    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = if (net >= 0) {
            "Chênh lệch: bạn đang cho vay nhiều hơn ${Formatters.moneyWithUnit(net)}"
        } else {
            "Chênh lệch: bạn đang nợ nhiều hơn ${Formatters.moneyWithUnit(-net)}"
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center
    )
}

@Composable
private fun DebtSummaryBox(
    title: String,
    amount: Double,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.10f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                Formatters.moneyWithUnit(amount),
                fontWeight = FontWeight.Bold,
                color = color,
                fontSize = 16.sp
            )
        }
    }
}

@Composable
private fun DebtCard(
    debt: DebtEntity,
    walletName: String?,
    onToggleSettled: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLent = debt.type == DebtType.LENT
    val color = if (isLent) incomeColor else expenseColor
    // So theo ngày: hẹn trả hôm nay thì chưa phải quá hạn
    val today = DateUtils.startOfDay()
    val overdue = debt.dueDate != null && !debt.isSettled && debt.dueDate < today
    val dueSoon = debt.dueDate != null && !debt.isSettled && !overdue &&
        debt.dueDate < today + 4L * 24 * 60 * 60 * 1000

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (debt.isSettled) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isLent) Icons.AutoMirrored.Filled.CallReceived else Icons.AutoMirrored.Filled.CallMade,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = debt.personName,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (debt.isSettled) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                )
                Text(
                    text = (if (isLent) "Cho vay" else "Đi vay") + (walletName?.let { " • $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = color,
                    fontWeight = FontWeight.Medium
                )
                if (debt.dueDate != null) {
                    Text(
                        text = "Hạn trả: ${Formatters.date(debt.dueDate)}${if (overdue) " • Quá hạn" else if (dueSoon) " • Sắp tới hạn" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overdue) expenseColor else if (dueSoon) AccentAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (debt.note.isNotBlank()) {
                    Text(
                        text = debt.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.moneyWithUnit(debt.amount),
                    fontWeight = FontWeight.Bold,
                    color = if (debt.isSettled) MaterialTheme.colorScheme.onSurfaceVariant else color
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onToggleSettled, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text(
                            text = if (debt.isSettled) "Mở lại" else "Đã trả",
                            fontSize = 12.sp,
                            color = if (debt.isSettled) AccentBlue else incomeColor
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Xóa",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    title,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun EmptyPlanCard(title: String, message: String) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Default.Flag,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    extraContent: @Composable () -> Unit = {}
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(message)
                extraContent()
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed, contentColor = Color.White)
            ) { Text("Xóa") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

// ---------------------- Dialogs ----------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSavingsGoalDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, target: Double, deadline: Long?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf<Long?>(null) }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mục tiêu tiết kiệm mới", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên mục tiêu") },
                    placeholder = { Text("Ví dụ: Mua laptop") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                MoneyTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = "Số tiền cần tích lũy (VNĐ)"
                )
                DatePickerField(
                    label = "Hạn hoàn thành (tùy chọn)",
                    selectedMillis = deadline,
                    onSelect = { deadline = it }
                )
                if (deadline != null) {
                    TextButton(onClick = { deadline = null }) { Text("Bỏ hạn hoàn thành") }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = targetText.toDoubleOrNull()
                    if (name.isBlank()) {
                        Toast.makeText(context, "Vui lòng nhập tên mục tiêu", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (target == null || target <= 0) {
                        Toast.makeText(context, "Số tiền không hợp lệ", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onConfirm(name.trim(), target, deadline)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = Color.White)
            ) { Text("Tạo mục tiêu") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContributeGoalDialog(
    goal: SavingsGoalEntity,
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, walletId: Long?) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var walletId by remember { mutableStateOf(wallets.firstOrNull()?.id) }
    val context = LocalContext.current
    val remaining = (goal.targetAmount - goal.savedAmount).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nạp tiết kiệm", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Mục tiêu: ${goal.name}")
                Text(
                    "Còn cần: ${Formatters.moneyWithUnit(remaining)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                MoneyTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = "Số tiền nạp (VNĐ)"
                )
                WalletPicker(
                    title = "Lấy tiền từ",
                    wallets = wallets,
                    selectedId = walletId,
                    onSelect = { walletId = it },
                    noneLabel = "Ngoài ứng dụng"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(500_000L, 1_000_000L, 2_000_000L).forEach { quick ->
                        AssistChip(
                            onClick = { amountText = addToMoneyInput(amountText, quick) },
                            label = { Text("+${Formatters.compactMoney(quick.toDouble())}", fontSize = 12.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount == null || amount <= 0) {
                        Toast.makeText(context, "Số tiền không hợp lệ", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onConfirm(amount, walletId)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = Color.White)
            ) { Text("Nạp") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRecurringDialog(
    categories: List<CategoryEntity>,
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, TransactionType, Long, Long, String, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var note by remember { mutableStateOf("") }
    var dayText by remember { mutableStateOf("1") }
    val context = LocalContext.current

    val availableCategories = categories.filter { it.type == type && !it.isSystem }
    var categoryId by remember { mutableLongStateOf(0L) }
    var walletId by remember { mutableLongStateOf(0L) }

    LaunchedEffect(availableCategories) {
        if (availableCategories.none { it.id == categoryId }) {
            categoryId = availableCategories.firstOrNull()?.id ?: 0L
        }
    }
    LaunchedEffect(wallets) {
        if (wallets.none { it.id == walletId }) {
            walletId = wallets.firstOrNull()?.id ?: 0L
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Giao dịch định kỳ", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == TransactionType.EXPENSE,
                        onClick = { type = TransactionType.EXPENSE },
                        label = { Text("Khoản chi") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ExpenseRed,
                            selectedLabelColor = Color.White
                        )
                    )
                    FilterChip(
                        selected = type == TransactionType.INCOME,
                        onClick = { type = TransactionType.INCOME },
                        label = { Text("Khoản thu") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IncomeGreen,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tên khoản định kỳ") },
                    placeholder = { Text("Ví dụ: Tiền trọ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                MoneyTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = "Số tiền (VNĐ)"
                )
                OutlinedTextField(
                    value = dayText,
                    onValueChange = { input ->
                        if (input.length <= 2 && input.all { it.isDigit() }) dayText = input
                    },
                    label = { Text("Ngày trong tháng (1 - 31)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Danh mục", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableCategories) { category ->
                        FilterChip(
                            selected = categoryId == category.id,
                            onClick = { categoryId = category.id },
                            label = { Text(category.name, fontSize = 11.sp) }
                        )
                    }
                }

                Text("Ví", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(wallets) { wallet ->
                        FilterChip(
                            selected = walletId == wallet.id,
                            onClick = { walletId = wallet.id },
                            label = { Text(wallet.name, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú (tùy chọn)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    val day = dayText.toIntOrNull()
                    if (title.isBlank()) {
                        Toast.makeText(context, "Vui lòng nhập tên khoản", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (amount == null || amount <= 0) {
                        Toast.makeText(context, "Số tiền không hợp lệ", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (day == null || day !in 1..31) {
                        Toast.makeText(context, "Ngày phải từ 1 đến 31", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (categoryId == 0L) {
                        Toast.makeText(context, "Vui lòng chọn danh mục", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (walletId == 0L) {
                        Toast.makeText(context, "Vui lòng chọn ví", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onConfirm(title.trim(), amount, type, categoryId, walletId, note.trim(), day)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = Color.White)
            ) { Text("Lưu") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDebtDialog(
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, DebtType, Long?, String, Long?) -> Unit
) {
    var walletId by remember { mutableStateOf<Long?>(null) }
    var person by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(DebtType.LENT) }
    var dueDate by remember { mutableStateOf<Long?>(null) }
    var note by remember { mutableStateOf("") }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm khoản nợ", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == DebtType.LENT,
                        onClick = { type = DebtType.LENT },
                        label = { Text("Cho vay") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IncomeGreen,
                            selectedLabelColor = Color.White
                        )
                    )
                    FilterChip(
                        selected = type == DebtType.BORROWED,
                        onClick = { type = DebtType.BORROWED },
                        label = { Text("Đi vay") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ExpenseRed,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                OutlinedTextField(
                    value = person,
                    onValueChange = { person = it },
                    label = { Text("Tên người") },
                    placeholder = { Text("Ví dụ: Minh") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                MoneyTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = "Số tiền (VNĐ)"
                )
                WalletPicker(
                    title = if (type == DebtType.LENT) "Trừ tiền từ ví" else "Cộng tiền vào ví",
                    wallets = wallets,
                    selectedId = walletId,
                    onSelect = { walletId = it },
                    noneLabel = "Chỉ ghi sổ"
                )
                DatePickerField(
                    label = "Ngày hẹn trả (tùy chọn)",
                    selectedMillis = dueDate,
                    onSelect = { dueDate = it }
                )
                if (dueDate != null) {
                    TextButton(onClick = { dueDate = null }) { Text("Bỏ ngày hẹn") }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú (tùy chọn)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (person.isBlank()) {
                        Toast.makeText(context, "Vui lòng nhập tên người", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (amount == null || amount <= 0) {
                        Toast.makeText(context, "Số tiền không hợp lệ", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onConfirm(person.trim(), amount, type, dueDate, note.trim(), walletId)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = Color.White)
            ) { Text("Lưu") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    selectedMillis: Long?,
    allowFuture: Boolean = true,
    onSelect: (Long) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }

    Surface(
        onClick = { showPicker = true },
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = selectedMillis?.let(Formatters::date) ?: "Chưa chọn",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }

    if (showPicker) {
        val lastSelectableDay = remember { DateUtils.localToPickerUtc(System.currentTimeMillis()) }
        val state = rememberDatePickerState(
            initialSelectedDateMillis = selectedMillis?.let { DateUtils.localToPickerUtc(it) },
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    allowFuture || utcTimeMillis <= lastSelectableDay
            }
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onSelect(DateUtils.pickerUtcToLocal(it, selectedMillis)) }
                        showPicker = false
                    }
                ) { Text("Chọn") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Hủy") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

private fun parseColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        PrimaryGreen
    }
}
