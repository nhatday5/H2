package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Dark Obsidian & Ember Palette (FridaBox Primary Dark-First Identity)
val ObsidianBg = Color(0xFF0B0F14)
val ObsidianSurface = Color(0xFF131922)
val ObsidianSurfaceHigh = Color(0xFF1B2430)
val ObsidianSurfaceHighest = Color(0xFF232E3D)
val ObsidianOutline = Color(0xFF2D3B4E)
val ObsidianOutlineSubtle = Color(0xFF1E2836)

val EmberOrange = Color(0xFFFF6B35)
val EmberOrangeLight = Color(0xFFFF8A5C)
val EmberOrangeContainer = Color(0xFF3D1D11)
val OnEmberOrangeContainer = Color(0xFFFFD6C7)

val ElectricCyan = Color(0xFF38BDF8)
val ElectricCyanContainer = Color(0xFF0E2C3E)
val OnElectricCyanContainer = Color(0xFFBAE6FD)

val TerminalEmerald = Color(0xFF22C55E)
val TerminalEmeraldContainer = Color(0xFF0F2E1C)
val OnTerminalEmeraldContainer = Color(0xFFBBF7D0)

val PausedAmber = Color(0xFFF59E0B)
val PausedAmberContainer = Color(0xFF35260B)

val AlertRed = Color(0xFFEF4444)
val AlertRedContainer = Color(0xFF3A1418)

val SlateTextPrimary = Color(0xFFE8EEF6)
val SlateTextSecondary = Color(0xFF94A3B8)

// Crisp Technical Light Palette
val LightCanvas = Color(0xFFF4F6F9)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceHigh = Color(0xFFEAEFF5)
val LightOutline = Color(0xFFCBD5E1)
val LightEmberPrimary = Color(0xFFD94E1F)
val LightEmberContainer = Color(0xFFFFE5DC)
val LightCyanSecondary = Color(0xFF0284C7)
val LightCyanContainer = Color(0xFFE0F2FE)
val LightEmeraldTertiary = Color(0xFF15803D)
val LightEmeraldContainer = Color(0xFFDCFCE7)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF475569)

@Immutable
data class FridaSemanticColors(
  val running: Color,
  val runningContainer: Color,
  val paused: Color,
  val pausedContainer: Color,
  val computer: Color,
  val computerContainer: Color,
  val error: Color,
  val errorContainer: Color,
  val codeBg: Color,
  val codeKeyword: Color,
  val codeString: Color,
  val codeComment: Color,
  val codeApi: Color,
  val cardBorder: Color
)

val DarkSemanticColors = FridaSemanticColors(
  running = TerminalEmerald,
  runningContainer = TerminalEmeraldContainer,
  paused = PausedAmber,
  pausedContainer = PausedAmberContainer,
  computer = ElectricCyan,
  computerContainer = ElectricCyanContainer,
  error = AlertRed,
  errorContainer = AlertRedContainer,
  codeBg = Color(0xFF090D12),
  codeKeyword = Color(0xFFFF7B72),
  codeString = Color(0xFFA5D6FF),
  codeComment = Color(0xFF6E7681),
  codeApi = Color(0xFFFFA657),
  cardBorder = ObsidianOutline
)

val LightSemanticColors = FridaSemanticColors(
  running = Color(0xFF15803D),
  runningContainer = Color(0xFFDCFCE7),
  paused = Color(0xFFB45309),
  pausedContainer = Color(0xFFFEF3C7),
  computer = Color(0xFF0369A1),
  computerContainer = Color(0xFFE0F2FE),
  error = Color(0xFFDC2626),
  errorContainer = Color(0xFFFEE2E2),
  codeBg = Color(0xFF0F172A),
  codeKeyword = Color(0xFFFF7B72),
  codeString = Color(0xFFA5D6FF),
  codeComment = Color(0xFF94A3B8),
  codeApi = Color(0xFFFFA657),
  cardBorder = LightOutline
)

val LocalFridaSemanticColors = staticCompositionLocalOf { DarkSemanticColors }
