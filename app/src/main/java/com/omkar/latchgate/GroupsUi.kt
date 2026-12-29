package com.omkar.latchgate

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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun GroupsSection(
    repo: Repository,
    groups: List<RewardGroup>,
    habits: List<Habit>,
    today: LocalDate
) {
    val accent = LocalAccent.current
    var editing by remember { mutableStateOf<RewardGroup?>(null) }
    var creating by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("REWARD GROUPS", Modifier.weight(1f), color = Muted, fontSize = 12.sp)
        TextButton({ creating = true }) { Text("＋ Group", color = accent, fontSize = 13.sp) }
    }

    if (groups.isEmpty()) {
        Panel {
            Text("Reward groups", fontWeight = FontWeight.Bold)
            Text("Group habits together (e.g., Study: any 2 of 4 → 20m pass, or Morning: all 3 → 30m pass).", color = SecondaryText, fontSize = 13.sp)
            Text("Tap ＋ Group above to create your first group.", color = Muted, fontSize = 12.sp)
        }
    } else {
        groups.forEach { g ->
            val members = remember(habits, g.id) { habits.filter { it.ruleGroupId == g.id } }
            val completedIds = remember(members) { members.filter { it.isCompletedToday }.map { it.id }.toSet() }
            val progress = remember(members, completedIds, g, today) {
                evaluateGroupProgress(members.map { it.id }, completedIds, g.requiredCount, g.requireAll == 1, g.daysMask, today)
            }
            val color = habitColor(g.colorIndex)
            Panel(
                border = if (progress.qualified) androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.45f)) else Hairline
            ) {
                Row(
                    Modifier.fillMaxWidth().clickable { editing = g },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HabitIconBadge(habitIcon(g.iconKey), color, progress.qualified, size = 36.dp)
                    Column(Modifier.weight(1f)) {
                        Text(g.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            groupRuleLabel(g.requiredCount, g.requireAll == 1, members.size) +
                                if (g.daysMask != ALL_DAYS_MASK) " · ${formatDays(g.daysMask)}" else "",
                            color = Muted, fontSize = 12.sp
                        )
                    }
                    Badge(
                        if (progress.qualified) "Earned ✓" else "+${g.rewardMinutes}m",
                        if (progress.qualified) color else accent
                    )
                }
                if (members.isNotEmpty() && progress.requiredCount > 0) {
                    LinearProgressIndicator(
                        progress = { (progress.doneToday.toFloat() / progress.requiredCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = color, trackColor = CellEmpty
                    )
                    Text("${progress.doneToday} / ${progress.requiredCount} completed today", color = SecondaryText, fontSize = 11.sp)
                }
            }
        }
    }

    if (creating || editing != null) {
        GroupEditorSheet(
            repo = repo,
            existing = editing,
            habits = habits,
            onClose = { creating = false; editing = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupEditorSheet(
    repo: Repository,
    existing: RewardGroup?,
    habits: List<Habit>,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var iconKey by remember(existing) { mutableStateOf(existing?.iconKey ?: "check") }
    var colorIndex by remember(existing) { mutableIntStateOf(existing?.colorIndex ?: 0) }
    var requireAll by remember(existing) { mutableStateOf(existing?.requireAll == 1) }
    var reqCount by remember(existing) { mutableIntStateOf(existing?.requiredCount ?: 2) }
    val rewardChoices = listOf(10, 15, 20, 30, 45)
    var rewardIdx by remember(existing) {
        mutableIntStateOf(rewardChoices.indexOf(existing?.rewardMinutes ?: 15).coerceAtLeast(1))
    }
    var daysMask by remember(existing) { mutableIntStateOf(existing?.daysMask ?: ALL_DAYS_MASK) }
    var selectedMembers by remember(existing, habits) {
        mutableStateOf(if (existing == null) emptySet() else habits.filter { it.ruleGroupId == existing.id }.map { it.id }.toSet())
    }
    var confirmDelete by remember { mutableStateOf(false) }
    val color = habitColor(colorIndex)

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (existing == null) "New reward group" else "Edit group", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Cancel", color = SecondaryText) }
            }
            OutlinedTextField(name, { name = it.take(36) }, label = { Text("Group name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Text("Icon", color = Muted, fontSize = 12.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                habitIconOptions.forEach { opt ->
                    val sel = opt.key == iconKey
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) color.copy(alpha = 0.18f) else CardElevated)
                            .border(1.dp, if (sel) color else Color(0xFF23232B), RoundedCornerShape(10.dp))
                            .semantics { contentDescription = opt.label }
                            .clickable { iconKey = opt.key },
                        contentAlignment = Alignment.Center
                    ) { Icon(opt.icon, null, Modifier.size(19.dp), tint = if (sel) color else SecondaryText) }
                }
            }

            Text("Color", color = Muted, fontSize = 12.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                habitColorOptions.forEachIndexed { i, opt ->
                    val sel = i == colorIndex
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(opt.color)
                            .border(if (sel) 2.5.dp else 0.dp, Primary, CircleShape)
                            .semantics { contentDescription = opt.name }
                            .clickable { colorIndex = i },
                        contentAlignment = Alignment.Center
                    ) { if (sel) Icon(Glyphs.Check, null, Modifier.size(15.dp), tint = Color.Black) }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Complete all assigned habits", Modifier.weight(1f), fontSize = 14.sp)
                Switch(requireAll, { requireAll = it })
            }
            if (!requireAll) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Required completions (X of Y)", color = SecondaryText, fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton({ reqCount = (reqCount - 1).coerceAtLeast(1) }, border = HairlineStrong) { Text("−") }
                        Text("  $reqCount  ", style = Counter)
                        OutlinedButton({ reqCount = (reqCount + 1).coerceAtMost(maxOf(2, selectedMembers.size.coerceAtLeast(10))) }, border = HairlineStrong) { Text("+") }
                    }
                }
            }

            Text("Reward pass", color = Muted, fontSize = 12.sp)
            Choices(rewardChoices.map { "${it}m" }, rewardIdx, color) { rewardIdx = it }

            Text("Schedule", color = Muted, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                dayInitials.forEachIndexed { i, d ->
                    val bit = 1 shl i
                    val on = (daysMask and bit) != 0
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (on) color.copy(alpha = 0.18f) else CardElevated)
                            .border(1.dp, if (on) color else Color(0xFF23232B), CircleShape)
                            .semantics { contentDescription = dayNames[i] }
                            .clickable { val next = daysMask xor bit; if (next != 0) daysMask = next },
                        contentAlignment = Alignment.Center
                    ) { Text(d, color = if (on) color else Muted, fontSize = 12.sp) }
                }
            }

            if (habits.isNotEmpty()) {
                Text("Habits in group", color = Muted, fontSize = 12.sp)
                habits.forEach { h ->
                    val member = h.id in selectedMembers
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            selectedMembers = if (member) selectedMembers - h.id else selectedMembers + h.id
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(member, null)
                        Text(h.title, Modifier.padding(start = 8.dp), fontSize = 14.sp)
                    }
                }
            }

            Button(
                {
                    val group = RewardGroup(
                        id = existing?.id ?: 0L,
                        name = name.trim(),
                        iconKey = iconKey,
                        colorIndex = colorIndex,
                        requiredCount = reqCount.coerceAtLeast(1),
                        requireAll = if (requireAll) 1 else 0,
                        rewardMinutes = rewardChoices[rewardIdx],
                        daysMask = daysMask
                    )
                    scope.launch {
                        val savedId = if (existing == null) repo.dao.saveGroup(group) else {
                            repo.dao.saveGroup(group)
                            existing.id
                        }
                        repo.dao.setGroupMembers(savedId, selectedMembers)
                        repo.syncWidgets()
                        view.pulse(Feedback.Confirm)
                        onClose()
                    }
                },
                Modifier.fillMaxWidth().heightIn(min = 50.dp),
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.Black)
            ) { Text("Save group", fontWeight = FontWeight.Bold) }

            if (existing != null) {
                OutlinedButton(
                    { confirmDelete = true },
                    Modifier.fillMaxWidth(),
                    border = HairlineStrong
                ) { Text("Delete group", color = Coral) }
            }
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = CardBlack,
            title = { Text("Delete ${existing.name}?") },
            text = { Text("Assigned habits will become standalone habits. Earned passes are kept.") },
            confirmButton = {
                TextButton({
                    confirmDelete = false
                    scope.launch {
                        repo.dao.deleteGroupAndDetach(existing.id)
                        repo.syncWidgets()
                        onClose()
                    }
                }) { Text("Delete", color = Coral) }
            },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel", color = accent) } }
        )
    }
}
