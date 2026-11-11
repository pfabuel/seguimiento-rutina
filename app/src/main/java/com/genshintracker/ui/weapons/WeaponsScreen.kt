package com.genshintracker.ui.weapons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genshintracker.ui.characters.OwnedFilter
import com.genshintracker.ui.characters.SearchField
import com.genshintracker.ui.characters.WEAPON_TYPES
import com.genshintracker.ui.characters.toggle
import com.genshintracker.ui.components.ChipFilterRow
import com.genshintracker.ui.components.EmptyState
import com.genshintracker.ui.components.GameImage
import com.genshintracker.ui.components.LoadingState
import com.genshintracker.ui.components.ProgressBar
import com.genshintracker.ui.components.RarityStars
import com.genshintracker.ui.components.ScreenScaffold
import com.genshintracker.ui.components.StickyTable
import com.genshintracker.ui.components.TableColumn
import com.genshintracker.ui.navigation.Nav
import com.genshintracker.ui.theme.rarityColor

@Composable
fun WeaponsScreen(nav: Nav, vm: WeaponsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showFilters by remember { mutableStateOf(false) }
    ScreenScaffold(
        title = "Armas",
        actions = {
            IconButton(onClick = { vm.setGrid(!ui.grid) }) {
                Icon(if (ui.grid) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView, if (ui.grid) "Ver tabla" else "Ver cuadrícula")
            }
            IconButton(onClick = { showFilters = true }) {
                BadgedBox(badge = { if (ui.filters.activeCount > 0) Badge { Text("${ui.filters.activeCount}") } }) {
                    Icon(Icons.Filled.FilterList, "Filtros")
                }
            }
            IconButton(onClick = nav::settings) { Icon(Icons.Filled.Settings, "Ajustes") }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            val data = ui.data
            if (data == null) { LoadingState(); return@Column }
            SearchField(ui.filters.query, vm::setQuery, "Buscar arma…")
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(5, 4, 3).forEach { r ->
                    FilterChip(selected = r in ui.filters.rarities, onClick = { vm.update { it.copy(rarities = it.rarities.toggle(r)) } },
                        label = { Text("$r★", color = rarityColor(r)) })
                }
                FilterChip(selected = ui.filters.owned == OwnedFilter.OWNED,
                    onClick = { vm.update { it.copy(owned = if (it.owned == OwnedFilter.OWNED) OwnedFilter.ALL else OwnedFilter.OWNED) } },
                    label = { Text("Las tengo") })
            }
            Text(
                "${ui.rows.size} de ${ui.total} armas",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (ui.rows.isEmpty()) {
                EmptyState(Icons.Filled.SearchOff, "Sin resultados", "Ninguna arma coincide con la búsqueda o los filtros.") {
                    TextButton(onClick = { vm.clearFilters(); vm.setQuery("") }) { Text("Quitar filtros") }
                }
            } else if (ui.grid) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(104.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(ui.rows, key = { it.w.id }) { r ->
                        Column(
                            Modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(1.5.dp, if (r.owned) rarityColor(r.w.rarity) else Color.Transparent, RoundedCornerShape(14.dp))
                                .clickable { nav.weapon(r.w.id) },
                        ) {
                            Box {
                                GameImage(data.imageUrl(r.w.icon), Modifier.fillMaxWidth().aspectRatio(1f), rarity = r.w.rarity,
                                    contentScale = ContentScale.Fit, shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                                if (r.owned) Text(
                                    "R${r.p?.refinement} · ${r.p?.level}", style = MaterialTheme.typography.labelSmall, color = Color.White,
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(RoundedCornerShape(6.dp))
                                        .background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 4.dp),
                                )
                            }
                            Column(Modifier.padding(6.dp)) {
                                Text(r.w.name, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                                r.progress?.let { ProgressBar(it, Modifier.fillMaxWidth().padding(top = 4.dp)) }
                            }
                        }
                    }
                }
            } else {
                val first = TableColumn<WeaponRow>("name", "Arma", 176.dp) { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GameImage(data.imageUrl(r.w.icon), Modifier.size(42.dp), rarity = r.w.rarity, contentScale = ContentScale.Fit)
                        Spacer(Modifier.width(8.dp))
                        Text(r.w.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                val cols = listOf(
                    TableColumn<WeaponRow>("rarity", "Rareza", 84.dp) { RarityStars(it.w.rarity, 12.dp) },
                    TableColumn("type", "Tipo", 110.dp) { Text(it.w.weaponText, style = MaterialTheme.typography.bodySmall) },
                    TableColumn("atk", "ATQ base", 96.dp) { Text("${it.w.baseAtk} → ${it.w.maxAtk}", style = MaterialTheme.typography.bodySmall) },
                    TableColumn("substat", "Secundaria", 150.dp) { r ->
                        Text(r.w.substat?.let { "$it ${r.w.substatMax ?: ""}" } ?: "—", style = MaterialTheme.typography.bodySmall, maxLines = 2)
                    },
                    TableColumn("owned", "¿La tengo?", 92.dp) {
                        if (it.owned) Icon(Icons.Filled.CheckCircle, "Sí", tint = Color(0xFF6FCF97)) else Text("—")
                    },
                    TableColumn("level", "Nivel", 64.dp) { r -> Text(if (r.owned) "${r.p?.level}${if (r.p?.ascended == true) "✦" else ""}" else "—") },
                    TableColumn("refinement", "Refin.", 64.dp) { r -> Text(if (r.owned) "R${r.p?.refinement}" else "—") },
                    TableColumn("progress", "Objetivo", 110.dp) { r ->
                        val p = r.progress
                        if (p == null) Text("—") else Column { Text("${(p * 100).toInt()} %", style = MaterialTheme.typography.labelMedium); ProgressBar(p, Modifier.width(90.dp)) }
                    },
                )
                StickyTable(ui.rows, { it.w.id }, first, cols, ui.filters.sortKey, ui.filters.asc, vm::sort, { nav.weapon(it.w.id) })
            }
        }
    }
    if (showFilters) {
        ModalBottomSheet(onDismissRequest = { showFilters = false }) {
            val f = ui.filters
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Filtros", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = vm::clearFilters) { Text("Limpiar") }
                }
                ChipFilterRow("Tipo", WEAPON_TYPES.map { it.first }, f.types, { t -> vm.update { it.copy(types = it.types.toggle(t)) } },
                    { k -> WEAPON_TYPES.first { it.first == k }.second })
                ChipFilterRow("Rareza", listOf(5, 4, 3, 2, 1), f.rarities, { r -> vm.update { it.copy(rarities = it.rarities.toggle(r)) } }, { "$it★" }, { rarityColor(it) })
                ChipFilterRow("Posesión", OwnedFilter.entries.toList(), setOf(f.owned), { o -> vm.update { it.copy(owned = o) } }, { it.label.replace("los", "las") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = f.pendingGoal, onClick = { vm.update { it.copy(pendingGoal = !it.pendingGoal) } }, label = { Text("Con objetivo pendiente") })
                    FilterChip(selected = f.farmableToday, onClick = { vm.update { it.copy(farmableToday = !it.farmableToday) } }, label = { Text("Farmeable hoy") })
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
