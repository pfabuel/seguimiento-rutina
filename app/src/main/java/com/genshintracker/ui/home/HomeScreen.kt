package com.genshintracker.ui.home

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.genshintracker.data.GameData
import com.genshintracker.data.GameDataRepository
import com.genshintracker.data.ProgressRepository
import com.genshintracker.data.Settings
import com.genshintracker.data.SettingsRepository
import com.genshintracker.data.db.ChecklistItem
import com.genshintracker.domain.DomainToday
import com.genshintracker.domain.GameClock
import com.genshintracker.domain.Goal
import com.genshintracker.domain.GoalPlanner
import com.genshintracker.domain.HEROS_WIT_ID
import com.genshintracker.domain.MORA_ID
import com.genshintracker.domain.ResinClock
import com.genshintracker.domain.formatHm
import com.genshintracker.domain.missing
import com.genshintracker.notifications.ResinReminder
import com.genshintracker.ui.components.GameImage
import com.genshintracker.ui.components.LoadingState
import com.genshintracker.ui.components.NumberInputDialog
import com.genshintracker.ui.components.ProgressBar
import com.genshintracker.ui.components.ScreenScaffold
import com.genshintracker.ui.components.SectionCard
import com.genshintracker.ui.components.fmt
import com.genshintracker.ui.navigation.Nav
import com.genshintracker.ui.planner.minuteTicker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class HomeUi(
    val data: GameData,
    val settings: Settings,
    val now: Instant,
    val today: Int,
    val gameDate: String,
    val untilReset: String,
    val domains: List<DomainToday>,
    val closest: List<Goal>,
    val goalCount: Int,
    val moraMissing: Long,
    val witsMissing: Long,
    val checklist: List<ChecklistItem>,
    val ownedCount: Int,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    gameRepo: GameDataRepository,
    private val repo: ProgressRepository,
    private val settingsRepo: SettingsRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    init {
        viewModelScope.launch { repo.ensureDefaultChecklist() }
    }

    val ui: StateFlow<HomeUi?> = combine(
        flow { emit(gameRepo.get()) },
        combine(repo.characters, repo.weapons, repo.inventory) { c, w, i -> Triple(c, w, i) },
        repo.checklist,
        settingsRepo.settings,
        minuteTicker(),
    ) { d, (chars, weapons, inv), checklist, s, now ->
        val today = GameClock.gameDayNumber(now, s.server)
        val goals = GoalPlanner.goals(d, chars, weapons)
        val miss = missing(GoalPlanner.totalNeeds(goals), inv)
        HomeUi(
            d, s, now, today, GameClock.gameDate(now, s.server).toString(), GameClock.timeUntilReset(now, s.server).formatHm(),
            GoalPlanner.domainsToday(d, goals, inv, today),
            goals.filter { it.progress < 1f }.sortedByDescending { it.progress }.take(5),
            goals.size,
            miss[MORA_ID] ?: 0L,
            miss[HEROS_WIT_ID] ?: 0L,
            checklist,
            chars.count { it.owned },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun toggle(item: ChecklistItem, gameDate: String) = viewModelScope.launch { repo.toggleChecklist(item, gameDate) }
    fun addChecklist(title: String) = viewModelScope.launch { repo.addChecklist(title) }
    fun deleteChecklist(id: Long) = viewModelScope.launch { repo.deleteChecklist(id) }

    fun setResin(value: Int, notify: Boolean) = viewModelScope.launch {
        val now = Instant.now()
        settingsRepo.setResin(value, now)
        val info = ui.value?.data?.progression?.resin ?: return@launch
        if (notify) ResinReminder.schedule(context, ResinClock.fullAt(value, now, info))
    }

    fun setNotify(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setResinNotify(enabled)
        val u = ui.value ?: return@launch
        val s = u.settings
        if (enabled && s.resin != null && s.resinAt != null) {
            ResinReminder.schedule(context, ResinClock.fullAt(s.resin, s.resinAt, u.data.progression.resin))
        } else {
            ResinReminder.cancel(context)
        }
    }
}

@Composable
fun HomeScreen(nav: Nav, vm: HomeViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsStateWithLifecycle()
    ScreenScaffold(title = "Genshin Tracker", actions = { IconButton(onClick = nav::settings) { Icon(Icons.Filled.Settings, "Ajustes") } }) { pad ->
        val ui = state
        if (ui == null) { LoadingState(Modifier.padding(pad)); return@ScreenScaffold }
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { DayCard(ui) }
            item { ResinCard(ui, vm) }
            item { FarmCard(ui, nav) }
            item { GoalsCard(ui, nav) }
            item { ChecklistCard(ui, vm) }
        }
    }
}

@Composable
private fun DayCard(ui: HomeUi) {
    SectionCard {
        Text(GameClock.dayName(ui.today), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("Día de juego en ${ui.settings.server.label} · reinicio en ${ui.untilReset}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text("${ui.ownedCount} personajes registrados · ${ui.goalCount} objetivos activos", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ResinCard(ui: HomeUi, vm: HomeViewModel) {
    val info = ui.data.progression.resin
    val s = ui.settings
    var editing by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> vm.setNotify(granted) }
    SectionCard("Resina original", action = {
        IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, "Introducir resina") }
    }) {
        if (s.resin == null || s.resinAt == null) {
            Text("Introduce tu resina actual para estimar cuándo se llenará.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton(onClick = { editing = true }) { Text("Introducir resina") }
        } else {
            val cur = ResinClock.current(s.resin, s.resinAt, ui.now, info)
            val full = ResinClock.fullAt(s.resin, s.resinAt, info)
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$cur", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(" / ${info.max}", style = MaterialTheme.typography.titleMedium)
            }
            ProgressBar(cur / info.max.toFloat(), Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            val fmt = DateTimeFormatter.ofPattern("EEEE HH:mm", Locale.forLanguageTag("es-ES")).withZone(ZoneId.systemDefault())
            Text(
                if (full == null || !full.isAfter(ui.now)) "¡Resina llena!" else "Llena el ${fmt.format(full)} (en ${java.time.Duration.between(ui.now, full).formatHm()})",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text("Avisarme cuando esté llena", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = s.resinNotify, onCheckedChange = { on ->
                if (on && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.setNotify(on)
            })
        }
    }
    if (editing) {
        NumberInputDialog("Resina actual", s.resin?.let { ResinClock.current(it, s.resinAt ?: ui.now, ui.now, info).toLong() } ?: 0L, max = 2000,
            onDismiss = { editing = false }) { v ->
            vm.setResin(v.toInt(), s.resinNotify); editing = false
        }
    }
    LaunchedEffect(Unit) { ResinReminder.createChannel(context) }
}

@Composable
private fun FarmCard(ui: HomeUi, nav: Nav) {
    SectionCard("Farmeo de hoy", action = {
        TextButton(onClick = { nav.tab("planner") }) { Text("Planificador"); Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(16.dp)) }
    }) {
        if (ui.goalCount == 0) {
            Text("Sin objetivos todavía. Abre un personaje y activa «Objetivo».", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (ui.domains.isEmpty()) {
            Text("Hoy no hay dominios con materiales que necesites.", style = MaterialTheme.typography.bodySmall)
        } else {
            ui.domains.forEach { d ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    val m = ui.data.materialById[d.materials.last().first]
                    GameImage(ui.data.imageUrl(m?.icon), Modifier.size(36.dp), rarity = m?.rarity)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(d.domainName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Para " + d.forWhom.joinToString(", "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (ui.moraMissing > 0 || ui.witsMissing > 0) {
            Spacer(Modifier.height(8.dp))
            Text("Te faltan en total: ${ui.moraMissing.fmt()} de Mora y ${ui.witsMissing.fmt()} Experiencias del héroe", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun GoalsCard(ui: HomeUi, nav: Nav) {
    if (ui.closest.isEmpty()) return
    SectionCard("Más cerca de completar") {
        ui.closest.forEach { g ->
            Row(
                Modifier.fillMaxWidth().clickable { if (g.isCharacter) nav.character(g.id) else nav.weapon(g.id) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GameImage(ui.data.imageUrl(g.icon), Modifier.size(44.dp), rarity = g.rarity)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(g.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(g.summary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    ProgressBar(g.progress, Modifier.fillMaxWidth().padding(top = 4.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text("${(g.progress * 100).toInt()} %", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ChecklistCard(ui: HomeUi, vm: HomeViewModel) {
    var adding by remember { mutableStateOf(false) }
    var editMode by remember { mutableStateOf(false) }
    val done = ui.checklist.count { it.doneOnGameDate == ui.gameDate }
    SectionCard("Checklist diaria ($done/${ui.checklist.size})", action = {
        Row {
            IconButton(onClick = { editMode = !editMode }) { Icon(Icons.Filled.Edit, "Editar lista") }
            IconButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, "Añadir tarea") }
        }
    }) {
        Text("Se reinicia sola a las 04:00 del servidor.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ui.checklist.forEach { item ->
            val checked = item.doneOnGameDate == ui.gameDate
            Row(Modifier.fillMaxWidth().clickable { vm.toggle(item, ui.gameDate) }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = checked, onCheckedChange = { vm.toggle(item, ui.gameDate) })
                Text(item.title, Modifier.weight(1f), textDecoration = if (checked) TextDecoration.LineThrough else null,
                    color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                if (editMode) IconButton(onClick = { vm.deleteChecklist(item.id) }) { Icon(Icons.Filled.Close, "Eliminar") }
            }
        }
    }
    if (adding) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Nueva tarea diaria") },
            text = { OutlinedTextField(text, { text = it }, singleLine = true, placeholder = { Text("p. ej. Pescar") }) },
            confirmButton = { TextButton(onClick = { if (text.isNotBlank()) vm.addChecklist(text.trim()); adding = false }) { Text("Añadir") } },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Cancelar") } },
        )
    }
}
