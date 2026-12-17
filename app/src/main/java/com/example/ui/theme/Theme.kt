package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FridaDarkColorScheme = darkColorScheme(
  primary = EmberOrange,
  onPrimary = Color(0xFF1A0904),
  primaryContainer = EmberOrangeContainer,
  onPrimaryContainer = OnEmberOrangeContainer,
  secondary = ElectricCyan,
  onSecondary = Color(0xFF041C2B),
  secondaryContainer = ElectricCyanContainer,
  onSecondaryContainer = OnElectricCyanContainer,
  tertiary = TerminalEmerald,
  onTertiary = Color(0xFF042110),
  tertiaryContainer = TerminalEmeraldContainer,
  onTertiaryContainer = OnTerminalEmeraldContainer,
  background = ObsidianBg,
  onBackground = SlateTextPrimary,
  surface = ObsidianSurface,
  onSurface = SlateTextPrimary,
  surfaceVariant = ObsidianSurfaceHigh,
  onSurfaceVariant = SlateTextSecondary,
  surfaceContainerLowest = ObsidianBg,
  surfaceContainerLow = ObsidianSurface,
  surfaceContainer = ObsidianSurfaceHigh,
  surfaceContainerHigh = ObsidianSurfaceHighest,
  outline = ObsidianOutline,
  outlineVariant = ObsidianOutlineSubtle,
  error = AlertRed,
  onError = Color.White,
  errorContainer = AlertRedContainer,
  onErrorContainer = Color(0xFFFECACA)
)

private val FridaLightColorScheme = lightColorScheme(
  primary = LightEmberPrimary,
  onPrimary = Color.White,
  primaryContainer = LightEmberContainer,
  onPrimaryContainer = Color(0xFF431407),
  secondary = LightCyanSecondary,
  onSecondary = Color.White,
  secondaryContainer = LightCyanContainer,
  onSecondaryContainer = Color(0xFF082F49),
  tertiary = LightEmeraldTertiary,
  onTertiary = Color.White,
  tertiaryContainer = LightEmeraldContainer,
  onTertiaryContainer = Color(0xFF052E16),
  background = LightCanvas,
  onBackground = LightTextPrimary,
  surface = LightSurface,
  onSurface = LightTextPrimary,
  surfaceVariant = LightSurfaceHigh,
  onSurfaceVariant = LightTextSecondary,
  outline = LightOutline,
  outlineVariant = Color(0xFFE2E8F0),
  error = Color(0xFFDC2626),
  onError = Color.White
)

private val FridaBoxShapes = Shapes(
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun FridaBoxTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit
) {
  val colorScheme = if (darkTheme) FridaDarkColorScheme else FridaLightColorScheme
  val semantic = if (darkTheme) DarkSemanticColors else LightSemanticColors

  CompositionLocalProvider(LocalFridaSemanticColors provides semantic) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = FridaBoxTypography,
      shapes = FridaBoxShapes,
      content = content
    )
  }
}
