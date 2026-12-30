package com.omkar.latchgate

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChildProtectionSheet(
    repo: Repository,
    prefs: Preferences,
    blockedToday: Int,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()
    val accessActive by Signals.access.collectAsState()

    val enabled = prefs.on("childProtectOn")
    val noticeSeen = prefs.on("childProtectNoticeSeen")
    val actionMode = prefs.number("childProtectAction").toInt().coerceIn(0, 1) // 0 = Close & Home, 1 = Back only
    val customBlocked = remember(prefs.extra) { parseDomainCsv(prefs.option("childProtectCustomBlocked")) }
    val allowlist = remember(prefs.extra) { parseDomainCsv(prefs.option("childProtectAllowlist")) }

    var builtinCount by remember { mutableIntStateOf(0) }
    var importedCount by remember { mutableIntStateOf(0) }
    var showDisclosure by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var testInput by remember { mutableStateOf("") }
    var testResult by remember { mutableStateOf<DomainCheckResult?>(null) }
    var addBlockInput by remember { mutableStateOf("") }
    var addAllowInput by remember { mutableStateOf("") }
    var confirmClearImported by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val counts = withContext(Dispatchers.IO) {
            AdultBlocklistStore.ensureLoaded(ctx)
            AdultBlocklistStore.builtinCount(ctx) to AdultBlocklistStore.importedCount(ctx)
        }
        builtinCount = counts.first
        importedCount = counts.second
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openInputStream(uri)?.use { stream ->
                        AdultBlocklistStore.importHostsStream(ctx, stream)
                    } ?: 0
                }
            }
            res.onSuccess { count ->
                importedCount = count
                repo.update { it.set("childProtectImportedCount", count).set("childProtectImportedAt", System.currentTimeMillis()) }
                statusMsg = "Imported $count hashed domains locally."
            }.onFailure {
                statusMsg = "Could not read selected blocklist file."
            }
        }
    }

    fun setPref(key: String, value: Any) {
        scope.launch { repo.update { it.set(key, value) } }
    }

    if (showDisclosure) {
        AlertDialog(
            onDismissRequest = { showDisclosure = false },
            containerColor = CardBlack,
            title = { Text("Enable browser domain protection?") },
            text = {
                Text(
                    "When enabled, LatchGate’s optional Accessibility service reads ONLY the address-bar view ID of supported browsers locally in memory, extracts the hostname, and checks it against the offline SHA-256 hashed blocklist.\n\n" +
                        "• Visited URLs and domains are NEVER logged, stored, or sent off your phone.\n" +
                        "• Messages, typed text, passwords, and non-browser apps are NEVER read.\n" +
                        "• Master Pause, Android Settings, and uninstall remain accessible (no Device Admin).\n" +
                        "• Offline lists cannot detect images, videos, DMs, in-app WebViews, or every new domain.",
                    fontSize = 13.sp, lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton({
                    showDisclosure = false
                    setPref("childProtectNoticeSeen", true)
                    setPref("childProtectOn", true)
                    if (!accessActive) {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    }
                }) { Text("Agree & enable", color = accent) }
            },
            dismissButton = {
                TextButton({ showDisclosure = false }) { Text("Not now", color = Primary) }
            }
        )
    }

    if (confirmClearImported) {
        AlertDialog(
            onDismissRequest = { confirmClearImported = false },
            containerColor = CardBlack,
            title = { Text("Clear imported blocklist?") },
            text = { Text("Removes your imported local hosts hashes. The bundled offline database stays intact.") },
            confirmButton = {
                TextButton({
                    confirmClearImported = false
                    scope.launch {
                        withContext(Dispatchers.IO) { AdultBlocklistStore.clearImported(ctx) }
                        importedCount = 0
                        repo.update { it.set("childProtectImportedCount", 0).set("childProtectImportedAt", 0) }
                        statusMsg = "Imported blocklist cleared."
                    }
                }) { Text("Clear", color = Coral) }
            },
            dismissButton = {
                TextButton({ confirmClearImported = false }) { Text("Cancel", color = Primary) }
            }
        )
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
                    Text("Child Protection", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Offline hashed adult domain blocker · Voluntary controls", color = Muted, fontSize = 12.sp)
                }
                TextButton(onClose) { Text("Done", color = accent) }
            }

            statusMsg?.let { Badge(it, accent) }

            Panel(color = CardElevated) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Block adult websites", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            when {
                                !enabled -> "Off by default · Opt-in only"
                                prefs.paused -> "Paused by Master Pause"
                                !accessActive -> "Enable Accessibility to activate"
                                else -> "Active in ${browserUrlBars.size} supported browsers"
                            },
                            color = if (enabled && accessActive && !prefs.paused) accent else Amber,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { want ->
                            if (want && !noticeSeen) showDisclosure = true
                            else setPref("childProtectOn", want)
                        }
                    )
                }
                if (enabled && !accessActive) {
                    OutlinedButton(
                        { runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } },
                        Modifier.fillMaxWidth(),
                        border = HairlineStrong
                    ) { Text("Open Accessibility settings", color = accent) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Panel(Modifier.weight(1f), color = CardBlack) {
                        Text("%,d".format(builtinCount + importedCount), style = Counter, fontSize = 20.sp, color = accent)
                        Text("Hashed domains", color = Muted, fontSize = 11.sp)
                    }
                    Panel(Modifier.weight(1f), color = CardBlack) {
                        Text("$blockedToday", style = Counter, fontSize = 20.sp, color = if (blockedToday > 0) Coral else Primary)
                        Text("Closed today", color = Muted, fontSize = 11.sp)
                    }
                }
            }

            Panel(color = CardElevated) {
                Text("When a blocked site is detected", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Choices(listOf("Close & go Home", "Go Back only"), actionMode, accent) { setPref("childProtectAction", it) }
                Text("No URL or domain name is ever saved — only an anonymous timestamped count.", color = Muted, fontSize = 11.sp)
            }

            Panel(color = CardElevated) {
                Text("Check a domain locally", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        testInput, { testInput = it.take(120) },
                        label = { Text("e.g. test.xxx or example.com") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        {
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    evaluateUrlBarDomain(
                                        testInput,
                                        AdultBlocklistStore.builtinHashes(ctx),
                                        AdultBlocklistStore.importedHashes(ctx),
                                        customBlocked,
                                        allowlist
                                    )
                                }
                                testResult = res
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                    ) { Text("Test", fontWeight = FontWeight.Bold) }
                }
                testResult?.let { r ->
                    val label = if (r.normalizedHost == null) "Enter a valid hostname (no spaces)."
                    else "${if (r.blocked) "Would block" else "Allowed"} · ${r.reason.label}"
                    Text(label, color = if (r.blocked) Coral else accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }

            Panel(color = CardElevated) {
                Text("Local hosts / blocklist database", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    "Bundled: %,d SHA-256 hashed domains + .xxx / .adult / .porn / .sex TLDs.\nImported: %,d additional hashed domains (stored privately on device)."
                        .format(builtinCount, importedCount),
                    color = SecondaryText, fontSize = 12.sp, lineHeight = 17.sp
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        { importLauncher.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) },
                        Modifier.weight(1f),
                        border = HairlineStrong
                    ) { Text("Import hosts file", color = accent, fontSize = 12.sp) }
                    if (importedCount > 0) {
                        OutlinedButton({ confirmClearImported = true }, border = HairlineStrong) {
                            Text("Clear", color = Coral, fontSize = 12.sp)
                        }
                    }
                }
            }

            Panel(color = CardElevated) {
                Text("Custom blocked domains (${customBlocked.size})", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        addBlockInput, { addBlockInput = it.take(120) },
                        label = { Text("Add domain to block") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        {
                            val host = extractHostFromUrlBar(addBlockInput)
                            if (host != null) {
                                setPref("childProtectCustomBlocked", serializeDomainCsv(customBlocked + host))
                                addBlockInput = ""
                                statusMsg = "Added custom blocked domain."
                            } else statusMsg = "Enter a valid domain name."
                        },
                        border = HairlineStrong
                    ) { Text("Add", color = accent) }
                }
                customBlocked.sorted().forEach { dom ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(dom, Modifier.weight(1f), fontSize = 13.sp, color = SecondaryText)
                        TextButton({ setPref("childProtectCustomBlocked", serializeDomainCsv(customBlocked - dom)) }) {
                            Text("Remove", color = Coral, fontSize = 12.sp)
                        }
                    }
                }
            }

            Panel(color = CardElevated) {
                Text("Allowlist exceptions (${allowlist.size})", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("Exceptions always override built-in and imported blocklists.", color = Muted, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        addAllowInput, { addAllowInput = it.take(120) },
                        label = { Text("Add allowed domain") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        {
                            val host = extractHostFromUrlBar(addAllowInput)
                            if (host != null) {
                                setPref("childProtectAllowlist", serializeDomainCsv(allowlist + host))
                                addAllowInput = ""
                                statusMsg = "Added allowlist exception."
                            } else statusMsg = "Enter a valid domain name."
                        },
                        border = HairlineStrong
                    ) { Text("Add", color = accent) }
                }
                allowlist.sorted().forEach { dom ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(dom, Modifier.weight(1f), fontSize = 13.sp, color = SecondaryText)
                        TextButton({ setPref("childProtectAllowlist", serializeDomainCsv(allowlist - dom)) }) {
                            Text("Remove", color = Coral, fontSize = 12.sp)
                        }
                    }
                }
            }

            Panel(color = CardElevated) {
                Text("Supported browsers & honest limits", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    "Supported: Chrome, Brave, Edge, Firefox, Samsung Internet, Opera, DuckDuckGo, Kiwi, Vivaldi, Cromite.\n\n" +
                        "Limits: Because LatchGate stays strictly offline with no screen capture, no VPN, and no Device Admin, it cannot inspect images/videos/messages, in-app WebViews, unsupported browsers, or newly created domains not in the database. Controls remain voluntary.",
                    color = Muted, fontSize = 11.sp, lineHeight = 16.sp
                )
            }
        }
    }
}
