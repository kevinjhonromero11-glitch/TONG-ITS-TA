package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TongitsColorScheme = darkColorScheme(
    primary = ActionGold,
    onPrimary = Color(0xFF281A00),
    primaryContainer = FeltBright,
    onPrimaryContainer = SunlitSand,
    secondary = StatusOnline,
    onSecondary = Color(0xFF042617),
    secondaryContainer = Color(0xFF104934),
    onSecondaryContainer = SeafoamTint,
    tertiary = CardRed,
    onTertiary = Color.White,
    background = FeltDeep,
    onBackground = SunlitSand,
    surface = Color(0xFF0B4631),
    onSurface = SunlitSand,
    surfaceVariant = Color(0xFF11573D),
    onSurfaceVariant = Color(0xFFC8E4D8),
    outline = Color(0xFF3E7C64),
    error = StatusOffline,
    onError = Color.White,
)

private val TongitsLightColorScheme = lightColorScheme(
    primary = FeltEmerald,
    onPrimary = SunlitSand,
    primaryContainer = SeafoamTint,
    onPrimaryContainer = FeltDeep,
    secondary = ActionGoldDark,
    onSecondary = Color.White,
    background = SunlitSand,
    onBackground = WarmSlate,
    surface = Color.White,
    onSurface = WarmSlate,
    surfaceVariant = BanigCream,
    onSurfaceVariant = MutedPine,
    error = CardRed,
    onError = Color.White,
)

val TongitsShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) TongitsColorScheme else TongitsLightColorScheme,
        typography = Typography,
        shapes = TongitsShapes,
        content = content,
    )
}
