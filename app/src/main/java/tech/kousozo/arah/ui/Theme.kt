package tech.kousozo.arah.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Palet Neo-Tactile Ceramic (2030 Neumorphism):
 * Permukaan keramik lembut dengan dual-shadow (highlight atas-kiri + bayangan lembut bawah-kanan)
 * dan aksen sinyal bersih bergaya navigasi modern (AMap-inspired).
 */
@Immutable
data class ArahPalette(
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceInset: Color,
    val shadowLight: Color,
    val shadowDark: Color,
    val rimLight: Color,
    val rimDark: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val accentBlue: Color,
    val accentBlueSoft: Color,
    val accentBlueText: Color,
    val accentLime: Color,
    val accentLimeText: Color,
    val accentAmber: Color,
    val accentAmberText: Color,
    val accentCoral: Color,
    val accentCoralSoft: Color,
    val accentCoralText: Color,
    val hudBg: Color,
    val hudInk: Color,
    val hudSubtle: Color,
)

private val LightPalette = ArahPalette(
    canvas = Color(0xFFECEFF4),
    surface = Color(0xFFF2F4F8),
    surfaceElevated = Color(0xFFF8F9FC),
    surfaceInset = Color(0xFFE3E7EE),
    shadowLight = Color(0xFFFFFFFF),
    shadowDark = Color(0xFFC5CCD8),
    rimLight = Color(0xE6FFFFFF),
    rimDark = Color(0x289AA3B2),
    ink = Color(0xFF12151C),
    inkSecondary = Color(0xFF4B5262),
    inkMuted = Color(0xFF848C9E),
    accentBlue = Color(0xFF2E8BFF),
    accentBlueSoft = Color(0xFFDCEBFF),
    accentBlueText = Color(0xFF0A3770),
    accentLime = Color(0xFFBCE86C),
    accentLimeText = Color(0xFF1B3304),
    accentAmber = Color(0xFFF9DD4A),
    accentAmberText = Color(0xFF2B2200),
    accentCoral = Color(0xFFEB5757),
    accentCoralSoft = Color(0xFFFCE2E2),
    accentCoralText = Color(0xFF7A1818),
    hudBg = Color(0xFF141821),
    hudInk = Color(0xFFF7F9FC),
    hudSubtle = Color(0xFFA0AABF),
)

private val DarkPalette = ArahPalette(
    canvas = Color(0xFF14161B),
    surface = Color(0xFF1B1E25),
    surfaceElevated = Color(0xFF222630),
    surfaceInset = Color(0xFF121419),
    shadowLight = Color(0xFF2A2F3B),
    shadowDark = Color(0xFF090A0D),
    rimLight = Color(0x26FFFFFF),
    rimDark = Color(0x66000000),
    ink = Color(0xFFF3F5FA),
    inkSecondary = Color(0xFFB4BCCB),
    inkMuted = Color(0xFF757E91),
    accentBlue = Color(0xFF4CA2FF),
    accentBlueSoft = Color(0xFF182C45),
    accentBlueText = Color(0xFFB8DAFF),
    accentLime = Color(0xFFB6E366),
    accentLimeText = Color(0xFF132603),
    accentAmber = Color(0xFFF7DA46),
    accentAmberText = Color(0xFF261E00),
    accentCoral = Color(0xFFFF6B6B),
    accentCoralSoft = Color(0xFF3A1D21),
    accentCoralText = Color(0xFFFFC2C2),
    hudBg = Color(0xFF1D222D),
    hudInk = Color(0xFFF7F9FC),
    hudSubtle = Color(0xFF9AA5BA),
)

val LocalArahColors = staticCompositionLocalOf { LightPalette }

object ArahColors {
    val current: ArahPalette
        @Composable get() = LocalArahColors.current
}

@Composable
fun ArahTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val palette = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = palette.accentBlue,
            onPrimary = Color.White,
            secondary = palette.accentLime,
            onSecondary = palette.accentLimeText,
            background = palette.canvas,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceInset,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.rimDark,
            error = palette.accentCoral,
        )
    } else {
        lightColorScheme(
            primary = palette.accentBlue,
            onPrimary = Color.White,
            secondary = palette.accentLime,
            onSecondary = palette.accentLimeText,
            background = palette.canvas,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceInset,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.rimDark,
            error = palette.accentCoral,
        )
    }
    CompositionLocalProvider(LocalArahColors provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
