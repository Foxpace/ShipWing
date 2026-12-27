package com.tomasrepcik.shipwing.platform.design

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
    primary = Color(0xFF226B70),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F1EF),
    onPrimaryContainer = Color(0xFF146463),
    secondary = Color(0xFF4F647D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECF1F6),
    onSecondaryContainer = Color(0xFF415873),
    background = Color(0xFFF3F6F8),
    onBackground = Color(0xFF1D2936),
    surface = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF8FAFB),
    surfaceContainerHighest = Color(0xFFE4EBEF),
    onSurface = Color(0xFF1D2936),
    surfaceVariant = Color(0xFFEDF1F4),
    onSurfaceVariant = Color(0xFF5C6B79),
    inversePrimary = Color(0xFFA3D7D1),
    inverseSurface = Color(0xFF26333E),
    inverseOnSurface = Color(0xFFF4F7FA),
    outline = Color(0xFF7C8A98),
    outlineVariant = Color(0xFFE1E7EC),
    error = Color(0xFFB32C38),
    errorContainer = Color(0xFFFFE6E7),
    onErrorContainer = Color(0xFF88212B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF94CEC8),
    onPrimary = Color(0xFF102E30),
    primaryContainer = Color(0xFF223E41),
    onPrimaryContainer = Color(0xFF9CD9CE),
    secondary = Color(0xFFB5C9E0),
    onSecondary = Color(0xFF1B2732),
    secondaryContainer = Color(0xFF2A3542),
    onSecondaryContainer = Color(0xFFCDDAEC),
    background = Color(0xFF11161C),
    onBackground = Color(0xFFF0F4F7),
    surface = Color(0xFF1C232C),
    surfaceContainer = Color(0xFF1C232C),
    surfaceContainerHigh = Color(0xFF222B36),
    surfaceContainerHighest = Color(0xFF343E49),
    onSurface = Color(0xFFF0F4F7),
    surfaceVariant = Color(0xFF262F38),
    onSurfaceVariant = Color(0xFFA5B1BF),
    inversePrimary = Color(0xFF226B70),
    inverseSurface = Color(0xFFE8EEF3),
    inverseOnSurface = Color(0xFF1D2936),
    outline = Color(0xFF81909E),
    outlineVariant = Color(0xFF303A44),
    error = Color(0xFFFFA3A6),
    errorContainer = Color(0xFF411F2A),
    onErrorContainer = Color(0xFFFFB9BD),
)

private val ShipWingTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.5).sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.25).sp,
    ),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
)

private val ShipWingShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(9.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(18.dp),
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
