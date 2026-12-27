package com.omkar.latchgate

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.time.*

import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import kotlin.math.roundToInt

@Composable
fun AccessGuard() {
    val ctx=LocalContext.current
    var disclosure by remember { mutableStateOf(false) }
    val active by Signals.access.collectAsState()
    Access("Accessibility",if(active) "Auto-Exit service connected" else "Optional short-form auto-exit",active) { disclosure=true }
    if(disclosure) AlertDialog(onDismissRequest={disclosure=false},title={Text("Allow short-form detection?")},
        text={Text("Android Accessibility lets LatchGate inspect the foreground app name and look for specific view IDs in YouTube, Instagram and Snapchat. When you enable a guard, LatchGate presses Back on detected short videos. It records the app and time locally. It does not read messages, typed text or passwords, or send data off your phone. You can turn it off in Accessibility settings at any time.")},
        confirmButton={TextButton({disclosure=false; runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }}) {Text("Agree & open settings")}},
        dismissButton={TextButton({disclosure=false}) {Text("Not now")}})
}

@Composable
fun Shields(repo:Repository,p:Preferences,targets:List<Target>,rules:List<Rule>,events:List<Impulse>) {
    val scope=rememberCoroutineScope()
    val ctx=LocalContext.current
    val active by Signals.access.collectAsState()
    val running by Signals.running.collectAsState()
    val ask=androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { ctx.startForegroundService(Intent(ctx,Monitor::class.java)) }
    var permissions by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        permissions=ctx.usageAllowed() && Settings.canDrawOverlays(ctx)
        onPauseOrDispose {}
    }
    fun set(key:String,value:Any) { scope.launch { repo.update { it.set(key,value) } } }
    var studio by rememberSaveable { mutableStateOf(false) }
    var test by remember { mutableStateOf<Challenge?>(null) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun closeSearch() {
        focus.clearFocus()
        searching=false
        query=""
    }
    androidx.activity.compose.BackHandler(enabled=searching) { closeSearch() }
    var edit by remember { mutableStateOf<Rule?>(null) }
    var limit by remember { mutableIntStateOf(12) }
    Column(Modifier.imePadding()) {
    if (!searching) {
    Panel {
        Text("Short-Form Doomscroll Guard",fontSize=18.sp)
        Text(when { p.paused -> "Paused"; active && shorts.keys.any { p.on(it) } -> "Auto-Exit Active"; else -> "Auto-Exit Off" },color=if(active && !p.paused) Mint else Muted)
        shorts.forEach { (pkg,label) ->
            HorizontalDivider(color=Untyped)
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                AppIcon(pkg)
                Text(label,Modifier.weight(1f))
                Switch(p.on(pkg),{set(pkg,it)})
            }
        }
        AccessGuard()
    }
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable {studio=!studio}) {
                Text("Sentence Gate Studio  ▾",fontSize=18.sp)
                Text(tones[p.number("tone").toInt()] + if(p.on("smart")) " · Escalation on" else "",fontSize=13.sp,color=Color.LightGray)
            }
            OutlinedButton({
                test=Challenge(Rule("com.instagram.android","Instagram"),p,events.filter {it.timestamp>=dayStart()},null,8,test=true)
            }) {Text("Test")}
        }
        if(studio) {
            Choices(tones,p.number("tone").toInt()) { set("tone",it) }
            if(p.number("tone")==3L) {
                var copy by remember { mutableStateOf(p.option("custom")) }
                OutlinedTextField(copy,{copy=it.take(240)},label={Text("Custom sentence")})
                TextButton({set("custom",copy)},enabled=copy.isNotBlank()) {Text(if(copy==p.option("custom")) "Saved" else "Save sentence")}
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Smart escalation",Modifier.weight(1f))
                Switch(p.on("smart"),{set("smart",it)})
            }
            Text("Sentence apps · 1–2 pause, 3–5 one sentence, 6+ two sentences",fontSize=13.sp,color=Color.LightGray)
        }
    }
    test?.let { Dialog({test=null},DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
        Gate(it,{test=null},{test=null})
    } }
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("App monitoring",Modifier.weight(1f))
            Switch(running,{
                if(!it) ctx.stopService(Intent(ctx,Monitor::class.java))
                else if(android.os.Build.VERSION.SDK_INT>=33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                    ask.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                else ctx.startForegroundService(Intent(ctx,Monitor::class.java))
            },enabled=permissions || running)
        }
        if(!permissions) Text("Enable Usage access and Display over apps in Today → Replay intro & permissions.",color=Amber)
        if(p.paused) Text("Master Pause is on.",color=Amber)
    }
    Text("APPS",color=Muted,modifier=Modifier.padding(vertical=8.dp))
    }
    Row(verticalAlignment=Alignment.CenterVertically) {
        OutlinedTextField(query,{query=it.take(100);limit=12},
            Modifier.weight(1f).onFocusChanged { if(it.isFocused) searching=true },
            placeholder={Text("Search apps")},singleLine=true,
            trailingIcon={ if(query.isNotEmpty()) TextButton({query="";limit=12}) {Text("Clear")} })
        if(searching) TextButton({closeSearch()}) { Text("Done") }
    }
    val search=remember(targets) { AppSearch(targets) }
    val filtered=remember(search,query,rules) {
        val saved=rules.associateBy { it.packageName }
        val results=search.matches(query).map { t ->
            saved[t.pkg]?.copy(appName=t.label) ?: Rule(t.pkg,t.label)
        }
        if(query.isBlank()) results.sortedBy { it.frictionTier.ordinal } else results
    }
    if(query.isNotBlank() && filtered.isEmpty()) Text("No close matches. Try fewer letters.",Modifier.padding(12.dp),color=Color.LightGray)
    filtered.take(limit).forEach { r ->
        Panel {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                AppIcon(r.packageName)
                Column(Modifier.weight(1f)) {
                    Text(r.appName,Modifier.fillMaxWidth().clickable { focus.clearFocus();edit=r },fontSize=17.sp)
                    Badge(if(r.isSocialTracked) "Social" else "Excluded",if(r.isSocialTracked) Coral else Muted) {
                        scope.launch { repo.dao.save(r.copy(isSocialTracked=!r.isSocialTracked)) }
                    }
                }
                Badge(tiers[r.frictionTier.ordinal],when(r.frictionTier) { Tier.HABIT_AND_GATE -> Mint; Tier.SENTENCE_ONLY -> Amber; else -> Color.LightGray }) {edit=r}
            }
        }
    }
    if(filtered.size>limit) TextButton({limit+=15}) {Text("More apps")}
    }
    edit?.let { r ->
        AlertDialog(onDismissRequest={edit=null},title={Text(r.appName)},text={ Column {
            tiers.forEachIndexed { i,label -> TextButton({
                scope.launch { repo.dao.save(r.copy(frictionTier=Tier.entries[i],activePassExpiresAt=0,wallExpiry=0)) }; edit=null
            }) {Text(label,color=if(i==r.frictionTier.ordinal) Mint else Primary)} }
        } },confirmButton={TextButton({edit=null}) { Text("Cancel") }})
    }
}

