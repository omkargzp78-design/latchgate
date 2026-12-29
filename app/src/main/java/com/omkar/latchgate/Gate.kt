package com.omkar.latchgate

import android.text.InputType
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import androidx.core.widget.doAfterTextChanged
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val appIconCache = android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(64)

@Composable
fun AppIcon(pkg: String, gray: Boolean = false) {
    val ctx = LocalContext.current
    val bitmap = remember(pkg) {
        appIconCache.get(pkg) ?: runCatching {
            ctx.packageManager.getApplicationIcon(pkg).toBitmap(72, 72).asImageBitmap()
        }.getOrNull()?.also { appIconCache.put(pkg, it) }
    }
    bitmap?.let {
        Image(
            it, null, Modifier.size(if (gray) 60.dp else 26.dp),
            colorFilter = if (gray) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
        )
    }
}

data class Challenge(
    val rule: Rule,
    val prefs: Preferences,
    val events: List<Impulse>,
    val pass: Int?,
    val attempt: Int,
    val expired: Boolean = false,
    val test: Boolean = false,
    val forcedAction: FrictionAction? = null,
    val realityStats: RealityStats? = null
) {
    val name = rule.appName
    val resolvedAction: FrictionAction? = when {
        forcedAction != null -> forcedAction
        rule.frictionTier == Tier.ADAPTIVE || (rule.frictionTier == Tier.SENTENCE_ONLY && prefs.on("smart")) -> {
            val th = AdaptiveThresholds.parse(rule.customAdaptive) ?: prefs.adaptiveThresholds()
            resolveFriction(attempt, th)
        }
        else -> null
    }

    val mode = when {
        test && forcedAction == FrictionAction.REALITY_CHECK -> "reality"
        test -> "type"
        expired -> "end"
        rule.frictionTier == Tier.HABIT_AND_GATE -> "token"
        rule.frictionTier == Tier.SPEED_BUMP_3S -> "wait"
        resolvedAction == FrictionAction.WAIT_3S -> "wait"
        resolvedAction == FrictionAction.REALITY_CHECK -> "reality"
        else -> "type"
    }

    fun sentence(): String {
        fun n(t: EventType) = events.count { it.type == t }
        val two = resolvedAction == FrictionAction.SENTENCE_2
        return renderGateSentence(
            toneIndex = prefs.number("tone").toInt(),
            appName = name,
            unlocks = n(EventType.PHONE_UNLOCK),
            shorts = n(EventType.SHORT_FORM_BLOCKED),
            socials = n(EventType.SOCIAL_INTERCEPTED),
            customTemplate = prefs.option("custom"),
            twoSentences = two
        )
    }
}

