package com.example.smartspend.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = ColorTokens.DarkPrimary,
    onPrimary = ColorTokens.DarkOnPrimary,
    primaryContainer = ColorTokens.DarkPrimaryContainer,
    onPrimaryContainer = ColorTokens.DarkOnPrimaryContainer,
    secondary = ColorTokens.DarkSecondary,
    onSecondary = ColorTokens.DarkOnSecondary,
    secondaryContainer = ColorTokens.DarkSecondaryContainer,
    onSecondaryContainer = ColorTokens.DarkOnSecondaryContainer,
    tertiary = AccentAmber,
    onTertiary = DarkBackground,
    background = DarkBackground,
    onBackground = TextPrimaryDark,
    surface = DarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurface,
    surfaceContainerHighest = DarkSurfaceVariant,
    outline = ColorTokens.DarkOutline,
    outlineVariant = ColorTokens.DarkOutlineVariant,
    error = ColorTokens.DarkError,
    onError = ColorTokens.DarkOnError,
    errorContainer = DangerContainerDark,
    onErrorContainer = ColorTokens.DarkOnErrorContainer
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryGreen,
    onPrimary = LightSurface,
    primaryContainer = PrimaryGreenLight,
    onPrimaryContainer = PrimaryGreenDark,
    secondary = AccentBlue,
    onSecondary = LightSurface,
    secondaryContainer = ColorTokens.LightSecondaryContainer,
    onSecondaryContainer = ColorTokens.LightOnSecondaryContainer,
    tertiary = AccentAmber,
    onTertiary = LightSurface,
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurface,
    surfaceContainerHighest = LightSurfaceVariant,
    outline = ColorTokens.LightOutline,
    outlineVariant = ColorTokens.LightOutlineVariant,
    error = ExpenseRed,
    onError = LightSurface,
    errorContainer = DangerContainerLight,
    onErrorContainer = ColorTokens.LightOnErrorContainer
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private object ColorTokens {
    val DarkPrimary = androidx.compose.ui.graphics.Color(0xFF6FD3BA)
    val DarkOnPrimary = androidx.compose.ui.graphics.Color(0xFF00382D)
    val DarkPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF0B4D3F)
    val DarkOnPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFB9EADF)
    val DarkSecondary = androidx.compose.ui.graphics.Color(0xFFA8C7FF)
    val DarkOnSecondary = androidx.compose.ui.graphics.Color(0xFF002E66)
    val DarkSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF1B3D73)
    val DarkOnSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFD7E3FF)
    // Viền của ô nhập và công tắc: cần tương phản tối thiểu 3:1 với nền
    val DarkOutline = androidx.compose.ui.graphics.Color(0xFF70857E)
    val LightOutline = androidx.compose.ui.graphics.Color(0xFF7A8C86)
    val DarkOutlineVariant = androidx.compose.ui.graphics.Color(0xFF33433F)
    val DarkError = androidx.compose.ui.graphics.Color(0xFFFFB4B4)
    val DarkOnError = androidx.compose.ui.graphics.Color(0xFF68000A)
    val DarkOnErrorContainer = androidx.compose.ui.graphics.Color(0xFFFFDAD9)
    val LightSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFE3EDFF)
    val LightOnSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF0B2E66)
    val LightOutlineVariant = androidx.compose.ui.graphics.Color(0xFFD5DFDB)
    val LightOnErrorContainer = androidx.compose.ui.graphics.Color(0xFFB3261E)
}

@Composable
fun SmartExpenseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            var context = view.context
            while (context is android.content.ContextWrapper) {
                if (context is Activity) {
                    val window = context.window
                    window.statusBarColor = colorScheme.background.toArgb()
                    window.navigationBarColor = colorScheme.background.toArgb()
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !darkTheme
                        isAppearanceLightNavigationBars = !darkTheme
                    }
                    break
                }
                context = context.baseContext
            }
        }
    }

    CompositionLocalProvider(LocalDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
