package com.talkingalarm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.talkingalarm.core.contract.ThemeMode

private val SunriseBackground = Color(0xFFFFF8F0)
private val SunriseCard = Color(0xFFFFFFFF)
private val SunriseText = Color(0xFF1F1B16)
private val SunriseTextSecondary = Color(0xFF6B5E52)
private val SunriseAccent = Color(0xFFB84A00)
private val SunriseAccentContainer = Color(0xFFFCE6D5)
private val SunriseOutline = Color(0xFFE2D5C8)

private val MidnightBackground = Color(0xFF0E1320)
private val MidnightCard = Color(0xFF1A2133)
private val MidnightText = Color(0xFFE8EAF2)
private val MidnightTextSecondary = Color(0xFF9BA3B8)
private val MidnightAccent = Color(0xFFFFB454)
private val MidnightAccentContainer = Color(0xFF332A1F)
private val MidnightOutline = Color(0xFF2B354D)

private val PureBlackBackground = Color(0xFF000000)
private val PureBlackCard = Color(0xFF121212)
private val PureBlackText = Color(0xFFEDEDED)
private val PureBlackTextSecondary = Color(0xFF9A9A9A)
private val PureBlackAccent = Color(0xFFFFB454)
private val PureBlackAccentContainer = Color(0xFF2B2114)
private val PureBlackOutline = Color(0xFF262626)

val SunriseColorScheme = lightColorScheme(
    primary = SunriseAccent,
    onPrimary = Color.White,
    primaryContainer = SunriseAccentContainer,
    onPrimaryContainer = SunriseAccent,
    secondary = SunriseAccent,
    onSecondary = Color.White,
    secondaryContainer = SunriseAccentContainer,
    onSecondaryContainer = SunriseText,
    background = SunriseBackground,
    onBackground = SunriseText,
    surface = SunriseBackground,
    onSurface = SunriseText,
    surfaceVariant = SunriseCard,
    onSurfaceVariant = SunriseTextSecondary,
    surfaceContainer = SunriseCard,
    surfaceContainerLow = SunriseCard,
    surfaceContainerHigh = Color(0xFFF7EDE2),
    surfaceContainerHighest = Color(0xFFEDE0D3),
    outline = SunriseOutline,
    outlineVariant = Color(0xFFEDE2D6),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
)

val MidnightColorScheme = darkColorScheme(
    primary = MidnightAccent,
    onPrimary = Color(0xFF1F1600),
    primaryContainer = MidnightAccentContainer,
    onPrimaryContainer = MidnightAccent,
    secondary = MidnightAccent,
    onSecondary = Color(0xFF1F1600),
    secondaryContainer = MidnightAccentContainer,
    onSecondaryContainer = MidnightText,
    background = MidnightBackground,
    onBackground = MidnightText,
    surface = MidnightBackground,
    onSurface = MidnightText,
    surfaceVariant = MidnightCard,
    onSurfaceVariant = MidnightTextSecondary,
    surfaceContainer = MidnightCard,
    surfaceContainerLow = MidnightCard,
    surfaceContainerHigh = Color(0xFF222B42),
    surfaceContainerHighest = Color(0xFF2A3450),
    outline = MidnightOutline,
    outlineVariant = Color(0xFF232C42),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

val PureBlackColorScheme = darkColorScheme(
    primary = PureBlackAccent,
    onPrimary = Color(0xFF1F1600),
    primaryContainer = PureBlackAccentContainer,
    onPrimaryContainer = PureBlackAccent,
    secondary = PureBlackAccent,
    onSecondary = Color(0xFF1F1600),
    secondaryContainer = PureBlackAccentContainer,
    onSecondaryContainer = PureBlackText,
    background = PureBlackBackground,
    onBackground = PureBlackText,
    surface = PureBlackBackground,
    onSurface = PureBlackText,
    surfaceVariant = PureBlackCard,
    onSurfaceVariant = PureBlackTextSecondary,
    surfaceContainer = PureBlackCard,
    surfaceContainerLow = PureBlackCard,
    surfaceContainerHigh = Color(0xFF1B1B1B),
    surfaceContainerHighest = Color(0xFF242424),
    outline = PureBlackOutline,
    outlineVariant = Color(0xFF1F1F1F),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

private val TalkingAlarmTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 64.sp,
        lineHeight = 72.sp,
        letterSpacing = (-1).sp,
    ),
    displayMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 42.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

@Composable
fun TalkingAlarmTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val colorScheme = when (themeMode) {
        ThemeMode.SYSTEM -> if (systemDark) MidnightColorScheme else SunriseColorScheme
        ThemeMode.SUNRISE -> SunriseColorScheme
        ThemeMode.MIDNIGHT -> MidnightColorScheme
        ThemeMode.PURE_BLACK -> PureBlackColorScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = TalkingAlarmTypography,
        content = content,
    )
}

/** Always dark, used by [com.talkingalarm.ui.RingingScreen]. */
@Composable
fun RingingDarkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MidnightColorScheme,
        typography = TalkingAlarmTypography,
        content = content,
    )
}