@Composable
fun Insights(repo:Repository,events:List<Impulse>,rules:List<Rule>,edit:()->Unit) {
    var avg by rememberSaveable { mutableStateOf(false) }
    val list=events.filter { avg || it.timestamp>=dayStart() }
    fun count(t:EventType)=list.count { it.type==t }
    fun value(n:Int)=if(avg) "%.1f".format(n/7.0) else n.toString()
    Row(verticalAlignment=Alignment.CenterVertically) {
        Text("Insights",Modifier.weight(1f),fontSize=25.sp,fontWeight=FontWeight.Bold)
        Choices(listOf("Today","7-Day Avg"),if(avg) 1 else 0) {avg=it==1}
    }
    Spacer(Modifier.height(15.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        listOf("Phone Unlocks","Short-Form","Social Taps").forEachIndexed { i,label ->
            val n=count(EventType.entries[i])
            Column(Modifier.weight(1f).heightIn(min=148.dp).background(CardBlack,RoundedCornerShape(16.dp))
                .border(Hairline,RoundedCornerShape(16.dp)).padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Icon(listOf(Glyphs.Lock,Glyphs.Shield,Glyphs.BarChart)[i],null,Modifier.align(Alignment.End),tint=Muted)
                Text(value(n),style=Counter,fontSize=26.sp,color=if(i==1) Coral else Primary)
                Text(label,fontSize=13.sp,lineHeight=16.sp)
                Text(when(i) {0 -> if(n==0) "No unlocks" else "Recorded";1 -> "Bounced";else -> if(rules.any {it.packageName.startsWith("com.whatsapp") && it.isSocialTracked}) "Tracked" else "Excl. WhatsApp"},fontSize=11.sp,color=Muted,lineHeight=14.sp)
            }
        }
    }
    val won=count(EventType.SOCIAL_BAILED)
    val lost=count(EventType.SOCIAL_OPENED)
    val ratio=won.toFloat()/(won+lost).coerceAtLeast(1)
    Panel {
        Text(if(won+lost==0) "No gate decisions yet" else "${(ratio*100).roundToInt()}% Impulse Win Rate",color=Mint,fontSize=18.sp)
        LinearProgressIndicator({ratio},Modifier.fillMaxWidth().height(11.dp).clip(CircleShape),color=Mint,trackColor=if(lost>0) Amber else Untyped)
        Row {Text("${value(won)} Bailed",Modifier.weight(1f),color=Mint);Text("${value(lost)} Opened",color=Amber)}
    }
    val hours=IntArray(24)
    list.filter {it.type==EventType.SOCIAL_INTERCEPTED || it.type==EventType.SHORT_FORM_BLOCKED}.forEach {
        hours[Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).hour]++
    }
    var selected by remember { mutableIntStateOf(-1) }
    val view=LocalView.current
    val peak=hours.maxOrNull() ?: 0
    fun hour(h:Int)="${if(h%12==0)12 else h%12}"+if(h<12)"A" else "P"
    Panel {
        Text("24-Hour Danger Heatmap",fontSize=18.sp)
        Text(when {
            selected>=0 -> "${hour(selected)} · ${value(hours[selected])} impulses"
            peak>0 -> "Peak · ${hour(hours.indexOf(peak))}"
            else -> "No impulses recorded"
        },color=Color.LightGray)
        fun pick(x:Float,w:Int) {
            val h=(x*24/w).toInt().coerceIn(0,23)
            if(selected!=h) view.pulse(Feedback.Tick)
            selected=h
        }
        Canvas(Modifier.fillMaxWidth().height(155.dp).pointerInput(Unit) {
            detectTapGestures { pick(it.x,size.width) }
        }.pointerInput(Unit) {
            detectDragGestures { change,_ -> pick(change.position.x,size.width) }
        }) {
            val step=size.width/24
            hours.forEachIndexed { i,n ->
                val f=n.toFloat()/peak.coerceAtLeast(1)
                val height=8.dp.toPx()+f*(size.height-8.dp.toPx())
                val color=when { selected==i -> Primary; n==0 -> Untyped; f>.8f -> Coral;else -> Amber.copy(.35f+.6f*f) }
                drawRoundRect(color,Offset(step*(i+.17f),size.height-height),Size(step*.66f,height),CornerRadius(3.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {listOf(0,6,12,18,23).forEach { Text(hour(it),color=Muted,fontSize=12.sp) }}
    }
    Box(Modifier.fillMaxWidth().padding(vertical=24.dp),contentAlignment=Alignment.Center) {
        Badge(if(rules.any { it.packageName.startsWith("com.whatsapp") && it.isSocialTracked }) "Excluded · Phone   ✎ Edit" else "Excluded · WhatsApp, Phone   ✎ Edit",Color.LightGray,edit)
    }
}
