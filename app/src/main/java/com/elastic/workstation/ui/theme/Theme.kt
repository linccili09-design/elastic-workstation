package com.elastic.workstation.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

val Paper = Color(0xFFF6F5F1)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceSoft = Color(0xFFEFEDE7)
val Ink = Color(0xFF1E1E1B)
val InkSoft = Color(0xFF69695F)
val Line = Color(0xFFE5E2D9)
val Sage = Color(0xFF2F5D4A)
val SageSoft = Color(0xFFE3EBE2)

val DarkBg = Color(0xFF121312)
val DarkSurface = Color(0xFF1B1C1A)
val DarkSurfaceSoft = Color(0xFF242623)
val DarkInk = Color(0xFFECEAE3)
val DarkInkSoft = Color(0xFFA3A399)
val DarkLine = Color(0xFF2E302C)
val SageDark = Color(0xFFA7C4A0)

const val THEME_SYSTEM = "system"
const val THEME_LIGHT = "light"
const val THEME_DARK = "dark"

private val LightScheme = lightColorScheme(
    primary = Sage,
    onPrimary = Color.White,
    primaryContainer = SageSoft,
    onPrimaryContainer = Ink,
    secondary = Color(0xFF5E6C7D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3E8EE),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFFB0744C),
    onTertiary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = SurfaceLight,
    onSurface = Ink,
    surfaceVariant = SurfaceSoft,
    onSurfaceVariant = InkSoft,
    outline = Line,
    outlineVariant = Line,
    error = Color(0xFFB3473C),
    onError = Color.White,
    errorContainer = Color(0xFFF6E1DE),
    onErrorContainer = Color(0xFF7A2C25)
)

private val DarkScheme = darkColorScheme(
    primary = SageDark,
    onPrimary = Color(0xFF16251C),
    primaryContainer = Color(0xFF2A3A30),
    onPrimaryContainer = DarkInk,
    secondary = Color(0xFF9FB0C2),
    onSecondary = Color(0xFF17202A),
    secondaryContainer = Color(0xFF2A323B),
    onSecondaryContainer = DarkInk,
    tertiary = Color(0xFFD6A384),
    onTertiary = Color(0xFF2E1D11),
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceSoft,
    onSurfaceVariant = DarkInkSoft,
    outline = DarkLine,
    outlineVariant = DarkLine,
    error = Color(0xFFE08A7E),
    onError = Color(0xFF3A1410),
    errorContainer = Color(0xFF4A2622),
    onErrorContainer = Color(0xFFF2C7C2)
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun ElasticTheme(themeMode: String, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        THEME_LIGHT -> false
        THEME_DARK -> true
        else -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val bg = if (dark) DarkBg.toArgb() else Paper.toArgb()
            window.statusBarColor = bg
            window.navigationBarColor = bg
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        typography = AppTypography,
        content = content
    )
}
