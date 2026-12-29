package com.omkar.latchgate

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

private const val CHANNEL_INTENTION = "intentions"

fun scheduleIntentionReminder(context: Context, appName: String, reason: String, minutes: Int) {
    if (minutes <= 0) return
    val req = OneTimeWorkRequestBuilder<IntentionReminderWorker>()
        .setInitialDelay(minutes.toLong(), TimeUnit.MINUTES)
        .setInputData(workDataOf("app" to appName, "reason" to reason, "mins" to minutes))
        .build()
    WorkManager.getInstance(context.applicationContext)
        .enqueueUniqueWork("intention_reminder", ExistingWorkPolicy.REPLACE, req)
}

class IntentionReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) return Result.success()
        val app = inputData.getString("app") ?: "your app"
        val mins = inputData.getInt("mins", 5)
        runCatching {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_INTENTION, "Session nudges", NotificationManager.IMPORTANCE_DEFAULT)
            )
            val open = PendingIntent.getActivity(
                applicationContext, 7001,
                Intent(applicationContext, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = Notification.Builder(applicationContext, CHANNEL_INTENTION)
                .setSmallIcon(R.drawable.latch)
                .setContentTitle("Gentle check-in · $app")
                .setContentText("Your planned ${mins}m pause is up. Ready to wrap up?")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            nm.notify(7001, n)
        }
        return Result.success()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntentionLogSheet(
    repo: Repository,
    entries: List<IntentionEntry>,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }
    val fmt = remember { DateTimeFormatter.ofPattern("MMM d · HH:mm").withZone(ZoneId.systemDefault()) }

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Intentional Opens", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Done", color = accent) }
            }
            Text("Stored locally on your device. Delete any entry or clear all at any time.", color = Muted, fontSize = 12.sp)

            if (entries.isEmpty()) {
                Panel(color = CardElevated) {
                    Text("No intentions logged yet", fontWeight = FontWeight.SemiBold)
                    Text("Enable “Ask why before entry” in Settings → Shields to prompt for quick reasons and optional session durations.", color = SecondaryText, fontSize = 12.sp)
                }
            } else {
                OutlinedButton({ confirmClear = true }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("Clear all intentions", color = Coral)
                }
                entries.take(30).forEach { e ->
                    Panel(color = CardElevated) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${e.appName} · ${e.reason}", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    fmt.format(Instant.ofEpochMilli(e.timestamp)) +
                                        if (e.plannedMinutes > 0) " · Planned ${e.plannedMinutes}m" else "",
                                    color = Muted, fontSize = 11.sp
                                )
                            }
                            TextButton({ scope.launch { repo.dao.removeIntention(e.id) } }) { Text("Delete", color = Coral, fontSize = 11.sp) }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = CardBlack,
            title = { Text("Clear all intentions?") },
            text = { Text("Deletes your locally stored app-opening intention log.") },
            confirmButton = {
                TextButton({
                    confirmClear = false
                    scope.launch { repo.dao.clearAllIntentions() }
                }) { Text("Clear", color = Coral) }
            },
            dismissButton = { TextButton({ confirmClear = false }) { Text("Cancel", color = Primary) } }
        )
    }
}
