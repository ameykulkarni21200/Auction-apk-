package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val BidArenaDarkColorScheme = darkColorScheme(
    primary = Gold500,
    onPrimary = Color(0xFF1A1200),
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = GoldOnContainerDark,
    secondary = Emerald500,
    onSecondary = Color(0xFF021C13),
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = EmeraldOnContainerDark,
    tertiary = Coral500,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = CoralContainerDark,
    onTertiaryContainer = CoralOnContainerDark,
    background = StadiumNavy950,
    onBackground = TextPrimaryDark,
    surface = StadiumNavy900,
    onSurface = TextPrimaryDark,
    surfaceVariant = StadiumNavy800,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = StadiumNavy950,
    surfaceContainerLow = StadiumNavy900,
    surfaceContainer = StadiumNavy850,
    surfaceContainerHigh = StadiumNavy800,
    surfaceContainerHighest = StadiumNavy700,
    outline = StadiumNavy600,
    outlineVariant = StadiumNavy700,
    error = Coral400,
    onError = Color(0xFF2B0000),
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralOnContainerDark,
)

private val BidArenaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun BidArenaTheme(
    content: @Composable () -> Unit,
) {
    val colorScheme = BidArenaDarkColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = BidArenaShapes,
        content = content,
    )
}
