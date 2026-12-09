package com.example.smartspend.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartspend.data.local.entity.TransactionType
import com.example.smartspend.data.local.entity.TransactionWithDetails
import com.example.smartspend.data.local.entity.WalletEntity
import com.example.smartspend.ui.theme.*
import com.example.smartspend.ui.viewmodel.ExpenseViewModel
import com.example.smartspend.ui.viewmodel.InsightLevel
import com.example.smartspend.utils.CsvExporter
import com.example.smartspend.utils.Formatters
import java.util.Calendar

@Composable
fun HomeScreen(
    viewModel: ExpenseViewModel,
    modifier: Modifier = Modifier,
    onNavigateToPlan: () -> Unit = {}
) {
    val context = LocalContext.current
    val totalBalance by viewModel.totalBalance.collectAsState()
    val monthIncome by viewModel.monthIncome.collectAsState()
    val monthExpense by viewModel.monthExpense.collectAsState()
    val transactions by viewModel.filteredTransactions.collectAsState()
    val allTransactions by viewModel.transactions.collectAsState()
    val wallets by viewModel.wallets.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedTimeFilter by viewModel.selectedTimeFilter.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val spendingInsight by viewModel.spendingInsight.collectAsState()
    val goals by viewModel.savingsGoals.collectAsState()

    LaunchedEffect(totalBalance, monthExpense) {
        com.example.smartspend.widget.SmartSpendWidgetProvider.refresh(context.applicationContext)
    }

    var showAddWalletDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var transactionToDelete by remember { mutableStateOf<TransactionWithDetails?>(null) }
    var transactionToEdit by remember { mutableStateOf<TransactionWithDetails?>(null) }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 0..10 -> "Chào buổi sáng"
            in 11..17 -> "Chào buổi chiều"
            else -> "Chào buổi tối"
        }
    }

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
                        text = "$greeting 👋",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "SmartSpend",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = PrimaryGreen
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val data = if (allTransactions.isEmpty()) emptyList() else allTransactions
                            if (data.isEmpty()) {
                                Toast.makeText(context, "Không có dữ liệu giao dịch để xuất!", Toast.LENGTH_SHORT).show()
                            } else {
                                CsvExporter.exportAndShareTransactions(context, data)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Xuất báo cáo",
                            tint = PrimaryGreen
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(PrimaryGreen.copy(alpha = 0.13f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = "Wallet",
                            tint = PrimaryGreen
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = { Text("Tìm giao dịch, ghi chú, danh mục...") },
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(PrimaryGreenDark, PrimaryGreen)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Text(
                            text = "Tổng số dư khả dụng",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = Formatters.moneyWithUnit(totalBalance),
                            color = Color.White,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SummaryPill(
                                icon = Icons.Default.ArrowDownward,
                                label = "Thu tháng này",
                                value = "+${Formatters.moneyWithUnit(monthIncome)}"
                            )
                            SummaryPill(
                                icon = Icons.Default.ArrowUpward,
                                label = "Chi tháng này",
                                value = "-${Formatters.moneyWithUnit(monthExpense)}",
                                valueColor = Color(0xFFFFD1D2)
                            )
                        }
                    }
                }
            }
        }

        spendingInsight?.let { insight ->
            item { SpendingInsightCard(insight = insight) }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickAction(
                    icon = Icons.Default.SwapHoriz,
                    label = "Chuyển tiền",
                    modifier = Modifier.weight(1f),
                    onClick = { showTransferDialog = true }
                )
                QuickAction(
                    icon = Icons.Default.AddCard,
                    label = "Thêm ví",
                    modifier = Modifier.weight(1f),
                    onClick = { showAddWalletDialog = true }
                )
                QuickAction(
                    icon = Icons.Default.TrackChanges,
                    label = "Kế hoạch",
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToPlan
                )
            }
        }

        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ví của tôi",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${wallets.size} ví",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(wallets, key = { it.id }) { wallet ->
                        WalletCard(wallet = wallet)
                    }
                }
            }
        }

        val activeGoal = goals.firstOrNull { !it.isCompleted } ?: goals.firstOrNull()
        if (activeGoal != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToPlan() },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Savings,
                                    contentDescription = null,
                                    tint = AccentBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Mục tiêu: ${activeGoal.name}",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "${(activeGoal.progress * 100).toInt()}%",
                                color = AccentBlue,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { activeGoal.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = AccentBlue,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${Formatters.moneyWithUnit(activeGoal.savedAmount)} / ${Formatters.moneyWithUnit(activeGoal.targetAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) "Giao dịch" else "Kết quả tìm kiếm",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${transactions.size} mục",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ExpenseViewModel.TimeFilter.entries.toList()) { filter ->
                        val isSelected = selectedTimeFilter == filter
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.setTimeFilter(filter) },
                            label = { Text(filter.label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryGreen,
                                selectedLabelColor = Color.White
                            ),
                            border = null
                        )
                    }
                }
            }
        }

        if (transactions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = "Empty",
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (searchQuery.isBlank() || selectedTimeFilter != ExpenseViewModel.TimeFilter.ALL)
                                "Chưa có giao dịch nào" else "Không tìm thấy giao dịch phù hợp",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (searchQuery.isBlank()) "Bấm nút (+) để thêm khoản thu/chi đầu tiên!"
                            else "Thử tìm kiếm với từ khóa khác",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(transactions, key = { it.id }) { item ->
                TransactionRowItem(
                    transaction = item,
                    onItemClick = {
                        if (item.isTransfer) {
                            Toast.makeText(context, "Giao dịch chuyển tiền nội bộ không thể chỉnh sửa.", Toast.LENGTH_SHORT).show()
                        } else {
                            transactionToEdit = item
                        }
                    },
                    onDeleteClick = {
                        if (item.isTransfer) {
                            Toast.makeText(context, "Không thể xóa riêng một chiều của giao dịch chuyển tiền.", Toast.LENGTH_SHORT).show()
                        } else {
                            transactionToDelete = item
                        }
                    }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(80.dp)) }
    }

    transactionToEdit?.let { tx ->
        EditTransactionDialog(
            transaction = tx,
            categories = categories,
            wallets = wallets,
            onDismiss = { transactionToEdit = null },
            onConfirm = { newAmount, newType, newCatId, newWalletId, newNote, newTimestamp ->
                viewModel.updateTransaction(
                    oldTransaction = tx,
                    newAmount = newAmount,
                    newType = newType,
                    newCategoryId = newCatId,
                    newWalletId = newWalletId,
                    newNote = newNote,
                    newTimestamp = newTimestamp
                )
                transactionToEdit = null
                Toast.makeText(context, "Đã cập nhật giao dịch!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    transactionToDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { transactionToDelete = null },
            title = { Text("Xóa giao dịch?") },
            text = {
                Text(
                    "Giao dịch '${tx.categoryName} - ${Formatters.moneyWithUnit(tx.amount)}' sẽ bị xóa và số tiền được hoàn lại vào ví '${tx.walletName}'."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTransaction(tx)
                        transactionToDelete = null
                        Toast.makeText(context, "Đã xóa giao dịch và hoàn số dư!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) { Text("Xóa") }
            },
            dismissButton = {
                TextButton(onClick = { transactionToDelete = null }) { Text("Hủy") }
            }
        )
    }

    if (showAddWalletDialog) {
        AddWalletDialog(
            onDismiss = { showAddWalletDialog = false },
            onConfirm = { name, balance ->
                viewModel.addWallet(name, balance)
                showAddWalletDialog = false
                Toast.makeText(context, "Đã thêm ví '$name'!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showTransferDialog) {
        TransferMoneyDialog(
            wallets = wallets,
            onDismiss = { showTransferDialog = false },
            onConfirm = { fromWalletId, toWalletId, amount, note ->
                viewModel.transferBetweenWallets(fromWalletId, toWalletId, amount, note)
                showTransferDialog = false
                Toast.makeText(context, "Chuyển tiền thành công!", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
private fun SummaryPill(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color = Color.White
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(label, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
            Text(value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SpendingInsightCard(insight: com.example.smartspend.ui.viewmodel.SpendingInsight) {
    val color = when (insight.level) {
        InsightLevel.POSITIVE -> IncomeGreen
        InsightLevel.WARNING -> AccentAmber
        InsightLevel.DANGER -> ExpenseRed
    }
    val icon = when (insight.level) {
        InsightLevel.POSITIVE -> Icons.Default.Lightbulb
        InsightLevel.WARNING -> Icons.Default.WarningAmber
        InsightLevel.DANGER -> Icons.Default.ErrorOutline
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.10f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(insight.title, fontWeight = FontWeight.Bold, color = color)
                Text(
                    insight.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun QuickAction(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(PrimaryGreen.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(19.dp))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun WalletCard(wallet: WalletEntity) {
    val color = parseWalletColor(wallet.colorHex)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.width(178.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = getCategoryIcon(wallet.iconName),
                        contentDescription = wallet.name,
                        tint = color,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = wallet.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = Formatters.moneyWithUnit(wallet.balance),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (wallet.balance < 0) ExpenseRed else PrimaryGreen
            )
            Text(
                text = "Số dư hiện tại",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TransactionRowItem(
    transaction: TransactionWithDetails,
    onItemClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isExpense = transaction.type == TransactionType.EXPENSE
    val isTransfer = transaction.isTransfer
    val accent = when {
        isTransfer -> TransferGray
        isExpense -> ExpenseRed
        else -> IncomeGreen
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onItemClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isTransfer) Icons.Default.SwapHoriz else getCategoryIcon(transaction.categoryIcon),
                        contentDescription = transaction.categoryName,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isTransfer) "Chuyển tiền nội bộ" else transaction.categoryName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (isTransfer) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = TransferGray.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    "Nội bộ",
                                    fontSize = 9.sp,
                                    color = TransferGray,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (transaction.note.isNotBlank()) "${transaction.note} • ${transaction.walletName}" else transaction.walletName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = Formatters.dateTime(transaction.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${if (isExpense) "-" else "+"}${Formatters.moneyWithUnit(transaction.amount)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = onDeleteClick, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (isTransfer) Icons.Default.Lock else Icons.Default.Close,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AddWalletDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, balance: Double) -> Unit
) {
    var walletName by remember { mutableStateOf("") }
    var balanceText by remember { mutableStateOf("") }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm ví / tài khoản", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = walletName,
                    onValueChange = { walletName = it },
                    label = { Text("Tên ví") },
                    placeholder = { Text("Ví dụ: Ví MoMo, Techcombank...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) balanceText = it },
                    label = { Text("Số dư ban đầu (VNĐ)") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (walletName.isBlank()) {
                        Toast.makeText(context, "Vui lòng nhập tên ví", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val balance = balanceText.toDoubleOrNull() ?: 0.0
                    onConfirm(walletName.trim(), balance)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
            ) { Text("Tạo ví") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

fun getCategoryIcon(iconName: String): ImageVector {
    return when (iconName) {
        "Restaurant" -> Icons.Default.Restaurant
        "DirectionsCar" -> Icons.Default.DirectionsCar
        "ShoppingCart" -> Icons.Default.ShoppingCart
        "ReceiptLong" -> Icons.AutoMirrored.Filled.ReceiptLong
        "SportsEsports" -> Icons.Default.SportsEsports
        "LocalHospital" -> Icons.Default.LocalHospital
        "Payments" -> Icons.Default.Payments
        "CardGiftcard" -> Icons.Default.CardGiftcard
        "TrendingUp" -> Icons.AutoMirrored.Filled.TrendingUp
        "SwapHoriz" -> Icons.Default.SwapHoriz
        "Savings" -> Icons.Default.Savings
        "Laptop" -> Icons.Default.Laptop
        "Flight" -> Icons.Default.Flight
        "School" -> Icons.Default.School
        "Home" -> Icons.Default.HomeWork
        "FitnessCenter" -> Icons.Default.FitnessCenter
        "PhoneAndroid" -> Icons.Default.PhoneAndroid
        "Pets" -> Icons.Default.Pets
        "AccountBalanceWallet" -> Icons.Default.AccountBalanceWallet
        "CreditCard" -> Icons.Default.CreditCard
        else -> Icons.Default.Category
    }
}

private fun parseWalletColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        AccentBlue
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTransactionDialog(
    transaction: TransactionWithDetails,
    categories: List<com.example.smartspend.data.local.entity.CategoryEntity>,
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, type: TransactionType, categoryId: Long, walletId: Long, note: String, timestamp: Long) -> Unit
) {
    var amountText by remember { mutableStateOf(transaction.amount.toLong().toString()) }
    var selectedType by remember { mutableStateOf(transaction.type) }
    var selectedCategoryId by remember { mutableLongStateOf(transaction.categoryId) }
    var selectedWalletId by remember { mutableLongStateOf(transaction.walletId) }
    var note by remember { mutableStateOf(transaction.note) }
    var timestamp by remember { mutableLongStateOf(transaction.timestamp) }
    val context = LocalContext.current

    val availableCategories = categories.filter { it.type == selectedType && !it.isSystem }
    val availableWallets = wallets

    LaunchedEffect(availableCategories) {
        if (availableCategories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = availableCategories.firstOrNull()?.id ?: 0L
        }
    }
    LaunchedEffect(availableWallets) {
        if (availableWallets.none { it.id == selectedWalletId }) {
            selectedWalletId = availableWallets.firstOrNull()?.id ?: 0L
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chỉnh sửa giao dịch", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedType == TransactionType.EXPENSE,
                        onClick = { selectedType = TransactionType.EXPENSE },
                        label = { Text("Khoản chi") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ExpenseRed,
                            selectedLabelColor = Color.White
                        )
                    )
                    FilterChip(
                        selected = selectedType == TransactionType.INCOME,
                        onClick = { selectedType = TransactionType.INCOME },
                        label = { Text("Khoản thu") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IncomeGreen,
                            selectedLabelColor = Color.White
                        )
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) amountText = it },
                    label = { Text("Số tiền (VNĐ)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                DatePickerField(
                    label = "Ngày giao dịch",
                    selectedMillis = timestamp,
                    onSelect = { timestamp = it ?: timestamp }
                )

                Text("Ví", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableWallets, key = { it.id }) { wallet ->
                        FilterChip(
                            selected = selectedWalletId == wallet.id,
                            onClick = { selectedWalletId = wallet.id },
                            label = { Text(wallet.name, fontSize = 11.sp) }
                        )
                    }
                }

                Text("Danh mục", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableCategories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.name, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    if (amount <= 0.0) {
                        Toast.makeText(context, "Vui lòng nhập số tiền hợp lệ", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (selectedCategoryId == 0L) {
                        Toast.makeText(context, "Vui lòng chọn danh mục", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (selectedWalletId == 0L) {
                        Toast.makeText(context, "Vui lòng chọn ví", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val wallet = availableWallets.firstOrNull { it.id == selectedWalletId }
                    if (selectedType == TransactionType.EXPENSE && wallet != null) {
                        val available = wallet.balance + when {
                            transaction.walletId != wallet.id -> 0.0
                            transaction.type == TransactionType.EXPENSE -> transaction.amount
                            else -> -transaction.amount
                        }
                        if (amount > available) {
                            Toast.makeText(
                                context,
                                "Số dư ví '${wallet.name}' không đủ (${Formatters.moneyWithUnit(available)})",
                                Toast.LENGTH_LONG
                            ).show()
                            return@Button
                        }
                    }
                    onConfirm(amount, selectedType, selectedCategoryId, selectedWalletId, note.trim(), timestamp)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
            ) { Text("Lưu thay đổi") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferMoneyDialog(
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onConfirm: (fromWalletId: Long, toWalletId: Long, amount: Double, note: String) -> Unit
) {
    if (wallets.size < 2) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Chuyển tiền") },
            text = { Text("Bạn cần có ít nhất 2 ví để sử dụng tính năng chuyển tiền.") },
            confirmButton = { Button(onClick = onDismiss) { Text("Đã hiểu") } }
        )
        return
    }

    var fromWalletId by remember { mutableLongStateOf(wallets.first().id) }
    var toWalletId by remember { mutableLongStateOf(wallets.getOrNull(1)?.id ?: wallets.first().id) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val context = LocalContext.current

    val sourceWallet = wallets.find { it.id == fromWalletId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chuyển tiền giữa các ví", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Từ ví", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(wallets, key = { it.id }) { wallet ->
                        FilterChip(
                            selected = fromWalletId == wallet.id,
                            onClick = {
                                fromWalletId = wallet.id
                                if (toWalletId == wallet.id) {
                                    toWalletId = wallets.firstOrNull { it.id != wallet.id }?.id ?: wallet.id
                                }
                            },
                            label = { Text("${wallet.name} (${Formatters.money(wallet.balance)}đ)", fontSize = 11.sp) }
                        )
                    }
                }

                Text("Đến ví", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(wallets.filter { it.id != fromWalletId }, key = { it.id }) { wallet ->
                        FilterChip(
                            selected = toWalletId == wallet.id,
                            onClick = { toWalletId = wallet.id },
                            label = { Text(wallet.name, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) amountText = it },
                    label = { Text("Số tiền chuyển (VNĐ)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú (tùy chọn)") },
                    placeholder = { Text("Ví dụ: Rút tiền ATM, nạp ví...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    if (amount <= 0.0) {
                        Toast.makeText(context, "Vui lòng nhập số tiền hợp lệ", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (sourceWallet != null && amount > sourceWallet.balance) {
                        Toast.makeText(context, "Số dư ví nguồn không đủ!", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onConfirm(fromWalletId, toWalletId, amount, note.trim())
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
            ) { Text("Xác nhận chuyển") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}
