package com.example.ui.theme

import androidx.compose.ui.graphics.Color

val EmeraldPrimary = Color(0xFF00B887)
val EmeraldDarkPrimary = Color(0xFF00E0A4)
val IndigoSecondary = Color(0xFF2563EB)
val IndigoDarkSecondary = Color(0xFF60A5FA)
val AmberGold = Color(0xFFF59E0B)
val CoralAlert = Color(0xFFEF4444)
val WhatsAppGreen = Color(0xFF25D366)
val WhatsAppGreenDark = Color(0xFF128C7E)

val LightBackground = Color(0xFFF6F8FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEBF0F7)
val LightOnBackground = Color(0xFF0F172A)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF475569)
val LightOutline = Color(0xFFCBD5E1)

val DarkBackground = Color(0xFF080C14)
val DarkSurface = Color(0xFF111827)
val DarkSurfaceVariant = Color(0xFF1E293B)
val DarkOnBackground = Color(0xFFF8FAFC)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF334155)

fun parseHexColor(hex: String?, fallback: Color): Color {
  if (hex.isNullOrBlank()) return fallback
  return try {
    val clean = hex.trim().removePrefix("#")
    val colorLong = when (clean.length) {
      6 -> ("FF$clean").toLong(16)
      8 -> clean.toLong(16)
      else -> return fallback
    }
    Color(colorLong)
  } catch (_: Exception) {
    fallback
  }
}
