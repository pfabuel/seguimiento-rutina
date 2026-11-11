package com.genshintracker.ui.inventory

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.genshintracker.data.GameData
import com.genshintracker.data.GameDataRepository
import com.genshintracker.data.Material
import com.genshintracker.data.MaterialKind
import com.genshintracker.data.ProgressRepository
import com.genshintracker.domain.GoalPlanner
import com.genshintracker.ui.characters.SearchField
import com.genshintracker.ui.components.EmptyState
import com.genshintracker.ui.components.GameImage
import com.genshintracker.ui.components.LoadingState
import com.genshintracker.ui.components.NumberInputDialog
import com.genshintracker.ui.components.ScreenScaffold
import com.genshintracker.ui.components.fmt
import com.genshintracker.ui.components.materialWhere
import com.genshintracker.ui.navigation.Nav
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class InventoryUi(
    val data: GameData? = null,
    val groups: List<Pair<String, List<Material>>> = emptyList(),
    val inventory: Map<String, Long> = emptyMap(),
    val needs: Map<String, Long> = emptyMap(),
    val query: String = "",
    val onlyNeeded: Boolean = false,
)

@HiltViewModel
class InventoryViewModel @Inject constructor(gameRepo: GameDataRepository, private val repo: ProgressRepository) : ViewModel() {
    private val query = MutableStateFlow("")
    private val onlyNeeded = MutableStateFlow(false)

    val ui: StateFlow<InventoryUi> = combine(
        flow { emit(gameRepo.get()) }, repo.inventory, combine(repo.characters, repo.weapons) { c, w -> c to w }, query, onlyNeeded,
    ) { d, inv, (chars, weapons), q, only ->
        val needs = GoalPlanner.totalNeeds(GoalPlanner.goals(d, chars, weapons))
        val qq = q.trim().lowercase()
        val list = d.materials.filter { m ->
            (qq.isEmpty() || m.name.lowercase().contains(qq)) && (!only || (needs[m.id] ?: 0) > 0)
        }
        val groups = MaterialKind.ORDER.mapNotNull { k ->
            val items = list.filter { it.kind == k }.sortedWith(compareBy({ it.sortRank }, { it.rarity }, { it.id }))
            if (items.isEmpty()) null else MaterialKind.label(k) to items
        }
        InventoryUi(d, groups, inv, needs, q, only)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InventoryUi())

    fun setQuery(q: String) { query.value = q }
    fun setOnlyNeeded(v: Boolean) { onlyNeeded.value = v }
    fun set(id: String, count: Long) = viewModelScope.launch { repo.setInventory(id, count) }
}

@Composable
fun InventoryScreen(nav: Nav, vm: InventoryViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Material?>(null) }
    ScreenScaffold(title = "Inventario", actions = { IconButton(onClick = nav::settings) { Icon(Icons.Filled.Settings, "Ajustes") } }) { pad ->
        val data = ui.data
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (data == null) { LoadingState(); return@Column }
            SearchField(ui.query, vm::setQuery, "Buscar material…")
            Row(Modifier.padding(horizontal = 16.dp)) {
                FilterChip(selected = ui.onlyNeeded, onClick = { vm.setOnlyNeeded(!ui.onlyNeeded) }, label = { Text("Solo lo que necesito para mis objetivos") })
            }
            if (ui.groups.isEmpty()) {
                EmptyState(
                    Icons.Filled.Inventory2,
                    if (ui.onlyNeeded) "Nada pendiente" else "Sin resultados",
                    if (ui.onlyNeeded) "Activa objetivos en tus personajes o armas para ver aquí lo que necesitas." else "Prueba con otro nombre.",
                )
                return@Column
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                ui.groups.forEach { (title, items) ->
                    stickyHeader(key = "h_$title") {
                        Text(
                            "$title (${items.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    items(items, key = { it.id }) { m ->
                        InventoryRow(data, m, ui.inventory[m.id] ?: 0L, ui.needs[m.id] ?: 0L, onEdit = { editing = m }) { vm.set(m.id, it) }
                    }
                }
            }
        }
    }
    editing?.let { m ->
        NumberInputDialog(m.name, ui.inventory[m.id] ?: 0L, onDismiss = { editing = null }) { v -> vm.set(m.id, v); editing = null }
    }
}

@Composable
private fun InventoryRow(data: GameData, m: Material, count: Long, need: Long, onEdit: () -> Unit, onSet: (Long) -> Unit) {
    val step = if (m.kind == MaterialKind.MORA) 10_000L else 1L
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        GameImage(data.imageUrl(m.icon), Modifier.size(44.dp), rarity = m.rarity, contentScale = ContentScale.Fit)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(m.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(materialWhere(m), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (need > 0) {
                val ok = count >= need
                Text(
                    if (ok) "Necesitas ${need.fmt()} ✓" else "Necesitas ${need.fmt()} · faltan ${(need - count).fmt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (ok) androidx.compose.ui.graphics.Color(0xFF6FCF97) else MaterialTheme.colorScheme.error,
                )
            }
        }
        FilledTonalIconButton(onClick = { onSet((count - step).coerceAtLeast(0)) }, enabled = count > 0, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Filled.Remove, "Restar")
        }
        Text(
            count.fmt(),
            modifier = Modifier.widthIn(min = 56.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onEdit).padding(horizontal = 4.dp, vertical = 8.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        FilledTonalIconButton(onClick = { onSet(count + step) }, modifier = Modifier.size(40.dp)) { Icon(Icons.Filled.Add, "Sumar") }
    }
}
