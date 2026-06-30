package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Let's define custom accent colors:
val NothingRed = Color(0xFFFF3B30)
val SlateGrey = Color(0xFF71717A)
val RoyalBlue = Color(0xFF007AFF)
val ForestGreen = Color(0xFF34C759)
val CyberPurple = Color(0xFFAF52DE)

@Composable
fun MyApplicationTheme(
    themeMode: String = "dark", // "system", "light", "dark"
    themeColor: String = "red", // "red", "slate", "blue", "green", "purple"
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }

    val primaryColor = when (themeColor) {
        "red" -> NothingRed
        "slate" -> SlateGrey
        "blue" -> RoyalBlue
        "green" -> ForestGreen
        "purple" -> CyberPurple
        else -> NothingRed
    }

    val colorScheme: ColorScheme = if (isDark) {
        darkColorScheme(
            primary = primaryColor,
            onPrimary = Color.Black,
            primaryContainer = Color(0xFF18181B), // CardGrey
            onPrimaryContainer = Color.White,
            secondary = Color(0xFF71717A), // TextGrey
            onSecondary = Color.White,
            background = Color.Black,
            onBackground = Color.White,
            surface = Color.Black,
            onSurface = Color.White,
            surfaceVariant = Color(0xFF18181B), // CardGrey
            onSurfaceVariant = Color.White,
            outline = Color(0xFF27272A) // BorderGrey
        )
    } else {
        lightColorScheme(
            primary = primaryColor,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFF4F4F5), // Light card background
            onPrimaryContainer = Color.Black,
            secondary = Color(0xFF71717A),
            onSecondary = Color.Black,
            background = Color.White,
            onBackground = Color.Black,
            surface = Color.White,
            onSurface = Color.Black,
            surfaceVariant = Color(0xFFF4F4F5),
            onSurfaceVariant = Color.Black,
            outline = Color(0xFFE4E4E7) // Light gray border
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
