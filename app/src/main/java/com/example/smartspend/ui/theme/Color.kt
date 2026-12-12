package com.example.smartspend.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalDarkTheme = staticCompositionLocalOf { false }

// Bảng màu thương hiệu SmartSpend
val PrimaryGreen = Color(0xFF0E7C66)
val PrimaryGreenDark = Color(0xFF075948)
val PrimaryGreenLight = Color(0xFFE4F3EF)

val AccentBlue = Color(0xFF2F6FED)
val AccentAmber = Color(0xFFF59E0B)
val ExpenseRed = Color(0xFFE5484D)
val IncomeGreen = Color(0xFF12805C)

/** Xanh thu nhập dùng cho chữ và biểu tượng: bản sáng hơn ở nền tối để đủ tương phản. */
val incomeColor: Color
    @Composable get() = if (LocalDarkTheme.current) Color(0xFF4FC59B) else IncomeGreen

/** Đỏ chi tiêu dùng cho chữ và biểu tượng, có bản sáng hơn cho nền tối. */
val expenseColor: Color
    @Composable get() = if (LocalDarkTheme.current) Color(0xFFFF8A8D) else Color(0xFFC9353A)

// Cặp màu thu/chi trên biểu đồ: xanh dương - cam để người mù màu đỏ/lục vẫn phân biệt được
val chartIncome: Color
    @Composable get() = if (LocalDarkTheme.current) Color(0xFF338CED) else Color(0xFF257DE0)
val chartExpense: Color
    @Composable get() = if (LocalDarkTheme.current) Color(0xFFE76624) else Color(0xFFF47230)
val TransferGray = Color(0xFF607D8B)

val DarkBackground = Color(0xFF0B1412)
val DarkSurface = Color(0xFF14201D)
val DarkSurfaceVariant = Color(0xFF1D2C28)
val LightBackground = Color(0xFFF4F7F6)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEAF0EE)

val TextPrimaryDark = Color(0xFFF2F6F4)
val TextSecondaryDark = Color(0xFFA8B7B2)
val TextPrimaryLight = Color(0xFF14201D)
val TextSecondaryLight = Color(0xFF5C6B67)

val CardBorder = Color(0xFFE2EAE7)
val CardBorderDark = Color(0xFF263531)

val DangerContainerDark = Color(0xFF3B1A1B)
val WarningContainerDark = Color(0xFF3A2A0F)
val SuccessContainerDark = Color(0xFF102E25)

val DangerContainerLight = Color(0xFFFDECEC)
val WarningContainerLight = Color(0xFFFFF6E5)
val SuccessContainerLight = Color(0xFFE7F6F0)
