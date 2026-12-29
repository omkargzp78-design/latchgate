package com.omkar.latchgate

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Mint = Color(0xFF22C55E)
val Sky = Color(0xFF38BDF8)
val Violet = Color(0xFFA855F7)
val Amber = Color(0xFFF59E0B)
val Coral = Color(0xFFEF4444)
val Teal = Color(0xFF14B8A6)
val Rose = Color(0xFFF43F5E)
val Lime = Color(0xFF84CC16)

val Muted = Color(0xFF9999A4)
val SecondaryText = Color(0xFFC4C4CE)
val Primary = Color(0xFFF5F5F7)
val Untyped = Color(0xFF878791)
val CardBlack = Color(0xFF0A0A0D)
val CardElevated = Color(0xFF111116)
val CellEmpty = Color(0xFF16161C)
val Hairline = BorderStroke(1.dp, Color(0xFF1C1C21))
val HairlineStrong = BorderStroke(1.dp, Color(0xFF292932))
val Counter = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum", fontSize = 14.sp)
val motion = spring<Float>(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)

val accentsUI = listOf(Mint, Color(0xFF38BDF8), Color(0xFFA855F7), Amber, Color(0xFFE4E4E7))
val accentHexes = listOf(0xFF22C55E.toInt(), 0xFF38BDF8.toInt(), 0xFFA855F7.toInt(), 0xFFF59E0B.toInt(), 0xFFE4E4E7.toInt())
val accentLabels = listOf("Emerald", "Ocean", "Purple", "Amber", "Mono", "Custom")

data class HabitColorOption(val name: String, val color: Color, val argb: Int)

val habitColorOptions = listOf(
    HabitColorOption("Mint", Mint, 0xFF22C55E.toInt()),
    HabitColorOption("Sky", Sky, 0xFF38BDF8.toInt()),
    HabitColorOption("Violet", Violet, 0xFFA855F7.toInt()),
    HabitColorOption("Amber", Amber, 0xFFF59E0B.toInt()),
    HabitColorOption("Coral", Coral, 0xFFEF4444.toInt()),
    HabitColorOption("Teal", Teal, 0xFF14B8A6.toInt()),
    HabitColorOption("Rose", Rose, 0xFFF43F5E.toInt()),
    HabitColorOption("Lime", Lime, 0xFF84CC16.toInt())
)

fun habitColor(index: Int): Color = habitColorOptions.getOrElse(index) { habitColorOptions.first() }.color
fun habitColorArgb(index: Int): Int = habitColorOptions.getOrElse(index) { habitColorOptions.first() }.argb
fun accentArgbFor(prefs: Preferences?): Int {
    val idx = prefs?.number("accent")?.toInt() ?: 0
    if (idx == 5) {
        parseCustomAccentArgb(prefs?.option("customAccentHex").orEmpty())?.let { return it }
    }
    return accentHexes.getOrElse(idx) { accentHexes.first() }
}
fun accentFor(prefs: Preferences?): Color = Color(accentArgbFor(prefs))

val LocalAccent = compositionLocalOf { Mint }
val LocalReducedMotion = compositionLocalOf { false }
val LocalCompact = compositionLocalOf { false }
val LocalAnimIntensity = compositionLocalOf { 0 } // 0=Standard, 1=Subtle, 2=Off
val LocalDotMatrix = compositionLocalOf { false }

@Composable
fun displayHeadingStyle(sizeSp: Float = 24f): TextStyle {
    val dot = LocalDotMatrix.current
    return if (dot) {
        TextStyle(fontFamily = FontFamily.Monospace, fontSize = (sizeSp - 2f).sp, letterSpacing = 1.6.sp)
    } else {
        TextStyle(fontSize = sizeSp.sp, letterSpacing = (-0.3).sp)
    }
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    border: BorderStroke = Hairline,
    color: Color = CardBlack,
    content: @Composable ColumnScope.() -> Unit
) {
    val compact = LocalCompact.current
    Surface(
        modifier.fillMaxWidth().padding(vertical = if (compact) 4.dp else 6.dp),
        shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
        border = border,
        color = color
    ) {
        Column(Modifier.padding(if (compact) 12.dp else 15.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 10.dp), content = content)
    }
}

@Composable
fun Badge(text: String, color: Color = LocalAccent.current, click: (() -> Unit)? = null) {
    Text(
        text,
        Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.12f))
            .then(if (click != null) Modifier.clickable { click() } else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        color = color,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
}

@Composable
fun Choices(labels: List<String>, selected: Int, accent: Color = LocalAccent.current, choose: (Int) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        labels.forEachIndexed { i, label ->
            Badge(label, if (i == selected) accent else SecondaryText) { choose(i) }
        }
    }
}

@Composable
fun HabitIconBadge(
    icon: ImageVector,
    color: Color,
    completed: Boolean = false,
    size: Dp = 40.dp,
    showCheckWhenCompleted: Boolean = true
) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(if (completed) color.copy(alpha = 0.18f) else color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = if (completed) 0.55f else 0.25f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (completed && showCheckWhenCompleted) Glyphs.Check else icon,
            null,
            Modifier.size(size * 0.52f),
            tint = color
        )
    }
}
