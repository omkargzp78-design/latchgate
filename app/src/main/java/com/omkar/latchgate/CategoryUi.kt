package com.omkar.latchgate

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesSheet(
    repo: Repository,
    prefs: Preferences,
    rules: List<Rule>,
    targets: List<Target>,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val customCats = remember(prefs.extra) { prefs.customCategories() }
    val cats = remember(customCats) { allCategories(customCats) }

    val savedByPkg = remember(rules) { rules.associateBy { it.packageName } }
    val snapshots = remember(targets, savedByPkg) {
        targets.map { t ->
            val r = savedByPkg[t.pkg]
            val catId = effectiveCategoryId(t.pkg, r?.category ?: "NONE", r?.isSocialTracked ?: (t.pkg in Rule(t.pkg, t.label).let { if (it.isSocialTracked) setOf(t.pkg) else emptySet() }))
            RuleSnapshot(t.pkg, catId, r?.hasTierOverride == true)
        }
    }
    val namesByPkg = remember(targets) { targets.associate { it.pkg to it.label } }

    var bulkTarget by remember { mutableStateOf<AppCategory?>(null) }
    var creating by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("App categories", Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Done", color = accent) }
            }
            Text(
                "Organize apps for Productive vs Distracting insights and bulk friction rules. Individual app overrides and system exclusions are preserved.",
                color = SecondaryText,
                fontSize = 13.sp
            )

            if (!creating) {
                OutlinedButton({ creating = true }, Modifier.fillMaxWidth(), border = HairlineStrong) {
                    Text("＋ Custom category", color = accent)
                }
            } else {
                var newName by remember { mutableStateOf("") }
                var newKind by remember { mutableIntStateOf(1) }
                var newColor by remember { mutableIntStateOf(2) }
                Panel(color = CardElevated) {
                    Text("New category", fontWeight = FontWeight.Bold)
                    OutlinedTextField(newName, { newName = it.take(28) }, label = { Text("Category name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Choices(CategoryKind.entries.map { it.label }, newKind, habitColor(newColor)) { newKind = it }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        habitColorOptions.forEachIndexed { i, opt ->
                            val sel = i == newColor
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(opt.color)
                                    .border(if (sel) 2.dp else 0.dp, Primary, CircleShape)
                                    .semantics { contentDescription = opt.name }
                                    .clickable { newColor = i },
                                contentAlignment = Alignment.Center
                            ) { if (sel) Icon(Glyphs.Check, null, Modifier.size(14.dp), tint = Color.Black) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton({ creating = false }, Modifier.weight(1f)) { Text("Cancel", color = SecondaryText) }
                        Button(
                            {
                                val id = "CUSTOM:" + System.currentTimeMillis()
                                val item = AppCategory(id, newName.trim(), CategoryKind.entries[newKind], newColor, isCustom = true)
                                scope.launch { repo.update { it.saveCustomCategories(customCats + item) } }
                                creating = false
                            },
                            Modifier.weight(1f),
                            enabled = newName.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = habitColor(newColor), contentColor = Color.Black)
                        ) { Text("Create") }
                    }
                }
            }

            cats.forEach { cat ->
                val matching = snapshots.filter { it.effectiveCategoryId == cat.id }
                val overrides = matching.count { it.hasTierOverride }
                val color = habitColor(cat.colorIndex)
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spacer(Modifier.size(10.dp).clip(CircleShape).background(color))
                        Column(Modifier.weight(1f)) {
                            Text(cat.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${cat.kind.label} · ${matching.size} ${if (matching.size == 1) "app" else "apps"}" +
                                    if (overrides > 0) " · $overrides override${if (overrides == 1) "" else "s"}" else "",
                                color = Muted,
                                fontSize = 12.sp
                            )
                        }
                        if (matching.isNotEmpty() && cat.id != "NONE") {
                            Badge("Bulk rule", color) { view.pulse(Feedback.Tick); bulkTarget = cat }
                        }
                        if (cat.isCustom) {
                            TextButton({
                                scope.launch {
                                    repo.dao.clearCategory(cat.id)
                                    repo.update { it.saveCustomCategories(customCats.filterNot { c -> c.id == cat.id }) }
                                }
                            }) { Text("Delete", color = Coral, fontSize = 12.sp) }
                        }
                    }
                }
            }
        }
    }

    bulkTarget?.let { cat ->
        var chosenTier by remember { mutableIntStateOf(Tier.ADAPTIVE.ordinal) }
        var includeOverrides by remember { mutableStateOf(false) }
        val result = remember(cat.id, snapshots, includeOverrides) {
            resolveBulkCategoryUpdate(cat.id, snapshots, includeOverrides)
        }
        AlertDialog(
            onDismissRequest = { bulkTarget = null },
            containerColor = CardBlack,
            title = { Text("Set rule for ${cat.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Applies to ${result.targetPackages.size} ${if (result.targetPackages.size == 1) "app" else "apps"}" +
                            if (result.keptOverrides > 0) " (${result.keptOverrides} individual override${if (result.keptOverrides == 1) "" else "s"} kept)." else ".",
                        color = SecondaryText,
                        fontSize = 13.sp
                    )
                    Choices(tiers, chosenTier, accent) { chosenTier = it }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { includeOverrides = !includeOverrides }) {
                        Checkbox(includeOverrides, { includeOverrides = it })
                        Text("Also update overridden apps", fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                TextButton({
                    val tier = Tier.entries[chosenTier]
                    scope.launch {
                        result.targetPackages.forEach { pkg ->
                            val existing = savedByPkg[pkg]
                            if (existing == null) {
                                repo.dao.save(Rule(pkg, namesByPkg[pkg] ?: pkg, frictionTier = tier, category = cat.id, hasTierOverride = false))
                            } else {
                                repo.dao.save(existing.copy(frictionTier = tier, category = if (existing.category == "NONE") cat.id else existing.category, activePassExpiresAt = 0, wallExpiry = 0))
                            }
                        }
                        repo.syncWidgets()
                    }
                    bulkTarget = null
                }, enabled = result.targetPackages.isNotEmpty()) { Text("Apply", color = accent) }
            },
            dismissButton = { TextButton({ bulkTarget = null }) { Text("Cancel", color = Primary) } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveStudioSheet(
    repo: Repository,
    prefs: Preferences,
    events: List<Impulse>,
    focusMinutesLeft: Int?,
    onTestRealityCheck: (RealityStats) -> Unit,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    val scope = rememberCoroutineScope()
    val saved = remember(prefs.extra) { prefs.adaptiveThresholds() }
    var waitMax by remember(saved) { mutableIntStateOf(saved.waitMax) }
    var s1Max by remember(saved) { mutableIntStateOf(saved.oneSentenceMax) }
    var s2Max by remember(saved) { mutableIntStateOf(saved.twoSentenceMax) }
    var cooldownOn by remember(saved) { mutableStateOf(saved.cooldownEnabled) }
    var cooldownMins by remember(saved) { mutableIntStateOf(saved.cooldownMinutes) }
    var cooldownStep by remember(saved) { mutableIntStateOf(saved.cooldownStep) }

    var tone by remember(prefs.extra) { mutableIntStateOf(prefs.realityTone().ordinal) }
    var customTpl by remember(prefs.extra) { mutableStateOf(prefs.option("realityCustom")) }

    val todayStart = remember { dayStart() }
    val todayEvents = remember(events, todayStart) { events.filter { it.timestamp >= todayStart } }
    val unlocks = todayEvents.count { it.type == EventType.PHONE_UNLOCK }
    val shortsCount = todayEvents.count { it.type == EventType.SHORT_FORM_BLOCKED }
    val socialOpens = todayEvents.count { it.type == EventType.SOCIAL_INTERCEPTED }
    val isSample = socialOpens == 0
    val previewStats = RealityStats(
        appName = "Instagram",
        opensToday = if (isSample) 11 else socialOpens,
        minutesToday = null,
        unlocksToday = unlocks,
        shortFormToday = shortsCount,
        activeFocusMinutesLeft = focusMinutesLeft
    )
    val previewText = renderRealityCheck(RealityTone.entries[tone], customTpl, previewStats)

    fun persistThresholds(w: Int = waitMax, o: Int = s1Max, t: Int = s2Max, cOn: Boolean = cooldownOn, cMin: Int = cooldownMins, cStep: Int = cooldownStep) {
        val next = AdaptiveThresholds(w, o, t, cMin, cStep, cOn).normalized()
        waitMax = next.waitMax; s1Max = next.oneSentenceMax; s2Max = next.twoSentenceMax
        cooldownOn = next.cooldownEnabled; cooldownMins = next.cooldownMinutes; cooldownStep = next.cooldownStep
        scope.launch { repo.update { it.set("adaptive", next.serialize()) } }
    }

    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = CardBlack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Adaptive & Reality Check", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                TextButton(onClose) { Text("Done", color = accent) }
            }
            Text(
                "Used by apps set to Adaptive (or Sentence Only with Smart Escalation). Master Pause and immediate exit always remain available.",
                color = SecondaryText,
                fontSize = 13.sp
            )

            Panel(color = CardElevated) {
                Text("Daily attempt thresholds", fontWeight = FontWeight.Bold)
                ThresholdRow("3s speed bump (1–$waitMax)", waitMax, { persistThresholds(w = waitMax - 1) }, { persistThresholds(w = waitMax + 1) })
                ThresholdRow("1 sentence (${waitMax + 1}–$s1Max)", s1Max, { persistThresholds(o = s1Max - 1) }, { persistThresholds(o = s1Max + 1) })
                ThresholdRow("2 sentences (${s1Max + 1}–$s2Max)", s2Max, { persistThresholds(t = s2Max - 1) }, { persistThresholds(t = s2Max + 1) })
                Text("${s2Max + 1}+ attempts → Personalized reality check", color = accent, fontSize = 12.sp)
            }

            Panel(color = CardElevated) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Break cooldown decay", fontWeight = FontWeight.Bold)
                        Text("Lower friction gently after stepping away", color = Muted, fontSize = 12.sp)
                    }
                    Switch(cooldownOn, { persistThresholds(cOn = it) })
                }
                if (cooldownOn) {
                    ThresholdRow("Cooldown break", cooldownMins, { persistThresholds(cMin = cooldownMins - 15) }, { persistThresholds(cMin = cooldownMins + 15) }, "m")
                    ThresholdRow("Steps reduced", cooldownStep, { persistThresholds(cStep = cooldownStep - 1) }, { persistThresholds(cStep = cooldownStep + 1) })
                }
            }

            Panel(color = CardElevated) {
                Text("Reality Check tone", fontWeight = FontWeight.Bold)
                Choices(RealityTone.entries.map { it.label }, tone, accent) { idx ->
                    tone = idx
                    scope.launch { repo.update { it.set("realityTone", idx) } }
                }
                if (tone == RealityTone.CUSTOM.ordinal) {
                    OutlinedTextField(
                        customTpl,
                        { customTpl = it.take(220) },
                        label = { Text("Custom template") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("{app}", "{opens}", "{minutes}", "{unlocks}", "{focus}").forEach { token ->
                            Badge(token, SecondaryText) { customTpl = (customTpl + " $token").trim().take(220) }
                        }
                    }
                    TextButton({ scope.launch { repo.update { it.set("realityCustom", customTpl) } } }) {
                        Text("Save template", color = accent)
                    }
                }
                Text(
                    if (isSample) "Sample preview (no social opens recorded today):" else "Live preview from today’s records:",
                    color = Muted,
                    fontSize = 11.sp
                )
                Text(
                    previewText,
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBlack)
                        .border(Hairline, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    color = Primary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                OutlinedButton(
                    { onTestRealityCheck(previewStats) },
                    Modifier.fillMaxWidth(),
                    border = HairlineStrong
                ) { Text("Test reality check overlay", color = accent) }
            }
        }
    }
}

@Composable
private fun ThresholdRow(
    label: String,
    value: Int,
    minus: () -> Unit,
    plus: () -> Unit,
    suffix: String = ""
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 13.sp, color = SecondaryText)
        TextButton(minus, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(34.dp)) { Text("−", fontSize = 18.sp, color = Primary) }
        Text("$value$suffix", style = Counter, fontSize = 13.sp, color = Primary, modifier = Modifier.padding(horizontal = 4.dp))
        TextButton(plus, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(34.dp)) { Text("+", fontSize = 18.sp, color = Primary) }
    }
}
