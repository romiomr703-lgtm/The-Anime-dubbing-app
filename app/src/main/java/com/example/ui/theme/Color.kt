package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Core Obsidian & Midnight Navy Palette
val ObsidianBlack = Color(0xFF05070E)
val DeepNavy = Color(0xFF0A0E1A)
val NavySurface = Color(0xFF0F1526)
val NavyCard = Color(0xFF141C31)
val NavyCardElevated = Color(0xFF1B2541)
val NavyBorder = Color(0xFF263356)
val NavyBorderSubtle = Color(0xFF1C2742)

// Luminous Violet & Cyan Accents
val ElectricViolet = Color(0xFF8B5CF6)
val NeonViolet = Color(0xFFA855F7)
val DeepVioletContainer = Color(0xFF2A1B54)
val ElectricCyan = Color(0xFF06B6D4)
val GlowCyan = Color(0xFF22D3EE)
val DeepCyanContainer = Color(0xFF0E3446)

// Typography & Neutral Ink
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFFA3B3CC)
val TextMuted = Color(0xFF6B7C99)

// Semantic Status Tokens
val StatusReady = Color(0xFF10B981)
val StatusWarning = Color(0xFFF59E0B)
val StatusDisconnected = Color(0xFFF43F5E)
val StatusInfo = Color(0xFF38BDF8)

// Reusable Studio Gradients
object StudioGradients {
    val primaryAccent: Brush = Brush.horizontalGradient(
        colors = listOf(ElectricViolet, NeonViolet, ElectricCyan)
    )

    val subtleAccent: Brush = Brush.linearGradient(
        colors = listOf(
            ElectricViolet.copy(alpha = 0.24f),
            ElectricCyan.copy(alpha = 0.16f)
        )
    )

    val cardBorderAccent: Brush = Brush.linearGradient(
        colors = listOf(
            ElectricViolet.copy(alpha = 0.55f),
            ElectricCyan.copy(alpha = 0.45f)
        )
    )

    val appBackground: Brush = Brush.verticalGradient(
        colors = listOf(DeepNavy, ObsidianBlack, Color(0xFF04060C))
    )

    val heroScrim: Brush = Brush.verticalGradient(
        colors = listOf(
            DeepNavy.copy(alpha = 0.28f),
            DeepNavy.copy(alpha = 0.78f),
            ObsidianBlack.copy(alpha = 0.96f)
        )
    )
}
