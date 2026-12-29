package com.omkar.latchgate

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

private fun shareMonthlyWrappedImage(context: Context, data: MonthlyWrappedData, accentArgb: Int, hideApp: Boolean): Boolean {
    return runCatching {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)
        val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0A0A0D") }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.parseColor("#1C1C21") }
        val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#9999A4"); textSize = 26f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.1f }
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5F5F7"); textSize = 58f; typeface = Typeface.DEFAULT_BOLD }
        val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb; textSize = 72f; typeface = Typeface.MONOSPACE }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C4C4CE"); textSize = 32f }

        c.drawText("LATCHGATE · MONTHLY WRAPPED", 72f, 112f, label)
        c.drawText(data.monthLabel, 72f, 184f, title)
        c.drawRoundRect(RectF(72f, 214f, 240f, 222f), 4f, 4f, accent)

        val hero = RectF(72f, 270f, 1008f, 520f)
        c.drawRoundRect(hero, 32f, 32f, card); c.drawRoundRect(hero, 32f, 32f, border)
        c.drawText("DEEP FOCUS (30 DAYS)", 110f, 332f, label)
        c.drawText(formatMinutesCompact(data.totalFocusMinutes), 110f, 434f, big)
        c.drawText("${data.completedSessions} completed sessions", 110f, 486f, body)

        val left = RectF(72f, 550f, 524f, 770f)
        val right = RectF(556f, 550f, 1008f, 770f)
        c.drawRoundRect(left, 32f, 32f, card); c.drawRoundRect(left, 32f, 32f, border)
        c.drawRoundRect(right, 32f, 32f, card); c.drawRoundRect(right, 32f, 32f, border)
        c.drawText("HABITS COMPLETED", 104f, 610f, label)
        c.drawText("${data.habitsCompleted}", 104f, 706f, big)
        c.drawText("GATE BAILOUTS", 588f, 610f, label)
        c.drawText("${data.gateBailouts}", 588f, 706f, big)

        val notes = RectF(72f, 800f, 1008f, 1180f)
        c.drawRoundRect(notes, 32f, 32f, card); c.drawRoundRect(notes, 32f, 32f, border)
        c.drawText("HIGHLIGHTS", 110f, 862f, label)
        var y = 924f
        data.bestDayLabel?.let { c.drawText("• Best focus day: $it", 110f, y, body); y += 52f }
        if (!hideApp && data.topDistractingApp != null) {
            c.drawText("• Top distracting app: ${data.topDistractingApp.first.take(20)}", 110f, y, body); y += 52f
        }
        data.highlights.take(3).forEach { line ->
            c.drawText("• ${line.take(44)}", 110f, y, body); y += 52f
        }

        label.textSize = 22f
        c.drawText("GENERATED ON-DEVICE · ZERO CLOUD · ZERO TELEMETRY", 72f, 1296f, label)

        val dir = File(context.cacheDir, "reports").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val file = File(dir, "latchgate-monthly-wrapped.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.reports", file)
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }, "Share Monthly Wrapped"))
        true
    }.getOrDefault(false)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyWrappedSheet(
    prefs: Preferences,
    data: MonthlyWrappedData,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    var hideApp by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf<String?>(null) }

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
                Column(Modifier.weight(1f)) {
                    Text("Monthly Wrapped", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text(data.monthLabel, color = Muted, fontSize = 12.sp)
                }
                TextButton(onClose) { Text("Done", color = accent) }
            }
            status?.let { Badge(it, accent) }
            Panel(color = CardElevated) {
                Text("30-day deep focus", color = Muted, fontSize = 12.sp)
                Text(formatMinutesCompact(data.totalFocusMinutes), style = Counter, fontSize = 36.sp, color = accent)
                Text(
                    "${data.completedSessions} ${if (data.completedSessions == 1) "session" else "sessions"} · " +
                        "${data.habitsCompleted} ${if (data.habitsCompleted == 1) "habit" else "habits"} · " +
                        "${data.gateBailouts} ${if (data.gateBailouts == 1) "bailout" else "bailouts"}",
                    color = SecondaryText, fontSize = 12.sp
                )
                data.bestDayLabel?.let { Text("Most focused day: $it", color = Primary, fontSize = 13.sp) }
            }
            if (data.highlights.isNotEmpty()) {
                Panel(color = CardElevated) {
                    Text("Highlights", fontWeight = FontWeight.Bold)
                    data.highlights.forEach { Text("• $it", color = SecondaryText, fontSize = 13.sp) }
                }
            }
            Panel(color = CardElevated) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Hide app names when sharing", Modifier.weight(1f), fontSize = 13.sp)
                    Switch(hideApp, { hideApp = it })
                }
                Button(
                    {
                        val ok = shareMonthlyWrappedImage(ctx, data, accentArgbFor(prefs), hideApp)
                        status = if (ok) "Wrapped card ready to share." else "Could not render image."
                    },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = androidx.compose.ui.graphics.Color.Black)
                ) { Text("Share Monthly Wrapped", fontWeight = FontWeight.Bold) }
            }
        }
    }
}
