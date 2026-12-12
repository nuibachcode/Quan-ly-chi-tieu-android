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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartspend.domain.CategoryTotal
import com.example.smartspend.domain.MonthSummary
import com.example.smartspend.ui.components.rememberEntrance
import com.example.smartspend.ui.theme.PrimaryGreen
import com.example.smartspend.ui.theme.chartExpense
import com.example.smartspend.ui.theme.chartIncome
import com.example.smartspend.ui.theme.expenseColor
import com.example.smartspend.ui.theme.incomeColor
import com.example.smartspend.ui.viewmodel.ExpenseViewModel
import com.example.smartspend.utils.Formatters
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

enum class ChartTab {
    DONUT, BAR
}

@Composable
fun StatisticsScreen(
    viewModel: ExpenseViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.statistics.collectAsState()
    var selectedTab by rememberSaveable { mutableStateOf(ChartTab.DONUT) }

    val statistics = state ?: return
    val month = statistics.month
    val categoryTotals = month.expenseByCategory
    val totalChartExpense = month.expense
    val balance = month.balance
    // Đổi tháng thì bỏ chọn, vì vị trí danh mục của mỗi tháng khác nhau
    // Đặt ở cấp màn hình: nếu nằm trong biểu đồ, hiệu ứng sẽ chạy lại mỗi lần cuộn ra rồi cuộn vào
    val chartAnimation = remember { Animatable(0f) }
    LaunchedEffect(month.monthStart, selectedTab) {
        chartAnimation.snapTo(0f)
        chartAnimation.animateTo(1f, tween(durationMillis = 450, easing = FastOutSlowInEasing))
    }
    val trendEntrance = rememberEntrance(ready = true)
    var selectedCategoryIndex by remember(month.monthStart) { mutableStateOf<Int?>(null) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = viewModel::showPreviousMonth) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Tháng trước")
                }
                Text(
                    text = Formatters.monthYear(month.monthStart),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = viewModel::showNextMonth, enabled = statistics.canGoNext) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Tháng sau")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatBox(
                    label = "Thu nhập",
                    value = month.income,
                    color = incomeColor,
                    icon = Icons.Default.ArrowDownward,
                    modifier = Modifier.weight(1f)
                )
                StatBox(
                    label = "Chi tiêu",
                    value = month.expense,
                    color = expenseColor,
                    icon = Icons.Default.ArrowUpward,
                    modifier = Modifier.weight(1f)
                )
                StatBox(
                    label = "Chênh lệch",
                    value = balance,
                    color = if (balance >= 0) MaterialTheme.colorScheme.primary else expenseColor,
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
                        text = "Cân đối dòng tiền",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    val totalFlow = (month.income + month.expense).coerceAtLeast(1.0)
                    val incomeRatio = (month.income / totalFlow).toFloat().coerceIn(0f, 1f)

                    LinearProgressIndicator(
                        progress = { incomeRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(CircleShape),
                        color = incomeColor,
                        trackColor = expenseColor.copy(alpha = 0.75f),
                        drawStopIndicator = {}
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Thu: +${Formatters.moneyWithUnit(month.income)}",
                            color = incomeColor,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Chi: -${Formatters.moneyWithUnit(month.expense)}",
                            color = expenseColor,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (balance >= 0) {
                            "Thu nhiều hơn chi ${Formatters.moneyWithUnit(balance)}."
                        } else {
                            "Chi nhiều hơn thu ${Formatters.moneyWithUnit(-balance)}."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { TrendCard(statistics.trend, trendEntrance) }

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
                            text = "Chưa có khoản chi nào trong tháng này",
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
                                progress = { chartAnimation.value },
                                onSelect = { index ->
                                    selectedCategoryIndex = if (selectedCategoryIndex == index) null else index
                                }
                            )
                        } else {
                            BarChart(
                                categoryTotals = categoryTotals,
                                maxAmount = categoryTotals.maxOfOrNull { it.amount } ?: 1.0,
                                selectedIndex = selectedCategoryIndex,
                                progress = { chartAnimation.value },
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
                val category = categoryTotals[index]
                val amount = category.amount
                val color = category.color
                val ratio = if (totalChartExpense > 0) (amount / totalChartExpense).toFloat() else 0f
                val percent = (ratio * 100).roundToInt()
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = category.name,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            Text(
                                text = "${Formatters.moneyWithUnit(amount)} ($percent%)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { ratio * chartAnimation.value },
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
    categoryTotals: List<CategoryTotal>,
    totalAmount: Double,
    selectedIndex: Int?,
    progress: () -> Float,
    onSelect: (Int) -> Unit
) {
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
                        categoryTotals.forEachIndexed { idx, (_, _, _, amount) ->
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

            categoryTotals.forEachIndexed { index, category ->
                val sweep = if (totalAmount > 0) (category.amount / totalAmount * 360f).toFloat() else 0f
                // Khe hở 2dp giữa các phần; đầu phẳng để độ dài cung đúng với tỷ lệ
                val gap = if (categoryTotals.size > 1) Math.toDegrees(2.dp.toPx() / radius.toDouble()).toFloat() else 0f
                val animatedSweep = ((sweep - gap) * progress()).coerceAtLeast(0.5f)
                val isSelected = selectedIndex == index
                val currentStroke = if (isSelected) selectedStrokeWidth else strokeWidth

                drawArc(
                    color = category.color,
                    startAngle = startAngle,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(diameter, diameter),
                    style = Stroke(width = currentStroke, cap = StrokeCap.Butt)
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
                val percent = if (totalAmount > 0) (selected.amount / totalAmount * 100).roundToInt() else 0
                Text(
                    text = selected.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = Formatters.moneyWithUnit(selected.amount),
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
    categoryTotals: List<CategoryTotal>,
    maxAmount: Double,
    selectedIndex: Int?,
    progress: () -> Float,
    onSelect: (Int) -> Unit
) {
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
            displayList.forEachIndexed { index, category ->
                val amount = category.amount
                val color = category.color
                val heightRatio = if (maxAmount > 0) (amount / maxAmount).toFloat() else 0f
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
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height((155.dp * heightRatio).coerceAtLeast(6.dp))
                            // Chỉ đổi ở bước vẽ, không dựng lại giao diện ở từng khung hình
                            .graphicsLayer {
                                scaleY = progress()
                                transformOrigin = TransformOrigin(0.5f, 1f)
                            }
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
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
            displayList.forEachIndexed { index, category ->
                Text(
                    text = category.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 11.sp,
                    fontWeight = if (selectedIndex == index) FontWeight.Bold else FontWeight.Normal,
                    color = if (selectedIndex == index) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(48.dp)
                )
            }
        }
    }
}

/** Màu đi theo danh mục, không theo thứ hạng, nên một danh mục luôn cùng màu ở mọi tháng. */
private val CategoryTotal.color: Color
    get() = runCatching { Color(android.graphics.Color.parseColor(colorHex)) }.getOrDefault(Color(0xFF607D8B))

/** Thu và chi của 6 tháng. Chạm vào một tháng để xem số chính xác. */
@Composable
private fun TrendCard(trend: List<MonthSummary>, entrance: () -> Float) {
    var selectedIndex by remember(trend.last().monthStart) { mutableIntStateOf(trend.lastIndex) }
    val selected = trend[selectedIndex.coerceIn(trend.indices)]
    val incomeBar = chartIncome
    val expenseBar = chartExpense
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val highlight = MaterialTheme.colorScheme.surfaceVariant
    val axisMax = niceAxisMax(trend.maxOf { maxOf(it.income, it.expense) })
    val chartHeight = 150.dp

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Xu hướng 6 tháng", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                Formatters.monthYear(selected.monthStart),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendValue("Thu", selected.income, incomeBar)
                LegendValue("Chi", selected.expense, expenseBar)
            }
            Spacer(modifier = Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .height(chartHeight)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    listOf(axisMax, axisMax / 2, 0.0).forEach { tick ->
                        Text(
                            Formatters.compactMoney(tick),
                            fontSize = 10.sp,
                            lineHeight = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(chartHeight)
                            .pointerInput(trend) {
                                detectTapGestures { offset ->
                                    selectedIndex = (offset.x / size.width * trend.size).toInt().coerceIn(trend.indices)
                                }
                            }
                    ) {
                        val slot = size.width / trend.size
                        drawRoundRect(
                            color = highlight,
                            topLeft = Offset(slot * selectedIndex, 0f),
                            size = Size(slot, size.height),
                            cornerRadius = CornerRadius(6.dp.toPx())
                        )
                        listOf(0f, 0.5f, 1f).forEach { fraction ->
                            val y = size.height * fraction
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                        }
                        val gap = 2.dp.toPx()
                        val barWidth = minOf(14.dp.toPx(), (slot - gap) * 0.36f)
                        val corner = CornerRadius(4.dp.toPx())
                        trend.forEachIndexed { index, item ->
                            val center = slot * index + slot / 2
                            listOf(
                                Triple(item.income, center - gap / 2 - barWidth, incomeBar),
                                Triple(item.expense, center + gap / 2, expenseBar)
                            ).forEach { (value, x, color) ->
                                val height = (value / axisMax).toFloat() * size.height * entrance()
                                if (height > 0f) {
                                    val bar = Path().apply {
                                        addRoundRect(
                                            RoundRect(
                                                x, size.height - height, x + barWidth, size.height,
                                                topLeftCornerRadius = corner,
                                                topRightCornerRadius = corner
                                            )
                                        )
                                    }
                                    drawPath(bar, color)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        trend.forEachIndexed { index, item ->
                            Text(
                                Formatters.shortMonth(item.monthStart),
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                fontSize = 11.sp,
                                fontWeight = if (index == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendValue(label: String, value: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("$label ${Formatters.moneyWithUnit(value)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Làm tròn lên 1, 2, 4, 6, 8 hoặc 10 x 10^n để cả vạch giữa trục cũng là số đẹp. */
private fun niceAxisMax(value: Double): Double {
    if (value <= 0) return 1_000_000.0
    val magnitude = 10.0.pow(floor(log10(value)))
    return listOf(1.0, 2.0, 4.0, 6.0, 8.0, 10.0).first { it * magnitude >= value } * magnitude
}
