package com.genshintracker.ui.characters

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import com.genshintracker.ui.components.ChipFilterRow
import com.genshintracker.ui.components.ElementBadge
import com.genshintracker.ui.components.EmptyState
import com.genshintracker.ui.components.GameImage
import com.genshintracker.ui.components.LoadingState
import com.genshintracker.ui.components.ProgressBar
import com.genshintracker.ui.components.RarityStars
import com.genshintracker.ui.components.ScreenScaffold
import com.genshintracker.ui.components.StickyTable
import com.genshintracker.ui.components.TableColumn
import com.genshintracker.ui.navigation.Nav
import com.genshintracker.ui.theme.elementColor
import com.genshintracker.ui.theme.rarityColor

@Composable
fun CharactersScreen(nav: Nav, vm: CharactersViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showFilters by remember { mutableStateOf(false) }
    ScreenScaffold(
        title = "Personajes",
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
        val data = ui.data
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (data == null) { LoadingState(); return@Column }
            SearchField(ui.filters.query, vm::setQuery, "Buscar personaje…")
            QuickFilters(ui, vm)
            Text(
                "${ui.rows.size} de ${ui.total} personajes",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (ui.rows.isEmpty()) {
                EmptyState(Icons.Filled.SearchOff, "Sin resultados", "Ningún personaje coincide con la búsqueda o los filtros.") {
                    TextButton(onClick = { vm.clearFilters(); vm.setQuery("") }) { Text("Quitar filtros") }
                }
            } else if (ui.grid) {
                CharacterGrid(ui, nav)
            } else {
                CharacterTable(ui, vm, nav)
            }
        }
    }
    if (showFilters) {
        ModalBottomSheet(onDismissRequest = { showFilters = false }) {
            CharacterFilterSheet(ui, vm)
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        trailingIcon = { if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Filled.Clear, "Borrar") } },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
    )
}

@Composable
private fun QuickFilters(ui: CharactersUi, vm: CharactersViewModel) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ELEMENTS.forEach { e ->
            FilterChip(
                selected = e in ui.filters.elements,
                onClick = { vm.update { it.copy(elements = it.elements.toggle(e)) } },
                label = { Text(e) },
                leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(elementColor(e))) },
            )
        }
    }
}

