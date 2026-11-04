package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
  primary = SulhPrimary,
  onPrimary = Color.White,
  primaryContainer = SulhPrimaryContainer,
  onPrimaryContainer = SulhOnPrimaryContainer,
  secondary = SulhSecondary,
  onSecondary = Color.White,
  secondaryContainer = SulhSecondaryContainer,
  onSecondaryContainer = SulhOnSecondaryContainer,
  background = SulhBackground,
  onBackground = SulhTextPrimary,
  surface = SulhSurface,
  onSurface = SulhTextPrimary,
  surfaceVariant = SulhSurfaceVariant,
  onSurfaceVariant = SulhTextSecondary,
  outline = SulhOutline,
  outlineVariant = SulhOutlineVariant,
  error = SulhError,
  onError = Color.White,
  errorContainer = SulhErrorContainer,
  onErrorContainer = SulhError
)

private val DarkColorScheme = darkColorScheme(
  primary = SulhPrimaryLight,
  onPrimary = Color.Black,
  primaryContainer = SulhPrimaryDark,
  onPrimaryContainer = Color.White,
  secondary = SulhSecondary,
  onSecondary = Color.White,
  secondaryContainer = SulhPrimaryDark,
  onSecondaryContainer = Color.White,
  background = Color(0xFF101913),
  onBackground = Color(0xFFE9F0EC),
  surface = Color(0xFF16231B),
  onSurface = Color(0xFFE9F0EC),
  surfaceVariant = Color(0xFF1E2E24),
  onSurfaceVariant = Color(0xFFB4C5BC),
  outline = Color(0xFF33493C),
  outlineVariant = Color(0xFF25372C),
  error = Color(0xFFFFB4AB),
  onError = Color(0xFF690005)
)

@Composable
fun SulhTechnicianTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    content = content
  )
}
