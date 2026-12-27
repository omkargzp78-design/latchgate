package com.omkar.latchgate

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// Only package the seven strokes used in the navigation and intro.
object Glyphs {
    private fun icon(name: String, path: String) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                stroke = SolidColor(Color.White), strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
            )
        }.build()

    val CalendarMonth = icon("Calendar", "M5 5H19Q21 5 21 7V19Q21 21 19 21H5Q3 21 3 19V7Q3 5 5 5ZM7 3V7M17 3V7M3 10H21M8 14H8.1M12 14H12.1M16 14H16.1M8 17H8.1M12 17H12.1")
    val Checklist = icon("Checklist", "M2 6L4 8L8 3M11 6H22M2 13L4 15L8 10M11 13H22M3 20H7M11 20H22")
    val Shield = icon("Shield", "M12 2L21 5V11Q21 18 12 22Q3 18 3 11V5Z")
    val BarChart = icon("Insights", "M3 20V12H7V20ZM10 20V7H14V20ZM17 20V3H21V20Z")
    val TaskAlt = icon("Goal", "M21 11A9 9 0 1 1 15 3.5M8 11L12 15L22 4")
    val Keyboard = icon("Keyboard", "M2 5H22V19H2ZM6 9H6.1M10 9H10.1M14 9H14.1M18 9H18.1M6 12H6.1M10 12H10.1M14 12H14.1M18 12H18.1M8 15H16")
    val Lock = icon("Lock", "M5 10H19V21H5ZM8 10V7A4 4 0 0 1 16 7V10M12 14V17")
}
