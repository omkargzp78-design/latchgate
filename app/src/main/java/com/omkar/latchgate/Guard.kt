package com.omkar.latchgate

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.os.SystemClock
import kotlinx.coroutines.*

// Two unexpected restarts in ten seconds trigger a persistent fail-open state.
suspend fun Repository.watch(key:String) {
    val now=System.currentTimeMillis()
    update {
        val rapid=now-it.number(key) in 0..10000
        it.set(key,it.number(key+"Last")).set(key+"Last",now).copy(paused=it.paused || rapid)
    }
}

class DoomscrollAccessibilityService:AccessibilityService() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val last=mutableMapOf<String,Long>()
    private val lastAdult=mutableMapOf<String,Long>()
    private var prefs:Preferences?=null
    private var customBlocked:Set<String> = emptySet()
    private var customAllow:Set<String> = emptySet()
    private var repo:Repository?=null
    private val ids=mapOf(
        "com.google.android.youtube" to listOf("reel_watch_player","reel_player_page_container"),
        "com.instagram.android" to listOf("clips_viewer_view_pager","clips_viewer_video_layout"),
        "com.snapchat.android" to listOf("spotlight_video_player","spotlight_view_pager")
    )

    override fun onServiceConnected() {
        scope.launch {
            withContext(Dispatchers.IO) { AdultBlocklistStore.ensureLoaded(this@DoomscrollAccessibilityService) }
            val data=(application as LatchApp).repository.await()
            data.watch("guard")
            repo=data
            Signals.access.value=true
            data.preferences.collect {
                prefs=it
                customBlocked=parseDomainCsv(it.option("childProtectCustomBlocked"))
                customAllow=parseDomainCsv(it.option("childProtectAllowlist"))
            }
        }
    }
    override fun onAccessibilityEvent(event:AccessibilityEvent?) {
        val p=prefs ?: return
        if(p.paused || event==null) return
        val pkg=event.packageName?.toString() ?: return
        if(event.eventType==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && Signals.running.value)
            Signals.foreground.tryEmit(pkg)
        val now=SystemClock.elapsedRealtime()

        // 1. Optional Child Protection browser URL-bar domain check (OFF by default, host-only in memory).
        val barIds=browserUrlBars[pkg]
        if(barIds!=null && p.on("childProtectOn") && p.on("childProtectNoticeSeen") && now-(lastAdult[pkg] ?: -5000L)>=3000L) {
            val matched=runCatching {
                val root=rootInActiveWindow ?: return@runCatching false
                if(root.packageName?.toString()!=pkg) return@runCatching false
                val builtin=AdultBlocklistStore.builtinHashes(this)
                val imported=AdultBlocklistStore.importedHashes(this)
                barIds.any { id ->
                    root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").any { node ->
                        if(!node.isVisibleToUser || node.isFocused) return@any false
                        val raw=node.text?.toString() ?: return@any false
                        evaluateUrlBarDomain(raw, builtin, imported, customBlocked, customAllow).blocked
                    }
                }
            }.getOrDefault(false)
            if(matched) {
                lastAdult[pkg]=now
                val goHome=p.number("childProtectAction")==0L
                val acted=performGlobalAction(GLOBAL_ACTION_BACK)
                if(goHome) {
                    scope.launch {
                        delay(120L)
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    }
                }
                if(acted || goHome) {
                    AdultBlocklistStore.notifyBlocked(this)
                    scope.launch { repo?.dao?.record(Impulse(type=EventType.ADULT_SITE_BLOCKED,packageName=pkg)) }
                }
                return
            }
        }

        // 2. Optional short-form video auto-exit guard.
        val targets=ids[pkg] ?: return
        if(!p.on(pkg)) return
        if(now-(last[pkg] ?: -5000L)<4000L) return
        val detected=runCatching {
            val root=rootInActiveWindow ?: return
            root.packageName?.toString()==pkg && targets.any { id ->
                root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").any { it.isVisibleToUser }
            }
        }.getOrDefault(false)
        if(detected && performGlobalAction(GLOBAL_ACTION_BACK)) {
            last[pkg]=now
            scope.launch { repo?.dao?.record(Impulse(type=EventType.SHORT_FORM_BLOCKED,packageName=pkg)) }
        }
    }
    override fun onInterrupt() {}
    override fun onDestroy() {
        Signals.access.value=false
        scope.cancel()
        super.onDestroy()
    }
}
