package com.omkar.latchgate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementsSheet(
    achievements: List<Achievement>,
    enabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val accent = LocalAccent.current
    val unlockedCount = remember(achievements) { achievements.count { it.unlocked } }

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
                    Text("Achievements", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("$unlockedCount of ${achievements.size} milestones unlocked · zero guilt or streaks lost", color = Muted, fontSize = 12.sp)
                }
                TextButton(onClose) { Text("Done", color = accent) }
            }

            Panel(color = CardElevated) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Show achievements shortcut", Modifier.weight(1f), fontSize = 14.sp)
                    Switch(enabled, onToggleEnabled)
                }
            }

            achievements.forEach { a ->
                Panel(
                    color = CardElevated,
                    border = if (a.unlocked) androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.4f)) else Hairline
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = if (a.unlocked) Primary else SecondaryText)
                            Text(a.description, color = Muted, fontSize = 12.sp)
                        }
                        Badge(if (a.unlocked) "Unlocked ✓" else "${a.current}/${a.target}", if (a.unlocked) accent else Muted)
                    }
                    LinearProgressIndicator(
                        progress = { (a.current.toFloat() / a.target.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = if (a.unlocked) accent else SecondaryText,
                        trackColor = CellEmpty
                    )
                }
            }
        }
    }
}
