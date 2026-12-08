package com.railtrace.mailimporter.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DaylightColors = lightColorScheme(
    primary = Daylight.Link,
    onPrimary = Color.White,
    primaryContainer = Daylight.Tint,
    onPrimaryContainer = Daylight.BlueInk,
    secondary = Daylight.SuccessInk,
    secondaryContainer = Daylight.SuccessTint,
    onSecondaryContainer = Daylight.SuccessInk,
    background = Color(0xFFF4F9FF),
    onBackground = Daylight.Ink,
    surface = Color.White,
    onSurface = Daylight.Ink,
    surfaceVariant = Daylight.Tint,
    onSurfaceVariant = Daylight.Muted,
    outline = Daylight.Tertiary,
    outlineVariant = Daylight.Line,
    error = Daylight.DangerInk,
    errorContainer = Daylight.DangerTint,
    onErrorContainer = Daylight.DangerInk,
)

private val DaylightShapes = Shapes(
    extraSmall = Daylight.Field,
    small = Daylight.Field,
    medium = Daylight.Tile,
    large = Daylight.Panel,
    extraLarge = Daylight.Panel,
)

@Composable
fun RailTraceMailImporterTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DaylightColors, shapes = DaylightShapes, content = content)
}
