package com.genshintracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.genshintracker.data.GameData
import com.genshintracker.data.MaterialKind
import com.genshintracker.domain.GameClock
import com.genshintracker.domain.NeedSection
import com.genshintracker.domain.missing
import com.genshintracker.domain.total

/** Ordena materiales por tipo y rareza para mostrarlos de forma consistente. */
fun GameData.sortedItems(items: Map<String, Long>): List<Pair<String, Long>> =
    items.entries.sortedWith(
        compareBy<Map.Entry<String, Long>>(
            { MaterialKind.ORDER.indexOf(materialById[it.key]?.kind ?: "") },
            { materialById[it.key]?.sortRank ?: 0 },
            { materialById[it.key]?.rarity ?: 0 },
        ),
    ).map { it.key to it.value }

/** Calculadora: total que falta + desglose por fase. */
@Composable
fun NeedsView(data: GameData, sections: List<NeedSection>, inventory: Map<String, Long>, today: Int) {
    val total = sections.total()
    val miss = missing(total, inventory)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard("Total") {
            if (miss.isEmpty()) {
                Text("¡Tienes todo lo necesario en el inventario! 🎉", color = Color(0xFF6FCF97))
                Spacer(Modifier.height(8.dp))
            } else {
                Text(
                    "Faltan ${miss.size} de ${total.size} materiales (descontando tu inventario).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            data.sortedItems(total).forEach { (id, n) ->
                val m = data.materialById[id]
                MaterialLine(m, data.imageUrl(m?.icon), n, inventory[id] ?: 0L, m?.let { it.days.isNotEmpty() && GameClock.isAvailable(it.days, today) })
            }
        }
        sections.forEach { s -> CollapsibleSection(data, s, inventory) }
    }
}

@Composable
fun CollapsibleSection(data: GameData, s: NeedSection, inventory: Map<String, Long>?, initiallyOpen: Boolean = false) {
    var open by remember { mutableStateOf(initiallyOpen) }
    SectionCard {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                s.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
        }
        if (open) {
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            data.sortedItems(s.items).forEach { (id, n) ->
                val m = data.materialById[id]
                MaterialLine(m, data.imageUrl(m?.icon), n, inventory?.let { it[id] ?: 0L })
            }
        }
    }
}
