package com.genshintracker.ui.characters

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genshintracker.data.Build
import com.genshintracker.data.GameData
import com.genshintracker.data.WeaponRef
import com.genshintracker.domain.Leveling
import com.genshintracker.domain.LevelState
import com.genshintracker.domain.NeedSection
import com.genshintracker.ui.components.CollapsibleSection
import com.genshintracker.ui.components.ElementBadge
import com.genshintracker.ui.components.EmptyState
import com.genshintracker.ui.components.GameImage
import com.genshintracker.ui.components.LoadingState
import com.genshintracker.ui.components.NeedsView
import com.genshintracker.ui.components.ProgressBar
import com.genshintracker.ui.components.RarityStars
import com.genshintracker.ui.components.SectionCard
import com.genshintracker.ui.components.SpendDialog
import com.genshintracker.ui.components.StepSlider
import com.genshintracker.ui.components.Stepper
import com.genshintracker.ui.components.Tag
import com.genshintracker.ui.navigation.Nav
import com.genshintracker.ui.theme.elementColor
import com.genshintracker.ui.theme.rarityColor

private val TABS = listOf("Resumen", "Materiales", "Talentos", "Constelaciones", "Consejos")

@Composable
fun CharacterDetailScreen(nav: Nav, vm: CharacterDetailViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val state = ui
    if (state == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { LoadingState() }
        return
    }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf<SpendAction?>(null) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header(state, vm) }
            stickyHeader {
                PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp, containerColor = MaterialTheme.colorScheme.background) {
                    TABS.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
                }
            }
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (tab) {
                        0 -> SummaryTab(state, vm, nav) { pending = it }
                        1 -> MaterialsTab(state) { tab = 0 }
                        2 -> TalentsTab(state)
                        3 -> ConstellationsTab(state)
                        else -> AdviceTab(state, vm, nav)
                    }
                }
            }
        }
        IconButton(
            onClick = { nav.back() },
            modifier = Modifier.statusBarsPadding().padding(8.dp),
            colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.45f), contentColor = Color.White),
        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
    }

    pending?.let { action ->
        SpendDialog(action.title, action.items, state.data, state.inventory, onDismiss = { pending = null }) { consume ->
            vm.perform(action, consume)
            pending = null
        }
    }
}

@Composable
private fun Header(ui: CharacterDetailUi, vm: CharacterDetailViewModel) {
    val c = ui.c
    val elColor = elementColor(c.element)
    Box(Modifier.fillMaxWidth().height(300.dp).background(Brush.verticalGradient(listOf(elColor.copy(alpha = 0.35f), MaterialTheme.colorScheme.background)))) {
        GameImage(
            ui.data.imageUrl(c.splash) ?: ui.data.imageUrl(c.icon),
            Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            shape = RoundedCornerShape(0.dp),
        )
        val bgc = MaterialTheme.colorScheme.background
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to bgc.copy(alpha = 0.15f), 0.35f to bgc.copy(alpha = 0.35f), 0.7f to bgc.copy(alpha = 0.85f), 1f to bgc)))
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            RarityStars(c.rarity, 16.dp)
            Text(c.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            if (c.title.isNotBlank()) Text(c.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ElementBadge(c.element)
                Tag(c.weaponText, MaterialTheme.colorScheme.tertiary)
                Tag(c.region, MaterialTheme.colorScheme.secondary)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = ui.p.owned,
                    onClick = { vm.update { it.copy(owned = !it.owned) } },
                    label = { Text(if (ui.p.owned) "Lo tengo" else "No lo tengo") },
                    leadingIcon = { if (ui.p.owned) Icon(Icons.Filled.Check, null) },
                )
                FilterChip(
                    selected = ui.p.goalEnabled,
                    onClick = { vm.update { it.copy(goalEnabled = !it.goalEnabled) } },
                    label = { Text(if (ui.p.goalEnabled) "Con objetivo" else "Sin objetivo") },
                    leadingIcon = { Icon(Icons.Filled.Flag, null) },
                )
            }
        }
    }
}

