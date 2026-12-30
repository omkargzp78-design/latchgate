package com.omkar.latchgate

import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsSheet(
    repo: Repository,
    activeSpaceName: String?,
    childProtectOn: Boolean = false,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val running by Signals.running.collectAsState()
    val access by Signals.access.collectAsState()

    var usage by remember { mutableStateOf(ctx.usageAllowed()) }
    var overlay by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    var notify by remember { mutableStateOf(ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) }
    var dbSize by remember { mutableLongStateOf(0L) }

    LifecycleResumeEffect(Unit) {
        usage = ctx.usageAllowed()
        overlay = Settings.canDrawOverlays(ctx)
        notify = ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        onPauseOrDispose {}
    }
    LaunchedEffect(Unit) {
        dbSize = withContext(Dispatchers.IO) { repo.databaseSizeBytes() }
    }

    val refreshHz = remember {
        runCatching {
            val d = if (Build.VERSION.SDK_INT >= 30) (ctx as? Activity)?.display else null
            d?.refreshRate?.toInt() ?: 60
        }.getOrDefault(60)
    }
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.1.0" }.getOrDefault("1.1.0")
    }
    val nfc = remember { nfcAvailability(ctx) }

    fun openSetting(action: String) {
        val uri = Uri.parse("package:" + ctx.packageName)
        runCatching { ctx.startActivity(Intent(action, uri)) }
            .recoverCatching { ctx.startActivity(Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }
    }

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
                Text("Diagnostics", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Done", color = accent) }
            }
            Text("Local system health & recovery controls. Zero telemetry is collected or sent.", color = Muted, fontSize = 12.sp)

            Panel(color = CardElevated) {
                Text("App & storage", fontWeight = FontWeight.Bold)
                DiagLine("Version", "v$version")
                DiagLine("Database schema", "Room v6 (SQLCipher)")
                DiagLine("Database size", "${dbSize / 1024} KB")
                DiagLine("Network permissions", "None", accent)
                DiagLine("Display refresh", "${refreshHz} Hz")
                DiagLine("Android SDK", "${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
                DiagLine("Active Focus Space", activeSpaceName ?: "None")
                DiagLine("NFC hardware", nfc.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() })
            }

            Panel(color = CardElevated) {
                Text("Services & permissions", fontWeight = FontWeight.Bold)
                DiagLine("Monitoring service", if (running) "Running" else "Stopped", if (running) accent else Amber)
                DiagLine("Usage access", if (usage) "Granted" else "Missing", if (usage) accent else Amber)
                DiagLine("Display over apps", if (overlay) "Granted" else "Missing", if (overlay) accent else Amber)
                DiagLine("Short-form guard", if (access) "Connected" else "Off", if (access) accent else Muted)
                DiagLine(
                    "Child Protection",
                    when {
                        !childProtectOn -> "Off"
                        access -> "Active"
                        else -> "Needs Accessibility"
                    },
                    when {
                        !childProtectOn -> Muted
                        access -> accent
                        else -> Amber
                    }
                )
                DiagLine("Notifications", if (notify) "Allowed" else "Blocked", if (notify) accent else Amber)
            }

            Panel(color = CardElevated) {
                Text("Permission recovery", fontWeight = FontWeight.Bold)
                if (!usage) OutlinedButton({ openSetting(Settings.ACTION_USAGE_ACCESS_SETTINGS) }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Restore Usage access", color = accent)
                }
                if (!overlay) OutlinedButton({ openSetting(Settings.ACTION_MANAGE_OVERLAY_PERMISSION) }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Restore Display over apps", color = accent)
                }
                if (!notify) OutlinedButton({ openSetting(Settings.ACTION_APP_NOTIFICATION_SETTINGS) }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Restore Notifications", color = accent)
                }
                OutlinedButton({ openSetting(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Review battery optimization", color = Primary)
                }
            }
        }
    }
}

@Composable
private fun DiagLine(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color = Primary) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), color = SecondaryText, fontSize = 13.sp)
        Text(value, style = Counter, color = valueColor, fontSize = 12.sp)
    }
}
