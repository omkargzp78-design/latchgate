package com.omkar.latchgate

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BedtimeSheet(
    prefs: Preferences,
    targets: List<Target>,
    onSave: (BedtimeConfig) -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    var cfg by remember(prefs.extra) { mutableStateOf(prefs.bedtimeConfig()) }
    val activeNow = remember(cfg) { cfg.isActiveAt(LocalDateTime.now()) }
    val windDownNow = remember(cfg) { cfg.isWindDownAt(LocalDateTime.now()) }
    var q by remember { mutableStateOf("") }
    val search = remember(targets) { AppSearch(targets) }
    val matches = remember(search, q) { search.matches(q) }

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
                    Text("Bedtime Mode", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            activeNow -> "Active now · dimmed OLED rest mode"
                            windDownNow -> "Wind-down window active"
                            else -> "Overnight & timezone-safe weekday schedules"
                        },
                        color = if (activeNow) Amber else Muted, fontSize = 12.sp
                    )
                }
                TextButton(onClose) { Text("Done", color = accent) }
            }

            Panel(color = CardElevated) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable Bedtime Mode", Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Switch(cfg.enabled, { on -> val next = cfg.copy(enabled = on); cfg = next; onSave(next) })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Dim OLED interface during bedtime", Modifier.weight(1f), fontSize = 13.sp, color = SecondaryText)
                    Switch(cfg.dimInterface, { on -> val next = cfg.copy(dimInterface = on); cfg = next; onSave(next) })
                }
                Text("Wind-down reminder lead time", color = Muted, fontSize = 12.sp)
                val wdOpts = listOf(0, 15, 30, 45, 60)
                Choices(wdOpts.map { if (it == 0) "Off" else "${it}m" }, wdOpts.indexOf(cfg.windDownMinutes).coerceAtLeast(2), accent) { idx ->
                    val next = cfg.copy(windDownMinutes = wdOpts[idx]); cfg = next; onSave(next)
                }
            }

            Panel(color = CardElevated) {
                Text("Per-weekday schedule", fontWeight = FontWeight.Bold)
                Text("Emergency dialer, settings and Master Pause always stay accessible.", color = Muted, fontSize = 11.sp)
                cfg.days.forEach { d ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(dayNames[d.dayIndex], Modifier.weight(1f), fontSize = 13.sp, color = if (d.enabled) Primary else Muted)
                        OutlinedButton({
                            TimePickerDialog(ctx, { _, h, m ->
                                val updated = cfg.days.map { if (it.dayIndex == d.dayIndex) it.copy(startMinute = h * 60 + m) else it }
                                val next = cfg.copy(days = updated); cfg = next; onSave(next)
                            }, d.startMinute / 60, d.startMinute % 60, true).show()
                        }, border = HairlineStrong) { Text(formatMinuteClock(d.startMinute), style = Counter, fontSize = 11.sp, color = accent) }
                        Text("–", color = Muted)
                        OutlinedButton({
                            TimePickerDialog(ctx, { _, h, m ->
                                val updated = cfg.days.map { if (it.dayIndex == d.dayIndex) it.copy(endMinute = h * 60 + m) else it }
                                val next = cfg.copy(days = updated); cfg = next; onSave(next)
                            }, d.endMinute / 60, d.endMinute % 60, true).show()
                        }, border = HairlineStrong) { Text(formatMinuteClock(d.endMinute), style = Counter, fontSize = 11.sp, color = accent) }
                        Switch(d.enabled, { on ->
                            val updated = cfg.days.map { if (it.dayIndex == d.dayIndex) it.copy(enabled = on) else it }
                            val next = cfg.copy(days = updated); cfg = next; onSave(next)
                        })
                    }
                }
            }

            Panel(color = CardElevated) {
                Text("Optional restricted apps (${cfg.restrictedPackages.size})", fontWeight = FontWeight.Bold)
                Text("Selected apps show a calm typing gate during bedtime.", color = Muted, fontSize = 11.sp)
                OutlinedTextField(q, { q = it.take(60) }, label = { Text("Find apps") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                matches.sortedByDescending { it.pkg in cfg.restrictedPackages }.take(8).forEach { t ->
                    val on = t.pkg in cfg.restrictedPackages
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            val nextSet = if (on) cfg.restrictedPackages - t.pkg else cfg.restrictedPackages + t.pkg
                            val next = cfg.copy(restrictedPackages = nextSet); cfg = next; onSave(next)
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(on, null)
                        Text(t.label, Modifier.padding(start = 8.dp), fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
