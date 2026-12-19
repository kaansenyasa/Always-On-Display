package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AmoledColorScheme = darkColorScheme(
  primary = AccentWhite,
  onPrimary = OnAccentBlack,
  primaryContainer = OledSurfaceElevated,
  onPrimaryContainer = TextPrimary,
  secondary = TextSecondary,
  onSecondary = OnAccentBlack,
  secondaryContainer = OledSurfaceElevated,
  onSecondaryContainer = TextPrimary,
  background = OledBlack,
  onBackground = ClockWhite,
  surface = OledSurface,
  onSurface = TextPrimary,
  surfaceVariant = OledSurfaceElevated,
  onSurfaceVariant = TextSecondary,
  outline = OledHairline,
  outlineVariant = OledHairline,
)

@Composable
fun GeceSaatTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = AmoledColorScheme,
    typography = GeceSaatTypography,
    content = content,
  )
}
