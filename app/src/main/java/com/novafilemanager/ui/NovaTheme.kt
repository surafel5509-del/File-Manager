package com.novafilemanager.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.readable
import androidx.compose.ui.unit.sp
import com.novafilemanager.R

/** Nova File Manager Material 3 theme. */
@Composable
fun NovaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        darkTheme -> darkColorScheme(
            primary = Color(0xFF6366F1),
            secondary = Color(0xFF6C757D),
            tertiary = Color(0xFF0EA5E9),
            surface = Color(0xFF0F172A),
            background = Color(0xFF0B1020),
        )
        else -> lightColorScheme(
            primary = Color(0xFF6366F1),
            secondary = Color(0xFF6C757D),
            tertiary = Color(0xFF0EA5E9),
            surface = Color(0xFFFFFFFF),
            background = Color(0xFFFAFAFA),
        )
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(
            body1 = TextStyle(fontSize = 16.sp, fontFamily = FontFamily.Default),
            titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Medium),
            labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
        ),
        content = content
    )
}