@Composable
fun Gate(
    c: Challenge,
    bail: () -> Unit,
    onIntention: ((String, Int) -> Unit)? = null,
    enter: (Int?, Int?) -> Unit
) {
    val accent = LocalAccent.current
    val ask = c.prefs.on("intent") && !c.test
    var reason by remember(c) { mutableStateOf<Int?>(null) }
    var plannedMins by remember(c) { mutableStateOf(0) }
    var mode by remember(c) { mutableStateOf(if (ask && !c.expired) "reason" else c.mode) }
    val view = LocalView.current
    val ctx = LocalContext.current
    val sentence = remember(c) { c.sentence() }
    var typed by remember { mutableStateOf("") }
    val ready = typed == sentence
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val clock = remember { Animatable(0f) }
    LaunchedEffect(mode) {
        if (mode == "wait") { clock.snapTo(0f); clock.animateTo(1f, tween(3000, easing = LinearEasing)) }
        else if (mode == "reality") { clock.snapTo(0f); clock.animateTo(1f, tween(5000, easing = LinearEasing)) }
    }
    val base = Modifier.fillMaxSize().background(if (mode == "end") Color.Black.copy(0.52f) else Color.Black)
        .safeDrawingPadding().imePadding()
    Box(base, contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(if (mode == "end") 0.45f else 1f)
                .background(if (mode == "end") CardBlack else Color.Black, RoundedCornerShape(22.dp)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (mode == "type") {
                val words = sentence.split(" ")
                val count = if (ready) words.size else typed.commonPrefixWith(sentence).count { it == ' ' }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Badge("${c.name} · Attempt ${c.attempt}", SecondaryText)
                    Spacer(Modifier.weight(1f))
                    Text("$count / ${words.size} words", style = Counter)
                }
                LinearProgressIndicator(
                    { typed.commonPrefixWith(sentence).length.toFloat() / sentence.length.coerceAtLeast(1) },
                    Modifier.fillMaxWidth(),
                    color = accent,
                    trackColor = Untyped
                )
                var input by remember { mutableStateOf<EditText?>(null) }
                LaunchedEffect(input) {
                    val field = input ?: return@LaunchedEffect
                    repeat(20) {
                        withFrameNanos { }
                        if (field.isAttachedToWindow && field.hasWindowFocus() && field.requestFocus()) {
                            withFrameNanos { }
                            if (field.isFocused && ctx.getSystemService(InputMethodManager::class.java)
                                    .showSoftInput(field, 0)
                            ) return@LaunchedEffect
                        }
                        delay(65)
                    }
                }
                fun keyboard() {
                    input?.let {
                        it.requestFocus()
                        it.post { ctx.getSystemService(InputMethodManager::class.java).showSoftInput(it, 0) }
                    }
                }
                AndroidView(factory = { context ->
                    object : EditText(context) {
                        override fun onTextContextMenuItem(id: Int) = false
                    }.apply {
                        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                        imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI or android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                        isLongClickable = false
                        importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO
                        setTextColor(android.graphics.Color.TRANSPARENT)
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        isCursorVisible = false
                        filters = arrayOf(android.text.InputFilter { src, start, end, dest, from, to ->
                            if (Character.codePointCount(src, start, end) > 1 || dest.length - (to - from) + end - start > sentence.length + 1)
                                dest.subSequence(from, to) else null
                        })
                        doAfterTextChanged {
                            val next = it.toString()
                            if (next == sentence) view.pulse(Feedback.Confirm)
                            else if (next.length > typed.length && !sentence.startsWith(next)) {
                                view.pulse(Feedback.Reject)
                                scope.launch { if (!c.prefs.on("reduced")) { shake.snapTo(4f); shake.animateTo(0f, motion) } }
                            } else if (next.endsWith(" ") && sentence.startsWith(next)) view.pulse(Feedback.Tick)
                            typed = next
                        }
                        input = this
                        isFocusableInTouchMode = true
                    }
                }, modifier = Modifier.fillMaxWidth().height(2.dp).alpha(0f))
                val scroll = rememberScrollState()
                Text(
                    buildAnnotatedString {
                        sentence.forEachIndexed { i, ch ->
                            withStyle(
                                SpanStyle(
                                    color = when {
                                        ready -> accent
                                        i >= typed.length -> Untyped
                                        typed[i] == ch -> Color.White
                                        else -> Coral
                                    }
                                )
                            ) { append(ch) }
                        }
                    },
                    Modifier.weight(1f).fillMaxWidth().offset(x = shake.value.dp).verticalScroll(scroll).clickable { keyboard() },
                    style = Counter.copy(fontSize = 21.sp, lineHeight = 33.sp)
                )
                if (ready) Button({ enter(5, reason) }, Modifier.fillMaxWidth()) { Text(if (c.test) "Finish test" else "Enter ${c.name} (5 mins)") }
                OutlinedButton(bail, Modifier.fillMaxWidth().heightIn(min = 50.dp), border = HairlineStrong) {
                    Text(if (c.test) "Exit test" else "Never mind, Close App", color = Primary)
                }
            } else if (mode == "reality") {
                val stats = c.realityStats ?: RealityStats(
                    appName = c.name,
                    opensToday = c.attempt,
                    minutesToday = null,
                    unlocksToday = c.events.count { it.type == EventType.PHONE_UNLOCK },
                    shortFormToday = c.events.count { it.type == EventType.SHORT_FORM_BLOCKED },
                    activeFocusMinutesLeft = null
                )
                val message = renderRealityCheck(c.prefs.realityTone(), c.prefs.option("realityCustom"), stats)
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
                ) {
                    AppIcon(c.rule.packageName, true)
                    Badge("Reality check · Visit #${stats.opensToday}", Amber)
                    Text(
                        message,
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(CardBlack)
                            .border(Hairline, RoundedCornerShape(16.dp))
                            .padding(18.dp),
                        fontSize = 19.sp,
                        lineHeight = 28.sp,
                        textAlign = TextAlign.Center,
                        color = Primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Badge("${stats.opensToday} opens today", SecondaryText)
                        stats.minutesToday?.takeIf { it > 0 }?.let { Badge("${it}m est.", Amber) }
                    }
                    stats.activeFocusMinutesLeft?.takeIf { it > 0 }?.let {
                        Badge("Focus active · ${it}m left", accent)
                    }
                    LinearProgressIndicator({ clock.value }, Modifier.fillMaxWidth(0.7f), color = accent, trackColor = CellEmpty)
                }
                Button(
                    bail,
                    Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
                ) {
                    Text(if (c.test) "Exit preview" else if ((stats.activeFocusMinutesLeft ?: 0) > 0) "Return to Focus" else "Close App", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    { if (c.test) bail() else mode = "type" },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = c.test || clock.value >= 1f,
                    border = HairlineStrong
                ) {
                    Text(
                        if (c.test) "Done" else if (clock.value < 1f) "Pause ${((1f - clock.value) * 5).toInt() + 1}s to continue" else "Continue intentionally (type 1 sentence)",
                        color = if (c.test || clock.value >= 1f) Primary else Muted
                    )
                }
            } else {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
                ) {
                    if (mode != "end") AppIcon(c.rule.packageName, true)
                    Text(if (mode == "end") "Your session has ended" else c.name, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    if (mode != "end") Badge("Attempt ${c.attempt}", SecondaryText)
                    when (mode) {
                        "reason" -> {
                            Text("Why are you opening this app?")
                            Text("Optional planned duration", color = Muted, fontSize = 11.sp)
                            val durOpts = listOf(0, 5, 10, 15)
                            Choices(durOpts.map { if (it == 0) "No timer" else "${it}m" }, durOpts.indexOf(plannedMins).coerceAtLeast(0), accent) { idx ->
                                plannedMins = durOpts[idx]
                            }
                            intentions.forEachIndexed { i, label ->
                                OutlinedButton({
                                    reason = i
                                    onIntention?.invoke(label, plannedMins)
                                    mode = c.copy(expired = false).mode
                                }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                                    Text(label, color = Primary)
                                }
                            }
                            TextButton({ mode = c.copy(expired = false).mode }) { Text("Skip", color = SecondaryText) }
                        }
                        "wait" -> {
                            Canvas(Modifier.size(122.dp)) {
                                drawCircle(accent.copy(alpha = 0.25f), size.minDimension * 0.48f, style = Stroke(2.dp.toPx()))
                                drawCircle(Color.White, size.minDimension * (0.2f + 0.28f * clock.value), style = Stroke(2.dp.toPx()))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(5, 10, 15).forEach { m -> Button({ enter(m, reason) }, enabled = clock.value >= 1f) { Text("${m}m") } }
                            }
                        }
                        "end" -> TextButton({ mode = if (ask) "reason" else c.copy(expired = false).mode }) { Text("Choose another session", color = accent) }
                        else -> if (c.pass != null) Button({ enter(null, reason) }, Modifier.fillMaxWidth()) { Text("Spend 1 Pass (${c.pass}m)") }
                        else TextButton({ mode = "type" }) { Text("Type sentence for 5m pass", color = accent) }
                    }
                }
                OutlinedButton(bail, Modifier.fillMaxWidth().heightIn(min = 50.dp), border = HairlineStrong) { Text("Close App", color = Primary) }
            }
        }
    }
}
