package com.genshintracker.ui.weapons

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genshintracker.data.Character
import com.genshintracker.data.GameData
import com.genshintracker.domain.Leveling
import com.genshintracker.ui.characters.InfoRow
import com.genshintracker.ui.characters.SpendAction
import com.genshintracker.ui.components.EmptyState
import com.genshintracker.ui.components.GameImage
import com.genshintracker.ui.components.LoadingState
import com.genshintracker.ui.components.NeedsView
import com.genshintracker.ui.components.ProgressBar
import com.genshintracker.ui.components.RarityStars
import com.genshintracker.ui.components.ScreenScaffold
import com.genshintracker.ui.components.SectionCard
import com.genshintracker.ui.components.SpendDialog
import com.genshintracker.ui.components.StepSlider
import com.genshintracker.ui.components.Stepper
import com.genshintracker.ui.components.Tag
import com.genshintracker.ui.navigation.Nav

@Composable
fun WeaponDetailScreen(nav: Nav, vm: WeaponDetailViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsStateWithLifecycle()
    val ui = state
    var pending by remember { mutableStateOf<SpendAction?>(null) }
    ScreenScaffold(title = ui?.w?.name ?: "Arma", onBack = { nav.back() }) { pad ->
        if (ui == null) { LoadingState(Modifier.padding(pad)); return@ScreenScaffold }
        val w = ui.w
        val p = ui.p
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GameImage(ui.data.imageUrl(w.icon), Modifier.size(96.dp), rarity = w.rarity, contentScale = ContentScale.Fit)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(w.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        RarityStars(w.rarity, 16.dp)
                        Spacer(Modifier.height(4.dp))
                        Tag(w.weaponText, MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
            item {
                SectionCard("Estadísticas") {
                    InfoRow("ATQ base", "${w.baseAtk} (nv. 1) → ${w.maxAtk} (nv. ${w.maxLevel})")
                    w.substat?.let { InfoRow(it, "${w.substatBase ?: "—"} → ${w.substatMax ?: "—"}") }
                    if (w.version.isNotBlank()) InfoRow("Versión", w.version)
                }
            }
            if (w.passiveName != null) item { PassiveCard(w.passiveName, w.passiveR1, w.passiveR5) }
            item {
                SectionCard("Mi progreso", action = { Switch(checked = p.owned, onCheckedChange = { v -> vm.update { it.copy(owned = v) } }) }) {
                    Stepper("Nivel", p.level, 1..w.maxLevel, { vm.setLevel(it, ui.caps) })
                    if (p.level in ui.caps) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Ascendida en el nivel ${p.level}", Modifier.weight(1f))
                            Switch(checked = p.ascended, onCheckedChange = { v -> vm.update { it.copy(ascended = v, owned = true) } })
                        }
                    }
                    Stepper("Refinamiento", p.refinement, 1..5, { v -> vm.update { it.copy(refinement = v, owned = true) } }, display = { "R$it" })
                    vm.ascendAction(ui)?.let { a ->
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { pending = a }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.TrendingUp, null); Spacer(Modifier.width(6.dp)); Text(a.title)
                        }
                    }
                }
            }
            item {
                SectionCard("Objetivo", action = { Switch(checked = p.goalEnabled, onCheckedChange = { v -> vm.update { it.copy(goalEnabled = v) } }) }) {
                    if (!p.goalEnabled) {
                        Text("Activa un objetivo para calcular los materiales que faltan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        return@SectionCard
                    }
                    ui.progress?.let { pr ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressBar(pr, Modifier.weight(1f)); Spacer(Modifier.width(8.dp)); Text("${(pr * 100).toInt()} %", fontWeight = FontWeight.Bold)
                        }
                    }
                    val options = Leveling.milestones(ui.caps, w.maxLevel).drop(1)
                    val sel = options.indexOfFirst { it.level == p.goalLevel && it.ascended == p.goalAscended }.let { if (it < 0) options.lastIndex else it }
                    StepSlider("Nivel objetivo", options, sel, { i -> val o = options[i]; vm.update { it.copy(goalLevel = o.level, goalAscended = o.ascended) } }) { Leveling.label(it) }
                    Stepper("Refinamiento objetivo", p.goalRefinement, 1..5, { v -> vm.update { it.copy(goalRefinement = v) } }, display = { "R$it" })
                    if (p.goalRefinement > p.refinement) {
                        Text(
                            "Para refinar necesitas ${p.goalRefinement - p.refinement} copia(s) más de esta arma.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (p.goalEnabled) {
                item {
                    if (ui.goalSections.isEmpty()) EmptyState(Icons.Filled.Check, "¡Objetivo cumplido!", "El arma ya está al nivel que querías.")
                    else NeedsView(ui.data, ui.goalSections, ui.inventory, ui.today)
                }
            } else {
                item {
                    Text("Coste completo (1 → ${w.maxLevel})", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    NeedsView(ui.data, ui.calc.weaponNeeds(w, com.genshintracker.domain.LevelState(1), com.genshintracker.domain.LevelState(w.maxLevel)), ui.inventory, ui.today)
                }
            }
            if (ui.recommendedFor.isNotEmpty()) item { CharacterStrip("Personajes que suelen usarla", ui.recommendedFor, ui.data, nav) }
            if (ui.equippedBy.isNotEmpty()) item { CharacterStrip("Equipada por", ui.equippedBy, ui.data, nav) }
            if (w.description.isNotBlank()) item {
                Text(w.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        pending?.let { a ->
            SpendDialog(a.title, a.items, ui.data, ui.inventory, onDismiss = { pending = null }) { consume ->
                vm.performAscend(a, consume); pending = null
            }
        }
    }
}

@Composable
private fun PassiveCard(name: String, r1: String?, r5: String?) {
    var r by remember { mutableStateOf(1) }
    SectionCard("Pasiva: $name") {
        if (r5 != null) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(1, 5).forEachIndexed { i, v ->
                    SegmentedButton(selected = r == v, onClick = { r = v }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text("R$v") }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Text(if (r == 1) r1 ?: "" else r5 ?: "", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CharacterStrip(title: String, chars: List<Character>, data: GameData, nav: Nav) {
    SectionCard(title) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(chars, key = { it.id }) { c ->
                Column(Modifier.width(72.dp).clickable { nav.character(c.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    GameImage(data.imageUrl(c.icon), Modifier.size(60.dp), rarity = c.rarity)
                    Text(c.name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}
