package com.example.smartspend.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.example.smartspend.domain.BusinessException
import com.example.smartspend.ui.theme.ExpenseRed
import com.example.smartspend.ui.theme.PrimaryGreen
import com.example.smartspend.ui.theme.expenseColor
import com.example.smartspend.ui.viewmodel.ExpenseViewModel
import com.example.smartspend.utils.AppPrefs
import com.example.smartspend.utils.BiometricHelper
import com.example.smartspend.utils.DatabaseBackupHelper
import com.example.smartspend.utils.PinManager
import com.example.smartspend.utils.ReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    viewModel: ExpenseViewModel,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSecurityChanged: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sharedPrefs = remember { context.getSharedPreferences(AppPrefs.NAME, Context.MODE_PRIVATE) }
    val pinManager = remember { PinManager(context) }

    var isPinEnabled by remember { mutableStateOf(pinManager.isEnabled) }
    var isBiometricEnabled by remember { mutableStateOf(pinManager.isBiometricEnabled) }
    var isReminderEnabled by remember { mutableStateOf(sharedPrefs.getBoolean(AppPrefs.DAILY_REMINDER, false)) }
    var pinDialog by remember { mutableStateOf<PinDialogMode?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showStartFreshDialog by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    /** Chạy thao tác file ở nền, chặn bấm lặp và luôn báo lỗi cho người dùng. */
    fun runFileTask(failure: String, block: suspend () -> Unit) {
        if (isBusy) return
        isBusy = true
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: BusinessException) {
                Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.e("SettingsScreen", failure, e)
                Toast.makeText(context, failure, Toast.LENGTH_LONG).show()
            } finally {
                isBusy = false
            }
        }
    }

    val biometricAvailable = remember { BiometricHelper.isAvailable(context) }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        restoreUri = uri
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
                        pinDialog = if (checked) PinDialogMode.CREATE else PinDialogMode.DISABLE
                    }
                )

                if (isPinEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SimpleActionRow(
                        icon = Icons.Default.Password,
                        title = "Đổi mã PIN",
                        subtitle = "Cập nhật mã khóa 4 chữ số",
                        onClick = { pinDialog = PinDialogMode.CHANGE }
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
                            pinManager.isBiometricEnabled = checked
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
                            sharedPrefs.edit { putBoolean(AppPrefs.DAILY_REMINDER, false) }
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
                    subtitle = "File .db không được mã hóa, hãy lưu ở nơi riêng tư",
                    onClick = {
                        runFileTask("Không thể sao lưu dữ liệu") {
                            val share = DatabaseBackupHelper.createBackup(context)
                            context.startActivity(Intent.createChooser(share, "Lưu file sao lưu vào"))
                        }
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
                    icon = Icons.Default.DeleteSweep,
                    title = "Bắt đầu với dữ liệu trống",
                    subtitle = "Xóa dữ liệu mẫu để ghi chép chi tiêu thật",
                    tint = expenseColor,
                    onClick = { showStartFreshDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SimpleActionRow(
                    icon = Icons.Default.RestartAlt,
                    title = "Khôi phục dữ liệu mẫu",
                    subtitle = "Xóa dữ liệu hiện tại và tạo lại ví, danh mục mẫu",
                    tint = expenseColor,
                    onClick = { showResetDialog = true }
                )
            }
        }

        item { SectionTitle("Thông tin ứng dụng") }

        item {
            SettingCard {
                InfoRow("Phiên bản", remember { appVersion(context) })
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

    pinDialog?.let { mode ->
        PinDialog(
            mode = mode,
            pinManager = pinManager,
            onDismiss = { pinDialog = null },
            onDone = {
                pinDialog = null
                isPinEnabled = pinManager.isEnabled
                isBiometricEnabled = pinManager.isBiometricEnabled
                onSecurityChanged()
                Toast.makeText(context, mode.successMessage, Toast.LENGTH_SHORT).show()
            }
        )
    }

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { if (!isBusy) restoreUri = null },
            title = { Text("Khôi phục từ file này?") },
            text = { Text("Toàn bộ dữ liệu hiện tại sẽ được thay bằng dữ liệu trong file. Nếu file không hợp lệ, dữ liệu hiện tại được giữ nguyên.") },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        runFileTask("Không thể khôi phục dữ liệu") {
                            try {
                                DatabaseBackupHelper.restore(context, uri)
                            } finally {
                                restoreUri = null
                            }
                            DatabaseBackupHelper.restartApp(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed, contentColor = Color.White)
                ) { Text(if (isBusy) "Đang xử lý..." else "Khôi phục") }
            },
            dismissButton = {
                TextButton(onClick = { restoreUri = null }, enabled = !isBusy) { Text("Hủy") }
            }
        )
    }

    if (showStartFreshDialog) {
        AlertDialog(
            onDismissRequest = { showStartFreshDialog = false },
            title = { Text("Xóa toàn bộ dữ liệu?") },
            text = { Text("Mọi giao dịch, ví, ngân sách, mục tiêu và sổ nợ sẽ bị xóa vĩnh viễn. Ứng dụng chỉ giữ lại danh mục mặc định và một ví tiền mặt 0 đ.") },
            confirmButton = {
                Button(
                    onClick = {
                        showStartFreshDialog = false
                        viewModel.startFresh()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed, contentColor = Color.White)
                ) { Text("Xóa tất cả") }
            },
            dismissButton = {
                TextButton(onClick = { showStartFreshDialog = false }) { Text("Hủy") }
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
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed, contentColor = Color.White)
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

private enum class PinDialogMode(val title: String, val successMessage: String) {
    CREATE("Thiết lập mã PIN", "Đã kích hoạt mã PIN!"),
    CHANGE("Đổi mã PIN", "Đã đổi mã PIN!"),
    DISABLE("Tắt khóa ứng dụng", "Đã tắt khóa ứng dụng");

    val needsCurrentPin get() = this != CREATE
    val needsNewPin get() = this != DISABLE
}

/** Đổi hoặc tắt khóa đều phải nhập đúng PIN hiện tại, phòng khi người khác cầm máy đang mở. */
@Composable
private fun PinDialog(
    mode: PinDialogMode,
    pinManager: PinManager,
    onDismiss: () -> Unit,
    onDone: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var isWorking by remember { mutableStateOf(false) }

    fun submit() {
        error = when {
            mode.needsNewPin && newPin.length != PinManager.PIN_LENGTH -> "Mã PIN phải đủ 4 chữ số"
            mode.needsNewPin && newPin != confirmPin -> "Mã PIN xác nhận không khớp"
            else -> null
        }
        if (error != null) return
        isWorking = true
        scope.launch {
            val verified = withContext(Dispatchers.Default) {
                val ok = !mode.needsCurrentPin || pinManager.verify(currentPin)
                if (ok) if (mode.needsNewPin) pinManager.setPin(newPin) else pinManager.disable()
                ok
            }
            isWorking = false
            if (verified) {
                onDone()
            } else {
                currentPin = ""
                val waitSeconds = (pinManager.lockoutRemainingMs() + 999) / 1000
                error = if (waitSeconds > 0) "Nhập sai quá nhiều lần, thử lại sau $waitSeconds giây" else "Mã PIN hiện tại không đúng"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(mode.title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (mode.needsCurrentPin) PinField("Mã PIN hiện tại", currentPin) { currentPin = it }
                if (mode.needsNewPin) {
                    PinField("Mã PIN mới (4 số)", newPin) { newPin = it }
                    PinField("Nhập lại mã PIN mới", confirmPin) { confirmPin = it }
                    Text(
                        "Mã PIN không thể lấy lại. Nếu quên, bạn phải xóa dữ liệu ứng dụng.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = ::submit,
                enabled = !isWorking,
                colors = ButtonDefaults.buttonColors(containerColor = if (mode.needsNewPin) PrimaryGreen else ExpenseRed, contentColor = Color.White)
            ) { Text(if (mode.needsNewPin) "Lưu mã PIN" else "Tắt khóa") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
private fun PinField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= PinManager.PIN_LENGTH && it.all { c -> c in '0'..'9' }) onValueChange(it) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

private fun appVersion(context: Context): String =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

private fun enableReminder(context: Context, sharedPrefs: android.content.SharedPreferences) {
    sharedPrefs.edit { putBoolean(AppPrefs.DAILY_REMINDER, true) }
    ReminderScheduler.scheduleDailyReminder(context, 20, 0)
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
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
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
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
            Text(title, fontWeight = FontWeight.SemiBold, color = if (tint != MaterialTheme.colorScheme.primary) tint else MaterialTheme.colorScheme.onSurface)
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
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary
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
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
    }
}
