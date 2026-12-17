package sbs.sanka.riichinami.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object ParlorColors {
    val BgAbyss = Color(0xFF07111E)
    val SurfaceNavy = Color(0xFF0F2137)
    val SurfaceElevated = Color(0xFF162D4A)
    val BorderSubtle = Color(0xFF23436B)
    val FeltGreen = Color(0xFF0C3B2E)
    val FeltGreenBorder = Color(0xFF1B6CA8)
    val FeltEmeraldDark = Color(0xFF082920)
    val AmosCyan = Color(0xFF38BDF8)
    val AmosFrameBlue = Color(0xFF43B0E1)
    val AmosCrossNavy = Color(0xFF0B2548)
    val AccentGold = Color(0xFFFBBF24)
    val AccentGoldSoft = Color(0xFFFEF08A)
    val EastRed = Color(0xFFEF4444)
    val SuccessGreen = Color(0xFF10B981)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
}

private val ParlorColorScheme = darkColorScheme(
    primary = ParlorColors.AmosCyan,
    onPrimary = Color(0xFF061526),
    primaryContainer = Color(0xFF163A5F),
    onPrimaryContainer = ParlorColors.TextPrimary,
    secondary = ParlorColors.AccentGold,
    onSecondary = Color(0xFF1F1600),
    secondaryContainer = Color(0xFF2B3E58),
    onSecondaryContainer = ParlorColors.TextPrimary,
    background = ParlorColors.BgAbyss,
    onBackground = ParlorColors.TextPrimary,
    surface = ParlorColors.SurfaceNavy,
    onSurface = ParlorColors.TextPrimary,
    surfaceVariant = ParlorColors.SurfaceElevated,
    onSurfaceVariant = ParlorColors.TextSecondary,
    outline = ParlorColors.BorderSubtle,
    error = ParlorColors.EastRed,
)

@Composable
fun MahjongParlorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ParlorColorScheme,
        content = content,
    )
}
