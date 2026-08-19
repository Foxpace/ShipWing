package com.tomasrepcik.shipwing.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF4F5FFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5E8FF),
    onPrimaryContainer = Color(0xFF17216B),
    secondary = Color(0xFF087F78),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8F3F0),
    onSecondaryContainer = Color(0xFF075B57),
    tertiary = Color(0xFF7C4DFF),
    onTertiary = Color.White,
    background = Color(0xFFF5F6FA),
    onBackground = Color(0xFF171821),
    surface = Color.White,
    onSurface = Color(0xFF171821),
    surfaceVariant = Color(0xFFEEF0F6),
    onSurfaceVariant = Color(0xFF626778),
    outline = Color(0xFFD6D9E4),
    outlineVariant = Color(0xFFE8EAF1),
    error = Color(0xFFC33B4A),
    errorContainer = Color(0xFFFFE6E8),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9C0FF),
    onPrimary = Color(0xFF19256F),
    primaryContainer = Color(0xFF303D9E),
    onPrimaryContainer = Color(0xFFE2E5FF),
    secondary = Color(0xFF7AD7D0),
    onSecondary = Color(0xFF003C39),
    secondaryContainer = Color(0xFF155B57),
    onSecondaryContainer = Color(0xFFB4F2ED),
    tertiary = Color(0xFFD0BCFF),
    onTertiary = Color(0xFF35176A),
    background = Color(0xFF101117),
    onBackground = Color(0xFFF0F1F7),
    surface = Color(0xFF1A1C24),
    onSurface = Color(0xFFF0F1F7),
    surfaceVariant = Color(0xFF262934),
    onSurfaceVariant = Color(0xFFB8BCCB),
    outline = Color(0xFF444958),
    outlineVariant = Color(0xFF30333E),
    error = Color(0xFFFFB3BA),
    errorContainer = Color(0xFF6D2630),
)

private val ShipWingTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 29.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp),
)

private val ShipWingShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun ShipWingTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = ShipWingTypography,
        shapes = ShipWingShapes,
        content = content,
    )
}
