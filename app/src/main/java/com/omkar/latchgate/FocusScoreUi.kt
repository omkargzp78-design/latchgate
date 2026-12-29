package com.omkar.latchgate

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun DailyFocusScoreCard(
    scoreResult: FocusScoreResult?,
    onClick: () -> Unit
) {
    val accent = LocalAccent.current
    val reduced = LocalReducedMotion.current
    val target = ((scoreResult?.score ?: 0) / 100f).coerceIn(0f, 1f)
    val arc by animateFloatAsState(target, if (reduced) snap() else motion, label = "scoreArc")

    Panel {
        Row(
            Modifier.fillMaxWidth().clickable { onClick() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(56.dp)) {
                    val stroke = 5.5.dp.toPx()
                    val inset = stroke
                    val rect = Size(size.width - inset * 2, size.height - inset * 2)
                    drawArc(accent.copy(alpha = 0.14f), -90f, 360f, false, Offset(inset, inset), rect, style = Stroke(stroke))
                    if (scoreResult != null) {
                        drawArc(accent, -90f, 360f * arc, false, Offset(inset, inset), rect, style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                }
                Text(
                    scoreResult?.score?.toString() ?: "—",
                    style = Counter,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (scoreResult != null) Primary else Muted
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Daily Focus Score", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    scoreResult?.explanation ?: "Complete a habit or focus session to generate today’s score.",
                    color = SecondaryText, fontSize = 12.sp, maxLines = 2
                )
            }
            Text("›", color = Muted, fontSize = 20.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusScoreSheet(
    scoreResult: FocusScoreResult?,
    history7d: List<DailyScoreEntry>,
    dailyGoalMin: Int,
    scoringEnabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onChangeDailyGoal: (Int) -> Unit,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    val reduced = LocalReducedMotion.current
    val target = ((scoreResult?.score ?: 0) / 100f).coerceIn(0f, 1f)
    val arc by animateFloatAsState(target, if (reduced) snap() else motion, label = "sheetScoreArc")

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily Focus Score", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Done", color = accent) }
            }

            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(164.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(158.dp)) {
                        val stroke = 11.dp.toPx()
                        val inset = stroke * 1.1f
                        val rect = Size(size.width - inset * 2, size.height - inset * 2)
                        drawArc(accent.copy(alpha = 0.14f), -90f, 360f, false, Offset(inset, inset), rect, style = Stroke(stroke))
                        if (scoreResult != null) {
                            drawArc(accent, -90f, 360f * arc, false, Offset(inset, inset), rect, style = Stroke(stroke, cap = StrokeCap.Round))
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(scoreResult?.score?.toString() ?: "—", style = Counter, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                        Text("out of 100", color = Muted, fontSize = 11.sp)
                    }
                }
            }

            Text(
                scoreResult?.explanation ?: "No data recorded yet today. Scoring is calculated transparently on-device and skips unavailable categories.",
                color = SecondaryText, fontSize = 13.sp
            )

            if (scoreResult != null) {
                Panel(color = CardElevated) {
                    Text("Score breakdown", fontWeight = FontWeight.Bold)
                    scoreResult.parts.forEach { part ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth()) {
                                Text("${part.label} (${part.effectiveWeight}%)", Modifier.weight(1f), fontSize = 13.sp, color = SecondaryText)
                                Text("${part.rawPercent}%", style = Counter, fontSize = 13.sp, color = accent)
                            }
                            LinearProgressIndicator(
                                progress = { (part.rawPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                                color = accent, trackColor = CellEmpty
                            )
                        }
                    }
                    Text("Base weights: Habits 30% · Focus 30% · Screen limits 25% · Intentional opens 15%. Missing sources reweight proportionally.", color = Muted, fontSize = 11.sp)
                }
            }

            Panel(color = CardElevated) {
                Text("Last 7 days", fontWeight = FontWeight.Bold)
                Row(
                    Modifier.fillMaxWidth().height(92.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    history7d.forEach { entry ->
                        val sc = entry.score
                        val h = if (sc == null || sc == 0) 6 else (8 + (sc * 62) / 100)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(sc?.toString() ?: "—", color = Muted, fontSize = 9.sp, style = Counter)
                            Spacer(
                                Modifier.width(22.dp).height(h.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (sc == null) CellEmpty else accent.copy(alpha = 0.45f + 0.55f * (sc / 100f)))
                            )
                            Text(entry.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), color = Muted, fontSize = 10.sp)
                        }
                    }
                }
            }

            Panel(color = CardElevated) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Daily focus goal", Modifier.weight(1f), fontSize = 14.sp)
                    OutlinedButton({ onChangeDailyGoal((dailyGoalMin - 15).coerceAtLeast(15)) }, border = HairlineStrong) { Text("−") }
                    Text("  ${dailyGoalMin}m  ", style = Counter)
                    OutlinedButton({ onChangeDailyGoal((dailyGoalMin + 15).coerceAtMost(360)) }, border = HairlineStrong) { Text("+") }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Daily Focus Score", Modifier.weight(1f), fontSize = 14.sp)
                    Switch(scoringEnabled, onToggleEnabled)
                }
            }
        }
    }
}
