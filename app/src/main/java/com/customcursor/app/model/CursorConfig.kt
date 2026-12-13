package com.customcursor.app.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

enum class CursorShape(val label: String) {
    ARROW("Arrow"),
    HAND("Hand"),
    CROSSHAIR("Crosshair"),
    CIRCLE("Circle"),
    DIAMOND("Diamond"),
    STAR("Star")
}

enum class CursorTheme(
    val label: String,
    val fill: Int,
    val border: Int,
    val shape: CursorShape
) {
    WINDOWS("Windows 11", 0xFFFFFFFF.toInt(), 0xFF202020.toInt(), CursorShape.ARROW),
    NEON("Neon", 0xFF00E5FF.toInt(), 0xFF1A1A2E.toInt(), CursorShape.ARROW),
    GAMING("Gaming", 0xFFFF1744.toInt(), 0xFF240046.toInt(), CursorShape.CROSSHAIR)
}

data class CursorConfig(
    val shape: CursorShape = CursorShape.ARROW,
    val theme: CursorTheme = CursorTheme.NEON,
    val sizeDp: Float = 32f,
    val fillColorArgb: Int = Color(0xFF00E5FF).toArgb(),
    val borderColorArgb: Int = Color(0xFF1A1A2E).toArgb(),
    val borderThicknessDp: Float = 2f,
    val opacity: Float = 1f,
    val isEnabled: Boolean = false,
    val customImageUri: String? = null
)
