package com.genshintracker.ui.planner

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.genshintracker.data.GameData
import com.genshintracker.data.GameDataRepository
import com.genshintracker.data.MaterialKind
import com.genshintracker.data.ProgressRepository
import com.genshintracker.data.Settings
import com.genshintracker.data.SettingsRepository
import com.genshintracker.domain.DomainToday
import com.genshintracker.domain.GameClock
import com.genshintracker.domain.GoalCoverage
import com.genshintracker.domain.GoalPlanner
import com.genshintracker.domain.ResinEstimate
import com.genshintracker.domain.ResinEstimator
import com.genshintracker.domain.formatHm
import com.genshintracker.domain.missing
import com.genshintracker.ui.components.EmptyState
import com.genshintracker.ui.components.GameImage
import com.genshintracker.ui.components.LoadingState
import com.genshintracker.ui.components.MaterialLine
import com.genshintracker.ui.components.ProgressBar
import com.genshintracker.ui.components.ScreenScaffold
import com.genshintracker.ui.components.SectionCard
import com.genshintracker.ui.components.fmt
import com.genshintracker.ui.components.sortedItems
import com.genshintracker.ui.navigation.Nav
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/** Emite la hora actual cada minuto (para cuentas atrás y cambio de día). */
fun minuteTicker(): Flow<Instant> = flow {
    while (true) {
        emit(Instant.now())
        delay(60_000)
    }
}

data class PlannerUi(
    val data: GameData,
    val settings: Settings,
    val today: Int,
    val untilReset: String,
    val openDomainsToday: List<String>,
    val domains: List<DomainToday>,
    val coverage: List<GoalCoverage>,
    val missingTotal: Map<String, Long>,
    val inventory: Map<String, Long>,
    val resin: ResinEstimate,
)

