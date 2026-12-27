package com.omkar.latchgate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PassWallet(ledger: List<Entry>, habits: List<Habit>, rules: List<Rule>, now: Long, close: () -> Unit) {
    val context = LocalContext.current
    val accent = LocalAccent.current
    val bank = remember(ledger) {
        ledger.groupBy { it.durationMinutes }.mapValues { (_, rows) -> rows.sumOf { it.deltaPasses } }
            .filterValues { it > 0 }.toSortedMap()
    }
    val titles = remember(habits) { habits.associate { it.id to it.title } }
    val format = remember { DateTimeFormatter.ofPattern("MMM d · HH:mm").withZone(ZoneId.systemDefault()) }
    val sessions = remember(rules, now) { rules.map { it.appName to it.remaining(context) }.filter { it.second > 0 } }
    ModalBottomSheet(
        onDismissRequest = close,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        LazyColumn(
            Modifier.fillMaxWidth().navigationBarsPadding(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pass wallet", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    TextButton(close) { Text("Done", color = accent) }
                }
                Text("${bank.entries.sumOf { it.key * it.value }} min available", color = accent, fontSize = 22.sp)
            }
            if (bank.isEmpty()) item { Text("Finish a habit or focus session to earn a pass.", color = SecondaryText) }
            else item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    bank.forEach { (duration, count) -> Badge("$count × ${duration}m", accent) }
                }
                Text("Your shortest pass is used first at a habit gate.", color = Muted, fontSize = 13.sp)
            }
            if (sessions.isNotEmpty()) item {
                Panel {
                    Text("Active sessions", fontWeight = FontWeight.Bold)
                    sessions.forEach { (name, left) ->
                        val seconds = (left + 999) / 1000
                        Row {
                            Text(name, Modifier.weight(1f))
                            Text("%02d:%02d".format(seconds / 60, seconds % 60), color = Amber, style = Counter)
                        }
                    }
                }
            }
            if (ledger.isNotEmpty()) item { Text("HISTORY", color = Muted, fontSize = 13.sp) }
            items(ledger, key = { it.id }) { entry ->
                val id = entry.reason.split('/').getOrNull(1)?.toLongOrNull()
                val label = when (entry.reason.substringBefore('/')) {
                    "focus" -> "Quick focus"
                    "pomodoro" -> "Deep Focus cycle"
                    "group" -> "Daily group"
                    "habit" -> titles[id] ?: "Completed habit"
                    else -> "Pass spent"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(label)
                        Text(format.format(Instant.ofEpochMilli(entry.timestamp)), fontSize = 12.sp, color = Muted)
                    }
                    val earned = entry.deltaPasses > 0
                    Badge((if (earned) "+" else "−") + "${entry.durationMinutes}m", if (earned) accent else Amber)
                }
                HorizontalDivider(Modifier.padding(top = 12.dp), color = Muted.copy(0.2f))
            }
        }
    }
}
