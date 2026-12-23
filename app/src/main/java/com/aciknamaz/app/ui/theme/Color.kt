package com.aciknamaz.app.ui.theme

import androidx.compose.ui.graphics.Color

data class NamazColors(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val foreground: Color,
    val primary: Color,
    val onPrimary: Color,
    val mutedForeground: Color,
    val outline: Color,
    val link: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val star: Color,
    val error: Color,
    val onError: Color,
)

val LightNamazColors = NamazColors(
    background = Color(0xFFF5F3F1),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF3F0EC),
    foreground = Color(0xFF1C1917),
    primary = Color(0xFF1C1917),
    onPrimary = Color(0xFFFFFFFF),
    mutedForeground = Color(0xFF78716C),
    outline = Color(0xFFE7E3DE),
    link = Color(0xFF1D4ED8),
    accent = Color(0xFFEA580C),
    onAccent = Color(0xFFFFFFFF),
    accentContainer = Color(0xFFFFF1E8),
    star = Color(0xFFF59E0B),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
)

val DarkNamazColors = NamazColors(
    background = Color(0xFF18191C),
    surface = Color(0xFF222327),
    surfaceVariant = Color(0xFF2D2F34),
    foreground = Color(0xFFE4E4E7),
    primary = Color(0xFFE4E4E7),
    onPrimary = Color(0xFF18191C),
    mutedForeground = Color(0xFF9A9CA3),
    outline = Color(0xFF34363C),
    link = Color(0xFF8FB8C0),
    accent = Color(0xFFFB923C),
    onAccent = Color(0xFF18191C),
    accentContainer = Color(0xFF3A2417),
    star = Color(0xFFFBBF24),
    error = Color(0xFFF87171),
    onError = Color(0xFF18191C),
)
