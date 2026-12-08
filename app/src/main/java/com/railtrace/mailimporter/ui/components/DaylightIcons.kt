package com.railtrace.mailimporter.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.railtrace.mailimporter.ui.theme.Daylight

internal enum class DaylightIcon {
    MAIL, TICKET, EXPORT, SHIELD, CALENDAR, FOLDER, PLUS, BACK, EYE, EYE_OFF, CHECK, WARNING,
}

internal fun Modifier.describe(label: String): Modifier = semantics { contentDescription = label }

@Composable
internal fun DaylightGlyph(
    icon: DaylightIcon,
    color: Color,
    modifier: Modifier = Modifier.size(18.dp),
) {
    Canvas(modifier) {
        val unit = size.minDimension / 24f
        val stroke = Stroke(1.75f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun point(x: Int, y: Int) = Offset(x * unit, y * unit)
        fun line(vararg coordinates: Int, closed: Boolean = false) {
            val path = Path().apply {
                moveTo(coordinates[0] * unit, coordinates[1] * unit)
                for (index in 2 until coordinates.size step 2) {
                    lineTo(coordinates[index] * unit, coordinates[index + 1] * unit)
                }
                if (closed) close()
            }
            drawPath(path, color, style = stroke)
        }
        fun frame(left: Int, top: Int, width: Int, height: Int) {
            drawRoundRect(color, point(left, top), Size(width * unit, height * unit), CornerRadius(2 * unit), style = stroke)
        }
        when (icon) {
            DaylightIcon.MAIL -> {
                frame(3, 5, 18, 14)
                line(4, 7, 12, 13, 20, 7)
            }
            DaylightIcon.TICKET -> {
                line(4, 6, 20, 6, 20, 9, 17, 12, 20, 15, 20, 18, 4, 18, 4, 15, 7, 12, 4, 9, closed = true)
                line(12, 9, 12, 10)
                line(12, 14, 12, 15)
            }
            DaylightIcon.EXPORT -> {
                line(12, 15, 12, 3)
                line(8, 7, 12, 3, 16, 7)
                line(4, 13, 4, 20, 20, 20, 20, 13)
            }
            DaylightIcon.SHIELD -> {
                line(12, 3, 20, 6, 19, 14, 16, 18, 12, 21, 8, 18, 5, 14, 4, 6, closed = true)
                line(8, 12, 11, 15, 16, 10)
            }
            DaylightIcon.CALENDAR -> {
                frame(3, 5, 18, 15)
                line(3, 10, 21, 10)
                line(8, 3, 8, 7)
                line(16, 3, 16, 7)
                drawCircle(color, 1.3f * unit, point(12, 15))
            }
            DaylightIcon.FOLDER -> line(3, 5, 9, 5, 12, 8, 21, 8, 21, 19, 3, 19, closed = true)
            DaylightIcon.PLUS -> {
                line(5, 12, 19, 12)
                line(12, 5, 12, 19)
            }
            DaylightIcon.BACK -> line(15, 5, 8, 12, 15, 19)
            DaylightIcon.EYE, DaylightIcon.EYE_OFF -> {
                val eye = Path().apply {
                    moveTo(2 * unit, 12 * unit)
                    quadraticTo(12 * unit, 0f, 22 * unit, 12 * unit)
                    quadraticTo(12 * unit, 24 * unit, 2 * unit, 12 * unit)
                    close()
                }
                drawPath(eye, color, style = stroke)
                drawCircle(color, 2.5f * unit, point(12, 12), style = stroke)
                if (icon == DaylightIcon.EYE_OFF) line(4, 4, 20, 20)
            }
            DaylightIcon.CHECK -> line(5, 12, 10, 17, 19, 7)
            DaylightIcon.WARNING -> {
                line(12, 3, 22, 20, 2, 20, closed = true)
                line(12, 9, 12, 13)
                drawCircle(color, unit, point(12, 16))
            }
        }
    }
}

@Composable
internal fun MicrosoftMark(size: Int = 38) {
    Box(Modifier.size(size.dp).background(Color(0xFF0078D4), RoundedCornerShape(12.dp))) {
        Canvas(Modifier.matchParentSize()) {
            val tile = this.size.width * .19f
            val gap = this.size.width * .045f
            val start = (this.size.width - tile * 2 - gap) / 2
            for (row in 0..1) for (column in 0..1) {
                drawRect(
                    Daylight.Highlight,
                    Offset(start + column * (tile + gap), start + row * (tile + gap)),
                    Size(tile, tile),
                )
            }
        }
    }
}
