package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color

private val DarkColorScheme =
  darkColorScheme(
    primary = Primitives.EmeraldMintDark,
    secondary = Primitives.SoftRoseDark,
    tertiary = Primitives.SeafoamMintDark,
    background = Primitives.CosmicNavy,
    surface = Primitives.MidnightSlate,
    surfaceVariant = Primitives.ElevatedSlate,
    outline = Primitives.SlateBorderDark,
    onPrimary = Color(0xFF06211B),
    onSecondary = Color(0xFF2B0B17),
    onBackground = Primitives.OffWhiteDark,
    onSurface = Primitives.OffWhiteDark,
    onSurfaceVariant = Primitives.NeutralGrayDark
  )

private val LightColorScheme =
  lightColorScheme(
    primary = Primitives.PassionRoseLight,
    secondary = ModernHealthTokens.WomenPink,
    tertiary = Primitives.SoftRoseLight,
    background = Primitives.BlossomCream,
    surface = Primitives.PureWhite,
    surfaceVariant = Primitives.SoftAlabaster,
    outline = ModernHealthTokens.CardBorderLight,
    onPrimary = Primitives.PureWhite,
    onSecondary = Primitives.PureWhite,
    onBackground = Primitives.SlateBlueLight,
    onSurface = Primitives.SlateBlueLight,
    onSurfaceVariant = Primitives.NeutralGrayLight
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false, // Set to false to strictly enforce our custom professional palette
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
