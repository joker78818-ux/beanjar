package com.beanjar.android.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

// Beanjar brand: the deep-green puck of the launcher icon on a near-black green night theme.
private val BeanDark = Color(0xFF0B1512)
private val BeanSurface = Color(0xFF121E19)
private val BeanSurfaceHigh = Color(0xFF1B2B24)
private val Mint = Color(0xFF6FE3BE)
private val MintDim = Color(0xFF9FDCC4)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Mint,
    onPrimary = Color(0xFF003828),
    primaryContainer = Color(0xFF00513B),
    onPrimaryContainer = Color(0xFFB9F8DE),
    secondary = Color(0xFF9FDCC4),
    onSecondary = Color(0xFF0B3527),
    secondaryContainer = Color(0xFF1E4A3A),
    onSecondaryContainer = Color(0xFFD6F4E6),
    tertiary = Color(0xFFFFC978),
    onTertiary = Color(0xFF4A2E00),
    tertiaryContainer = Color(0xFF6B4700),
    onTertiaryContainer = Color(0xFFFFE3B3),
    background = BeanDark,
    onBackground = Color(0xFFE2F1E9),
    surface = BeanSurface,
    onSurface = Color(0xFFE2F1E9),
    surfaceVariant = BeanSurfaceHigh,
    onSurfaceVariant = Color(0xFFB9CFC3),
    surfaceContainerLowest = Color(0xFF080F0C),
    surfaceContainerLow = Color(0xFF0F1915),
    surfaceContainer = BeanSurface,
    surfaceContainerHigh = BeanSurfaceHigh,
    surfaceContainerHighest = Color(0xFF24362E),
    outline = Color(0xFF5F7A6C),
    outlineVariant = Color(0xFF394E43),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF006C4F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF9FF3CF),
    onPrimaryContainer = Color(0xFF002115),
    secondary = Color(0xFF2F6B54),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC2F9DB),
    onSecondaryContainer = Color(0xFF022016),
    tertiary = Color(0xFF8A5A00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE0A6),
    onTertiaryContainer = Color(0xFF2A1A00),
    background = Color(0xFFF2F9F4),
    onBackground = Color(0xFF0E1B15),
    surface = Color.White,
    onSurface = Color(0xFF0E1B15),
    surfaceVariant = Color(0xFFDCEEE3),
    onSurfaceVariant = Color(0xFF3F594B),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7FCF8),
    surfaceContainer = Color(0xFFEFF7F1),
    surfaceContainerHigh = Color(0xFFE7F2EB),
    surfaceContainerHighest = Color(0xFFDFECe4),
    outline = Color(0xFF6E8577),
    outlineVariant = Color(0xFFBCCDC1),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 30.sp, letterSpacing = (-0.2).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun BeanjarTheme(
    themeMode: String = "system",
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val scheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (dark) DarkScheme else LightScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            var ctx: android.content.Context? = view.context
            while (ctx != null && ctx !is Activity) ctx = (ctx as? android.content.ContextWrapper)?.baseContext
            val window = (ctx as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
}
