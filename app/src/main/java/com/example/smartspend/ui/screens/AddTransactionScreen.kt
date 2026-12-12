package com.example.smartspend.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.smartspend.data.local.entity.CategoryEntity
import com.example.smartspend.data.local.entity.TransactionType
import com.example.smartspend.ui.components.MoneyTextField
import com.example.smartspend.ui.components.addToMoneyInput
import com.example.smartspend.ui.theme.ExpenseRed
import com.example.smartspend.ui.theme.IncomeGreen
import com.example.smartspend.ui.theme.PrimaryGreen
import com.example.smartspend.ui.theme.expenseColor
import com.example.smartspend.ui.theme.incomeColor
import com.example.smartspend.ui.viewmodel.ExpenseViewModel
import com.example.smartspend.utils.Formatters
import com.example.smartspend.utils.ReceiptScanner
import java.io.File
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AddTransactionScreen(
    viewModel: ExpenseViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val categories by viewModel.categories.collectAsState()
    val wallets by viewModel.wallets.collectAsState()

    // rememberSaveable: không mất dữ liệu đang nhập khi xoay màn hình hoặc khi mở máy ảnh
    var selectedType by rememberSaveable { mutableStateOf(TransactionType.EXPENSE) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var noteText by rememberSaveable { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable { mutableLongStateOf(0L) }
    var selectedWalletId by rememberSaveable { mutableLongStateOf(0L) }
    var selectedTimestamp by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var isScanning by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var cameraImageUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var categoryToDelete by remember { mutableStateOf<CategoryEntity?>(null) }

    val filteredCategories = categories.filter { it.type == selectedType && !it.isSystem }

    LaunchedEffect(filteredCategories) {
        if (filteredCategories.isNotEmpty() && filteredCategories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = filteredCategories.first().id
        }
    }
    LaunchedEffect(wallets) {
        if (wallets.isNotEmpty() && wallets.none { it.id == selectedWalletId }) {
            selectedWalletId = wallets.first().id
        }
    }

    fun applyScanResult(amount: Double?, suggestedCategory: String?, note: String) {
        if (amount != null && amount > 0) {
            amountText = amount.toLong().toString()
        }
        if (note.isNotBlank()) {
            noteText = note
        }
        selectedType = TransactionType.EXPENSE
        if (!suggestedCategory.isNullOrBlank()) {
            val matched = categories.firstOrNull {
                it.type == TransactionType.EXPENSE && !it.isSystem &&
                    it.name.contains(suggestedCategory, ignoreCase = true)
            }
            if (matched != null) selectedCategoryId = matched.id
        }
        val message = if (amount != null) {
            "Đã nhận diện ${Formatters.moneyWithUnit(amount)}. Hãy kiểm tra lại trước khi lưu."
        } else {
            "Không tìm thấy số tiền trên ảnh, vui lòng nhập tay."
        }
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraImageUri
        if (success && uri != null) {
            isScanning = true
            coroutineScope.launch {
                try {
                    val result = ReceiptScanner.scanFromUri(context, uri)
                    applyScanResult(result.amount, result.suggestedCategoryName, result.note)
                } catch (e: Exception) {
                    Toast.makeText(context, "Lỗi quét ảnh: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                } finally {
                    isScanning = false
                    // Ảnh chỉ dùng để đọc chữ, không giữ lại trong cache
                    deleteReceiptImages(context)
                    cameraImageUri = null
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isScanning = true
            coroutineScope.launch {
                try {
                    val result = ReceiptScanner.scanFromUri(context, uri)
                    applyScanResult(result.amount, result.suggestedCategoryName, result.note)
                } catch (e: Exception) {
                    Toast.makeText(context, "Lỗi đọc ảnh: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                } finally {
                    isScanning = false
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Thêm giao dịch", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.DocumentScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Quét hóa đơn",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "Tự động điền số tiền và danh mục",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                    fontSize = 12.sp
                                )
                            }
                        }
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val uri = createReceiptImageUri(context)
                                cameraImageUri = uri
                                try {
                                    cameraLauncher.launch(uri)
                                } catch (e: ActivityNotFoundException) {
                                    Toast.makeText(context, "Thiết bị không có ứng dụng máy ảnh", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            enabled = !isScanning
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Chụp ảnh", fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            enabled = !isScanning
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Chọn ảnh", fontSize = 13.sp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp)
            ) {
                TabButton(
                    title = "Khoản chi",
                    isSelected = selectedType == TransactionType.EXPENSE,
                    activeColor = ExpenseRed,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        selectedType = TransactionType.EXPENSE
                        selectedCategoryId = 0L
                    }
                )
                TabButton(
                    title = "Khoản thu",
                    isSelected = selectedType == TransactionType.INCOME,
                    activeColor = IncomeGreen,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        selectedType = TransactionType.INCOME
                        selectedCategoryId = 0L
                    }
                )
            }

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Số tiền (VNĐ)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MoneyTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        placeholderStyle = MaterialTheme.typography.headlineLarge,
                        textStyle = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selectedType == TransactionType.EXPENSE) expenseColor else incomeColor
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (selectedType == TransactionType.EXPENSE) expenseColor else incomeColor,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(50_000L, 100_000L, 500_000L).forEach { quick ->
                            AssistChip(
                                onClick = { amountText = addToMoneyInput(amountText, quick) },
                                label = { Text("+${quick / 1000}k", fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            DatePickerField(
                label = "Ngày giao dịch",
                selectedMillis = selectedTimestamp,
                allowFuture = false,
                onSelect = { selectedTimestamp = it }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Danh mục",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { showAddCategoryDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tạo mới")
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredCategories, key = { it.id }) { category ->
                    val isSelected = category.id == selectedCategoryId
                    val categoryColor = try {
                        Color(android.graphics.Color.parseColor(category.colorHex))
                    } catch (e: Exception) {
                        PrimaryGreen
                    }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) categoryColor.copy(alpha = 0.13f)
                            else MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onLongClick = { if (!category.isDefault) categoryToDelete = category },
                                onLongClickLabel = "Xóa danh mục",
                                onClick = { selectedCategoryId = category.id }
                            )
                            .then(
                                if (isSelected) Modifier.border(1.5.dp, categoryColor, RoundedCornerShape(14.dp))
                                else Modifier
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) categoryColor else MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = getCategoryIcon(category.iconName),
                                    contentDescription = category.name,
                                    tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = category.name,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            Text(
                text = "Tài khoản / Ví thanh toán",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(wallets, key = { it.id }) { wallet ->
                    val isSelected = wallet.id == selectedWalletId
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedWalletId = wallet.id },
                        label = { Text(wallet.name) },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Ghi chú (tùy chọn)") },
                placeholder = { Text("Ví dụ: Ăn trưa cùng đồng nghiệp") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount == null || amount <= 0) {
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
                    val wallet = wallets.firstOrNull { it.id == selectedWalletId }
                    if (selectedType == TransactionType.EXPENSE && wallet != null && amount > wallet.balance) {
                        Toast.makeText(
                            context,
                            "Số dư ví '${wallet.name}' không đủ (${Formatters.moneyWithUnit(wallet.balance)})",
                            Toast.LENGTH_LONG
                        ).show()
                        return@Button
                    }

                    // Khóa nút tới khi ghi xong để bấm hai lần không tạo hai giao dịch
                    isSaving = true
                    viewModel.addTransaction(
                        amount = amount,
                        type = selectedType,
                        categoryId = selectedCategoryId,
                        walletId = selectedWalletId,
                        note = noteText.trim(),
                        timestamp = selectedTimestamp,
                        onFinished = { success -> if (success) onBack() else isSaving = false }
                    )
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = Color.White)
            ) {
                Text("Lưu giao dịch", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showAddCategoryDialog) {
        CreateCategoryDialog(
            defaultType = selectedType,
            onDismiss = { showAddCategoryDialog = false },
            onConfirm = { name, type, iconName, colorHex ->
                viewModel.addCategory(name, type, iconName, colorHex)
                showAddCategoryDialog = false
            }
        )
    }

    categoryToDelete?.let { category ->
        AlertDialog(
            onDismissRequest = { categoryToDelete = null },
            title = { Text("Xóa danh mục '${category.name}'?") },
            text = { Text("Chỉ xóa được danh mục chưa có giao dịch nào sử dụng. Hạn mức của danh mục (nếu có) cũng bị xóa.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCategory(category)
                        categoryToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed, contentColor = Color.White)
                ) { Text("Xóa") }
            },
            dismissButton = { TextButton(onClick = { categoryToDelete = null }) { Text("Hủy") } }
        )
    }
}

@Composable
fun TabButton(
    title: String,
    isSelected: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val fill = animateFloatAsState(if (isSelected) 1f else 0f, tween(180), label = "tab")
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .drawBehind { drawRect(activeColor, alpha = fill.value) }
            .clickable { onClick() }
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun CreateCategoryDialog(
    defaultType: TransactionType,
    onDismiss: () -> Unit,
    onConfirm: (name: String, type: TransactionType, iconName: String, colorHex: String) -> Unit
) {
    var categoryName by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(defaultType) }
    var selectedIcon by remember { mutableStateOf("ShoppingCart") }
    var selectedColor by remember { mutableStateOf("#FF9800") }
    val context = LocalContext.current

    val iconOptions = listOf(
        "Restaurant" to "Ăn uống",
        "ShoppingCart" to "Mua sắm",
        "DirectionsCar" to "Di chuyển",
        "ReceiptLong" to "Hóa đơn",
        "SportsEsports" to "Giải trí",
        "LocalHospital" to "Y tế",
        "Payments" to "Lương",
        "CardGiftcard" to "Thưởng",
        "TrendingUp" to "Đầu tư",
        "School" to "Học tập",
        "Home" to "Nhà cửa",
        "FitnessCenter" to "Sức khỏe"
    )

    val colorOptions = listOf(
        "#E53935", "#FF9800", "#4CAF50", "#2196F3",
        "#9C27B0", "#00BCD4", "#FFEB3B", "#795548"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tạo danh mục mới", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    value = categoryName,
                    onValueChange = { categoryName = it },
                    label = { Text("Tên danh mục") },
                    placeholder = { Text("Ví dụ: Học tập, Du lịch...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Biểu tượng", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(iconOptions) { (iconKey, label) ->
                        val isSelected = selectedIcon == iconKey
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) PrimaryGreen else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { selectedIcon = iconKey },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = getCategoryIcon(iconKey),
                                contentDescription = label,
                                tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Text("Màu sắc", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(colorOptions) { hex ->
                        val isSelected = selectedColor == hex
                        val parsedColor = try {
                            Color(android.graphics.Color.parseColor(hex))
                        } catch (e: Exception) {
                            PrimaryGreen
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(parsedColor)
                                .clickable { selectedColor = hex }
                                .then(
                                    if (isSelected) Modifier.border(3.dp, Color.Black.copy(alpha = 0.5f), CircleShape)
                                    else Modifier
                                )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (categoryName.isBlank()) {
                        Toast.makeText(context, "Vui lòng nhập tên danh mục", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onConfirm(categoryName.trim(), selectedType, selectedIcon, selectedColor)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = Color.White)
            ) { Text("Tạo danh mục") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

private fun deleteReceiptImages(context: Context) {
    File(context.cacheDir, "receipts").deleteRecursively()
}

private fun createReceiptImageUri(context: Context): Uri {
    val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
    val file = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
