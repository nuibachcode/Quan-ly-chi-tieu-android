package com.example.smartspend.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartspend.data.local.entity.TransactionType
import com.example.smartspend.ui.theme.ExpenseRed
import com.example.smartspend.ui.theme.IncomeGreen
import com.example.smartspend.ui.theme.PrimaryGreen
import com.example.smartspend.ui.viewmodel.ExpenseViewModel
import com.example.smartspend.utils.Formatters
import kotlin.math.atan2

// Bảng màu cho biểu đồ
private val ChartPalette = listOf(
    Color(0xFFE5484D),
    Color(0xFFF59E0B),
    Color(0xFF0E7C66),
    Color(0xFF2F6FED),
    Color(0xFF9C27B0),
    Color(0xFF00BCD4),
    Color(0xFFE91E63),
    Color(0xFF795548),
    Color(0xFF607D8B),
    Color(0xFF8BC34A)
)

enum class ChartTab {
    DONUT, BAR
}

@Composable
fun StatisticsScreen(
    viewModel: ExpenseViewModel,
    modifier: Modifier = Modifier
) {
    val transactions by viewModel.transactions.collectAsState()
    val monthExpense by viewModel.monthExpense.collectAsState()
    val monthIncome by viewModel.monthIncome.collectAsState()

    var selectedTab by remember { mutableStateOf(ChartTab.DONUT) }
    var selectedCategoryIndex by remember { mutableStateOf<Int?>(null) }

    val startOfMonth = viewModel.startOfMonth
    val endOfMonth = viewModel.endOfMonth
    val monthTransactions = transactions.filter { it.timestamp >= startOfMonth && it.timestamp < endOfMonth }
    val expenseTransactions = monthTransactions.filter { it.type == TransactionType.EXPENSE && !it.isTransfer }

    val categoryTotals = expenseTransactions
        .groupBy { it.categoryName }
        .mapValues { entry -> entry.value.sumOf { it.amount } }
        .toList()
        .sortedByDescending { it.second }

    val totalChartExpense = categoryTotals.sumOf { it.second }
    val balance = monthIncome - monthExpense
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
            Text(
                text = "Báo cáo & Thống kê",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = monthLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatBox(
                    label = "Thu nhập",
                    value = monthIncome,
                    color = IncomeGreen,
                    icon = Icons.Default.ArrowDownward,
                    modifier = Modifier.weight(1f)
                )
                StatBox(
                    label = "Chi tiêu",
                    value = monthExpense,
                    color = ExpenseRed,
                    icon = Icons.Default.ArrowUpward,
                    modifier = Modifier.weight(1f)
                )
                StatBox(
                    label = "Chênh lệch",
                    value = balance,
                    color = if (balance >= 0) PrimaryGreen else ExpenseRed,
                    icon = Icons.Default.PieChart,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Cân đối dòng tiền tháng này",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    val totalFlow = (monthIncome + monthExpense).coerceAtLeast(1.0)
                    val incomeRatio = (monthIncome / totalFlow).toFloat().coerceIn(0f, 1f)

                    LinearProgressIndicator(
                        progress = { incomeRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(CircleShape),
                        color = IncomeGreen,
                        trackColor = ExpenseRed.copy(alpha = 0.75f)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Thu: +${Formatters.moneyWithUnit(monthIncome)}",
                            color = IncomeGreen,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Chi: -${Formatters.moneyWithUnit(monthExpense)}",
                            color = ExpenseRed,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (balance >= 0) {
                            "Bạn đang tiết kiệm được ${Formatters.moneyWithUnit(balance)} trong tháng này."
                        } else {
                            "Bạn đang chi vượt thu nhập ${Formatters.moneyWithUnit(-balance)}."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cơ cấu chi tiêu",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(3.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == ChartTab.DONUT,
                        onClick = { selectedTab = ChartTab.DONUT },
                        label = { Text("Tròn", fontSize = 12.sp) },
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryGreen,
                            selectedLabelColor = Color.White
                        )
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    FilterChip(
                        selected = selectedTab == ChartTab.BAR,
                        onClick = { selectedTab = ChartTab.BAR },
                        label = { Text("Cột", fontSize = 12.sp) },
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryGreen,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        if (categoryTotals.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Chưa có giao dịch chi tiêu trong tháng này",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (selectedTab == ChartTab.DONUT) {
                            DonutChart(
                                categoryTotals = categoryTotals,
                                totalAmount = totalChartExpense,
                                selectedIndex = selectedCategoryIndex,
                                onSelect = { index ->
                                    selectedCategoryIndex = if (selectedCategoryIndex == index) null else index
                                }
                            )
                        } else {
                            BarChart(
                                categoryTotals = categoryTotals,
                                maxAmount = categoryTotals.maxOfOrNull { it.second } ?: 1.0,
                                selectedIndex = selectedCategoryIndex,
                                onSelect = { index ->
                                    selectedCategoryIndex = if (selectedCategoryIndex == index) null else index
                                }
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Chi tiết từng danh mục",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(categoryTotals.indices.toList()) { index ->
                val (catName, amount) = categoryTotals[index]
                val color = ChartPalette[index % ChartPalette.size]
                val ratio = if (totalChartExpense > 0) (amount / totalChartExpense).toFloat() else 0f
                val percent = (ratio * 100).toInt()
                val isSelected = selectedCategoryIndex == index

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedCategoryIndex = if (selectedCategoryIndex == index) null else index
                        },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) color.copy(alpha = 0.10f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, color) else null
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = catName,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            Text(
                                text = "${Formatters.moneyWithUnit(amount)} ($percent%)",
                                fontWeight = FontWeight.Bold,
                                color = color,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = color,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(80.dp)) }
    }
}

@Composable
private fun StatBox(
    label: String,
    value: Double,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = Formatters.money(value),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DonutChart(
    categoryTotals: List<Pair<String, Double>>,
    totalAmount: Double,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit
) {
    val animationProgress = remember { Animatable(0f) }

    LaunchedEffect(categoryTotals) {
        animationProgress.snapTo(0f)
        animationProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing)
        )
    }

    Box(
        modifier = Modifier
            .size(250.dp)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(categoryTotals, totalAmount) {
                    detectTapGestures { offset ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val dx = offset.x - center.x
                        val dy = offset.y - center.y
                        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                        if (angle < 0) angle += 360f
                        val chartAngle = (angle + 90f) % 360f

                        var accumulatedAngle = 0f
                        categoryTotals.forEachIndexed { idx, (_, amount) ->
                            val sweep = if (totalAmount > 0) (amount / totalAmount * 360f).toFloat() else 0f
                            if (chartAngle in accumulatedAngle..(accumulatedAngle + sweep)) {
                                onSelect(idx)
                                return@detectTapGestures
                            }
                            accumulatedAngle += sweep
                        }
                    }
                }
        ) {
            val strokeWidth = 32.dp.toPx()
            val selectedStrokeWidth = 42.dp.toPx()
            val diameter = size.minDimension - selectedStrokeWidth
            val radius = diameter / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            var startAngle = -90f

            categoryTotals.forEachIndexed { index, (_, amount) ->
                val sweep = if (totalAmount > 0) (amount / totalAmount * 360f).toFloat() else 0f
                val animatedSweep = sweep * animationProgress.value
                val color = ChartPalette[index % ChartPalette.size]
                val isSelected = selectedIndex == index
                val currentStroke = if (isSelected) selectedStrokeWidth else strokeWidth

                drawArc(
                    color = color,
                    startAngle = startAngle,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(diameter, diameter),
                    style = Stroke(width = currentStroke, cap = StrokeCap.Round)
                )

                startAngle += sweep
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(36.dp)
        ) {
            if (selectedIndex != null && selectedIndex in categoryTotals.indices) {
                val selected = categoryTotals[selectedIndex]
                val percent = if (totalAmount > 0) (selected.second / totalAmount * 100).toInt() else 0
                Text(
                    text = selected.first,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ChartPalette[selectedIndex % ChartPalette.size],
                    textAlign = TextAlign.Center
                )
                Text(
                    text = Formatters.moneyWithUnit(selected.second),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "Tổng chi",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = Formatters.moneyWithUnit(totalAmount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${categoryTotals.size} danh mục",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun BarChart(
    categoryTotals: List<Pair<String, Double>>,
    maxAmount: Double,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit
) {
    val animationProgress = remember { Animatable(0f) }

    LaunchedEffect(categoryTotals) {
        animationProgress.snapTo(0f)
        animationProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
        )
    }

    val displayList = categoryTotals.take(6)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            displayList.forEachIndexed { index, (_, amount) ->
                val color = ChartPalette[index % ChartPalette.size]
                val heightRatio = if (maxAmount > 0) (amount / maxAmount).toFloat() else 0f
                val animatedHeight = 155.dp * heightRatio * animationProgress.value
                val isSelected = selectedIndex == index

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable { onSelect(index) }
                        .padding(horizontal = 4.dp)
                ) {
                    if (isSelected) {
                        Text(
                            text = Formatters.money(amount),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = color
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    Box(
                        modifier = Modifier
                            .width(30.dp)
                            .height(animatedHeight.coerceAtLeast(6.dp))
                            .clip(RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp))
                            .background(if (isSelected) color else color.copy(alpha = 0.85f))
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            displayList.forEachIndexed { index, (catName, _) ->
                Text(
                    text = if (catName.length > 8) catName.take(7) + ".." else catName,
                    fontSize = 11.sp,
                    fontWeight = if (selectedIndex == index) FontWeight.Bold else FontWeight.Normal,
                    color = if (selectedIndex == index) ChartPalette[index % ChartPalette.size]
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(48.dp)
                )
            }
        }
    }
}
