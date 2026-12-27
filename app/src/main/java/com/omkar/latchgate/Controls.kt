package com.omkar.latchgate

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.*
import kotlinx.coroutines.*

import android.app.TimePickerDialog
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import org.json.JSONObject

val accentsUI=listOf(Mint,Color(0xFF55C7FF),Color(0xFFC7A1FF))
val intentions=listOf("Reply","Share","Take a break","Browse")
fun Preferences.routines():List<Routine> {
    val json=JSONObject(extra)
    return templates.map { base ->
        val data=json.optJSONObject("routine/"+base.name) ?: return@map base
        base.copy(start=data.getInt("start"),end=data.getInt("end"),days=data.getInt("days"),
            tier=Tier.valueOf(data.getString("tier")),enabled=data.getBoolean("enabled"),
            packages=data.getString("apps").split(",").filter(String::isNotEmpty).toSet())
    }
}

fun Preferences.saveRoutine(r:Routine)=set("routine/"+r.name,JSONObject()
    .put("start",r.start).put("end",r.end).put("days",r.days).put("tier",r.tier.name)
    .put("enabled",r.enabled).put("apps",r.packages.joinToString(",")))

fun clockText(n:Int)="%02d:%02d".format(n/60,n%60)

@Composable
private fun ToggleLine(label:String,on:Boolean,change:(Boolean)->Unit) {
    Row(verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f))
        Switch(on,change)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Controls(repo:Repository,p:Preferences,targets:List<Target>) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var page by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Routine?>(null) }
    val routines=remember(p.extra){ p.routines() }
    fun set(key:String,v:Any) { scope.launch { repo.update { it.set(key,v) } } }
    fun save(r:Routine) { scope.launch { repo.update { it.saveRoutine(r) } } }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedButton({page=1},Modifier.weight(1f)) {Text("Schedules")}
        OutlinedButton({page=2},Modifier.weight(1f)) {Text("Settings")}
    }
    if(page==0) return
    ModalBottomSheet(onDismissRequest={page=0;editing=null},containerColor=CardBlack,
        sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            val draft=editing
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(draft?.name ?: if(page==1) "Schedules" else "Settings",Modifier.weight(1f),fontSize=24.sp,fontWeight=FontWeight.Bold)
                TextButton({if(draft!=null) editing=null else page=0}) { Text(if(draft!=null) "Cancel" else "Done") }
            }
            if(draft!=null) {
                fun pick(start:Boolean) {
                    val n=if(start) draft.start else draft.end
                    TimePickerDialog(context,{_,h,m->
                        editing=if(start) draft.copy(start=h*60+m) else draft.copy(end=h*60+m)
                    },n/60,n%60,true).show()
                }
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    OutlinedButton({pick(true)}) { Text("From "+clockText(draft.start)) }
                    OutlinedButton({pick(false)}) { Text("To "+clockText(draft.end)) }
                }
                if(draft.start>=draft.end) Text(if(draft.start==draft.end) "Choose different start and end times." else "Ends the following day",color=Amber)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    listOf("M","T","W","T","F","S","S").forEachIndexed { i,d ->
                        val bit=1 shl i
                        Badge(d,if(draft.days and bit!=0) Mint else Muted) { editing=draft.copy(days=draft.days xor bit) }
                    }
                }
                Choices(tiers,draft.tier.ordinal) {editing=draft.copy(tier=Tier.entries[it])}
                var query by remember { mutableStateOf("") }
                val search=remember(targets) { AppSearch(targets) }
                val matches=remember(search,query) { search.matches(query) }
                OutlinedTextField(query,{query=it.take(100)},label={Text("Find apps")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Button({save(draft.copy(enabled=true));editing=null},Modifier.fillMaxWidth(),
                    enabled=draft.packages.isNotEmpty() && draft.days!=0 && draft.start!=draft.end) {
                    Text("Save and enable · ${draft.packages.size} selected")
                }
                var limit by remember(query){mutableIntStateOf(8)}
                matches.sortedByDescending { it.pkg in draft.packages }.take(limit).forEach { t ->
                    val selected=t.pkg in draft.packages
                    Row(Modifier.fillMaxWidth().clickable {
                        editing=draft.copy(packages=if(selected) draft.packages-t.pkg else draft.packages+t.pkg)
                    },verticalAlignment=Alignment.CenterVertically) {
                        Checkbox(selected,null);Spacer(Modifier.width(12.dp));Text(t.label,Modifier.padding(vertical=10.dp))
                    }
                }
                if(matches.size>limit) TextButton({limit+=12}) {Text("More apps")}
            } else if(page==1) {
                Text("The first matching schedule takes priority. Existing passes keep their remaining time. Requires app monitoring.",color=Color.LightGray)
                routines.forEach { r ->
                    Panel {
                        ToggleLine(r.name,r.enabled) { if(r.packages.isEmpty()) editing=r else save(r.copy(enabled=it)) }
                        Text("${clockText(r.start)} – ${clockText(r.end)}  ·  ${tiers[r.tier.ordinal]}",style=Counter)
                        Text(listOf("Mon","Tue","Wed","Thu","Fri","Sat","Sun").filterIndexed { i,_ -> r.days and (1 shl i)!=0 }.joinToString(" "),color=Muted)
                        Badge(if(r.packages.isEmpty()) "Choose apps" else "Edit · ${r.packages.size} apps") {editing=r}
                    }
                }
            } else {
                var usage by remember {mutableStateOf(false)}
                var overlay by remember {mutableStateOf(false)}
                var notify by remember {mutableStateOf(false)}
                val connected by Signals.access.collectAsState()
                val running by Signals.running.collectAsState()
                LifecycleResumeEffect(Unit) {
                    usage=context.usageAllowed()
                    overlay=Settings.canDrawOverlays(context)
                    notify=context.getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()
                    onPauseOrDispose {}
                }
                fun open(action:String) {
                    runCatching { context.startActivity(Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName)) }
                }
                Panel {
                    Text("Permission health",fontWeight=FontWeight.Bold)
                    listOf("Usage access" to usage,"Display over apps" to overlay,"Optional auto-exit service" to connected,
                        "Notifications" to notify,"Monitoring" to running).forEach { (key,ok)->
                        Row {Text(key,Modifier.weight(1f));Text(if(ok) "On" else "Off",color=if(ok) Mint else Amber)}
                    }
                    Text("Change usage and display access through Today → Replay intro & permissions.",color=Muted,fontSize=13.sp)
                    TextButton({open(Settings.ACTION_APP_NOTIFICATION_SETTINGS)}) {Text("Notification preferences")}
                }
                Panel {
                    Text("Sessions",fontWeight=FontWeight.Bold)
                    ToggleLine("Floating countdown",p.on("pill")){set("pill",it)}
                    ToggleLine("Vibrate at 30 seconds",p.on("buzz")){set("buzz",it)}
                    ToggleLine("Ask why before entry",p.on("intent")){set("intent",it)}
                    Text("Choose a reason on gated apps. Only daily totals are kept for seven days.",color=Muted,fontSize=13.sp)
                }
                Panel {
                    Text("Button accent")
                    Choices(listOf("Mint","Sky","Violet"),p.number("accent").toInt()) {set("accent",it)}
                    Text("Haptic feedback")
                    Choices(listOf("Standard","Light","Off"),p.number("haptics").toInt()) {set("haptics",it)}
                    ToggleLine("Reduced motion",p.on("reduced")){set("reduced",it)}
                    Text("If monitoring stops in the background, review LatchGate’s battery settings. Keep default optimization unless needed.",color=Color.LightGray)
                    TextButton({open(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)}) { Text("Battery settings") }
                }
            }
        }
    }
}
