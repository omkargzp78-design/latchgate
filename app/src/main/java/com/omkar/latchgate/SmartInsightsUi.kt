package com.omkar.latchgate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SmartInsightsCard(
    result: SmartInsightsResult,
    labelFor: (String) -> String
) {
    val accent = LocalAccent.current
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Smart Insights", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Badge("On-device", accent)
        }
        if (!result.hasEnoughData) {
            Text(
                "Not enough local data yet for trend comparisons or peak-hour insights. Complete a few habits, focus blocks, or enable Usage access.",
                color = Muted, fontSize = 12.sp, lineHeight = 18.sp
            )
            return@Panel
        }
        if (result.peakHours.isNotEmpty()) {
            val hrs = result.peakHours.joinToString(", ") { h ->
                "${if (h % 12 == 0) 12 else h % 12}${if (h < 12) "A" else "P"}"
            }
            InsightLine("Peak distraction hours", hrs, Coral)
        }
        result.screenTrendPercent?.let { pct ->
            InsightLine(
                "Today vs 7-day average",
                if (pct > 0) "+$pct%" else "$pct%",
                if (pct > 15) Amber else accent
            )
        }
        if (result.reopenedApps.isNotEmpty()) {
            Text("Frequently reopened today", color = Muted, fontSize = 11.sp)
            result.reopenedApps.forEach { (pkg, opens) ->
                Row(Modifier.fillMaxWidth()) {
                    Text(labelFor(pkg), Modifier.weight(1f), fontSize = 13.sp, maxLines = 1)
                    Text("$opens opens", style = Counter, color = Amber, fontSize = 12.sp)
                }
            }
        }
        if (result.suggestions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("SUGGESTIONS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                result.suggestions.take(3).forEach { s ->
                    Panel(color = CardElevated) {
                        Text(s.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (s.category == "POSITIVE") accent else Primary)
                        Text(s.detail, fontSize = 12.sp, color = SecondaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightLine(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), color = SecondaryText, fontSize = 13.sp)
        Text(value, style = Counter, color = color, fontSize = 13.sp)
    }
}
