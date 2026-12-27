package com.omkar.latchgate

import android.app.*
import android.app.usage.*
import android.content.*
import android.os.*
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.work.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.time.*
import java.util.concurrent.TimeUnit

fun Preferences.option(key: String) = runCatching { JSONObject(extra).optString(key, "") }.getOrDefault("")
fun Preferences.set(key: String, value: Any) = copy(extra = runCatching { JSONObject(extra) }.getOrDefault(JSONObject()).put(key, value).toString())
fun Preferences.on(key: String) = option(key) == "true"
fun Preferences.number(key: String) = option(key).toLongOrNull() ?: 0L
fun Preferences.pomodoro(): PomodoroState = PomodoroState.parse(option("pomodoro"))
fun Preferences.savePomodoro(state: PomodoroState) = set("pomodoro", state.serialize())

fun dayStart(date: LocalDate = LocalDate.now()) = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
fun Context.boot() = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1)
fun Rule.remaining(context: Context): Long = if (bootCount >= 0 && bootCount == context.boot())
    activePassExpiresAt - android.os.SystemClock.elapsedRealtime() else wallExpiry - System.currentTimeMillis()

@Suppress("DEPRECATION")
fun Context.usageAllowed() = getSystemService(AppOpsManager::class.java).checkOpNoThrow(
    AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName
) == AppOpsManager.MODE_ALLOWED

data class Target(val pkg: String, val label: String)
fun Context.blockable(): List<Target> {
    val pm = packageManager
    val safe = mutableSetOf(
        packageName, "android", "com.android.systemui", "com.android.settings",
        "com.android.phone", "com.android.dialer", "com.google.android.dialer", "com.android.packageinstaller",
        "com.android.permissioncontroller", "com.google.android.packageinstaller", "com.google.android.permissioncontroller"
    )
    getSystemService(TelecomManager::class.java).defaultDialerPackage?.let { safe.add(it) }
    listOf(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), Intent(Intent.ACTION_DIAL),
        Intent(Settings.ACTION_SETTINGS), Intent(Intent.ACTION_VIEW).setDataAndType(
            android.net.Uri.parse("content://local/file.apk"), "application/vnd.android.package-archive"
        )
    ).forEach { intent ->
        pm.queryIntentActivities(intent, 0).forEach { safe.add(it.activityInfo.packageName) }
    }
    return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .filter { it.activityInfo.packageName !in safe && !Regex("(^|[.])(launcher[0-9]*|settings|packageinstaller|dialer|systemui|incallui)([.]|$)").containsMatchIn(it.activityInfo.packageName) }
        .map { Target(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
}

object Signals {
    val access = kotlinx.coroutines.flow.MutableStateFlow(false)
    val running = kotlinx.coroutines.flow.MutableStateFlow(false)
    val foreground = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 8)
}

val sources = listOf("Focus Timer", "Good Apps", "Health", "Dev / NFC", "Manual")
val tiers = listOf("Habit + Gate", "Sentence Only", "3s Bump", "Free")
val tones = listOf("Dynamic Live Stats", "Reality Check", "Mild Self-Roast", "Custom")
val shorts = mapOf(
    "com.google.android.youtube" to "YouTube Shorts",
    "com.instagram.android" to "Instagram Reels",
    "com.snapchat.android" to "Snapchat Spotlight"
)

private fun scheduleFocusWork(context: Context, delayMillis: Long, workName: String = "focus") {
    val safeDelay = delayMillis.coerceAtLeast(1000L)
    WorkManager.getInstance(context).enqueueUniqueWork(
        workName,
        ExistingWorkPolicy.REPLACE,
        OneTimeWorkRequestBuilder<FocusWorker>().setInitialDelay(safeDelay, TimeUnit.MILLISECONDS).build()
    )
}

private fun gentlePulse(context: Context, prefs: Preferences) {
    if (!prefs.on("buzz")) return
    @Suppress("DEPRECATION")
    runCatching {
        context.getSystemService(Vibrator::class.java)
            .vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}

suspend fun Repository.finishFocus(context: Context? = null) {
    val now = System.currentTimeMillis()
    val p = preferences.first()
    var changed = false

    val end = p.number("end")
    if (end in 1..now) {
        val id = p.number("focus")
        if (id == 0L) dao.award("focus/$end", 15)
        else dao.byId(id)?.let { dao.advance(id, it.targetValue, dayStart()) }
        update {
            if (it.number("end") != end) it else {
                val cleared = it.set("end", 0)
                val minutes = it.number("focusLength").toInt()
                if (minutes <= 0) cleared else cleared.daily(
                    "bestFocus",
                    Instant.ofEpochMilli(end).atZone(ZoneId.systemDefault()).toLocalDate(),
                    minutes,
                    true
                )
            }
        }
        context?.let { gentlePulse(it, p) }
        changed = true
    }

    val pomo = p.pomodoro()
    val transition = reconcilePomodoro(pomo, now)
    if (transition.phaseFinished != null) {
        if (transition.awardReason != null && transition.awardMinutes > 0) {
            dao.award(transition.awardReason, transition.awardMinutes)
        }
        update { current ->
            val withBest = if (transition.focusLengthCompleted > 0) {
                current.daily(
                    "bestFocus",
                    Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate(),
                    transition.focusLengthCompleted,
                    true
                )
            } else current
            if (withBest.pomodoro().sessionId == pomo.sessionId &&
                withBest.pomodoro().phase == pomo.phase &&
                withBest.pomodoro().currentCycle == pomo.currentCycle
            ) withBest.savePomodoro(transition.state) else withBest
        }
        if (context != null) {
            gentlePulse(context, p)
            if (transition.state.isActive && !transition.state.isPaused) {
                scheduleFocusWork(context, transition.state.phaseEndMillis - now, "pomodoro")
            } else {
                WorkManager.getInstance(context).cancelUniqueWork("pomodoro")
            }
        }
        changed = true
    }

    if (changed) syncWidgets()
}

class FocusWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        (applicationContext as LatchApp).repository.await().finishFocus(applicationContext)
        return Result.success()
    }
}

