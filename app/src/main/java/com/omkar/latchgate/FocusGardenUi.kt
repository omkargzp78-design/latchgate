package com.omkar.latchgate

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PlantIllustration(species: PlantSpecies, stage: PlantStage, modifier: Modifier = Modifier) {
    val color = Color(species.colorHex)
    val stem = Color(0xFF4ADE80).copy(alpha = 0.72f)
    Canvas(modifier.size(64.dp)) {
        val cx = size.width / 2f
        val ground = size.height * 0.84f
        // Minimal OLED pot / soil line
        drawLine(Color(0xFF2E2E38), Offset(size.width * 0.22f, ground), Offset(size.width * 0.78f, ground), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        when (stage) {
            PlantStage.SEED -> {
                drawOval(color.copy(alpha = 0.9f), Offset(cx - 6.dp.toPx(), ground - 10.dp.toPx()), Size(12.dp.toPx(), 9.dp.toPx()))
            }
            PlantStage.SPROUT -> {
                drawLine(stem, Offset(cx, ground), Offset(cx, ground - 18.dp.toPx()), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                drawOval(color, Offset(cx - 12.dp.toPx(), ground - 24.dp.toPx()), Size(12.dp.toPx(), 8.dp.toPx()))
                drawOval(color.copy(alpha = 0.85f), Offset(cx, ground - 24.dp.toPx()), Size(12.dp.toPx(), 8.dp.toPx()))
            }
            PlantStage.GROWING -> {
                drawLine(stem, Offset(cx, ground), Offset(cx, ground - 30.dp.toPx()), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                drawOval(color, Offset(cx - 17.dp.toPx(), ground - 26.dp.toPx()), Size(16.dp.toPx(), 10.dp.toPx()))
                drawOval(color, Offset(cx + 1.dp.toPx(), ground - 31.dp.toPx()), Size(16.dp.toPx(), 10.dp.toPx()))
                drawCircle(color.copy(alpha = 0.85f), 7.dp.toPx(), Offset(cx, ground - 35.dp.toPx()))
            }
            PlantStage.MATURE -> {
                drawLine(stem, Offset(cx, ground), Offset(cx, ground - 34.dp.toPx()), strokeWidth = 3.2.dp.toPx(), cap = StrokeCap.Round)
                val crown = Path().apply {
                    moveTo(cx, ground - 48.dp.toPx())
                    cubicTo(cx + 22.dp.toPx(), ground - 40.dp.toPx(), cx + 22.dp.toPx(), ground - 16.dp.toPx(), cx, ground - 22.dp.toPx())
                    cubicTo(cx - 22.dp.toPx(), ground - 16.dp.toPx(), cx - 22.dp.toPx(), ground - 40.dp.toPx(), cx, ground - 48.dp.toPx())
                    close()
                }
                drawPath(crown, color.copy(alpha = 0.28f))
                drawPath(crown, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(color, 5.dp.toPx(), Offset(cx, ground - 35.dp.toPx()))
                drawCircle(color.copy(alpha = 0.7f), 3.dp.toPx(), Offset(cx - 10.dp.toPx(), ground - 29.dp.toPx()))
                drawCircle(color.copy(alpha = 0.7f), 3.dp.toPx(), Offset(cx + 10.dp.toPx(), ground - 29.dp.toPx()))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusGardenSheet(
    focusSessions: List<FocusSession>,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    val summary = remember(focusSessions) {
        buildFocusGarden(
            focusSessions.map { GardenSessionInput(it.id, it.label, it.dateKey, it.completedMinutes, it.completed) }
        )
    }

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
                Column(Modifier.weight(1f)) {
                    Text("Focus Garden", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Plants grow from real focus sessions and never die.", color = Muted, fontSize = 12.sp)
                }
                TextButton(onClose) { Text("Done", color = accent) }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Panel(Modifier.weight(1f), color = CardElevated) {
                    Text("Plants", color = Muted, fontSize = 11.sp)
                    Text("${summary.plants.size}", style = Counter, fontSize = 24.sp, color = accent)
                }
                Panel(Modifier.weight(1f), color = CardElevated) {
                    Text("Mature", color = Muted, fontSize = 11.sp)
                    Text("${summary.matureCount}", style = Counter, fontSize = 24.sp, color = Primary)
                }
                Panel(Modifier.weight(1f), color = CardElevated) {
                    Text("Species", color = Muted, fontSize = 11.sp)
                    Text("${summary.unlockedSpecies.size}/${PlantSpecies.entries.size}", style = Counter, fontSize = 24.sp, color = Primary)
                }
            }

            if (summary.plants.isEmpty()) {
                Panel(color = CardElevated) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlantIllustration(PlantSpecies.MOSS, PlantStage.SEED)
                            Text("Your garden is quiet and ready.", fontWeight = FontWeight.SemiBold)
                            Text("Finish any focus session (10m+) to sprout your first plant. Missed days never harm your grove.", color = SecondaryText, fontSize = 12.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            } else {
                Text("HISTORICAL GROVE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                summary.plants.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { plant ->
                            Column(
                                Modifier.weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CardElevated)
                                    .border(Hairline, RoundedCornerShape(14.dp))
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                PlantIllustration(plant.species, plant.stage)
                                Text(plant.species.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text("${plant.minutes}m · ${plant.stage.label}", color = Muted, fontSize = 10.sp)
                                Text(plant.dateKey.takeLast(5), style = Counter, color = SecondaryText, fontSize = 9.sp)
                            }
                        }
                        repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }

            Panel(color = CardElevated) {
                Text("Species guide", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    "• Dew Moss: <15m · Silver Fern: 15–24m · Calm Bamboo: 25–49m\n" +
                        "• Quiet Bonsai: 50–89m · Deep Redwood: 90m+ · Dawn Lotus: 20+ sessions",
                    color = SecondaryText, fontSize = 12.sp, lineHeight = 18.sp
                )
            }
        }
    }
}
