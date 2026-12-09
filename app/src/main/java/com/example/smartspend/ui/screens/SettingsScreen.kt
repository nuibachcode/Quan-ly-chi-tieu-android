package com.example.smartspend.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.smartspend.data.local.AppDatabase
import com.example.smartspend.ui.theme.ExpenseRed
import com.example.smartspend.ui.theme.PrimaryGreen
import com.example.smartspend.ui.viewmodel.ExpenseViewModel
import com.example.smartspend.utils.BiometricHelper
import com.example.smartspend.utils.DatabaseBackupHelper
import com.example.smartspend.utils.ReminderScheduler

@Composable
fun SettingsScreen(
    viewModel: ExpenseViewModel,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSecurityChanged: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sharedPrefs = remember { context.getSharedPreferences("smart_spend_prefs", Context.MODE_PRIVATE) }

    var isPinEnabled by remember { mutableStateOf(sharedPrefs.getBoolean("pin_enabled", false)) }
    var isBiometricEnabled by remember { mutableStateOf(sharedPrefs.getBoolean("biometric_enabled", false)) }
    var isReminderEnabled by remember { mutableStateOf(sharedPrefs.getBoolean("daily_reminder", false)) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    val biometricAvailable = remember { BiometricHelper.isAvailable(context) }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val success = DatabaseBackupHelper.restoreDatabase(context, uri)
            if (success) {
                Toast.makeText(context, "Khôi phục thành công, đang khởi động lại...", Toast.LENGTH_SHORT).show()
                DatabaseBackupHelper.restartApp(context)
            } else {
                Toast.makeText(context, "File sao lưu không hợp lệ!", Toast.LENGTH_LONG).show()
            }
        }
    }

    var pendingReminderEnable by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pendingReminderEnable) {
            enableReminder(context, sharedPrefs)
            isReminderEnabled = true
            Toast.makeText(context, "Đã bật nhắc nhở lúc 20:00 hàng ngày!", Toast.LENGTH_SHORT).show()
        } else {
            isReminderEnabled = false
            Toast.makeText(context, "Cần quyền thông báo để bật nhắc nhở", Toast.LENGTH_SHORT).show()
        }
        pendingReminderEnable = false
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Cài đặt",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Bảo mật, giao diện và dữ liệu cá nhân",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item { SectionTitle("Bảo mật") }

        item {
            SettingCard {
                SettingSwitchRow(
                    icon = Icons.Default.Lock,
                    title = "Khóa bằng mã PIN",
                    subtitle = if (isPinEnabled) "Đang bảo vệ ứng dụng" else "Chưa kích hoạt",
                    checked = isPinEnabled,
                    onCheckedChange = { checked ->
                        if (checked) {
                            showPinDialog = true
                        } else {
                            sharedPrefs.edit()
                                .putBoolean("pin_enabled", false)
                                .putBoolean("biometric_enabled", false)
                                .remove("app_pin")
                                .apply()
                            isPinEnabled = false
                            isBiometricEnabled = false
                            onSecurityChanged()
                            Toast.makeText(context, "Đã tắt khóa ứng dụng", Toast.LENGTH_SHORT).show()
                        }
                    }
                )

                if (isPinEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SimpleActionRow(
                        icon = Icons.Default.Password,
                        title = "Đổi mã PIN",
                        subtitle = "Cập nhật mã khóa 4 chữ số",
                        onClick = { showPinDialog = true }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingSwitchRow(
                        icon = Icons.Default.Fingerprint,
                        title = "Mở khóa sinh trắc học",
                        subtitle = when {
                            !biometricAvailable -> "Thiết bị không hỗ trợ vân tay/khuôn mặt"
                            isBiometricEnabled -> "Đang bật vân tay / khuôn mặt"
                            else -> "Mở khóa nhanh bằng vân tay hoặc khuôn mặt"
                        },
                        checked = isBiometricEnabled,
                        enabled = biometricAvailable,
                        onCheckedChange = { checked ->
                            sharedPrefs.edit().putBoolean("biometric_enabled", checked).apply()
                            isBiometricEnabled = checked
                            onSecurityChanged()
                            Toast.makeText(
                                context,
                                if (checked) "Đã bật mở khóa sinh trắc học" else "Đã tắt mở khóa sinh trắc học",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
            }
        }

        item { SectionTitle("Giao diện") }

        item {
            SettingCard {
                SettingSwitchRow(
                    icon = if (isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                    title = "Chế độ nền tối",
                    subtitle = if (isDarkMode) "Đang dùng giao diện tối" else "Đang dùng giao diện sáng",
                    checked = isDarkMode,
                    onCheckedChange = onToggleDarkMode
                )
            }
        }

        item { SectionTitle("Thông báo") }

        item {
            SettingCard {
                SettingSwitchRow(
                    icon = Icons.Default.NotificationsActive,
                    title = "Nhắc nhở ghi chép hàng ngày",
                    subtitle = if (isReminderEnabled) "Thông báo lúc 20:00 mỗi tối" else "Đang tắt",
                    checked = isReminderEnabled,
                    onCheckedChange = { checked ->
                        if (checked) {
                            val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            if (needsPermission) {
                                pendingReminderEnable = true
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                enableReminder(context, sharedPrefs)
                                isReminderEnabled = true
                                Toast.makeText(context, "Đã bật nhắc nhở lúc 20:00 hàng ngày!", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            sharedPrefs.edit().putBoolean("daily_reminder", false).apply()
                            ReminderScheduler.cancelReminder(context)
                            isReminderEnabled = false
                            Toast.makeText(context, "Đã tắt nhắc nhở hàng ngày", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }

        item { SectionTitle("Dữ liệu & Sao lưu") }

        item {
            SettingCard {
                SimpleActionRow(
                    icon = Icons.Default.CloudUpload,
                    title = "Sao lưu dữ liệu",
                    subtitle = "Lưu file .db ra Drive, Zalo hoặc bộ nhớ máy",
                    onClick = {
                        AppDatabase.checkpoint()
                        val success = DatabaseBackupHelper.backupDatabase(context)
                        Toast.makeText(
                            context,
                            if (success) "Đã chuẩn bị file sao lưu!" else "Không thể sao lưu dữ liệu",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SimpleActionRow(
                    icon = Icons.Default.Restore,
                    title = "Khôi phục từ file sao lưu",
                    subtitle = "Chọn file .db đã lưu để nạp lại dữ liệu",
                    onClick = { restoreLauncher.launch(arrayOf("*/*")) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SimpleActionRow(
                    icon = Icons.Default.RestartAlt,
                    title = "Khôi phục dữ liệu mẫu",
                    subtitle = "Xóa dữ liệu hiện tại và tạo lại ví, danh mục mẫu",
                    tint = ExpenseRed,
                    onClick = { showResetDialog = true }
                )
            }
        }

        item { SectionTitle("Thông tin ứng dụng") }

        item {
            SettingCard {
                InfoRow("Phiên bản", "1.0.0")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                InfoRow("Quét hóa đơn", "OCR xử lý trên thiết bị")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                InfoRow("Cơ sở dữ liệu", "Room SQLite (offline)")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                InfoRow("Bảo mật", "PIN + sinh trắc học")
            }
        }

        item {
            Text(
                text = "SmartSpend • Ứng dụng quản lý chi tiêu cá nhân",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }

        item { Spacer(modifier = Modifier.height(80.dp)) }
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        var confirmPinInput by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Thiết lập mã PIN", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) pinInput = it },
                        label = { Text("Nhập mã PIN 4 số") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPinInput,
                        onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) confirmPinInput = it },
                        label = { Text("Xác nhận lại mã PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinInput.length != 4) {
                            Toast.makeText(context, "Mã PIN phải đủ 4 chữ số", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (pinInput != confirmPinInput) {
                            Toast.makeText(context, "Mã PIN xác nhận không khớp!", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        sharedPrefs.edit()
                            .putBoolean("pin_enabled", true)
                            .putString("app_pin", pinInput)
                            .apply()
                        isPinEnabled = true
                        showPinDialog = false
                        onSecurityChanged()
                        Toast.makeText(context, "Đã kích hoạt mã PIN!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                ) {
                    Text("Lưu mã PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Hủy") }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Khôi phục dữ liệu mẫu?") },
            text = { Text("Toàn bộ giao dịch, ví, ngân sách, mục tiêu và sổ nợ hiện tại sẽ bị xóa và thay bằng dữ liệu mẫu. Hãy sao lưu trước nếu cần.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        viewModel.resetToSampleData()
                        Toast.makeText(context, "Đã khôi phục dữ liệu mẫu!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) {
                    Text("Khôi phục")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Hủy") }
            }
        )
    }
}

private fun enableReminder(context: Context, sharedPrefs: android.content.SharedPreferences) {
    sharedPrefs.edit().putBoolean("daily_reminder", true).apply()
    ReminderScheduler.scheduleDailyReminder(context, 20, 0)
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = PrimaryGreen
    )
}

@Composable
private fun SettingCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

@Composable
private fun SettingSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            SettingIcon(icon)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun SimpleActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: androidx.compose.ui.graphics.Color = PrimaryGreen,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingIcon(icon, tint)
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold, color = if (tint != PrimaryGreen) tint else MaterialTheme.colorScheme.onSurface)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color = PrimaryGreen
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = PrimaryGreen)
    }
}
