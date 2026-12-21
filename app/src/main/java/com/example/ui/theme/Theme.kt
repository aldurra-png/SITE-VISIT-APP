package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = FieldTeal,
    onPrimary = Color.White,
    primaryContainer = FieldTealContainer,
    onPrimaryContainer = InkNavy,
    secondary = InkNavy,
    onSecondary = Color.White,
    secondaryContainer = InkNavyContainer,
    onSecondaryContainer = InkNavy,
    tertiary = AmberWarning,
    onTertiary = Color.White,
    tertiaryContainer = AmberWarningBg,
    onTertiaryContainer = AmberWarning,
    background = WarmWhite,
    onBackground = InkTextLight,
    surface = PureSurface,
    onSurface = InkTextLight,
    surfaceVariant = SubtleStone,
    onSurfaceVariant = MutedSlate,
    outline = HairlineLight,
    outlineVariant = HairlineLight,
    error = SignalRed,
    onError = Color.White,
    errorContainer = SignalRedBg,
    onErrorContainer = SignalRed
)

private val DarkColors = darkColorScheme(
    primary = FieldTealDark,
    onPrimary = InkNavy,
    primaryContainer = FieldTealContainerDark,
    onPrimaryContainer = Color(0xFFD8F0EE),
    secondary = InkNavyDark,
    onSecondary = InkNavy,
    secondaryContainer = InkNavyContainerDark,
    onSecondaryContainer = InkTextDark,
    tertiary = AmberWarningDark,
    onTertiary = Color(0xFF2B1B00),
    tertiaryContainer = AmberWarningBgDark,
    onTertiaryContainer = AmberWarningDark,
    background = SlateNightBg,
    onBackground = InkTextDark,
    surface = SlateNightSurface,
    onSurface = InkTextDark,
    surfaceVariant = SlateNightContainer,
    onSurfaceVariant = MutedSlateDark,
    outline = HairlineDark,
    outlineVariant = HairlineDark,
    error = SignalRedDark,
    onError = Color(0xFF2E0707),
    errorContainer = SignalRedBgDark,
    onErrorContainer = SignalRedDark
)

val SiteNoteShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SiteNoteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isArabicUi: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val layoutDirection = if (isArabicUi) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildSiteNoteTypography(isArabic = isArabicUi),
            shapes = SiteNoteShapes,
            content = content
        )
    }
}
