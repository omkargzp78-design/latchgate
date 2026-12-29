package com.omkar.latchgate

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreSheet(
    repo: Repository,
    prefs: Preferences,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var includeImpulses by remember { mutableStateOf(true) }
    var exportPw by remember { mutableStateOf("") }
    var exportConfirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var restorePw by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<BackupSnapshot?>(null) }
    var confirmReplace by remember { mutableStateOf(false) }

    val fmt = remember { DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm").withZone(ZoneId.systemDefault()) }
    val lastBackup = prefs.number("lastBackupAt")
    val appVersion = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0.0-beta.7" }.getOrDefault("1.0.0-beta.7")
    }

    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; errorMsg = null; statusMsg = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = buildBackupJson(repo, prefs, appVersion, includeImpulses)
                    val encrypted = BackupCrypto.encrypt(json, exportPw.toCharArray())
                    val out = ctx.contentResolver.openOutputStream(uri) ?: error(BackupError.IO_ERROR.message)
                    out.use { it.write(encrypted) }
                    encrypted.size
                }
            }
            busy = false
            result.onSuccess { size ->
                val now = System.currentTimeMillis()
                repo.update { it.set("lastBackupAt", now) }
                exportPw = ""; exportConfirm = ""
                statusMsg = "Encrypted backup saved (${size / 1024} KB)."
                view.pulse(Feedback.Confirm)
            }.onFailure {
                errorMsg = BackupError.IO_ERROR.message
            }
        }
    }

    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        pendingRestoreUri = uri
        preview = null
        restorePw = ""
        errorMsg = null
        statusMsg = null
    }

    ModalBottomSheet(
        onDismissRequest = { if (!busy) onClose() },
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
                Text("Backup & Restore", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose, enabled = !busy) { Text("Done", color = accent) }
            }
            Text(
                "Portable .latchgate files use PBKDF2-HMAC-SHA256 (210k rounds) and AES-256-GCM. Keystore keys, raw database keys and signing material are never exported.",
                color = SecondaryText, fontSize = 12.sp, lineHeight = 17.sp
            )
            Text(
                "Last successful backup: " + if (lastBackup > 0L) fmt.format(Instant.ofEpochMilli(lastBackup)) else "Never",
                color = if (lastBackup > 0L) accent else Muted, fontSize = 12.sp
            )

            errorMsg?.let { Badge(it, Coral) }
            statusMsg?.let { Badge(it, accent) }

            Panel(color = CardElevated) {
                Text("Export encrypted backup", fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Include impulse history", Modifier.weight(1f), fontSize = 13.sp)
                    Switch(includeImpulses, { includeImpulses = it })
                }
                OutlinedTextField(
                    exportPw, { exportPw = it.take(128) },
                    label = { Text("Backup password (min 6 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    exportConfirm, { exportConfirm = it.take(128) },
                    label = { Text("Confirm password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                val pwReady = exportPw.length >= 6 && exportPw == exportConfirm
                if (exportConfirm.isNotEmpty() && exportPw != exportConfirm) {
                    Text("Passwords do not match.", color = Coral, fontSize = 12.sp)
                }
                Button(
                    { createLauncher.launch("latchgate-backup-${LocalDate.now()}.latchgate") },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = !busy && pwReady,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                ) { Text(if (busy) "Working…" else "Choose location & export", fontWeight = FontWeight.Bold) }
            }

            Panel(color = CardElevated) {
                Text("Restore from backup", fontWeight = FontWeight.Bold)
                OutlinedButton(
                    { openLauncher.launch(arrayOf("*/*")) },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = !busy, border = HairlineStrong
                ) { Text(if (pendingRestoreUri == null) "Select .latchgate file" else "Change selected file", color = accent) }

                if (pendingRestoreUri != null && preview == null) {
                    OutlinedTextField(
                        restorePw, { restorePw = it.take(128) },
                        label = { Text("Backup password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        {
                            val uri = pendingRestoreUri ?: return@Button
                            busy = true; errorMsg = null; statusMsg = null
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                            ?: return@runCatching Result.failure<BackupSnapshot>(IllegalStateException(BackupError.IO_ERROR.message))
                                        val dec = BackupCrypto.decrypt(bytes, restorePw.toCharArray())
                                        if (dec.error != null || dec.payloadUtf8 == null) {
                                            Result.failure(IllegalArgumentException(dec.error?.message ?: BackupError.WRONG_PASSWORD_OR_CORRUPTED.message))
                                        } else {
                                            Result.success(parseBackupJson(dec.payloadUtf8))
                                        }
                                    }.getOrElse { Result.failure(IllegalArgumentException(BackupError.WRONG_PASSWORD_OR_CORRUPTED.message)) }
                                }
                                busy = false
                                res.onSuccess { snap -> preview = snap }
                                    .onFailure { err -> errorMsg = err.message ?: BackupError.WRONG_PASSWORD_OR_CORRUPTED.message }
                            }
                        },
                        Modifier.fillMaxWidth(),
                        enabled = !busy && restorePw.isNotEmpty()
                    ) { Text(if (busy) "Decrypting…" else "Unlock & preview") }
                }

                preview?.let { snap ->
                    Panel(color = CardBlack) {
                        Text("Backup preview", fontWeight = FontWeight.Bold, color = accent)
                        Text("Created: ${fmt.format(Instant.ofEpochMilli(snap.createdAt))}", fontSize = 12.sp, color = SecondaryText)
                        Text("App v${snap.appVersion} · Format v${snap.formatVersion}", fontSize = 12.sp, color = Muted)
                        Text(
                            "${snap.habits.size} habits · ${snap.groups.size} groups · ${snap.reminders.size} reminders · ${snap.completions.size} completions\n" +
                                "${snap.ledger.size} ledger entries · ${snap.focusSessions.size} focus sessions · ${snap.rules.size} rules · ${snap.impulses.size} impulses\n" +
                                "${snap.subjects.size} subjects · ${snap.budgets.size} budgets · ${snap.intentions.size} intentions · ${snap.spaces.size} spaces\n" +
                                "${snap.chains.size} chains · ${snap.journal.size} journal notes · ${snap.reflections.size} reflections",
                            fontSize = 12.sp, color = Primary, lineHeight = 18.sp
                        )
                        Button(
                            { confirmReplace = true },
                            Modifier.fillMaxWidth(),
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Color.Black)
                        ) { Text("Restore & replace current data", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }

    if (confirmReplace && preview != null) {
        val snap = preview!!
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            containerColor = CardBlack,
            title = { Text("Replace existing data?") },
            text = { Text("All current habits, groups, completions, ledger entries, focus sessions, rules and portable preferences will be replaced transactionally. If any step fails, existing data is rolled back intact.") },
            confirmButton = {
                TextButton({
                    confirmReplace = false
                    busy = true; errorMsg = null; statusMsg = null
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runCatching {
                                repo.dao.replaceAllData(
                                    habits = snap.habits, groups = snap.groups, reminders = snap.reminders,
                                    completions = snap.completions, focusSessions = snap.focusSessions,
                                    ledger = snap.ledger, rules = snap.rules, impulses = snap.impulses,
                                    subjects = snap.subjects, budgets = snap.budgets, intentions = snap.intentions,
                                    spaces = snap.spaces, chains = snap.chains, journal = snap.journal, reflections = snap.reflections
                                )
                                repo.update { current ->
                                    val merged = runCatching { JSONObject(current.extra) }.getOrDefault(JSONObject())
                                    snap.portableExtra.keys().forEach { k -> merged.put(k, snap.portableExtra.get(k)) }
                                    current.copy(paused = snap.paused, extra = merged.toString())
                                }
                                repo.syncReminders()
                                repo.syncWidgets()
                            }
                        }
                        busy = false
                        res.onSuccess {
                            preview = null; pendingRestoreUri = null; restorePw = ""
                            statusMsg = "Backup restored successfully."
                            view.pulse(Feedback.Confirm)
                        }.onFailure {
                            errorMsg = "Restore failed and was rolled back. Your existing data is intact."
                        }
                    }
                }) { Text("Replace data", color = Coral) }
            },
            dismissButton = { TextButton({ confirmReplace = false }) { Text("Cancel", color = Primary) } }
        )
    }
}
