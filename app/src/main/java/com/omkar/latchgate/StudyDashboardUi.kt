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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyDashboardSheet(
    repo: Repository,
    subjects: List<StudySubject>,
    focusSessions: List<FocusSession>,
    today: LocalDate,
    onStartSubjectFocus: () -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()

    var editingSubject by remember { mutableStateOf<StudySubject?>(null) }
    var creating by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<FocusSession?>(null) }
    var deleteSubject by remember { mutableStateOf<StudySubject?>(null) }

    val weekStart = today.minusDays(6).toString()
    val todayKey = today.toString()
    val studyBySubjectWeek = remember(focusSessions, weekStart) {
        focusSessions.filter { it.dateKey >= weekStart && it.subjectId > 0L }
            .groupBy { it.subjectId }
            .mapValues { (_, list) -> list.sumOf { it.completedMinutes } }
    }
    val studyBySubjectToday = remember(focusSessions, todayKey) {
        focusSessions.filter { it.dateKey == todayKey && it.subjectId > 0L }
            .groupBy { it.subjectId }
            .mapValues { (_, list) -> list.sumOf { it.completedMinutes } }
    }
    val totalStudyWeek = studyBySubjectWeek.values.sum().coerceAtLeast(1)
    val monthStart = today.minusDays(27)
    val minsByDate = remember(focusSessions) {
        focusSessions.groupBy { it.dateKey }.mapValues { (_, l) -> l.sumOf { it.completedMinutes } }
    }
    val maxDayMin = remember(minsByDate) { minsByDate.values.maxOrNull()?.coerceAtLeast(1) ?: 1 }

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
                Text("Study Dashboard", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Done", color = accent) }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("SUBJECTS", Modifier.weight(1f), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                TextButton({ creating = true }) { Text("＋ Subject", color = accent) }
            }

            if (subjects.isEmpty()) {
                Panel(color = CardElevated) {
                    Text("No study subjects yet", fontWeight = FontWeight.SemiBold)
                    Text("Add subjects (e.g., Math, Coding, Reading) with custom colors, daily/weekly goals, and start timed Pomodoro sessions linked to them.", color = SecondaryText, fontSize = 12.sp)
                }
            } else {
                subjects.forEach { subj ->
                    val col = habitColor(subj.colorIndex)
                    val doneToday = studyBySubjectToday[subj.id] ?: 0
                    val doneWeek = studyBySubjectWeek[subj.id] ?: 0
                    Panel(color = CardElevated) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HabitIconBadge(habitIcon(subj.iconKey), col, false, size = 36.dp)
                            Column(Modifier.weight(1f)) {
                                Text(subj.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text("Today ${doneToday}/${subj.dailyGoalMinutes}m · Week ${doneWeek}/${subj.weeklyGoalMinutes}m", color = Muted, fontSize = 11.sp)
                            }
                            TextButton({
                                scope.launch {
                                    repo.beginPomodoro(ctx, 25, 5, 15, 4, subj.name, subjectId = subj.id)
                                    onStartSubjectFocus()
                                }
                            }) { Text("25m ▶", color = col, fontWeight = FontWeight.Bold) }
                        }
                        LinearProgressIndicator(
                            progress = { (doneWeek.toFloat() / subj.weeklyGoalMinutes.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                            color = col, trackColor = CellEmpty
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Badge("${(doneWeek * 100) / totalStudyWeek}% of study week", col)
                            Spacer(Modifier.weight(1f))
                            TextButton({ editingSubject = subj }) { Text("Edit", color = SecondaryText, fontSize = 12.sp) }
                            TextButton({ deleteSubject = subj }) { Text("Delete", color = Coral, fontSize = 12.sp) }
                        }
                    }
                }
            }

            // Monthly study calendar heatmap (28 days)
            Panel(color = CardElevated) {
                Text("Monthly focus heatmap", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("Last 28 days of completed focus minutes", color = Muted, fontSize = 11.sp)
                for (week in 0..3) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (dow in 0..6) {
                            val d = monthStart.plusDays((week * 7 + dow).toLong())
                            val mins = minsByDate[d.toString()] ?: 0
                            val alpha = if (mins <= 0) 0f else (0.28f + 0.72f * (mins.toFloat() / maxDayMin)).coerceIn(0.28f, 1f)
                            Box(
                                Modifier.weight(1f).height(26.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (mins <= 0) CellEmpty else accent.copy(alpha = alpha))
                                    .border(if (d == today) 1.dp else 0.dp, if (d == today) Primary else Color.Transparent, RoundedCornerShape(5.dp))
                                    .semantics { contentDescription = "$d: $mins minutes" }
                            )
                        }
                    }
                }
            }

            // Session history with editable optional notes
            Panel(color = CardElevated) {
                Text("Session history & notes", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (focusSessions.isEmpty()) {
                    Text("No sessions logged yet.", color = Muted, fontSize = 12.sp)
                } else {
                    focusSessions.take(8).forEach { s ->
                        val subjName = subjects.find { it.id == s.subjectId }?.name
                        Row(
                            Modifier.fillMaxWidth().clickable { editingNote = s }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(subjName?.let { "$it · ${s.label}" } ?: s.label, fontSize = 13.sp, maxLines = 1)
                                Text(
                                    if (s.note.isNotBlank()) s.note else "${s.dateKey} · Tap to add note",
                                    color = if (s.note.isNotBlank()) SecondaryText else Muted, fontSize = 11.sp, maxLines = 2
                                )
                            }
                            Badge("${s.completedMinutes}m", if (s.completed) accent else Amber)
                        }
                    }
                }
            }
        }
    }

    if (creating || editingSubject != null) {
        val base = editingSubject
        var name by remember(base) { mutableStateOf(base?.name.orEmpty()) }
        var iconKey by remember(base) { mutableStateOf(base?.iconKey ?: "book") }
        var colorIndex by remember(base) { mutableIntStateOf(base?.colorIndex ?: 0) }
        var dailyGoal by remember(base) { mutableIntStateOf(base?.dailyGoalMinutes ?: 30) }
        var weeklyGoal by remember(base) { mutableIntStateOf(base?.weeklyGoalMinutes ?: 180) }
        val col = habitColor(colorIndex)
        AlertDialog(
            onDismissRequest = { creating = false; editingSubject = null },
            containerColor = CardBlack,
            title = { Text(if (base == null) "New subject" else "Edit subject") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it.take(32) }, label = { Text("Subject name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        habitIconOptions.take(8).forEach { opt ->
                            val sel = opt.key == iconKey
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) col.copy(alpha = 0.2f) else CardElevated)
                                    .clickable { iconKey = opt.key },
                                contentAlignment = Alignment.Center
                            ) { Icon(opt.icon, null, Modifier.size(17.dp), tint = if (sel) col else SecondaryText) }
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        habitColorOptions.forEachIndexed { idx, opt ->
                            Box(
                                Modifier.size(26.dp).clip(CircleShape).background(opt.color)
                                    .border(if (idx == colorIndex) 2.dp else 0.dp, Primary, CircleShape)
                                    .clickable { colorIndex = idx }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Daily goal: ${dailyGoal}m", fontSize = 12.sp)
                        Row {
                            TextButton({ dailyGoal = (dailyGoal - 15).coerceAtLeast(15) }) { Text("−") }
                            TextButton({ dailyGoal = (dailyGoal + 15).coerceAtMost(360) }) { Text("+") }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Weekly goal: ${weeklyGoal}m", fontSize = 12.sp)
                        Row {
                            TextButton({ weeklyGoal = (weeklyGoal - 30).coerceAtLeast(30) }) { Text("−") }
                            TextButton({ weeklyGoal = (weeklyGoal + 30).coerceAtMost(2400) }) { Text("+") }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    {
                        scope.launch {
                            repo.dao.saveSubject(
                                StudySubject(
                                    id = base?.id ?: 0L, name = name.trim(), iconKey = iconKey, colorIndex = colorIndex,
                                    dailyGoalMinutes = dailyGoal, weeklyGoalMinutes = weeklyGoal,
                                    createdAt = base?.createdAt ?: System.currentTimeMillis()
                                )
                            )
                            creating = false; editingSubject = null
                        }
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = col, contentColor = Color.Black)
                ) { Text("Save") }
            },
            dismissButton = { TextButton({ creating = false; editingSubject = null }) { Text("Cancel", color = SecondaryText) } }
        )
    }

    editingNote?.let { session ->
        var noteText by remember(session) { mutableStateOf(session.note) }
        AlertDialog(
            onDismissRequest = { editingNote = null },
            containerColor = CardBlack,
            title = { Text("Session note") },
            text = {
                OutlinedTextField(noteText, { noteText = it.take(180) }, label = { Text("What did you work on?") }, modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp))
            },
            confirmButton = {
                TextButton({
                    scope.launch { repo.dao.updateFocusNote(session.id, noteText.trim()); editingNote = null }
                }) { Text("Save", color = accent) }
            },
            dismissButton = { TextButton({ editingNote = null }) { Text("Cancel", color = SecondaryText) } }
        )
    }

    deleteSubject?.let { s ->
        AlertDialog(
            onDismissRequest = { deleteSubject = null },
            containerColor = CardBlack,
            title = { Text("Delete ${s.name}?") },
            text = { Text("Past focus sessions remain in your history without the subject tag.") },
            confirmButton = {
                TextButton({
                    scope.launch { repo.dao.deleteSubjectAndDetach(s.id); deleteSubject = null }
                }) { Text("Delete", color = Coral) }
            },
            dismissButton = { TextButton({ deleteSubject = null }) { Text("Cancel", color = Primary) } }
        )
    }
}
