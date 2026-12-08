package com.railtrace.mailimporter.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal object Daylight {
    val Canvas = Brush.verticalGradient(
        listOf(Color(0xFFEBF5FF), Color(0xFFF4F9FF), Color(0xFFF4F7FB)),
    )
    val Card = Color(0xEBFFFFFF)
    val Glass = Color(0xE0FFFFFF)
    val Highlight = Color(0xFAFFFFFF)
    val Tint = Color(0xFFF0F7FF)
    val Line = Color(0xFFD6E6F8)
    val Shadow = Color(0xFF0E4890)

    val Blue = Color(0xFF007AFF)
    val Sky = Color(0xFF0EA5E9)
    val Link = Color(0xFF005FC9)
    val Green = Color(0xFF34C759)
    val Amber = Color(0xFFF59E0B)
    val Coral = Color(0xFFF43F5E)

    val Ink = Color(0xFF0F172A)
    val Muted = Color(0xFF475569)
    val Tertiary = Color(0xFF8E9BAE)
    val BlueInk = Color(0xFF075985)
    val SuccessInk = Color(0xFF047857)
    val WarningInk = Color(0xFF92400E)
    val DangerInk = Color(0xFFBE123C)
    val SuccessTint = Color(0xFFECFDF5)
    val WarningTint = Color(0xFFFFFBEB)
    val DangerTint = Color(0xFFFFF1F2)
    val NeutralTint = Color(0xFFF1F5F9)

    val PrimaryGradient = Brush.horizontalGradient(listOf(Blue, Sky))
    val SuccessGradient = Brush.horizontalGradient(listOf(Color(0xFFD9F8ED), Color(0xFFE4F4FF)))
    val Field = RoundedCornerShape(12.dp)
    val Tile = RoundedCornerShape(16.dp)
    val Panel = RoundedCornerShape(22.dp)
    val Pill = RoundedCornerShape(percent = 50)
}

internal data class TrainLivery(
    val leading: Color,
    val trailing: Color = leading,
    val text: Color = Color.White,
    val border: Color = Color.Transparent,
)

internal fun trainLivery(trainNo: String): TrainLivery = when (trainNo.firstOrNull()?.uppercaseChar()) {
    'X' -> TrainLivery(Color(0xFFEA3E1B), Color(0xFFFF6B2B))
    'G' -> TrainLivery(Color(0xFFB9820E), Color(0xFFDFAA28))
    'T' -> TrainLivery(Color.White, Color(0xFFEAF4FF), Color(0xFF0055B3), Color(0xFF0066CC))
    'K', 'C' -> TrainLivery(Color.White, Color(0xFFF3F4F6), Color(0xFF111827), Color(0xFF1E293B))
    'D' -> TrainLivery(Color(0xFF147A3E), Color(0xFF229A52))
    'Z' -> TrainLivery(Color(0xFF1A3A7A), Color(0xFF2856A8))
    'N', 'V' -> TrainLivery(Color.White, Color(0xFFFFF2F0), Color(0xFFC2362B), Color(0xFFD9483B))
    'S' -> TrainLivery(Color(0xFF4F46E5))
    'Y' -> TrainLivery(Color(0xFF7C3AED))
    else -> TrainLivery(Color(0xFF64748B))
}
