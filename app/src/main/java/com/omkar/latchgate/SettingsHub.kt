package com.omkar.latchgate

import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import kotlinx.coroutines.launch

@Composable
private fun SettingsToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp)
        Switch(checked, onChange)
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(title.uppercase(), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubSheet(
    repo: Repository,
    prefs: Preferences,
    onSetPref: ((String, Any) -> Unit)? = null,
    onOpenPrivacy: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenDiagnostics: () -> Unit = {},
    onReplayIntro: () -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()
    val accessOn by Signals.access.collectAsState()
    val running by Signals.running.collectAsState()

    var usage by remember { mutableStateOf(ctx.usageAllowed()) }
    var overlay by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    var notify by remember { mutableStateOf(ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) }
    LifecycleResumeEffect(Unit) {
        usage = ctx.usageAllowed()
        overlay = Settings.canDrawOverlays(ctx)
        notify = ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        onPauseOrDispose {}
    }

    fun set(key: String, value: Any) {
        if (onSetPref != null) {
            onSetPref(key, value)
        } else {
            scope.launch {
                repo.update { it.set(key, value) }
                if (key == "accent" || key == "widgetPrivacy") repo.syncWidgets()
                if (key == "remindersEnabled" || key == "quietHours") repo.syncReminders()
            }
        }
    }

    fun openAction(action: String) {
        runCatching { ctx.startActivity(Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }
    }

    val quiet = remember(prefs.extra) { QuietHours.parse(prefs.option("quietHours")) }
    val appVersion = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0.0-beta.7" }.getOrDefault("1.0.0-beta.7")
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Settings", Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Done", color = accent) }
            }

            // 1. General
            SectionHeader("General")
            Panel(color = CardElevated) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onReplayIntro, Modifier.weight(1f), border = HairlineStrong) {
                        Text("Intro & permissions", color = accent, fontSize = 12.sp)
                    }
                    OutlinedButton({ openAction(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) }, Modifier.weight(1f), border = HairlineStrong) {
                        Text("Battery settings", color = Primary, fontSize = 12.sp)
                    }
                }
            }

            // 2. Appearance & Personalization
            SectionHeader("Appearance")
            Panel(color = CardElevated) {
                Text("Accent color (OLED #000000 preserved)", color = SecondaryText, fontSize = 13.sp)
                val accentIdx = prefs.number("accent").toInt().coerceIn(0, accentLabels.lastIndex)
                Choices(accentLabels, accentIdx, accent) { set("accent", it) }
                if (accentIdx == 5) {
                    var hexDraft by remember(prefs.extra) { mutableStateOf(prefs.option("customAccentHex").ifBlank { "#22C55E" }) }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(hexDraft, { hexDraft = it.take(7) }, label = { Text("Hex (#RRGGBB)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedButton(
                            { set("customAccentHex", hexDraft.trim()) },
                            enabled = parseCustomAccentArgb(hexDraft) != null,
                            border = HairlineStrong
                        ) { Text("Apply", color = accent) }
                    }
                }
                Text("Animation intensity", color = SecondaryText, fontSize = 13.sp)
                val animIdx = prefs.number("animIntensity").toInt().coerceIn(0, 2)
                Choices(listOf("Standard", "Subtle", "Off"), animIdx, accent) { idx ->
                    set("animIntensity", idx)
                    set("reduced", idx == 2)
                }
                Text("Haptic feedback", color = SecondaryText, fontSize = 13.sp)
                Choices(listOf("Standard", "Light", "Off"), prefs.number("haptics").toInt(), accent) { set("haptics", it) }
                SettingsToggle("Compact card density", prefs.on("compactLayout")) { set("compactLayout", it) }
                SettingsToggle("Dot-matrix headings (Nothing OS style)", prefs.on("dotMatrix")) { set("dotMatrix", it) }
                SettingsToggle("Reduced motion", prefs.on("reduced")) { set("reduced", it) }
                var nameDraft by remember(prefs.extra) { mutableStateOf(prefs.option("userName")) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(nameDraft, { nameDraft = it.take(28) }, label = { Text("Greeting name (optional)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton({ set("userName", nameDraft.trim()) }, border = HairlineStrong) { Text("Save", color = accent) }
                }
            }

            SectionHeader("Today dashboard")
            Panel(color = CardElevated) {
                val order = remember(prefs.extra) { prefs.todayOrder() }
                val secLabels = mapOf(
                    "score" to "Focus Score ring",
                    "stats" to "Focus & Habits tiles",
                    "space" to "Active Focus Space",
                    "focus" to "Start Focus button",
                    "briefing" to "Morning Briefing / Reflection",
                    "habits" to "Today’s Routine",
                    "garden" to "Garden / Study / Badges"
                )
                val visKeys = mapOf(
                    "score" to "showScore",
                    "stats" to "showStats",
                    "space" to "showSpace",
                    "focus" to "showFocus",
                    "briefing" to "showBriefing",
                    "habits" to "showHabits",
                    "garden" to "showGarden"
                )
                order.forEachIndexed { idx, key ->
                    val visKey = visKeys[key] ?: return@forEachIndexed
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(secLabels[key] ?: key, Modifier.weight(1f), fontSize = 13.sp, color = SecondaryText)
                        TextButton({
                            if (idx > 0) {
                                val mut = order.toMutableList()
                                val item = mut.removeAt(idx)
                                mut.add(idx - 1, item)
                                set("todayOrder", mut.joinToString(","))
                            }
                        }, enabled = idx > 0) { Text("↑", color = if (idx > 0) accent else Muted) }
                        Switch(prefs.sectionVisible(visKey), { set(visKey, it.toString()) })
                    }
                }
            }

            // 3. Habits
            SectionHeader("Habits")
            Panel(color = CardElevated) {
                Text("Create multiple reward groups, configure weekday schedules, add optional NFC tag check-ins and set per-habit reminders inside the Habits tab.", color = SecondaryText, fontSize = 12.sp, lineHeight = 17.sp)
            }

            // 4. Focus
            SectionHeader("Focus")
            Panel(color = CardElevated) {
                SettingsToggle("Auto-activate shields during focus", prefs.on("autoShieldFocus")) { set("autoShieldFocus", it) }
                SettingsToggle("Vibrate at 30 seconds left", prefs.on("buzz")) { set("buzz", it) }
            }

            // 5. Shields
            SectionHeader("Shields")
            Panel(color = CardElevated) {
                listOf(
                    "Usage access" to usage,
                    "Display over apps" to overlay,
                    "Short-form guard" to accessOn,
                    "Monitoring" to running
                ).forEach { (k, ok) ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(k, Modifier.weight(1f), fontSize = 13.sp, color = SecondaryText)
                        Text(if (ok) "On" else "Off", color = if (ok) accent else Amber, fontSize = 13.sp)
                    }
                }
                SettingsToggle("Floating countdown pill", prefs.on("pill")) { set("pill", it) }
                SettingsToggle("Ask why before entry", prefs.on("intent")) { set("intent", it) }
            }

            // 6. Notifications
            SectionHeader("Notifications")
            Panel(color = CardElevated) {
                Row(Modifier.fillMaxWidth()) {
                    Text("System notifications", Modifier.weight(1f), fontSize = 13.sp, color = SecondaryText)
                    Text(if (notify) "On" else "Off", color = if (notify) accent else Amber, fontSize = 13.sp)
                }
                SettingsToggle("Local habit reminders", prefs.option("remindersEnabled") != "false") { set("remindersEnabled", it.toString()) }
                SettingsToggle("Quiet hours", quiet.enabled) { on ->
                    set("quietHours", quiet.copy(enabled = on).serialize())
                }
                if (quiet.enabled) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Window", Modifier.weight(1f), fontSize = 13.sp, color = SecondaryText)
                        OutlinedButton({
                            TimePickerDialog(ctx, { _, h, m ->
                                set("quietHours", QuietHours(quiet.enabled, h * 60 + m, quiet.endMinute).serialize())
                            }, quiet.startMinute / 60, quiet.startMinute % 60, true).show()
                        }, border = HairlineStrong) { Text(formatMinuteClock(quiet.startMinute), style = Counter, color = accent, fontSize = 12.sp) }
                        Text("–", color = Muted)
                        OutlinedButton({
                            TimePickerDialog(ctx, { _, h, m ->
                                set("quietHours", QuietHours(quiet.enabled, quiet.startMinute, h * 60 + m).serialize())
                            }, quiet.endMinute / 60, quiet.endMinute % 60, true).show()
                        }, border = HairlineStrong) { Text(formatMinuteClock(quiet.endMinute), style = Counter, color = accent, fontSize = 12.sp) }
                    }
                }
                TextButton({ openAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS) }) {
                    Text("Notification channels & preferences →", color = accent)
                }
            }

            // 7. Widgets
            SectionHeader("Widgets")
            Panel(color = CardElevated) {
                SettingsToggle("Widget privacy mode", prefs.on("widgetPrivacy")) { set("widgetPrivacy", it) }
                Text("Hides habit titles, app names, streaks and pass details on all home screen widgets.", color = Muted, fontSize = 12.sp)
                Text(
                    "Available widgets (6):\n• Daily Progress (2×2)\n• Today’s Habits (4×2)\n• Compact Focus Timer (4×1)\n• Shield Status (2×1)\n• Habit Calendar (4×2)\n• Pass Wallet (2×2)",
                    color = SecondaryText, fontSize = 12.sp, lineHeight = 18.sp
                )
                OutlinedButton({ scope.launch { repo.syncWidgets() } }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Refresh all widgets", color = accent)
                }
            }

            // 8. Privacy & Data
            SectionHeader("Privacy & Data")
            Panel(color = CardElevated) {
                Text("Storage usage, retention windows (7d–forever), permission audit and selective clearing.", color = SecondaryText, fontSize = 12.sp)
                OutlinedButton(onOpenPrivacy, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Open Privacy & Data", color = accent)
                }
            }

            // 9. Backup & Restore
            SectionHeader("Backup & Restore")
            Panel(color = CardElevated) {
                Text("Export or restore password-protected .latchgate files through Android’s file picker.", color = SecondaryText, fontSize = 12.sp)
                OutlinedButton(onOpenBackup, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Open Backup & Restore", color = accent)
                }
            }

            // 10. About & Diagnostics
            SectionHeader("About LatchGate")
            Panel(color = CardElevated) {
                Text("LatchGate v$appVersion", fontWeight = FontWeight.Bold)
                Text(
                    "• Zero internet & zero network permissions\n• SQLCipher database + Android Keystore Tink vault\n• Room schema v6 (non-destructive upgrades)\n• No telemetry, ads, cloud backups or Device Admin",
                    color = SecondaryText, fontSize = 12.sp, lineHeight = 18.sp
                )
                OutlinedButton(onOpenDiagnostics, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Open Diagnostics & recovery", color = accent)
                }
            }
        }
    }
}
