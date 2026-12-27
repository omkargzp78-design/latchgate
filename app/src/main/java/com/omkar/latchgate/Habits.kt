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
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import java.time.*

@Composable
fun Panel(content:@Composable ColumnScope.()->Unit) {
    Surface(Modifier.fillMaxWidth().padding(vertical=6.dp),shape=RoundedCornerShape(17.dp),border=Hairline,color=CardBlack) {
        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }
}
@Composable
fun Badge(text:String,color:Color=Mint,click:(()->Unit)?=null) {
    Text(text,Modifier.clip(CircleShape).background(color.copy(.11f))
        .then(if(click!=null) Modifier.clickable { click() } else Modifier).padding(horizontal=10.dp,vertical=6.dp),
        color=color,fontSize=12.sp,lineHeight=16.sp)
}
@Composable
fun Choices(labels:List<String>,selected:Int,choose:(Int)->Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { i,label -> Badge(label,if(i==selected) Mint else Color.LightGray) { choose(i) } }
    }
}
@Composable
fun Today(repo:Repository,habits:List<Habit>,ledger:List<Entry>,now:Long,p:Preferences,replay:()->Unit) {
    val scope=rememberCoroutineScope()
    val ctx=LocalContext.current
    val view=LocalView.current
    val done=habits.count { it.isCompletedToday }
    val progress by animateFloatAsState(done.toFloat()/habits.size.coerceAtLeast(1),motion,label="habits")
    val days=remember(ledger) { ledger.filter { it.deltaPasses>0 }.map {
        Instant.ofEpochMilli(it.timestamp).atZone(ZoneId.systemDefault()).toLocalDate() }.toSet() }
    var date=LocalDate.now()
    if(date !in days) date=date.minusDays(1)
    var streak=0
    while(date in days) { streak++; date=date.minusDays(1) }
    val seconds=((p.number("end")-now+999)/1000).coerceAtLeast(0)
    val left=habits.filter { !it.isCompletedToday && it.category in listOf(Category.GOOD_APP,Category.FOCUS_TIMER) }
        .minOfOrNull { it.targetValue-it.currentValue }
    Box(Modifier.fillMaxWidth().height(250.dp),contentAlignment=Alignment.Center) {
        Canvas(Modifier.size(246.dp)) {
            val s=13.dp.toPx()
            drawCircle(Brush.radialGradient(listOf(Color.Transparent,Mint.copy(.07f),Color.Transparent),radius=size.width/2))
            val rect=Size(size.width-3*s,size.height-3*s)
            val offset=Offset(1.5f*s,1.5f*s)
            drawArc(Color(0xFF10251A),-90f,360f,false,offset,rect,style=Stroke(s))
            drawArc(Mint,-90f,360*progress,false,offset,rect,style=Stroke(s,cap=StrokeCap.Round))
        }
        Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text("$done / ${habits.size}",style=Counter,fontSize=34.sp)
            Text("Habits",color=Color.LightGray)
            Badge("${streak}d streak",Color.LightGray)
            Text(when { seconds>0 -> "Focus · ${(seconds+59)/60}m left"; left!=null -> "Next target · ${left}m left"; else -> "Earn a pass below" },fontSize=12.sp,color=Muted)
        }
    }
    var expanded by rememberSaveable { mutableStateOf(false) }
    Panel {
        Row(Modifier.fillMaxWidth().clickable { expanded=!expanded }.padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(if(seconds>0) "◷  %02d:%02d".format(seconds/60,seconds%60) else "◷   Start 25m Focus",Modifier.weight(1f),fontSize=17.sp,color=if(seconds>0) Amber else Primary)
            Badge("+${habits.find { it.id==p.number("focus") && seconds>0 }?.rewardMinutes ?: 15}m Pass")
            Text(if(expanded) "  ▴" else "  ▶",color=Mint)
        }
        if(expanded) Button({ scope.launch {
            if(seconds>0) repo.update { it.set("end",0) } else repo.focus(ctx,null)
            expanded=false
        } },Modifier.fillMaxWidth()) { Text(if(seconds>0) "Cancel timer" else "Begin focus") }
    }
    Text("TODAY’S HABITS",Modifier.padding(top=15.dp,bottom=4.dp),fontSize=13.sp,color=Muted)
    if(habits.isEmpty()) Panel { Text("Add your first daily goal in Habits.",color=Color.LightGray) }
    habits.forEach { h ->
        Panel {
            Row(Modifier.fillMaxWidth().clickable(enabled=!h.isCompletedToday) {
                scope.launch {
                    when(h.category) {
                        Category.FOCUS_TIMER -> if(seconds==0L) repo.focus(ctx,h)
                        Category.GOOD_APP -> ctx.packageManager.getLaunchIntentForPackage(h.targetPackageName.orEmpty())?.let { ctx.startActivity(it) }
                        else -> if(repo.dao.advance(h.id,null,dayStart())) view.pulse(Feedback.Confirm)
                    }
                }
            },verticalAlignment=Alignment.CenterVertically) {
                Text(h.title,Modifier.weight(1f),fontSize=17.sp)
                Column(horizontalAlignment=Alignment.End) {
                    Text(when {
                        h.isCompletedToday -> "Completed  ✓"
                        h.category==Category.FOCUS_TIMER -> "${h.targetValue}m  ▶"
                        else -> "${h.currentValue} / ${h.targetValue}"+if(h.category==Category.GOOD_APP) "m" else "  ◯"
                    },style=Counter,color=if(h.isCompletedToday) Mint else Primary)
                    Badge(if(h.ruleGroupId!=null) "Group" else "+${h.rewardMinutes}m",if(h.isCompletedToday) Muted else Mint)
                }
            }
            if(h.category==Category.GOOD_APP || h.targetValue>1 && h.category!=Category.FOCUS_TIMER)
                LinearProgressIndicator({ h.currentValue.toFloat()/h.targetValue },Modifier.fillMaxWidth(),trackColor=Color(0xFF202025))
        }
    }
    TextButton(replay) { Text("Replay intro & permissions",color=Color.LightGray) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Habits(repo:Repository,habits:List<Habit>,targets:List<Target>) {
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf<Habit?>(null) }
    val scope=rememberCoroutineScope()
    Choices(listOf("All")+sources,filter) { filter=it }
    val grouped=habits.filter { it.ruleGroupId!=null }
    Panel {
        Text("Daily group",fontWeight=FontWeight.Bold)
        Text("Complete any 2 of ${grouped.size} goals to bank one 15m pass.",color=Color.LightGray)
        if(grouped.size<2) Text("Add at least two group goals to activate.",color=Amber,fontSize=13.sp)
        else Badge("${grouped.count { it.isCompletedToday }} completed")
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) { Button({sheet=true}) { Text("＋ Habit") } }
    habits.filter { filter==0 || it.category.ordinal==filter-1 }.forEach { h ->
        Panel {
            Text(h.title,fontSize=18.sp)
            Text("${sources[h.category.ordinal]}  ·  Target ${h.targetValue}",color=Color.LightGray)
            Row(verticalAlignment=Alignment.CenterVertically) {
                Badge(if(h.ruleGroupId==null) "+${h.rewardMinutes}m Pass" else "Daily group")
                Spacer(Modifier.weight(1f))
                TextButton({remove=h}) { Text("Remove",color=Coral) }
            }
        }
    }
    remove?.let { h -> AlertDialog(onDismissRequest={remove=null},title={Text("Remove ${h.title}?")},
        confirmButton={TextButton({scope.launch { repo.dao.remove(h.id) };remove=null}) {Text("Remove")}},
        dismissButton={TextButton({remove=null}) {Text("Cancel")}}) }
    if(sheet) ModalBottomSheet({sheet=false},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=CardBlack) {
        var source by remember { mutableIntStateOf(-1) }
        var title by remember { mutableStateOf("") }
        var target by remember { mutableIntStateOf(1) }
        var reward by remember { mutableIntStateOf(1) }
        var pkg by remember { mutableStateOf<Target?>(null) }
        var group by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(if(source<0) "Choose a source" else sources[source],fontSize=24.sp)
            if(source<0) sources.indices.chunked(2).forEach { pair ->
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    pair.forEach { i -> OutlinedButton({source=i;target=if(i==0) 25 else if(i==1) 20 else 1},Modifier.weight(1f).height(68.dp)) {Text(sources[i])} }
                }
            } else {
                if(source==1) {
                    var query by remember { mutableStateOf("") }
                    val search=remember(targets) { AppSearch(targets) }
                    val matches=remember(search,query) { search.matches(query) }
                    val focus=LocalFocusManager.current
                    OutlinedTextField(query,{query=it.take(100);pkg=null},label={Text(pkg?.label ?: "Find an app")},singleLine=true,
                        trailingIcon={if(query.isNotEmpty()) TextButton({query=""}) {Text("Clear")}})
                    if(query.isNotBlank() && matches.isEmpty()) Text("No close matches. Try fewer letters.",color=Color.LightGray)
                    if(pkg==null) matches.take(5).forEach { t ->
                        TextButton({pkg=t;title=t.label;query="";focus.clearFocus()}) {Text(t.label)}
                    }
                }
                if(source>=2) Text("Manual check-in",color=Muted)
                OutlinedTextField(title,{title=it.take(45)},label={Text("Habit name")},singleLine=true)
                Row(verticalAlignment=Alignment.CenterVertically) {
                    OutlinedButton({target=(target-1).coerceAtLeast(1)}) {Text("−")}
                    Text("  $target "+(if(source<2) "min" else "times")+"  ",style=Counter)
                    OutlinedButton({target=(target+1).coerceAtMost(240)}) {Text("+")}
                }
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Checkbox(group,{group=it});Text("Count toward daily group")
                }
                if(!group) Choices(listOf("10m pass","15m pass","30m pass"),reward) { reward=it }
                Button({
                    val h=Habit(title=title.trim(),category=Category.entries[source],targetValue=target,
                        targetPackageName=if(source==1) pkg?.pkg else null,rewardMinutes=if(group) 15 else listOf(10,15,30)[reward],
                        ruleGroupId=if(group) 1L else null)
                    scope.launch { repo.dao.save(h) };sheet=false
                },Modifier.fillMaxWidth(),enabled=title.isNotBlank() && (source!=1 || pkg!=null)) { Text("Save habit") }
                TextButton({source=-1;pkg=null;title=""}) { Text("Back") }
            }
        }
    }
}
