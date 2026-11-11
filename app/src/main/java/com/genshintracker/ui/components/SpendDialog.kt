package com.genshintracker.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.genshintracker.data.GameData

/**
 * Confirmación al completar una ascensión/talento: ofrece restar los materiales del inventario.
 */
@Composable
fun SpendDialog(
    title: String,
    items: Map<String, Long>,
    data: GameData,
    inventory: Map<String, Long>,
    onDismiss: () -> Unit,
    onConfirm: (consume: Boolean) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "¿Quieres restar automáticamente estos materiales de tu inventario?",
                    style = MaterialTheme.typography.bodyMedium,
                )
                items.forEach { (id, n) ->
                    val m = data.materialById[id]
                    MaterialLine(m, data.imageUrl(m?.icon), n, inventory[id] ?: 0L)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(true) }) { Text("Sí, restar") } },
        dismissButton = { TextButton(onClick = { onConfirm(false) }) { Text("Solo marcar") } },
    )
}
