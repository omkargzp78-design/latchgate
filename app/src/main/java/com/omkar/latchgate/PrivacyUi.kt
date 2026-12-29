package com.omkar.latchgate

import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_048_576L -> "%.2f MB".format(bytes / 1_048_576.0)
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyDataSheet(
    repo: Repository,
    prefs: Preferences,
    habits: List<Habit>,
    onOpenBackup: () -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()
    val accessConnected by Signals.access.collectAsState()

    var dbBytes by remember { mutableLongStateOf(0L) }
    var impulseCount by remember { mutableIntStateOf(0) }
    var focusCount by remember { mutableIntStateOf(0) }
    var compCount by remember { mutableIntStateOf(0) }
    var rulesCount by remember { mutableIntStateOf(0) }
    var confirmAction by remember { mutableStateOf<String?>(null) }
    var pickHabitClear by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        withContext(Dispatchers.IO) {
            dbBytes = repo.databaseSizeBytes()
            impulseCount = repo.dao.countImpulses()
            focusCount = repo.dao.countFocusSessions()
            compCount = repo.dao.countCompletions()
            rulesCount = repo.dao.countRules()
        }
    }
    LaunchedEffect(Unit) { reload() }

    val retentionDays = prefs.number("retentionDays").toInt()
    val lastBackup = prefs.number("lastBackupAt")
    val fmt = remember { DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm").withZone(ZoneId.systemDefault()) }
    var nfcState by remember { mutableStateOf(nfcAvailability(ctx)) }
    var usageOn by remember { mutableStateOf(ctx.usageAllowed()) }
    var overlayOn by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    var notifyOn by remember { mutableStateOf(ctx.getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()) }
    LifecycleResumeEffect(Unit) {
        nfcState = nfcAvailability(ctx)
        usageOn = ctx.usageAllowed()
        overlayOn = Settings.canDrawOverlays(ctx)
        notifyOn = ctx.getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()
        onPauseOrDispose {}
    }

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
                Text("Privacy & Data", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Done", color = accent) }
            }
            notice?.let { Badge(it, accent) }

            Panel(color = CardElevated) {
                Text("Local encrypted storage", fontWeight = FontWeight.Bold)
                StatLine("Database size", formatBytes(dbBytes))
                StatLine("Recorded impulse events", impulseCount.toString())
                StatLine("Focus sessions", focusCount.toString())
                StatLine("Habit completions", compCount.toString())
                StatLine("Tracked app rules", rulesCount.toString())
                StatLine("Encryption", "SQLCipher + Keystore Tink", accent)
                StatLine("Network permissions", "None", accent)
                StatLine("Last backup", if (lastBackup > 0L) fmt.format(Instant.ofEpochMilli(lastBackup)) else "Never")
                TextButton(onOpenBackup) { Text("Open Backup & Restore →", color = accent) }
            }

            Panel(color = CardElevated) {
                Text("Permission status", fontWeight = FontWeight.Bold)
                StatLine("Usage access", if (usageOn) "On" else "Off", if (usageOn) accent else Amber)
                StatLine("Display over apps", if (overlayOn) "On" else "Off", if (overlayOn) accent else Amber)
                StatLine("Short-form guard", if (accessConnected) "Connected" else "Off", if (accessConnected) accent else Muted)
                StatLine("Notifications", if (notifyOn) "On" else "Off", if (notifyOn) accent else Amber)
                StatLine("NFC reader", nfcState.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() })
            }

            Panel(color = CardElevated) {
                Text("Data retention", fontWeight = FontWeight.Bold)
                Text("Automatically trims impulse and focus history older than your chosen window. Pass balances and reward markers are never removed.", color = Muted, fontSize = 12.sp)
                Choices(
                    retentionDayOptions.map { retentionLabel(it) },
                    retentionDayOptions.indexOf(retentionDays).coerceAtLeast(retentionDayOptions.lastIndex),
                    accent
                ) { idx ->
                    val chosen = retentionDayOptions[idx]
                    scope.launch {
                        repo.update { it.set("retentionDays", chosen) }
                        repo.applyRetention()
                        reload()
                        notice = "Retention set to ${retentionLabel(chosen)}."
                    }
                }
            }

            Panel(color = CardElevated) {
                Text("Selective clearing", fontWeight = FontWeight.Bold)
                Text("Deleting history preserves your pass wallet and prevents duplicate rewards for already-earned passes.", color = Muted, fontSize = 12.sp)
                OutlinedButton({ confirmAction = "impulses" }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Clear impulse history", color = Coral)
                }
                OutlinedButton({ confirmAction = "focus" }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Clear focus history", color = Coral)
                }
                OutlinedButton({ confirmAction = "analytics" }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Clear usage-derived analytics", color = Coral)
                }
                OutlinedButton({ pickHabitClear = true }, Modifier.fillMaxWidth(), border = HairlineStrong, enabled = habits.isNotEmpty()) {
                    Text("Clear individual habit history", color = Coral)
                }
            }

            Panel(color = CardElevated) {
                Text("What comes from where", fontWeight = FontWeight.Bold)
                Text(
                    "• LatchGate stores locally: habits, completions, groups, reminders, pass ledger, focus sessions, gate decisions and your rules.\n" +
                        "• Android provides on demand: foreground app screen-time estimates, opens and daily usage summaries. LatchGate cannot erase Android’s system usage log.",
                    color = SecondaryText, fontSize = 12.sp, lineHeight = 18.sp
                )
            }
        }
    }

    confirmAction?.let { action ->
        val (title, body) = when (action) {
            "impulses" -> "Clear impulse history?" to "Deletes all recorded unlock, short-form and gate events. Pass balances and habits stay intact."
            "focus" -> "Clear focus history?" to "Deletes logged focus sessions. Earned passes and duplicate-reward protection stay intact."
            else -> "Clear usage analytics?" to "Deletes LatchGate’s 7-day opening reasons and best-focus cache. Android’s OS usage history is unchanged."
        }
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            containerColor = CardBlack,
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton({
                    confirmAction = null
                    scope.launch {
                        when (action) {
                            "impulses" -> repo.dao.clearAllImpulses()
                            "focus" -> repo.dao.clearAllFocusSessions()
                            else -> repo.update { p ->
                                val json = runCatching { JSONObject(p.extra) }.getOrDefault(JSONObject())
                                listOf("bestFocus", "reason0", "reason1", "reason2", "reason3").forEach { json.remove(it) }
                                p.copy(extra = json.toString())
                            }
                        }
                        repo.syncWidgets()
                        reload()
                        notice = "Selected history cleared. Pass balances preserved."
                    }
                }) { Text("Clear", color = Coral) }
            },
            dismissButton = { TextButton({ confirmAction = null }) { Text("Cancel", color = Primary) } }
        )
    }

    if (pickHabitClear) {
        AlertDialog(
            onDismissRequest = { pickHabitClear = false },
            containerColor = CardBlack,
            title = { Text("Choose habit history to clear") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    habits.forEach { h ->
                        TextButton({
                            pickHabitClear = false
                            scope.launch {
                                repo.dao.clearHabitHistory(h.id)
                                repo.syncWidgets()
                                reload()
                                notice = "Cleared completion history for ${h.title}."
                            }
                        }) { Text(h.title, color = Primary) }
                    }
                }
            },
            confirmButton = { TextButton({ pickHabitClear = false }) { Text("Cancel", color = accent) } }
        )
    }
}

@Composable
private fun StatLine(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color = Primary) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), color = SecondaryText, fontSize = 13.sp)
        Text(value, style = Counter, color = valueColor, fontSize = 12.sp)
    }
}