@HiltViewModel
class PlannerViewModel @Inject constructor(
    gameRepo: GameDataRepository,
    private val repo: ProgressRepository,
    settingsRepo: SettingsRepository,
) : ViewModel() {
    val ui: StateFlow<PlannerUi?> = combine(
        flow { emit(gameRepo.get()) },
        combine(repo.characters, repo.weapons) { c, w -> c to w },
        repo.inventory,
        settingsRepo.settings,
        minuteTicker(),
    ) { d, (chars, weapons), inv, s, now ->
        val today = GameClock.gameDayNumber(now, s.server)
        val goals = GoalPlanner.goals(d, chars, weapons)
        val miss = missing(GoalPlanner.totalNeeds(goals), inv)
        val open = d.materials.filter { (it.kind == MaterialKind.TALENT_BOOK || it.kind == MaterialKind.WEAPON_DOMAIN) && GameClock.isAvailable(it.days, today) }
            .mapNotNull { it.domain?.name }.distinct().sorted()
        PlannerUi(
            d, s, today, GameClock.timeUntilReset(now, s.server).formatHm(), open,
            GoalPlanner.domainsToday(d, goals, inv, today),
            GoalPlanner.coverage(goals, inv), miss, inv,
            ResinEstimator.estimate(miss, d.materialById, d.progression.resin),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun move(keys: List<String>, from: Int, to: Int) = viewModelScope.launch {
        if (to !in keys.indices) return@launch
        val list = keys.toMutableList()
        val k = list.removeAt(from)
        list.add(to, k)
        repo.reorderGoals(list)
    }
}

@Composable
fun PlannerScreen(nav: Nav, vm: PlannerViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsStateWithLifecycle()
    ScreenScaffold(title = "Planificador", actions = { IconButton(onClick = nav::settings) { Icon(Icons.Filled.Settings, "Ajustes") } }) { pad ->
        val ui = state
        if (ui == null) { LoadingState(Modifier.padding(pad)); return@ScreenScaffold }
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { TodayCard(ui) }
            if (ui.coverage.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Filled.CalendarMonth, "Aún no tienes objetivos",
                        "Abre un personaje o un arma, activa «Objetivo» y aquí verás qué farmear cada día, la lista de la compra y la resina estimada.",
                    )
                }
                return@LazyColumn
            }
            item { FarmTodayCard(ui) }
            item { PriorityCard(ui, nav, vm) }
            item { ShoppingListCard(ui) }
            item { ResinCard(ui) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodayCard(ui: PlannerUi) {
    SectionCard("Hoy: ${GameClock.dayName(ui.today)}") {
        Text("Servidor ${ui.settings.server.label} · reinicio diario en ${ui.untilReset}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (ui.today == 7) Text("¡Domingo! Todos los dominios están abiertos.", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
        Text("Dominios abiertos hoy (${ui.openDomainsToday.size})", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ui.openDomainsToday.forEach { SuggestionChip(onClick = {}, label = { Text(it.substringAfter(": "), style = MaterialTheme.typography.labelSmall) }) }
        }
    }
}

@Composable
private fun FarmTodayCard(ui: PlannerUi) {
    SectionCard("Qué farmear hoy") {
        if (ui.domains.isEmpty()) {
            Text("Hoy no hay dominios con materiales que necesites. ¡Aprovecha para jefes, especialidades o drops comunes!", style = MaterialTheme.typography.bodyMedium)
            return@SectionCard
        }
        ui.domains.forEachIndexed { i, d ->
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
            Text(d.domainName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(listOfNotNull(d.region, "Para: " + d.forWhom.joinToString(", ")).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            d.materials.forEach { (id, n) ->
                val m = ui.data.materialById[id]
                MaterialLine(m, ui.data.imageUrl(m?.icon), n + (ui.inventory[id] ?: 0L), ui.inventory[id] ?: 0L)
            }
        }
    }
}

@Composable
private fun PriorityCard(ui: PlannerUi, nav: Nav, vm: PlannerViewModel) {
    val keys = ui.coverage.map { it.goal.key }
    SectionCard("Mis objetivos (por prioridad)") {
        Text("El inventario se reparte en este orden. Usa las flechas para reordenar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        ui.coverage.forEachIndexed { i, cov ->
            val g = cov.goal
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", Modifier.width(22.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                GameImage(ui.data.imageUrl(g.icon), Modifier.size(40.dp).clickable { if (g.isCharacter) nav.character(g.id) else nav.weapon(g.id) }, rarity = g.rarity)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(g.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(g.summary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProgressBar(cov.coverage, Modifier.weight(1f), if (cov.missing.isEmpty()) Color(0xFF6FCF97) else MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(if (cov.missing.isEmpty()) "¡Listo!" else "${(cov.coverage * 100).toInt()} % cubierto", style = MaterialTheme.typography.labelSmall)
                    }
                }
                IconButton(onClick = { vm.move(keys, i, i - 1) }, enabled = i > 0) { Icon(Icons.Filled.ArrowUpward, "Subir") }
                IconButton(onClick = { vm.move(keys, i, i + 1) }, enabled = i < keys.lastIndex) { Icon(Icons.Filled.ArrowDownward, "Bajar") }
            }
        }
    }
}

@Composable
private fun ShoppingListCard(ui: PlannerUi) {
    SectionCard("Lista de la compra (todo lo que falta)") {
        if (ui.missingTotal.isEmpty()) {
            Text("¡Tienes todo lo necesario para tus objetivos! 🎉", color = Color(0xFF6FCF97))
            return@SectionCard
        }
        val sorted = ui.data.sortedItems(ui.missingTotal)
        var lastKind: String? = null
        sorted.forEach { (id, n) ->
            val m = ui.data.materialById[id]
            if (m?.kind != lastKind) {
                lastKind = m?.kind
                Text(MaterialKind.label(m?.kind ?: ""), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
            }
            MaterialLine(m, ui.data.imageUrl(m?.icon), n, availableToday = m?.let { it.days.isNotEmpty() && GameClock.isAvailable(it.days, ui.today) })
        }
    }
}

@Composable
private fun ResinCard(ui: PlannerUi) {
    val r = ui.resin
    val info = ui.data.progression.resin
    SectionCard("Estimación de resina") {
        if (r.lines.isEmpty()) {
            Text("No necesitas gastar resina para lo que te falta.")
            return@SectionCard
        }
        r.lines.forEach { l ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(l.label, Modifier.weight(1f))
                Text("${l.runs.toInt()} × → ${l.resin.fmt()}", fontWeight = FontWeight.SemiBold)
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        Row {
            Text("Total", Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text("${r.total.fmt()} de resina", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Text("≈ ${"%.1f".format(r.days)} días de regeneración natural (${24 * 60 / info.minutesPerResin} al día, 1 cada ${info.minutesPerResin} min, máx. ${info.max}).",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text(
            "Aproximación con rendimientos medios a Nivel de Mundo 8-9. Dominios ${info.talentDomain}, jefes ${info.normalBoss}, " +
                "semanales ${info.weeklyBossDiscounted} (las ${info.weeklyBossDiscountedRuns} primeras de la semana; luego ${info.weeklyBoss}). " +
                "La Mora y la EXP también se consiguen fuera de la irrigación, así que esa parte suele ser menor.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
