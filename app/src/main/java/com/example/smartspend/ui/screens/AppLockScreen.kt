package com.example.smartspend.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartspend.ui.components.popScale
import com.example.smartspend.ui.theme.PrimaryGreen
import com.example.smartspend.ui.theme.PrimaryGreenDark
import com.example.smartspend.ui.theme.expenseColor
import com.example.smartspend.utils.PinManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppLockScreen(
    pinManager: PinManager,
    onUnlockSuccess: () -> Unit,
    onBiometricUnlock: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val biometricEnabled = remember { pinManager.isBiometricEnabled }
    var inputPin by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var isChecking by remember { mutableStateOf(false) }
    var hasPromptedBiometric by rememberSaveable { mutableStateOf(false) }
    var lockoutMs by remember { mutableLongStateOf(pinManager.lockoutRemainingMs()) }

    LaunchedEffect(Unit) {
        if (biometricEnabled && !hasPromptedBiometric) {
            hasPromptedBiometric = true
            onBiometricUnlock()
        }
    }

    // Nhập sai: dãy chấm lắc ngang rồi về giữa
    val shake = remember { Animatable(0f) }
    LaunchedEffect(isError) {
        if (isError) {
            shake.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 360
                    -10f at 60
                    10f at 120
                    -7f at 190
                    7f at 250
                    -3f at 310
                }
            )
        } else {
            shake.snapTo(0f)
        }
    }

    // Đếm ngược thời gian tạm khóa
    LaunchedEffect(lockoutMs > 0) {
        while (lockoutMs > 0) {
            delay(500)
            lockoutMs = pinManager.lockoutRemainingMs()
        }
    }

    fun handleKeyPress(digit: String) {
        if (isChecking || lockoutMs > 0 || inputPin.length >= PinManager.PIN_LENGTH) return
        inputPin += digit
        isError = false
        if (inputPin.length == PinManager.PIN_LENGTH) {
            isChecking = true
            scope.launch {
                // Băm PIN tốn CPU có chủ đích nên không chạy trên main thread
                val correct = withContext(Dispatchers.Default) { pinManager.verify(inputPin) }
                isChecking = false
                inputPin = ""
                if (correct) {
                    onUnlockSuccess()
                } else {
                    isError = true
                    lockoutMs = pinManager.lockoutRemainingMs()
                }
            }
        }
    }

    val message = when {
        lockoutMs > 0 -> "Nhập sai quá nhiều lần. Thử lại sau ${formatCountdown(lockoutMs)}"
        isError -> "Mã PIN không đúng, còn ${pinManager.attemptsLeft()} lần thử"
        else -> "Nhập mã PIN 4 chữ số để mở khóa"
    }
    val hasProblem = isError || lockoutMs > 0

    fun handleDelete() {
        if (!isChecking && inputPin.isNotEmpty()) {
            inputPin = inputPin.dropLast(1)
            isError = false
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                // Màn hình ngang không đủ cao cho cả bàn phím số
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(PrimaryGreen, PrimaryGreenDark))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(42.dp)
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "SmartSpend",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasProblem) expenseColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (hasProblem) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(26.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.graphicsLayer { translationX = shake.value.dp.toPx() }
                ) {
                    for (i in 0 until 4) {
                        val isFilled = i < inputPin.length
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .popScale(active = isFilled || isError, inactiveScale = 0.8f, activeScale = 1f)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isError -> expenseColor
                                        isFilled -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                        )
                    }
                }

                if (biometricEnabled) {
                    Spacer(modifier = Modifier.height(20.dp))
                    TextButton(onClick = onBiometricUnlock) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mở khóa bằng vân tay / khuôn mặt")
                    }
                }
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(0.9f),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val keypad = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "DEL")
                )

                keypad.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        row.forEach { key ->
                            when (key) {
                                "" -> Spacer(modifier = Modifier.size(72.dp))
                                "DEL" -> Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .clickable { handleDelete() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = "Xóa một số",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                else -> Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { handleKeyPress(key) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = key,
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun formatCountdown(millis: Long): String {
    val seconds = (millis + 999) / 1000
    return if (seconds >= 60) "${seconds / 60} phút ${seconds % 60} giây" else "$seconds giây"
}
