package com.medtech.quietloop.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.medtech.quietloop.data.model.AppThemeMode

private val AmoledColorScheme = darkColorScheme(
    primary = Color(0xFF7DD3FC),
    onPrimary = Color(0xFF082F49),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFFFBBF24),
    background = Color(0xFF000000),
    surface = Color(0xFF0D1117),
    surfaceVariant = Color(0xFF161B22),
    onBackground = Color(0xFFE2E8F0),
    onSurface = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF94A3B8)
)

private val MidnightBlueColorScheme = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = Color(0xFF1E3A8A),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFFCD34D),
    background = Color(0xFF0B1120),
    surface = Color(0xFF131C31),
    surfaceVariant = Color(0xFF1E293B),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8)
)

@Composable
fun QuietLoopTheme(
    themeMode: AppThemeMode = AppThemeMode.AMOLED_BLACK,
    content: @Composable () -> Unit
) {
    val colors = when (themeMode) {
        AppThemeMode.AMOLED_BLACK -> AmoledColorScheme
        AppThemeMode.MIDNIGHT_BLUE -> MidnightBlueColorScheme
    }

    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