@Composable
private fun CharacterTable(ui: CharactersUi, vm: CharactersViewModel, nav: Nav) {
    val data = ui.data ?: return
    val first = TableColumn<CharacterRow>("name", "Personaje", 168.dp) { r ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            GameImage(data.imageUrl(r.c.icon), Modifier.size(42.dp), rarity = r.c.rarity)
            Spacer(Modifier.width(8.dp))
            Text(r.c.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    val cols = listOf(
        TableColumn<CharacterRow>("rarity", "Rareza", 84.dp) { RarityStars(it.c.rarity, 12.dp) },
        TableColumn("element", "Elemento", 96.dp) { ElementBadge(it.c.element, compact = true) },
        TableColumn("weapon", "Arma", 112.dp) { Text(it.c.weaponText, style = MaterialTheme.typography.bodySmall) },
        TableColumn("region", "Región", 100.dp) { Text(it.c.region, style = MaterialTheme.typography.bodySmall) },
        TableColumn("substat", "Stat asc.", 120.dp) { Text(it.c.substat, style = MaterialTheme.typography.bodySmall) },
        TableColumn("role", "Rol", 130.dp) {
            Text(it.c.roles.joinToString(", ").ifEmpty { "Pendiente" }, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                color = if (it.c.roles.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
        },
        TableColumn("owned", "¿Lo tengo?", 92.dp) {
            if (it.owned) Icon(Icons.Filled.CheckCircle, "Sí", tint = Color(0xFF6FCF97)) else Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        TableColumn("level", "Nivel", 64.dp) { r -> Text(if (r.owned) "${r.p?.level}${if (r.p?.ascended == true) "✦" else ""}" else "—") },
        TableColumn("const", "Const.", 64.dp) { r -> Text(if (r.owned) "C${r.p?.constellation}" else "—") },
        TableColumn("talents", "Talentos", 84.dp) { r -> Text(if (r.owned) r.p!!.talents.joinToString("/") else "—") },
        TableColumn("progress", "Objetivo", 110.dp) { r ->
            val p = r.progress
            if (p == null) Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else Column { Text("${(p * 100).toInt()} %", style = MaterialTheme.typography.labelMedium); ProgressBar(p, Modifier.width(90.dp)) }
        },
    )
    StickyTable(
        rows = ui.rows,
        rowKey = { it.c.id },
        first = first,
        columns = cols,
        sortKey = ui.filters.sortKey,
        sortAsc = ui.filters.asc,
        onSort = vm::sort,
        onRowClick = { nav.character(it.c.id) },
    )
}

@Composable
private fun CharacterGrid(ui: CharactersUi, nav: Nav) {
    val data = ui.data ?: return
    LazyVerticalGrid(
        columns = GridCells.Adaptive(104.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(ui.rows, key = { it.c.id }) { r ->
            Column(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.5.dp, if (r.owned) rarityColor(r.c.rarity) else Color.Transparent, RoundedCornerShape(14.dp))
                    .clickable { nav.character(r.c.id) },
            ) {
                Box {
                    GameImage(
                        data.imageUrl(r.c.icon),
                        Modifier.fillMaxWidth().aspectRatio(1f),
                        rarity = r.c.rarity,
                        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                    )
                    Box(Modifier.padding(6.dp).size(12.dp).clip(CircleShape).background(elementColor(r.c.element)))
                    if (r.owned) {
                        Text(
                            "C${r.p?.constellation} · ${r.p?.level}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                                .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 4.dp),
                        )
                    }
                }
                Column(Modifier.padding(6.dp)) {
                    Text(r.c.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    r.progress?.let { ProgressBar(it, Modifier.fillMaxWidth().padding(top = 4.dp)) }
                }
            }
        }
    }
}

@Composable
private fun CharacterFilterSheet(ui: CharactersUi, vm: CharactersViewModel) {
    val f = ui.filters
    val regions = ui.data?.characters?.map { it.region }?.distinct()?.sorted() ?: emptyList()
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Filtros", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = vm::clearFilters) { Text("Limpiar") }
        }
        ChipFilterRow("Elemento", ELEMENTS, f.elements, { e -> vm.update { it.copy(elements = it.elements.toggle(e)) } }, { it }, { elementColor(it) })
        ChipFilterRow("Arma", WEAPON_TYPES.map { it.first }, f.weapons, { w -> vm.update { it.copy(weapons = it.weapons.toggle(w)) } },
            { k -> WEAPON_TYPES.first { it.first == k }.second })
        ChipFilterRow("Rareza", listOf(5, 4), f.rarities, { r -> vm.update { it.copy(rarities = it.rarities.toggle(r)) } }, { "$it★" }, { rarityColor(it) })
        ChipFilterRow("Región", regions, f.regions, { r -> vm.update { it.copy(regions = it.regions.toggle(r)) } }, { it })
        ChipFilterRow("Rol", ROLES, f.roles, { r -> vm.update { it.copy(roles = it.roles.toggle(r)) } }, { it })
        ChipFilterRow("Posesión", OwnedFilter.entries.toList(), setOf(f.owned), { o -> vm.update { it.copy(owned = o) } }, { it.label })
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = f.pendingGoal, onClick = { vm.update { it.copy(pendingGoal = !it.pendingGoal) } }, label = { Text("Con objetivo pendiente") })
            FilterChip(selected = f.farmableToday, onClick = { vm.update { it.copy(farmableToday = !it.farmableToday) } }, label = { Text("Farmeable hoy") })
        }
        Spacer(Modifier.height(24.dp))
    }
}
