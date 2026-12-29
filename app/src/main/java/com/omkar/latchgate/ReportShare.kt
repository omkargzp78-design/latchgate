package com.omkar.latchgate

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private fun formatDurationReport(ms: Long): String {
    val min = ms / 60_000L
    return when {
        min >= 60 -> "${min / 60}h ${min % 60}m"
        min > 0 -> "${min}m"
        ms > 0 -> "<1m"
        else -> "0m"
    }
}

/**
 * Renders a privacy-conscious 1080×1350 pure-OLED weekly summary PNG on-device
 * and shares it only on explicit user action via a non-exported FileProvider.
 */
fun shareWeeklyReportImage(
    context: Context,
    report: WeeklyReportData,
    accentArgb: Int,
    hideAppNames: Boolean,
    appLabelFor: (String) -> String
): Boolean {
    return runCatching {
        val w = 1080
        val h = 1350
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        c.drawColor(Color.BLACK)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#1C1C21")
        }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0A0A0D") }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F5F7")
            textSize = 56f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9999A4")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F5F7")
            textSize = 60f
            typeface = Typeface.MONOSPACE
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C4C4CE")
            textSize = 30f
        }

        val fmt = DateTimeFormatter.ofPattern("MMM d")
        c.drawText("LATCHGATE · WEEKLY REPORT", 72f, 108f, labelPaint)
        c.drawText("${report.startDate.format(fmt)} – ${report.endDate.format(fmt)}", 72f, 178f, titlePaint)
        c.drawRoundRect(RectF(72f, 206f, 220f, 214f), 4f, 4f, accentPaint)

        fun drawTile(x: Float, y: Float, tw: Float, th: Float, label: String, value: String, sub: String, vColor: Int) {
            val rect = RectF(x, y, x + tw, y + th)
            c.drawRoundRect(rect, 28f, 28f, cardPaint)
            c.drawRoundRect(rect, 28f, 28f, borderPaint)
            c.drawText(label, x + 32f, y + 54f, labelPaint)
            valuePaint.color = vColor
            c.drawText(value, x + 32f, y + 132f, valuePaint)
            c.drawText(sub, x + 32f, y + 178f, bodyPaint)
        }

        val tw = 456f
        val th = 210f
        drawTile(72f, 260f, tw, th, "FOCUS MINUTES", "${report.totalFocusMinutes}m", "${report.completedPomodoroCycles} Pomodoro cycles", accentArgb)
        drawTile(552f, 260f, tw, th, "HABIT RATE", "${report.habitCompletionPercent}%", "${report.habitsCompleted} completed", Color.parseColor("#F5F5F7"))
        drawTile(72f, 496f, tw, th, "PASSES", "+${report.passesEarned} / -${report.passesSpent}", "${report.minutesEarned}m earned · ${report.minutesSpent}m spent", accentArgb)
        drawTile(
            552f, 496f, tw, th, "GATE BAILOUTS", "${report.gateBailouts}",
            "Longest focus ${if (report.longestFocusMinutes > 0) "${report.longestFocusMinutes}m" else "—"}",
            Color.parseColor("#F5F5F7")
        )

        var y = 768f
        val bestRect = RectF(72f, y, 1008f, y + 168f)
        c.drawRoundRect(bestRect, 28f, 28f, cardPaint)
        c.drawRoundRect(bestRect, 28f, 28f, borderPaint)
        c.drawText("HIGHLIGHTS", 104f, y + 54f, labelPaint)
        val bestDayText = report.mostProductiveDay?.dayOfWeek?.getDisplayName(TextStyle.FULL, Locale.ENGLISH) ?: "No activity yet"
        c.drawText("Most productive day: $bestDayText", 104f, y + 104f, bodyPaint)
        val stText = report.screenTimeMs?.let { formatDurationReport(it) } ?: "Usage access off"
        c.drawText("Screen time (est.): $stText", 104f, y + 144f, bodyPaint)
        y += 200f

        if (!hideAppNames && report.topDistractingApps.isNotEmpty()) {
            val dRect = RectF(72f, y, 1008f, y + 180f)
            c.drawRoundRect(dRect, 28f, 28f, cardPaint)
            c.drawRoundRect(dRect, 28f, 28f, borderPaint)
            c.drawText("MOST DISTRACTING (EST.)", 104f, y + 50f, labelPaint)
            report.topDistractingApps.take(3).forEachIndexed { idx, (pkg, ms) ->
                c.drawText("${idx + 1}. ${appLabelFor(pkg).take(26)} · ${formatDurationReport(ms)}", 104f, y + 94f + idx * 36f, bodyPaint)
            }
            y += 208f
        } else if (report.observations.isNotEmpty()) {
            val oRect = RectF(72f, y, 1008f, y + 200f)
            c.drawRoundRect(oRect, 28f, 28f, cardPaint)
            c.drawRoundRect(oRect, 28f, 28f, borderPaint)
            c.drawText("FACTUAL NOTES", 104f, y + 50f, labelPaint)
            report.observations.take(3).forEachIndexed { idx, line ->
                c.drawText("• ${line.take(48)}", 104f, y + 98f + idx * 42f, bodyPaint)
            }
            y += 224f
        }

        labelPaint.textSize = 22f
        c.drawText("GENERATED ON-DEVICE · ZERO CLOUD · ZERO TELEMETRY", 72f, 1296f, labelPaint)

        val dir = File(context.cacheDir, "reports").apply {
            mkdirs()
            listFiles()?.forEach { it.delete() }
        }
        val outFile = File(dir, "latchgate-weekly-${report.endDate}.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.reports", outFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share weekly report"))
        true
    }.getOrDefault(false)
}
