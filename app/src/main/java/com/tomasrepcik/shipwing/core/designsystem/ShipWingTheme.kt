package com.tomasrepcik.shipwing.core.designsystem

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

private val LightColors = lightColorScheme(
    primary = Color(0xFF305F72),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC6E8F4),
    onPrimaryContainer = Color(0xFF0A3341),
    secondary = Color(0xFF546863),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7E8E2),
    onSecondaryContainer = Color(0xFF162E2A),
    tertiary = Color(0xFF675A73),
    onTertiary = Color.White,
    background = Color(0xFFF7F9FA),
    onBackground = Color(0xFF191C1D),
    surface = Color(0xFFF7F9FA),
    onSurface = Color(0xFF191C1D),
    surfaceVariant = Color(0xFFDEE4E7),
    onSurfaceVariant = Color(0xFF42494D),
    outline = Color(0xFF727A7E),
    error = Color(0xFFBA1A1A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF90CDDF),
    onPrimary = Color(0xFF003544),
    primaryContainer = Color(0xFF174C5E),
    onPrimaryContainer = Color(0xFFC6E8F4),
    secondary = Color(0xFFB7CCC5),
    onSecondary = Color(0xFF223733),
    secondaryContainer = Color(0xFF394E4A),
    onSecondaryContainer = Color(0xFFD7E8E2),
    tertiary = Color(0xFFD0BFDA),
    onTertiary = Color(0xFF382D40),
    background = Color(0xFF101415),
    onBackground = Color(0xFFE1E3E4),
    surface = Color(0xFF101415),
    onSurface = Color(0xFFE1E3E4),
    surfaceVariant = Color(0xFF40484B),
    onSurfaceVariant = Color(0xFFC0C8CC),
    outline = Color(0xFF8A9296),
    error = Color(0xFFFFB4AB),
)

private val ShipWingTypography = Typography(
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp),
)

@Composable
fun ShipWingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = ShipWingTypography,
        content = content,
    )
}
