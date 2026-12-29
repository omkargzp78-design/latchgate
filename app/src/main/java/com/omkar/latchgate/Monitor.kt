package com.omkar.latchgate

import android.app.*
import android.app.usage.*
import android.content.*
import android.graphics.PixelFormat
import android.os.*
import android.provider.Settings
import android.view.*
import androidx.compose.material3.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.*
import androidx.savedstate.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private class WindowOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry
    private val state = SavedStateRegistryController.create(this)
    override val savedStateRegistry get() = state.savedStateRegistry
    override val viewModelStore = ViewModelStore()
    init {
        state.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }
}

class Monitor : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Mutex()
    private var overlay: ComposeView? = null
    private var owner: WindowOwner? = null
    private var current = ""
    private var cursor = 0L
    private var expires = false
    private var lastTimer = -1L
    private var paused = true
    private var options = Preferences()
    private var schedules = emptyList<Routine>()
    private var spaces = emptyList<SpaceScheduleInput>()
    private var overrideTier: Tier? = null
    private val pill by lazy { SessionPill(this) }
    private var allowed = emptyMap<String, Target>()
    private var cachedHomePkg: String? = null
    private var lastAllowedRefreshMs = 0L
    private lateinit var repo: Repository
    private val awake = MutableStateFlow(false)
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> { awake.value = false; clear() }
                Intent.ACTION_SCREEN_ON -> {
                    awake.value = true
                    if (::repo.isInitialized && System.currentTimeMillis() - lastAllowedRefreshMs > 300_000L) {
                        lastAllowedRefreshMs = System.currentTimeMillis()
                        scope.launch {
                            allowed = withContext(Dispatchers.IO) { blockable().associateBy { it.pkg } }
                            cachedHomePkg = withContext(Dispatchers.IO) {
                                packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
                            }
                        }
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    awake.value = true
                    if (::repo.isInitialized && !paused) scope.launch {
                        val now = System.currentTimeMillis()
                        if (repo.dao.events(now - 3000).first().none { it.type == EventType.PHONE_UNLOCK })
                            repo.dao.record(Impulse(type = EventType.PHONE_UNLOCK, timestamp = now))
                    }
                }
            }
        }
    }

    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") stopSelf()
        return START_STICKY
    }

    private fun notification(message: String): Notification {
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        val stop = PendingIntent.getService(this, 1, Intent(this, Monitor::class.java).setAction("stop"), flags)
        return Notification.Builder(this, "focus").setContentTitle("LatchGate").setContentText(message)
            .setSmallIcon(R.drawable.latch).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?, "Stop monitoring", stop).build()).build()
    }

    private fun status(text: String) { getSystemService(NotificationManager::class.java).notify(42, notification(text)) }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("focus", "App monitoring", NotificationManager.IMPORTANCE_LOW)
        )
        startForeground(42, notification("Starting shields"))
        Signals.running.value = true
        TileSync.refresh(this)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(receiver, filter)
        awake.value = getSystemService(PowerManager::class.java).isInteractive
        scope.launch {
            repo = (application as LatchApp).repository.await()
            repo.watch("monitor")
            allowed = withContext(Dispatchers.IO) { blockable().associateBy { it.pkg } }
            cachedHomePkg = withContext(Dispatchers.IO) {
                packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
            }
            lastAllowedRefreshMs = System.currentTimeMillis()
            cursor = System.currentTimeMillis()
            launch {
                repo.dao.focusSpaces().collect { list ->
                    spaces = list.map { it.toScheduleInput() }
                }
            }
            launch {
                repo.preferences.collect {
                    options = it
                    schedules = it.routines()
                    feedbackMode = it.number("haptics").toInt()
                    paused = it.paused
                    if (paused) clear()
                    if (lastTimer < 0) status(if (paused) "Shields paused" else "Monitoring active")
                }
            }
            launch {
                Signals.foreground.collect { pkg ->
                    val homePkg = cachedHomePkg
                    if (homePkg != null && pkg == homePkg) {
                        lock.withLock { clear() }
                    } else if (pkg in allowed && overlay == null && awake.value && !paused && !locked() && pkg != current) {
                        lock.withLock { inspect(pkg) }
                    }
                }
            }
            awake.collectLatest { on ->
                if (!on) return@collectLatest
                while (isActive) {
                    if (!usageAllowed() || !Settings.canDrawOverlays(this@Monitor)) { clear(); stopSelf(); break }
                    if (!paused && !locked()) {
                        val now = System.currentTimeMillis()
                        val pkg = withContext(Dispatchers.IO) {
                            val events = getSystemService(UsageStatsManager::class.java)
                                .queryEvents(cursor.coerceIn(now - 60000L, now), now)
                            val event = UsageEvents.Event()
                            var last: String? = null
                            while (events != null && events.hasNextEvent()) {
                                events.getNextEvent(event)
                                when (event.eventType) {
                                    1 -> last = event.packageName
                                    2 -> if (event.packageName == (last ?: current)) last = ""
                                    16, 17, 26 -> last = ""
                                }
                            }
                            last
                        }
                        cursor = now
                        lock.withLock { inspect(pkg ?: current) }
                    } else { clear(); cursor = System.currentTimeMillis() }
                    delay(if (expires) 850L else 1000L)
                }
            }
        }
    }

    private fun locked() = getSystemService(KeyguardManager::class.java).isKeyguardLocked

    private fun clear() {
        current = ""
        overrideTier = null
        pill.clear()
        expires = false
        hide()
        if (lastTimer >= 0) { lastTimer = -1; status(if (paused) "Shields paused" else "Monitoring active") }
    }

    private fun todayMinutesFor(pkg: String): Int? {
        if (!usageAllowed()) return null
        return runCatching {
            val start = dayStart()
            val now = System.currentTimeMillis()
            val events = getSystemService(UsageStatsManager::class.java).queryEvents(start, now) ?: return null
            val evt = UsageEvents.Event()
            var openedAt: Long? = null
            var total = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(evt)
                when (evt.eventType) {
                    1 -> if (evt.packageName == pkg && openedAt == null) openedAt = evt.timeStamp
                    2 -> if (evt.packageName == pkg && openedAt != null) {
                        total += (evt.timeStamp - openedAt!!).coerceAtLeast(0L)
                        openedAt = null
                    }
                    16, 17, 26 -> if (openedAt != null) {
                        total += (evt.timeStamp - openedAt!!).coerceAtLeast(0L)
                        openedAt = null
                    }
                }
            }
            if (openedAt != null) total += (now - openedAt!!).coerceAtLeast(0L)
            (total / 60_000L).toInt()
        }.getOrNull()
    }

    private suspend fun inspect(pkg: String) {
        val changed = pkg != current
        if (changed) { clear(); current = pkg }
        val target = allowed[pkg] ?: return
        val nowDt = java.time.LocalDateTime.now()
        val activeSpace = resolveActiveSpace(spaces, options.number("activeSpaceOverride"), nowDt)
        val spaceMode = activeSpace?.let { parseAppPolicies(it.appPolicies)[pkg] }
        val spaceTier = spaceMode?.let { effectiveTierForSpace(it, activeSpace.sentenceGateEnabled) }
        val bedtimeTier = if (options.bedtimeConfig().shouldRestrict(pkg, nowDt)) Tier.SENTENCE_ONLY else null
        val tier = spaceTier ?: schedules.tierFor(pkg, nowDt) ?: bedtimeTier
        val boundary = tier != overrideTier
        overrideTier = tier
        if (boundary) hide()
        if ((!changed && !expires && !boundary) || overlay != null) return
        val dao = repo.dao
        val saved = dao.rule(pkg)
        val base = saved ?: Rule(pkg, target.label)
        if (tier != null && saved == null) dao.ensure(base)
        val r = if (tier == null) base else base.copy(frictionTier = tier)
        if (current != pkg || paused || locked() || !awake.value) return
        val home = packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
        if (pkg == home?.activityInfo?.packageName || pkg == getSystemService(android.telecom.TelecomManager::class.java).defaultDialerPackage) {
            clear()
            return
        }
        val left = r.remaining(this)
        if (changed && r.isSocialTracked && left <= 0) {
            dao.record(Impulse(type = EventType.SOCIAL_INTERCEPTED, packageName = pkg))
        }
        if (r.frictionTier == Tier.FREE) {
            if (expires) { pill.clear(); expires = false; lastTimer = -1; status("Monitoring active") }
            return
        }
        if (left > 0) {
            expires = true
            val seconds = (left + 999) / 1000
            if (seconds != lastTimer) {
                lastTimer = seconds
                pill.tick(target.label, seconds, options, accentArgbFor(options))
                status("Session · %02d:%02d".format(seconds / 60, seconds % 60))
            }
            return
        }
        val ended = expires
        expires = false
        if (ended) { pill.clear(); lastTimer = -1; status("Session ended") }
        val prefs = repo.preferences.first()
        val now = System.currentTimeMillis()
        val todayMs = dayStart()
        val todayKey = java.time.LocalDate.now().toString()
        val savedDayKey = prefs.option("dayKey/$pkg")
        val sameDay = if (savedDayKey.isNotEmpty()) savedDayKey == todayKey else prefs.number("day/$pkg") == todayMs
        val thresholds = AdaptiveThresholds.parse(r.customAdaptive) ?: prefs.adaptiveThresholds()
        val attemptResult = nextAdaptiveAttempt(
            previousEffective = prefs.number("attempt/$pkg").toInt(),
            previousRawOpens = prefs.number("rawOpens/$pkg").toInt().takeIf { it > 0 } ?: prefs.number("attempt/$pkg").toInt(),
            lastVisitMillis = prefs.number("lastVisit/$pkg"),
            sameDay = sameDay,
            nowMillis = now,
            thresholds = thresholds
        )
        repo.update {
            it.set("attempt/$pkg", attemptResult.effectiveAttempt)
                .set("rawOpens/$pkg", attemptResult.rawDailyOpens)
                .set("lastVisit/$pkg", now)
                .set("day/$pkg", todayMs)
                .set("dayKey/$pkg", todayKey)
        }
        val todayEvents = dao.events(todayMs).first()
        val pomo = prefs.pomodoro()
        val quickEnd = prefs.number("end")
        val focusLeft = when {
            pomo.isActive && !pomo.isPaused -> ((pomo.remainingMillis(now) + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
            quickEnd > now -> ((quickEnd - now + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
            else -> null
        }
        val minsToday = withContext(Dispatchers.IO) { todayMinutesFor(pkg) }
        val realityStats = RealityStats(
            appName = r.appName,
            opensToday = attemptResult.rawDailyOpens,
            minutesToday = minsToday,
            unlocksToday = todayEvents.count { it.type == EventType.PHONE_UNLOCK },
            shortFormToday = todayEvents.count { it.type == EventType.SHORT_FORM_BLOCKED },
            activeFocusMinutesLeft = focusLeft
        )
        val c = Challenge(
            rule = r,
            prefs = prefs,
            events = todayEvents,
            pass = dao.nextPass(),
            attempt = attemptResult.effectiveAttempt,
            expired = ended,
            realityStats = realityStats
        )
        if (pkg != current || paused || locked() || !awake.value || !Settings.canDrawOverlays(this)) return
        show(c)
    }

    private fun show(c: Challenge) {
        val window = getSystemService(WindowManager::class.java)
        val holder = WindowOwner()
        owner = holder
        val view = ComposeView(this)
        overlay = view
        var busy = false
        fun bail() {
            if (busy || overlay !== view) return
            busy = true
            runCatching { startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            hide()
            if (c.rule.isSocialTracked) scope.launch {
                repo.dao.record(Impulse(type = EventType.SOCIAL_BAILED, packageName = c.rule.packageName))
            }
        }
        val accent = accentFor(c.prefs)
        val reduced = c.prefs.on("reduced")
        val dotMatrix = c.prefs.on("dotMatrix")
        view.setViewTreeLifecycleOwner(holder)
        view.setViewTreeSavedStateRegistryOwner(holder)
        view.setViewTreeViewModelStoreOwner(holder)
        view.setContent {
            CompositionLocalProvider(LocalAccent provides accent, LocalReducedMotion provides reduced, LocalDotMatrix provides dotMatrix) {
                MaterialTheme(colorScheme = darkColorScheme(primary = accent, onPrimary = Color.Black, onBackground = Primary, background = Color.Black)) {
                    CompositionLocalProvider(LocalContentColor provides Primary) {
                        Gate(
                            c,
                            ::bail,
                            onIntention = { label, plannedMins ->
                                scope.launch {
                                    repo.dao.recordIntention(
                                        IntentionEntry(
                                            packageName = c.rule.packageName,
                                            appName = c.rule.appName,
                                            reason = label,
                                            plannedMinutes = plannedMins
                                        )
                                    )
                                    if (plannedMins > 0) {
                                        scheduleIntentionReminder(this@Monitor, c.rule.appName, label, plannedMins)
                                    }
                                }
                            }
                        ) { mins, reason ->
                            if (!busy && overlay === view) {
                                busy = true
                                scope.launch {
                                    val granted = repo.dao.enter(c.rule.packageName, mins, boot())
                                    if (granted && reason != null) repo.update { it.daily("reason$reason", java.time.LocalDate.now(), 1) }
                                    if (granted) repo.syncWidgets()
                                    if (overlay === view) {
                                        if (granted) { view.pulse(Feedback.Confirm); expires = true }
                                        hide()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        val params = WindowManager.LayoutParams(
            -1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_SECURE, PixelFormat.TRANSLUCENT
        )
        @Suppress("DEPRECATION")
        params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        runCatching { window.addView(view, params) }.onFailure { hide() }
    }

    private fun hide() {
        val v = overlay ?: return
        overlay = null
        runCatching { getSystemService(WindowManager::class.java).removeViewImmediate(v) }
        v.disposeComposition()
        v.setViewTreeLifecycleOwner(null)
        v.setViewTreeSavedStateRegistryOwner(null)
        v.setViewTreeViewModelStoreOwner(null)
        owner?.registry?.currentState = Lifecycle.State.DESTROYED
        owner?.viewModelStore?.clear()
        owner = null
    }

    override fun onDestroy() {
        Signals.running.value = false
        TileSync.refresh(this)
        scope.cancel()
        pill.clear()
        hide()
        runCatching { unregisterReceiver(receiver) }
        super.onDestroy()
    }
}
