package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.StoreSettings

data class StoreDesignTokens(
  val cardCornerRadiusDp: Int = 18,
  val cardStyle: String = "elevated",
  val gradientStart: Color = Color(0xFF0F172A),
  val gradientEnd: Color = Color(0xFF065F46),
  val isDark: Boolean = false,
)

val LocalStoreDesignTokens = staticCompositionLocalOf { StoreDesignTokens() }

@Composable
fun RaihanXTheme(
  storeSettings: StoreSettings? = null,
  localDarkOverride: Boolean? = null,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val useDark = localDarkOverride ?: when (storeSettings?.themeMode) {
    "dark" -> true
    "light" -> false
    else -> systemDark
  }

  val customPrimary = parseHexColor(
    storeSettings?.primaryColorHex,
    if (useDark) EmeraldDarkPrimary else EmeraldPrimary
  )
  val customSecondary = parseHexColor(
    storeSettings?.secondaryColorHex,
    if (useDark) IndigoDarkSecondary else IndigoSecondary
  )

  val colorScheme = if (useDark) {
    darkColorScheme(
      primary = customPrimary,
      onPrimary = Color(0xFF042F24),
      primaryContainer = customPrimary.copy(alpha = 0.22f),
      onPrimaryContainer = Color(0xFFE2FFF5),
      secondary = customSecondary,
      onSecondary = Color(0xFF091D42),
      secondaryContainer = customSecondary.copy(alpha = 0.22f),
      onSecondaryContainer = Color(0xFFDBEAFE),
      tertiary = AmberGold,
      onTertiary = Color(0xFF2B1900),
      background = DarkBackground,
      onBackground = DarkOnBackground,
      surface = DarkSurface,
      onSurface = DarkOnSurface,
      surfaceVariant = DarkSurfaceVariant,
      onSurfaceVariant = DarkOnSurfaceVariant,
      outline = DarkOutline,
      error = CoralAlert,
      onError = Color.White,
    )
  } else {
    lightColorScheme(
      primary = customPrimary,
      onPrimary = Color.White,
      primaryContainer = customPrimary.copy(alpha = 0.14f),
      onPrimaryContainer = Color(0xFF064E3B),
      secondary = customSecondary,
      onSecondary = Color.White,
      secondaryContainer = customSecondary.copy(alpha = 0.12f),
      onSecondaryContainer = Color(0xFF1E3A8A),
      tertiary = AmberGold,
      onTertiary = Color.White,
      background = LightBackground,
      onBackground = LightOnBackground,
      surface = LightSurface,
      onSurface = LightOnSurface,
      surfaceVariant = LightSurfaceVariant,
      onSurfaceVariant = LightOnSurfaceVariant,
      outline = LightOutline,
      error = CoralAlert,
      onError = Color.White,
    )
  }

  val radius = (storeSettings?.cardCornerRadiusDp ?: 18).coerceIn(4, 32)
  val shapes = Shapes(
    small = RoundedCornerShape((radius * 0.55f).dp),
    medium = RoundedCornerShape(radius.dp),
    large = RoundedCornerShape((radius + 6).dp),
  )

  val fontScale = when (storeSettings?.fontScaleLabel) {
    "compact" -> 0.94f
    "editorial" -> 1.07f
    else -> 1.0f
  }

  val designTokens = StoreDesignTokens(
    cardCornerRadiusDp = radius,
    cardStyle = storeSettings?.cardStyle ?: "elevated",
    gradientStart = parseHexColor(storeSettings?.gradientStartHex, Color(0xFF0F172A)),
    gradientEnd = parseHexColor(storeSettings?.gradientEndHex, Color(0xFF065F46)),
    isDark = useDark,
  )

  CompositionLocalProvider(LocalStoreDesignTokens provides designTokens) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = buildRaihanXTypography(fontScale),
      shapes = shapes,
      content = content,
    )
  }
}
