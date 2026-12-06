package com.xfile.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.xfile.app.data.ThemeMode

// XFile brand palette — electric violet + teal on deep ink.
val XFileViolet = Color(0xFF6D4AFF)
val XFileVioletLight = Color(0xFF8B6CFF)
val XFileTeal = Color(0xFF00C2A8)
val XFileAmber = Color(0xFFFFB020)

private val LightColors = lightColorScheme(
    primary = XFileViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E0FF),
    onPrimaryContainer = Color(0xFF2A1A66),
    secondary = XFileTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9F5F0),
    onSecondaryContainer = Color(0xFF00574C),
    tertiary = XFileAmber,
    onTertiary = Color(0xFF3A2A00),
    tertiaryContainer = Color(0xFFFFEBC2),
    onTertiaryContainer = Color(0xFF5C4300),
    background = Color(0xFFF7F7FC),
    onBackground = Color(0xFF17171F),
    surface = Color.White,
    onSurface = Color(0xFF17171F),
    surfaceVariant = Color(0xFFE9E9F2),
    onSurfaceVariant = Color(0xFF5A5A6E),
    outline = Color(0xFFC9C9D9),
    error = Color(0xFFD93636),
)

private val DarkColors = darkColorScheme(
    primary = XFileVioletLight,
    onPrimary = Color(0xFF1D0B52),
    primaryContainer = Color(0xFF3B2A7A),
    onPrimaryContainer = Color(0xFFE7E0FF),
    secondary = Color(0xFF4FD8C4),
    onSecondary = Color(0xFF00332C),
    secondaryContainer = Color(0xFF00574C),
    onSecondaryContainer = Color(0xFFD9F5F0),
    tertiary = Color(0xFFFFC95C),
    onTertiary = Color(0xFF3A2A00),
    tertiaryContainer = Color(0xFF5C4300),
    onTertiaryContainer = Color(0xFFFFEBC2),
    background = Color(0xFF101018),
    onBackground = Color(0xFFF1F1F8),
    surface = Color(0xFF1A1A26),
    onSurface = Color(0xFFF1F1F8),
    surfaceVariant = Color(0xFF262637),
    onSurfaceVariant = Color(0xFFB9B9CC),
    outline = Color(0xFF3D3D55),
    error = Color(0xFFFF6B6B),
)

private val XFileTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
)

@Composable
fun XFileTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    useDynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = XFileTypography,
        content = content,
    )
}
