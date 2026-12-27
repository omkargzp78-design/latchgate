package com.omkar.latchgate

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// Minimal rounded-stroke vector icons bundled directly — zero icon-library dependency bloat.
object Glyphs {
    private fun icon(name: String, path: String) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                stroke = SolidColor(Color.White), strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
            )
        }.build()

    // Navigation & core UI
    val CalendarMonth = icon("Calendar", "M5 5H19Q21 5 21 7V19Q21 21 19 21H5Q3 21 3 19V7Q3 5 5 5ZM7 3V7M17 3V7M3 10H21M8 14H8.1M12 14H12.1M16 14H16.1M8 17H8.1M12 17H12.1")
    val Checklist = icon("Checklist", "M2 6L4 8L8 3M11 6H22M2 13L4 15L8 10M11 13H22M3 20H7M11 20H22")
    val Shield = icon("Shield", "M12 2L21 5V11Q21 18 12 22Q3 18 3 11V5Z")
    val BarChart = icon("Insights", "M3 20V12H7V20ZM10 20V7H14V20ZM17 20V3H21V20Z")
    val TaskAlt = icon("Goal", "M21 11A9 9 0 1 1 15 3.5M8 11L12 15L22 4")
    val Keyboard = icon("Keyboard", "M2 5H22V19H2ZM6 9H6.1M10 9H10.1M14 9H14.1M18 9H18.1M6 12H6.1M10 12H10.1M14 12H14.1M18 12H18.1M8 15H16")
    val Lock = icon("Lock", "M5 10H19V21H5ZM8 10V7A4 4 0 0 1 16 7V10M12 14V17")

    // Action glyphs
    val Check = icon("Check", "M5 12.5L9.5 17L19 7")
    val ArrowUp = icon("MoveUp", "M12 19V5M6 11L12 5L18 11")
    val ArrowDown = icon("MoveDown", "M12 5V19M6 13L12 19L18 13")
    val Drag = icon("Drag", "M5 8H19M5 12H19M5 16H19")
    val Pause = icon("Pause", "M9 6V18M15 6V18")
    val Play = icon("Play", "M7 5L19 12L7 19Z")
    val Skip = icon("Skip", "M5 6L14 12L5 18ZM18 6V18")
    val Expand = icon("Expand", "M15 3H21V9M9 21H3V15M21 3L14 10M3 21L10 14")

    // Habit customization icons
    val Book = icon("Book", "M4 5A2 2 0 0 1 6 3H12V20H6A2 2 0 0 0 4 21ZM20 5A2 2 0 0 0 18 3H12V20H18A2 2 0 0 1 20 21Z")
    val Timer = icon("Timer", "M9 2H15M12 6V12L15 15M12 21A8 8 0 1 1 12 5A8 8 0 0 1 12 21Z")
    val Dumbbell = icon("Dumbbell", "M3 10V14M6 7V17M18 7V17M21 10V14M6 12H18")
    val Run = icon("Run", "M14 5A1.5 1.5 0 1 1 14 2A1.5 1.5 0 0 1 14 5ZM7 11L11 8L15 11L19 9M11 8L9 14L5 19M9 14L14 16L13 21")
    val Droplet = icon("Droplet", "M12 3C12 3 5 10.5 5 15A7 7 0 0 0 19 15C19 10.5 12 3 12 3Z")
    val Moon = icon("Moon", "M19 14.5A7.5 7.5 0 1 1 9.5 5A6 6 0 0 0 19 14.5Z")
    val Sun = icon("Sun", "M12 16A4 4 0 1 0 12 8A4 4 0 0 0 12 16ZM12 2V4.5M12 19.5V22M4.9 4.9L6.7 6.7M17.3 17.3L19.1 19.1M2 12H4.5M19.5 12H22M4.9 19.1L6.7 17.3M17.3 6.7L19.1 4.9")
    val Code = icon("Code", "M8 7L3 12L8 17M16 7L21 12L16 17M13.5 5L10.5 19")
    val Heart = icon("Heart", "M12 20C12 20 4 14.8 4 9A4.5 4.5 0 0 1 12 6.2A4.5 4.5 0 0 1 20 9C20 14.8 12 20 12 20Z")
    val Pen = icon("Pen", "M4 20H8L19 9L15 5L4 16ZM13 7L17 11")
    val Music = icon("Music", "M9 18A2.5 2.5 0 1 1 9 13A2.5 2.5 0 0 1 9 18ZM19 16A2.5 2.5 0 1 1 19 11A2.5 2.5 0 0 1 19 16ZM11.5 15.5V6L21.5 4V13.5")
    val Flame = icon("Flame", "M12 2C12 2 18.5 8 18.5 13.5A6.5 6.5 0 0 1 5.5 13.5C5.5 10.5 7 8.5 8.5 7.5C8.5 10 10 11 10 11C10 7.5 12 2 12 2Z")
    val Bolt = icon("Bolt", "M13 2L4 14H11L10 22L20 10H13Z")
}

data class HabitIconOption(val key: String, val label: String, val icon: ImageVector)

val habitIconOptions = listOf(
    HabitIconOption("check", "Goal", Glyphs.TaskAlt),
    HabitIconOption("book", "Read", Glyphs.Book),
    HabitIconOption("timer", "Focus", Glyphs.Timer),
    HabitIconOption("flame", "Streak", Glyphs.Flame),
    HabitIconOption("dumbbell", "Lift", Glyphs.Dumbbell),
    HabitIconOption("run", "Move", Glyphs.Run),
    HabitIconOption("droplet", "Water", Glyphs.Droplet),
    HabitIconOption("heart", "Health", Glyphs.Heart),
    HabitIconOption("sun", "Morning", Glyphs.Sun),
    HabitIconOption("moon", "Sleep", Glyphs.Moon),
    HabitIconOption("code", "Code", Glyphs.Code),
    HabitIconOption("pen", "Write", Glyphs.Pen),
    HabitIconOption("music", "Music", Glyphs.Music),
    HabitIconOption("bolt", "Energy", Glyphs.Bolt)
)

fun habitIcon(key: String): ImageVector =
    habitIconOptions.find { it.key == key }?.icon ?: Glyphs.TaskAlt
