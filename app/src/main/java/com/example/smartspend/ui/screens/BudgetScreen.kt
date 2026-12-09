package com.example.smartspend.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartspend.data.local.entity.BudgetWithProgress
import com.example.smartspend.data.local.entity.TransactionType
import com.example.smartspend.ui.theme.AccentAmber
import com.example.smartspend.ui.theme.ExpenseRed
import com.example.smartspend.ui.theme.IncomeGreen
import com.example.smartspend.ui.theme.PrimaryGreen
import com.example.smartspend.ui.viewmodel.ExpenseViewModel
import com.example.smartspend.utils.Formatters

@Composable
fun BudgetScreen(
    viewModel: ExpenseViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val budgets by viewModel.budgets.collectAsState()
    val categories by viewModel.categories.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }

    val totalBudgetLimit = budgets.sumOf { it.limitAmount }
    val totalBudgetSpent = budgets.sumOf { it.currentSpent }
    val isOverTotal = totalBudgetLimit > 0 && totalBudgetSpent > totalBudgetLimit
    val remainingBudget = (totalBudgetLimit - totalBudgetSpent).coerceAtLeast(0.0)
    val monthLabel = Formatters.monthYear()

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
                        text = "Ngân sách",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = { showAddDialog = true }, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Thiết lập", fontSize = 13.sp)
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = if (isOverTotal) "Đã vượt hạn mức tháng" else "Còn lại có thể tiêu tháng này",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isOverTotal) {
                            "-${Formatters.moneyWithUnit(totalBudgetSpent - totalBudgetLimit)}"
                        } else {
                            Formatters.moneyWithUnit(remainingBudget)
                        },
                        fontSize = 29.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isOverTotal) ExpenseRed else PrimaryGreen
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    val overallProgress = if (totalBudgetLimit > 0) {
                        (totalBudgetSpent / totalBudgetLimit).toFloat().coerceIn(0f, 1f)
                    } else 0f
                    LinearProgressIndicator(
                        progress = { overallProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape),
                        color = when {
                            overallProgress >= 1f -> ExpenseRed
                            overallProgress >= 0.8f -> AccentAmber
                            else -> PrimaryGreen
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Đã tiêu: ${Formatters.moneyWithUnit(totalBudgetSpent)}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Hạn mức: ${Formatters.moneyWithUnit(totalBudgetLimit)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        val overCount = budgets.count { it.isOverBudget }
        val warningCount = budgets.count { it.isWarning }
        if (overCount > 0 || warningCount > 0) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (overCount > 0) ExpenseRed.copy(alpha = 0.10f)
                        else AccentAmber.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (overCount > 0) ExpenseRed else AccentAmber
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = when {
                                overCount > 0 && warningCount > 0 -> "$overCount danh mục vượt hạn mức, $warningCount danh mục sắp chạm hạn mức."
                                overCount > 0 -> "$overCount danh mục đã vượt hạn mức chi tiêu."
                                else -> "$warningCount danh mục đã dùng trên 80% hạn mức."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (overCount > 0) ExpenseRed else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Hạn mức theo danh mục",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        if (budgets.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Chưa có hạn mức nào",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Bấm 'Thiết lập' để đặt hạn mức cho Ăn uống, Mua sắm...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(budgets, key = { it.categoryId }) { item ->
                BudgetItemRow(
                    budget = item,
                    onDelete = {
                        viewModel.deleteBudget(item.categoryId)
                        Toast.makeText(context, "Đã xóa hạn mức", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(80.dp)) }
    }

    if (showAddDialog) {
        AddBudgetDialog(
            categories = categories.filter { it.type == TransactionType.EXPENSE && !it.isSystem },
            onDismiss = { showAddDialog = false },
            onConfirm = { catId, amount ->
                viewModel.setBudget(catId, amount)
                showAddDialog = false
                Toast.makeText(context, "Đã lưu hạn mức chi tiêu!", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun BudgetItemRow(
    budget: BudgetWithProgress,
    onDelete: () -> Unit
) {
    val isOver = budget.isOverBudget
    val isWarn = budget.isWarning

    val statusColor = when {
        isOver -> ExpenseRed
        isWarn -> AccentAmber
        else -> IncomeGreen
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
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
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.13f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = getCategoryIcon(budget.categoryIcon),
                            contentDescription = budget.categoryName,
                            tint = statusColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = budget.categoryName,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "Hạn mức ${Formatters.moneyWithUnit(budget.limitAmount)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = { budget.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Đã tiêu ${Formatters.moneyWithUnit(budget.currentSpent)} (${budget.percentage}%)",
                    fontSize = 12.sp,
                    color = statusColor,
                    fontWeight = FontWeight.SemiBold
                )

                if (isOver) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Vượt hạn mức", color = ExpenseRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (isWarn) {
                    Text("Cận hạn mức", color = AccentAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                } else {
                    Text(
                        "Còn ${Formatters.moneyWithUnit((budget.limitAmount - budget.currentSpent).coerceAtLeast(0.0))}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
fun AddBudgetDialog(
    categories: List<com.example.smartspend.data.local.entity.CategoryEntity>,
    onDismiss: () -> Unit,
    onConfirm: (categoryId: Long, amount: Double) -> Unit
) {
    var selectedCatId by remember { mutableLongStateOf(categories.firstOrNull()?.id ?: 0L) }
    var amountText by remember { mutableStateOf("") }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đặt hạn mức chi tiêu", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Chọn danh mục", fontSize = 13.sp)
                LazyColumn(modifier = Modifier.height(160.dp)) {
                    items(categories) { cat ->
                        val isSelected = cat.id == selectedCatId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) PrimaryGreen.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable { selectedCatId = cat.id }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = isSelected, onClick = { selectedCatId = cat.id })
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(cat.name, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) amountText = it },
                    label = { Text("Hạn mức tối đa (VNĐ)") },
                    placeholder = { Text("Ví dụ: 3000000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount == null || amount <= 0) {
                        Toast.makeText(context, "Vui lòng nhập số tiền hợp lệ", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (selectedCatId == 0L) {
                        Toast.makeText(context, "Vui lòng chọn danh mục", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onConfirm(selectedCatId, amount)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
            ) { Text("Lưu hạn mức") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}
