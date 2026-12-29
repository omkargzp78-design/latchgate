package com.omkar.latchgate

import android.app.TimePickerDialog
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.launch
import org.json.JSONObject

val intentions = listOf("Reply to someone", "Study or research", "Check something specific", "Entertainment", "Just opening out of habit")

fun Preferences.routines(): List<Routine> {
    val json = runCatching { JSONObject(extra) }.getOrDefault(JSONObject())
    return templates.map { base ->
        val data = json.optJSONObject("routine/" + base.name) ?: return@map base
        val parsedTier = runCatching { Tier.valueOf(data.optString("tier", base.tier.name)) }.getOrDefault(base.tier)
        base.copy(
            start = data.optInt("start", base.start).coerceIn(0, 1439),
            end = data.optInt("end", base.end).coerceIn(0, 1439),
            days = data.optInt("days", base.days),
            tier = parsedTier,
            enabled = data.optBoolean("enabled", base.enabled),
            packages = data.optString("apps", "").split(",").filter(String::isNotEmpty).toSet()
        )
    }
}

fun Preferences.saveRoutine(r: Routine) = set(
    "routine/" + r.name,
    JSONObject()
        .put("start", r.start).put("end", r.end).put("days", r.days).put("tier", r.tier.name)
        .put("enabled", r.enabled).put("apps", r.packages.joinToString(","))
)

fun clockText(n: Int) = "%02d:%02d".format(n / 60, n % 60)

@Composable
private fun ToggleLine(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(on, change)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Controls(repo: Repository, p: Preferences, targets: List<Target>, onOpenSettings: () -> Unit = {}) {
    val context = LocalContext.current
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()
    var page by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Routine?>(null) }
    val routines = remember(p.extra) { p.routines() }
    fun save(r: Routine) {
        scope.launch {
            repo.update { it.saveRoutine(r) }
            repo.syncWidgets()
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ page = 1 }, Modifier.weight(1f), border = HairlineStrong) { Text("Schedules", color = accent) }
        OutlinedButton(onOpenSettings, Modifier.weight(1f), border = HairlineStrong) { Text("Settings", color = accent) }
    }
    if (page == 0) return
    ModalBottomSheet(
        onDismissRequest = { page = 0; editing = null },
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val draft = editing
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(draft?.name ?: if (page == 1) "Schedules" else "Settings", Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                TextButton({ if (draft != null) editing = null else page = 0 }) { Text(if (draft != null) "Cancel" else "Done", color = accent) }
            }
            if (draft != null) {
                fun pick(start: Boolean) {
                    val n = if (start) draft.start else draft.end
                    TimePickerDialog(context, { _, h, m ->
                        editing = if (start) draft.copy(start = h * 60 + m) else draft.copy(end = h * 60 + m)
                    }, n / 60, n % 60, true).show()
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton({ pick(true) }, border = HairlineStrong) { Text("From " + clockText(draft.start)) }
                    OutlinedButton({ pick(false) }, border = HairlineStrong) { Text("To " + clockText(draft.end)) }
                }
                if (draft.start >= draft.end) Text(if (draft.start == draft.end) "Choose different start and end times." else "Ends the following day", color = Amber)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    dayInitials.forEachIndexed { i, d ->
                        val bit = 1 shl i
                        Badge(d, if (draft.days and bit != 0) accent else Muted) { editing = draft.copy(days = draft.days xor bit) }
                    }
                }
                Choices(tiers, draft.tier.ordinal, accent) { editing = draft.copy(tier = Tier.entries[it]) }
                var query by remember { mutableStateOf("") }
                val search = remember(targets) { AppSearch(targets) }
                val matches = remember(search, query) { search.matches(query) }
                OutlinedTextField(query, { query = it.take(100) }, label = { Text("Find apps") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                    { save(draft.copy(enabled = true)); editing = null },
                    Modifier.fillMaxWidth(),
                    enabled = draft.packages.isNotEmpty() && draft.days != 0 && draft.start != draft.end
                ) {
                    Text("Save and enable · ${draft.packages.size} selected")
                }
                var limit by remember(query) { mutableIntStateOf(8) }
                matches.sortedByDescending { it.pkg in draft.packages }.take(limit).forEach { t ->
                    val selected = t.pkg in draft.packages
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            editing = draft.copy(packages = if (selected) draft.packages - t.pkg else draft.packages + t.pkg)
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(selected, null)
                        Spacer(Modifier.width(12.dp))
                        Text(t.label, Modifier.padding(vertical = 10.dp))
                    }
                }
                if (matches.size > limit) TextButton({ limit += 12 }) { Text("More apps", color = accent) }
            } else if (page == 1) {
                Text("The first matching schedule takes priority. Existing passes keep their remaining time. Requires app monitoring.", color = SecondaryText)
                routines.forEach { r ->
                    Panel {
                        ToggleLine(r.name, r.enabled) { if (r.packages.isEmpty()) editing = r else save(r.copy(enabled = it)) }
                        Text("${clockText(r.start)} – ${clockText(r.end)}  ·  ${tiers[r.tier.ordinal]}", style = Counter)
                        Text(formatDays(r.days), color = Muted)
                        Badge(if (r.packages.isEmpty()) "Choose apps" else "Edit · ${r.packages.size} apps", accent) { editing = r }
                    }
                }
            }
        }
    }
}
