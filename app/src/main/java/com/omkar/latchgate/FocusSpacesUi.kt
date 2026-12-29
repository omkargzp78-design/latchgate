package com.omkar.latchgate

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusSpacesSheet(
    repo: Repository,
    spaces: List<FocusSpace>,
    targets: List<Target>,
    manualOverrideId: Long,
    onSetOverride: (Long) -> Unit,
    onStartSpaceFocus: (FocusSpace) -> Unit,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<FocusSpace?>(null) }

    val nowDt = LocalDateTime.now()
    val active = remember(spaces, manualOverrideId, nowDt.minute) {
        resolveActiveSpace(spaces.map { it.toScheduleInput() }, manualOverrideId, nowDt)
    }

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Focus Spaces", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            manualOverrideId > 0L && active != null -> "Manual override: ${active.name}"
                            active != null -> "Active by schedule: ${active.name}"
                            else -> "Separate rules for School, Study, Sleep & Personal"
                        },
                        color = if (active != null) habitColor(active.colorIndex) else Muted,
                        fontSize = 12.sp
                    )
                }
                TextButton(onClose) { Text("Done", color = accent) }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ creating = true }, Modifier.weight(1f), border = HairlineStrong) {
                    Text("＋ New space", color = accent)
                }
                if (manualOverrideId > 0L) {
                    OutlinedButton({ onSetOverride(0L) }, border = HairlineStrong) {
                        Text("Use schedule", color = Amber, fontSize = 12.sp)
                    }
                }
            }

            if (spaces.isEmpty()) {
                Panel(color = CardElevated) {
                    Text("Starter Focus Spaces", fontWeight = FontWeight.Bold)
                    Text(
                        "Create ready-made Study (4–8 PM, 50m focus), Sleep (11 PM–7 AM), Personal (manual, 25m focus), and School (weekdays 8 AM–3 PM) spaces. Emergency apps & WhatsApp start free.",
                        color = SecondaryText, fontSize = 12.sp, lineHeight = 18.sp
                    )
                    Button(
                        {
                            scope.launch {
                                starterFocusSpaces().forEachIndexed { idx, s ->
                                    repo.dao.saveSpace(
                                        FocusSpace(
                                            name = s.name, iconKey = s.iconKey, colorIndex = s.colorIndex,
                                            focusMinutes = s.focusMinutes,
                                            sentenceGateEnabled = if (s.sentenceGateEnabled) 1 else 0,
                                            scheduleEnabled = if (s.scheduleEnabled) 1 else 0,
                                            startMinute = s.startMinute, endMinute = s.endMinute,
                                            daysMask = s.daysMask, appPolicies = s.appPolicies, sortOrder = idx
                                        )
                                    )
                                }
                            }
                        },
                        Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                    ) { Text("Load Study, Sleep, Personal & School", fontWeight = FontWeight.Bold) }
                }
            } else {
                spaces.forEach { sp ->
                    val col = habitColor(sp.colorIndex)
                    val isActive = active?.id == sp.id
                    val sCount = remember(sp.appPolicies) { shieldedCount(sp.appPolicies) }
                    Panel(
                        color = CardElevated,
                        border = if (isActive) BorderStroke(1.dp, col.copy(alpha = 0.65f)) else Hairline
                    ) {
                        Row(
                            Modifier.fillMaxWidth().clickable { editing = sp },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HabitIconBadge(habitIcon(sp.iconKey), col, isActive, size = 40.dp, showCheckWhenCompleted = false)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(sp.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "$sCount app ${if (sCount == 1) "rule" else "rules"} · " +
                                        (if (sp.scheduleEnabled == 1) "${formatMinuteClock(sp.startMinute)}–${formatMinuteClock(sp.endMinute)} (${formatDays(sp.daysMask)})" else "Manual") +
                                        (if (sp.focusMinutes > 0) " · ${sp.focusMinutes}m timer" else " · Timer off"),
                                    color = Muted, fontSize = 11.sp
                                )
                            }
                            if (isActive) Badge("Active", col)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                { onSetOverride(if (manualOverrideId == sp.id) 0L else sp.id) },
                                border = HairlineStrong
                            ) {
                                Text(
                                    if (manualOverrideId == sp.id) "Stop override" else "Activate",
                                    color = if (manualOverrideId == sp.id) Amber else col, fontSize = 12.sp
                                )
                            }
                            if (sp.focusMinutes > 0) {
                                OutlinedButton({ onStartSpaceFocus(sp) }, border = HairlineStrong) {
                                    Text("Focus ${sp.focusMinutes}m", color = Primary, fontSize = 12.sp)
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton({ editing = sp }) { Text("Edit", color = SecondaryText, fontSize = 12.sp) }
                        }
                    }
                }
            }
            Text("Master Pause, default dialer, Android Settings, and emergency access always override Focus Spaces.", color = Muted, fontSize = 11.sp)
        }
    }

    if (creating || editing != null) {
        FocusSpaceEditorSheet(
            repo = repo,
            existing = editing,
            targets = targets,
            onDeleted = {
                if (editing?.id == manualOverrideId) onSetOverride(0L)
                editing = null
            },
            onClose = { creating = false; editing = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FocusSpaceEditorSheet(
    repo: Repository,
    existing: FocusSpace?,
    targets: List<Target>,
    onDeleted: () -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var iconKey by remember(existing) { mutableStateOf(existing?.iconKey ?: "book") }
    var colorIndex by remember(existing) { mutableIntStateOf(existing?.colorIndex ?: 0) }
    var focusMin by remember(existing) { mutableIntStateOf(existing?.focusMinutes ?: 50) }
    var gateOn by remember(existing) { mutableStateOf((existing?.sentenceGateEnabled ?: 1) == 1) }
    var schedOn by remember(existing) { mutableStateOf((existing?.scheduleEnabled ?: 0) == 1) }
    var startMin by remember(existing) { mutableIntStateOf(existing?.startMinute ?: (16 * 60)) }
    var endMin by remember(existing) { mutableIntStateOf(existing?.endMinute ?: (20 * 60)) }
    var daysMask by remember(existing) { mutableIntStateOf(existing?.daysMask ?: ALL_DAYS_MASK) }
    var policies by remember(existing) { mutableStateOf(parseAppPolicies(existing?.appPolicies.orEmpty())) }
    var query by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    val color = habitColor(colorIndex)
    val search = remember(targets) { AppSearch(targets) }
    val matches = remember(search, query) { search.matches(query) }

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (existing == null) "New Focus Space" else "Edit Focus Space", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Cancel", color = SecondaryText) }
            }
            OutlinedTextField(name, { name = it.take(32) }, label = { Text("Space name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Text("Icon", color = Muted, fontSize = 12.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                habitIconOptions.forEach { opt ->
                    val sel = opt.key == iconKey
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (sel) color.copy(alpha = 0.2f) else CardElevated)
                            .border(1.dp, if (sel) color else Color(0xFF23232B), RoundedCornerShape(10.dp))
                            .semantics { contentDescription = opt.label }
                            .clickable { iconKey = opt.key },
                        contentAlignment = Alignment.Center
                    ) { Icon(opt.icon, null, Modifier.size(18.dp), tint = if (sel) color else SecondaryText) }
                }
            }

            Text("Color", color = Muted, fontSize = 12.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                habitColorOptions.forEachIndexed { i, opt ->
                    val sel = i == colorIndex
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(opt.color)
                            .border(if (sel) 2.5.dp else 0.dp, Primary, CircleShape)
                            .clickable { colorIndex = i },
                        contentAlignment = Alignment.Center
                    ) { if (sel) Icon(Glyphs.Check, null, Modifier.size(14.dp), tint = Color.Black) }
                }
            }

            Text("Default focus timer", color = Muted, fontSize = 12.sp)
            val timerChoices = listOf(0, 15, 25, 45, 50, 60, 90)
            Choices(timerChoices.map { if (it == 0) "Off" else "${it}m" }, timerChoices.indexOf(focusMin).coerceAtLeast(0), color) {
                focusMin = timerChoices[it]
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Sentence gate required for shielded apps", Modifier.weight(1f), fontSize = 13.sp)
                Switch(gateOn, { gateOn = it })
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Automatic schedule", Modifier.weight(1f), fontSize = 13.sp)
                Switch(schedOn, { schedOn = it })
            }
            if (schedOn) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({
                        TimePickerDialog(ctx, { _, h, m -> startMin = h * 60 + m }, startMin / 60, startMin % 60, true).show()
                    }, border = HairlineStrong) { Text("From ${formatMinuteClock(startMin)}", style = Counter, color = color) }
                    OutlinedButton({
                        TimePickerDialog(ctx, { _, h, m -> endMin = h * 60 + m }, endMin / 60, endMin % 60, true).show()
                    }, border = HairlineStrong) { Text("To ${formatMinuteClock(endMin)}", style = Counter, color = color) }
                }
                if (startMin > endMin) Text("Overnight schedule (ends next morning)", color = Amber, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    dayInitials.forEachIndexed { i, d ->
                        val bit = 1 shl i
                        val on = (daysMask and bit) != 0
                        Box(
                            Modifier.size(34.dp).clip(CircleShape)
                                .background(if (on) color.copy(alpha = 0.2f) else CardElevated)
                                .border(1.dp, if (on) color else Color(0xFF23232B), CircleShape)
                                .clickable { val n = daysMask xor bit; if (n != 0) daysMask = n },
                            contentAlignment = Alignment.Center
                        ) { Text(d, color = if (on) color else Muted, fontSize = 11.sp) }
                    }
                }
            }

            Text("App rules inside this space", color = Muted, fontSize = 12.sp)
            OutlinedTextField(query, { query = it.take(60) }, label = { Text("Search apps") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            val orderedTargets = remember(matches, policies) {
                matches.sortedByDescending { it.pkg in policies }.take(10)
            }
            orderedTargets.forEach { t ->
                val mode = policies[t.pkg] ?: SpaceAppMode.FREE
                Panel(color = CardElevated) {
                    Text(t.label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Choices(SpaceAppMode.entries.map { it.label }, mode.ordinal, color) { idx ->
                        val chosen = SpaceAppMode.entries[idx]
                        policies = if (chosen == SpaceAppMode.FREE) policies - t.pkg else policies + (t.pkg to chosen)
                    }
                }
            }

            Button(
                {
                    val saved = FocusSpace(
                        id = existing?.id ?: 0L,
                        name = name.trim(),
                        iconKey = iconKey,
                        colorIndex = colorIndex,
                        focusMinutes = focusMin,
                        sentenceGateEnabled = if (gateOn) 1 else 0,
                        scheduleEnabled = if (schedOn) 1 else 0,
                        startMinute = startMin,
                        endMinute = endMin,
                        daysMask = daysMask,
                        appPolicies = serializeAppPolicies(policies),
                        sortOrder = existing?.sortOrder ?: 0
                    )
                    scope.launch {
                        repo.dao.saveSpace(saved)
                        onClose()
                    }
                },
                Modifier.fillMaxWidth().heightIn(min = 50.dp),
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.Black)
            ) { Text("Save Focus Space", fontWeight = FontWeight.Bold) }

            if (existing != null) {
                OutlinedButton({ confirmDelete = true }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Delete space", color = Coral)
                }
            }
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = CardBlack,
            title = { Text("Delete ${existing.name}?") },
            text = { Text("Apps fall back to your regular shield rules or next matching space.") },
            confirmButton = {
                TextButton({
                    confirmDelete = false
                    scope.launch { repo.dao.removeSpace(existing.id); onDeleted() }
                }) { Text("Delete", color = Coral) }
            },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel", color = Primary) } }
        )
    }
}
