package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light Institutional Palette (Crisp Ivory Alabaster + Deep Slate Ink)
val LightBackground = Color(0xFFF3F5F9)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE9EEF5)
val LightSurfaceContainerLow = Color(0xFFF8FAFC)
val LightSurfaceContainerHigh = Color(0xFFE2E8F0)
val LightPrimary = Color(0xFF1E3A8A)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFDBEAFE)
val LightOnPrimaryContainer = Color(0xFF172554)
val LightSecondary = Color(0xFF475569)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFE2E8F0)
val LightOnSecondaryContainer = Color(0xFF0F172A)
val LightTertiary = Color(0xFFD97706)
val LightOnBackground = Color(0xFF0F172A)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF475569)
val LightOutline = Color(0xFFCBD5E1)
val LightOutlineVariant = Color(0xFFE2E8F0)

// Dark Financial Terminal Palette (Obsidian Ink + Frosted Slate)
val DarkBackground = Color(0xFF0B0F17)
val DarkSurface = Color(0xFF131926)
val DarkSurfaceVariant = Color(0xFF1C2536)
val DarkSurfaceContainerLow = Color(0xFF101520)
val DarkSurfaceContainerHigh = Color(0xFF232E42)
val DarkPrimary = Color(0xFF60A5FA)
val DarkOnPrimary = Color(0xFF0A192F)
val DarkPrimaryContainer = Color(0xFF1E3A5F)
val DarkOnPrimaryContainer = Color(0xFFDBEAFE)
val DarkSecondary = Color(0xFF94A3B8)
val DarkOnSecondary = Color(0xFF0F172A)
val DarkSecondaryContainer = Color(0xFF1E293B)
val DarkOnSecondaryContainer = Color(0xFFE2E8F0)
val DarkTertiary = Color(0xFFFBBF24)
val DarkOnBackground = Color(0xFFF1F5F9)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF334155)
val DarkOutlineVariant = Color(0xFF1E293B)

/**
 * Semantic A-Share Market Colors:
 * Red = Inflow / Rise (红流入 / 红涨)
 * Green = Outflow / Fall (绿流出 / 绿跌)
 * Gold = NAV Trend Overlay Line
 */
@Immutable
data class MarketColors(
  val inflow: Color,
  val inflowSoft: Color,
  val inflowBar: Color,
  val outflow: Color,
  val outflowSoft: Color,
  val outflowBar: Color,
  val navLine: Color,
  val navLineGlow: Color,
  val estimatedBadge: Color,
  val estimatedBadgeBg: Color,
  val exactBadge: Color,
  val exactBadgeBg: Color,
  val cardBorder: Color,
)

val LightMarketColors = MarketColors(
  inflow = Color(0xFFD92D20),
  inflowSoft = Color(0xFFFEF0EE),
  inflowBar = Color(0xFFE53935),
  outflow = Color(0xFF0E9F6E),
  outflowSoft = Color(0xFFE9FBF3),
  outflowBar = Color(0xFF10B981),
  navLine = Color(0xFFD97706),
  navLineGlow = Color(0x33D97706),
  estimatedBadge = Color(0xFFB45309),
  estimatedBadgeBg = Color(0xFFFEF3C7),
  exactBadge = Color(0xFF1D4ED8),
  exactBadgeBg = Color(0xFFDBEAFE),
  cardBorder = Color(0xFFE2E8F0),
)

val DarkMarketColors = MarketColors(
  inflow = Color(0xFFFF5A52),
  inflowSoft = Color(0xFF34181B),
  inflowBar = Color(0xFFF43F5E),
  outflow = Color(0xFF2BD47D),
  outflowSoft = Color(0xFF102A1F),
  outflowBar = Color(0xFF10B981),
  navLine = Color(0xFFFBBF24),
  navLineGlow = Color(0x3DFBBF24),
  estimatedBadge = Color(0xFFFBBF24),
  estimatedBadgeBg = Color(0xFF33260F),
  exactBadge = Color(0xFF60A5FA),
  exactBadgeBg = Color(0xFF172554),
  cardBorder = Color(0xFF232F43),
)

val LocalMarketColors = staticCompositionLocalOf { LightMarketColors }
