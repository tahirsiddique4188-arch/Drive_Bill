package com.drivebill.tahir.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val FintechCanvas = Color(0xFFF4F7FB)
val FintechSurface = Color(0xFFFFFFFF)
val FintechBorder = Color(0xFFE2E8F0)
val FintechNavyDark = Color(0xFF0B1938)
val FintechCobalt = Color(0xFF1D4ED8)
val FintechCyan = Color(0xFF06B6D4)
val FintechEmerald = Color(0xFF10B981)
val FintechRose = Color(0xFFE11D48)
val FintechInk = Color(0xFF0B1220)
val FintechMuted = Color(0xFF64748B)
val FintechSoftBlue = Color(0xFFEFF6FF)
val FintechSoftEmerald = Color(0xFFECFDF5)
val FintechSoftRose = Color(0xFFFFF1F2)

private val DriveBillColors = lightColorScheme(
    primary = FintechCobalt,
    secondary = FintechCyan,
    tertiary = FintechEmerald,
    background = FintechCanvas,
    surface = FintechSurface,
    onPrimary = Color.White,
    onBackground = FintechInk,
    onSurface = FintechInk
)

@Composable
fun DriveBillTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DriveBillColors, content = content)
}