suspend fun Repository.focus(context: Context, habit: Habit?, quickMinutes: Int = 25) {
    val minutes = habit?.targetValue ?: quickMinutes.coerceIn(1, 120)
    val end = System.currentTimeMillis() + minutes * 60_000L
    update {
        val base = if (habit == null) it.set("quickMinutes", minutes) else it
        base.set("end", end).set("focus", habit?.id ?: 0).set("focusLength", minutes)
    }
    scheduleFocusWork(context, minutes * 60_000L, "focus")
    syncWidgets()
}

suspend fun Repository.cancelFocus(context: Context) {
    update { it.set("end", 0).set("focus", 0) }
    WorkManager.getInstance(context).cancelUniqueWork("focus")
    syncWidgets()
}

suspend fun Repository.beginPomodoro(
    context: Context,
    focusMinutes: Int,
    shortBreakMinutes: Int,
    longBreakMinutes: Int,
    totalCycles: Int,
    label: String
) {
    val now = System.currentTimeMillis()
    val state = startPomodoro(focusMinutes, shortBreakMinutes, longBreakMinutes, totalCycles, label, now)
    update {
        it.savePomodoro(state)
            .set("pomoFocus", state.focusMinutes)
            .set("pomoShort", state.shortBreakMinutes)
            .set("pomoLong", state.longBreakMinutes)
            .set("pomoCycles", state.totalCycles)
    }
    scheduleFocusWork(context, state.phaseEndMillis - now, "pomodoro")
    syncWidgets()
}

suspend fun Repository.togglePomodoroPause(context: Context) {
    val now = System.currentTimeMillis()
    val current = preferences.first().pomodoro()
    if (!current.isActive) return
    val next = if (current.isPaused) resumePomodoro(current, now) else pausePomodoro(current, now)
    update { it.savePomodoro(next) }
    if (next.isPaused) WorkManager.getInstance(context).cancelUniqueWork("pomodoro")
    else scheduleFocusWork(context, next.phaseEndMillis - now, "pomodoro")
    syncWidgets()
}

suspend fun Repository.skipPomodoro(context: Context) {
    val now = System.currentTimeMillis()
    val current = preferences.first().pomodoro()
    val transition = skipPomodoroPhase(current, now)
    update { it.savePomodoro(transition.state) }
    if (transition.state.isActive && !transition.state.isPaused) {
        scheduleFocusWork(context, transition.state.phaseEndMillis - now, "pomodoro")
    } else {
        WorkManager.getInstance(context).cancelUniqueWork("pomodoro")
    }
    syncWidgets()
}

suspend fun Repository.endPomodoro(context: Context) {
    update { it.savePomodoro(PomodoroState()) }
    WorkManager.getInstance(context).cancelUniqueWork("pomodoro")
    syncWidgets()
}

suspend fun Repository.refresh(context: Context) {
    val start = dayStart()
    dao.reset(start)
    if (!context.usageAllowed()) {
        syncWidgets()
        return
    }
    val usage = context.getSystemService(UsageStatsManager::class.java)
    val habits = dao.habits().first().filter { it.category == Category.GOOD_APP && !it.isCompletedToday }
    val now = System.currentTimeMillis()
    val events = usage.queryEvents(start, now) ?: return
    val evt = UsageEvents.Event()
    val opened = mutableMapOf<String, Long>()
    val totals = mutableMapOf<String, Long>()
    val unlocks = dao.events(start).first().filter { it.type == EventType.PHONE_UNLOCK }.map { it.timestamp }.toMutableList()
    while (events.hasNextEvent()) {
        events.getNextEvent(evt)
        val pkg = evt.packageName ?: continue
        when (evt.eventType) {
            1 -> opened.putIfAbsent(pkg, evt.timeStamp)
            2 -> opened.remove(pkg)?.let { totals[pkg] = (totals[pkg] ?: 0L) + (evt.timeStamp - it).coerceAtLeast(0L) }
            // Close active apps on screen-off / keyguard / device shutdown events to prevent phantom usage.
            16, 17, 26 -> {
                opened.forEach { (openPkg, since) ->
                    totals[openPkg] = (totals[openPkg] ?: 0L) + (evt.timeStamp - since).coerceAtLeast(0L)
                }
                opened.clear()
            }
            18 -> if (unlocks.none { kotlin.math.abs(it - evt.timeStamp) < 3000 }) {
                dao.record(Impulse(type = EventType.PHONE_UNLOCK, timestamp = evt.timeStamp))
                unlocks.add(evt.timeStamp)
            }
        }
    }
    var updatedAny = false
    habits.forEach { h ->
        val pkg = h.targetPackageName ?: return@forEach
        val openSince = opened[pkg]
        val time = (totals[pkg] ?: 0L) + if (openSince != null) (now - openSince).coerceAtLeast(0L) else 0L
        if (dao.advance(h.id, (time / 60000L).toInt(), start)) updatedAny = true
    }
    if (updatedAny) syncWidgets()
}
