package com.example.ppt_remote.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PptRemoteDarkColorScheme = darkColorScheme(
  primary = SkyPrimary,
  onPrimary = Color(0xFF041E2B),
  primaryContainer = Color(0xFF0C4A6E),
  onPrimaryContainer = SkySoft,
  secondary = EmeraldAccent,
  onSecondary = Color(0xFF022C22),
  tertiary = AmberAccent,
  background = ObsidianBg,
  onBackground = TextPrimary,
  surface = SlateSurface,
  onSurface = TextPrimary,
  surfaceVariant = GlassSurface,
  onSurfaceVariant = TextSecondary,
  outline = GlassBorder,
  error = RoseDanger,
  onError = Color(0xFF3F0D18)
)

@Composable
fun PptRemoteTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = PptRemoteDarkColorScheme,
    typography = Typography,
    content = content
  )
}