// ----------------------------------------------------------------------------- Resumen

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryTab(ui: CharacterDetailUi, vm: CharacterDetailViewModel, nav: Nav, onSpend: (SpendAction) -> Unit) {
    val c = ui.c
    SectionCard("Datos") {
        InfoRow("Stat de ascensión", c.substat)
        InfoRow("Rol habitual", c.roles.joinToString(", ").ifEmpty { "Pendiente" })
        if (c.affiliation.isNotBlank()) InfoRow("Afiliación", c.affiliation)
        if (c.birthday.isNotBlank()) InfoRow("Cumpleaños", c.birthday)
        if (c.version.isNotBlank()) InfoRow("Salida", "Versión ${c.version}")
        if (c.description.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(c.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    ProgressCard(ui, vm, nav, onSpend)
    GoalCard(ui, vm)
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, Modifier.weight(0.45f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(0.55f), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ProgressCard(ui: CharacterDetailUi, vm: CharacterDetailViewModel, nav: Nav, onSpend: (SpendAction) -> Unit) {
    val p = ui.p
    var pickWeapon by remember { mutableStateOf(false) }
    SectionCard("Mi progreso", action = {
        Switch(checked = p.owned, onCheckedChange = { v -> vm.update { it.copy(owned = v) } })
    }) {
        if (!p.owned) {
            Text("Marca que lo tienes para guardar su nivel, constelación y talentos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
        }
        Stepper("Nivel", p.level, 1..ui.maxLevel, { vm.setLevel(it, ui.caps) })
        if (p.level in ui.caps) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Ascendido en el nivel ${p.level}", Modifier.weight(1f))
                Switch(checked = p.ascended, onCheckedChange = { v -> vm.update { it.copy(ascended = v, owned = true) } })
            }
        }
        Stepper("Constelación", p.constellation, 0..6, { v -> vm.update { it.copy(constellation = v, owned = true) } }, display = { "C$it" })
        val names = ui.c.levelableTalents.map { it.name }
        listOf(p.talent1, p.talent2, p.talent3).forEachIndexed { i, v ->
            Stepper(talentShort(i, names), v, 1..10, { nv ->
                vm.update {
                    when (i) {
                        0 -> it.copy(talent1 = nv, owned = true)
                        1 -> it.copy(talent2 = nv, owned = true)
                        else -> it.copy(talent3 = nv, owned = true)
                    }
                }
            })
        }
        Spacer(Modifier.height(8.dp))
        val weapon = p.weaponId?.let { ui.data.weaponById[it] }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { pickWeapon = true }
                .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GameImage(ui.data.imageUrl(weapon?.icon), Modifier.size(40.dp), rarity = weapon?.rarity, contentScale = ContentScale.Fit)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Arma equipada", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(weapon?.name ?: "Ninguna (toca para elegir)", style = MaterialTheme.typography.bodyMedium)
            }
            if (weapon != null) TextButton(onClick = { nav.weapon(weapon.id) }) { Text("Ver") }
        }

        val ascend = vm.ascendAction(ui)
        val talentActions = (0..2).mapNotNull { vm.talentAction(ui, it) }
        if (ascend != null || talentActions.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Text("Completar un paso (con opción de restar materiales)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            ascend?.let { a ->
                Button(onClick = { onSpend(a) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.TrendingUp, null); Spacer(Modifier.width(6.dp)); Text(a.title)
                }
            }
            talentActions.forEach { a ->
                OutlinedButton(onClick = { onSpend(a) }, modifier = Modifier.fillMaxWidth()) { Text(a.title, maxLines = 1) }
            }
        }
    }
    if (pickWeapon) {
        WeaponPicker(ui.data, ui.c.weaponType, ui.weapons.filter { it.owned }.map { it.weaponId }.toSet(),
            onDismiss = { pickWeapon = false }) { id ->
            vm.update { it.copy(weaponId = id) }
            pickWeapon = false
        }
    }
}

@Suppress("UNUSED_PARAMETER")
private fun talentShort(i: Int, names: List<String>): String = listOf("Ataque normal", "Habilidad", "Definitiva")[i]

@Composable
private fun WeaponPicker(data: GameData, type: String, owned: Set<String>, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    val list = data.weapons.filter { it.weaponType == type && it.rarity >= 3 }
        .sortedWith(compareByDescending<com.genshintracker.data.Weapon> { it.id in owned }.thenByDescending { it.rarity }.thenBy { it.name })
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Elegir arma") },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                item {
                    Text("Sin arma", Modifier.fillMaxWidth().clickable { onPick(null) }.padding(vertical = 12.dp))
                }
                items(list, key = { it.id }) { w ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(w.id) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        GameImage(data.imageUrl(w.icon), Modifier.size(36.dp), rarity = w.rarity, contentScale = ContentScale.Fit)
                        Spacer(Modifier.width(8.dp))
                        Text(w.name, Modifier.weight(1f), color = rarityColor(w.rarity))
                        if (w.id in owned) Icon(Icons.Filled.Check, "La tengo", tint = Color(0xFF6FCF97))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalCard(ui: CharacterDetailUi, vm: CharacterDetailViewModel) {
    val p = ui.p
    SectionCard("Objetivo", action = {
        Switch(checked = p.goalEnabled, onCheckedChange = { v -> vm.update { it.copy(goalEnabled = v) } })
    }) {
        if (!p.goalEnabled) {
            Text("Activa un objetivo para calcular los materiales que te faltan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SectionCard
        }
        ui.progress?.let { pr ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressBar(pr, Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text("${(pr * 100).toInt()} %", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
        }
        val extra = ui.data.progression.extraLevels.map { it.level }
        val options = Leveling.milestones(ui.caps, 90, extra).drop(1)
        val selected = options.indexOfFirst { it.level == p.goalLevel && it.ascended == p.goalAscended }.let { if (it < 0) options.size - 1 - extra.size else it }
        StepSlider("Nivel objetivo", options, selected, { i -> val o = options[i]; vm.update { it.copy(goalLevel = o.level, goalAscended = o.ascended) } }) {
            Leveling.label(it) + if (it.level > 90) " (Estrella Fugaz)" else ""
        }
        val names = ui.c.levelableTalents.map { it.name }
        listOf(p.goalTalent1, p.goalTalent2, p.goalTalent3).forEachIndexed { i, v ->
            Stepper("${talentShort(i, names)} (objetivo)", v, 1..10, { nv ->
                vm.update {
                    when (i) {
                        0 -> it.copy(goalTalent1 = nv)
                        1 -> it.copy(goalTalent2 = nv)
                        else -> it.copy(goalTalent3 = nv)
                    }
                }
            })
        }
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple(80, true, 8), Triple(90, false, 9), Triple(90, false, 10)).forEach { (lv, asc, t) ->
                FilledTonalButton(onClick = {
                    vm.update { it.copy(goalLevel = lv, goalAscended = asc, goalTalent1 = t, goalTalent2 = t, goalTalent3 = t) }
                }) { Text("${Leveling.label(LevelState(lv, asc))} · $t/$t/$t") }
            }
        }
    }
}

// ----------------------------------------------------------------------------- Materiales

@Composable
private fun MaterialsTab(ui: CharacterDetailUi, goToSummary: () -> Unit) {
    if (ui.p.goalEnabled) {
        if (ui.goalSections.isEmpty()) {
            EmptyState(Icons.Filled.Check, "¡Objetivo cumplido!", "Ya has alcanzado el objetivo que marcaste.")
        } else {
            NeedsView(ui.data, ui.goalSections, ui.inventory, ui.today)
        }
    } else {
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Sin objetivo: se muestra el coste completo (1 → 90 y talentos 1 → 10).", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = goToSummary) { Text("Fijar un objetivo") }
        }
    }
    // Referencia: coste por fase y total
    val calc = ui.calc
    val base = com.genshintracker.domain.CharacterState(LevelState(1), listOf(1, 1, 1))
    val full = calc.characterNeeds(ui.c, base, com.genshintracker.domain.CharacterState(LevelState(90), listOf(10, 1, 1)))
    if (!ui.p.goalEnabled) NeedsView(ui.data, full, ui.inventory, ui.today)
    else {
        Text("Referencia: coste completo de ascensión y de un talento", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        full.forEach { CollapsibleSection(ui.data, it, null) }
    }
}

// ----------------------------------------------------------------------------- Talentos

@Composable
private fun TalentsTab(ui: CharacterDetailUi) {
    val labels = mapOf("normal" to "Ataque normal", "skill" to "Habilidad elemental", "burst" to "Habilidad definitiva", "special" to "Habilidad especial")
    val current = mapOf("normal" to ui.p.talent1, "skill" to ui.p.talent2, "burst" to ui.p.talent3)
    ui.c.talents.forEach { t ->
        ExpandableText(
            title = t.name,
            subtitle = labels[t.key] + (current[t.key]?.takeIf { ui.p.owned }?.let { " · Nv. $it" } ?: ""),
            body = t.description,
        )
    }
    Text("Pasivas", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
    ui.c.passives.forEach { ExpandableText(it.name, null, it.description) }
    if (ui.c.traveler) {
        Text(
            "Nota: el Viajero usa libros distintos según el talento; aquí se muestran los costes del primero.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text("Coste por nivel de talento", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
    ui.c.talentCosts.forEach { tc ->
        CollapsibleSection(ui.data, NeedSection("Nivel ${tc.level - 1} → ${tc.level}", tc.items.associate { it.id.toString() to it.count }), ui.inventory)
    }
}

@Composable
private fun ExpandableText(title: String, subtitle: String?, body: String) {
    var open by remember { mutableStateOf(false) }
    SectionCard {
        Column(Modifier.fillMaxWidth().clickable { open = !open }) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            subtitle?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.height(4.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (open) Int.MAX_VALUE else 3,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!open && body.length > 140) Text("Ver más", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

// ----------------------------------------------------------------------------- Constelaciones

@Composable
private fun ConstellationsTab(ui: CharacterDetailUi) {
    ui.c.constellations.forEach { k ->
        val unlocked = ui.p.owned && ui.p.constellation >= k.level
        SectionCard {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape)
                        .background(if (unlocked) elementColor(ui.c.element) else MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (unlocked) Text("C${k.level}", color = Color.Black, fontWeight = FontWeight.Bold)
                    else Icon(Icons.Filled.Lock, null, Modifier.size(16.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("C${k.level} · ${k.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(k.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------- Consejos

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdviceTab(ui: CharacterDetailUi, vm: CharacterDetailViewModel, nav: Nav) {
    val build: Build? = ui.data.builds.characters[ui.c.id]
    if (build == null) {
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Pendiente", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                "Todavía no hay una recomendación contrastada para este personaje. Puedes apuntar la tuya abajo.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        SectionCard("Sets de artefactos") {
            build.artifactSets.forEachIndexed { i, s ->
                Text("${i + 1}. " + s.pieces.joinToString(" + ") { "${it.set} (${it.count})" }, style = MaterialTheme.typography.bodyMedium)
                if (s.note.isNotBlank()) Text(s.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        build.mainStats?.let { ms ->
            SectionCard("Stats principales") {
                InfoRow("Reloj", ms.sands.joinToString(" / "))
                InfoRow("Cáliz", ms.goblet.joinToString(" / "))
                InfoRow("Corona", ms.circlet.joinToString(" / "))
            }
        }
        if (build.substats.isNotEmpty()) {
            SectionCard("Substats prioritarios") { Text(build.substats.joinToString("  >  "), style = MaterialTheme.typography.bodyMedium) }
        }
        SectionCard("Armas recomendadas") {
            WeaponRefs("5★", build.weapons.fiveStar, ui.data, nav)
            WeaponRefs("4★", build.weapons.fourStar, ui.data, nav)
            WeaponRefs("F2P", build.weapons.f2p, ui.data, nav)
        }
        if (build.talentPriority.isNotBlank()) {
            SectionCard("Prioridad de talentos") { Text(build.talentPriority) }
        }
        if (build.teams.isNotEmpty()) {
            SectionCard("Equipos de ejemplo") {
                build.teams.forEach { team ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        team.mapNotNull { ui.data.characterById[it] }.forEach { m ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(70.dp).clickable { nav.character(m.id) }) {
                                GameImage(ui.data.imageUrl(m.icon), Modifier.size(56.dp), rarity = m.rarity)
                                Text(m.name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        if (build.notes.isNotBlank()) SectionCard("Notas") { Text(build.notes, style = MaterialTheme.typography.bodySmall) }
        Text(
            "Fuente: ${ui.data.builds.fuente} · versión ${ui.data.builds.versionJuego}",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    NotesCard(ui.note, vm::saveNote)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeaponRefs(label: String, refs: List<WeaponRef>, data: GameData, nav: Nav) {
    if (refs.isEmpty()) return
    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        refs.forEach { r ->
            val w = data.weaponById[r.id]
            Row(
                Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { nav.weapon(r.id) }.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GameImage(data.imageUrl(w?.icon), Modifier.size(28.dp), rarity = r.rarity, contentScale = ContentScale.Fit)
                Spacer(Modifier.width(6.dp))
                Text(r.name, style = MaterialTheme.typography.bodySmall, color = rarityColor(r.rarity))
            }
        }
    }
}

@Composable
private fun NotesCard(saved: String, onSave: (String) -> Unit) {
    var text by remember(saved) { mutableStateOf(saved) }
    var justSaved by remember { mutableStateOf(false) }
    LaunchedEffect(justSaved) { if (justSaved) { kotlinx.coroutines.delay(1500); justSaved = false } }
    SectionCard("Mis notas") {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
            placeholder = { Text("Tu build, artefactos que tienes, recordatorios…") },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (justSaved) Text("Guardado ✓", color = Color(0xFF6FCF97), style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onSave(text); justSaved = true }, enabled = text != saved) { Text("Guardar") }
        }
    }
}
