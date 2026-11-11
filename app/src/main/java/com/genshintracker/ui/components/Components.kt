package com.genshintracker.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.genshintracker.data.ImageSources
import com.genshintracker.data.Material
import com.genshintracker.data.MaterialKind
import com.genshintracker.domain.GameClock
import com.genshintracker.ui.theme.elementColor
import com.genshintracker.ui.theme.rarityColor
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private val esFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-ES"))
fun Long.fmt(): String = esFormat.format(this)
fun Int.fmt(): String = esFormat.format(this.toLong())

/** Imagen remota con caché; si falla el servidor principal prueba el de respaldo y, si no, deja un recuadro de color. */
@Composable
fun GameImage(
    url: String?,
    modifier: Modifier = Modifier,
    rarity: Int? = null,
    contentScale: ContentScale = ContentScale.Crop,
    shape: RoundedCornerShape = RoundedCornerShape(10.dp),
) {
    val bg = rarity?.let { rarityColor(it).copy(alpha = 0.25f) } ?: MaterialTheme.colorScheme.surfaceVariant
    var current by remember(url) { mutableStateOf(url) }
    SubcomposeAsyncImage(
        model = current,
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier.clip(shape).background(bg),
        loading = { Box(Modifier.fillMaxSize().background(bg)) },
        error = { Box(Modifier.fillMaxSize().background(bg)) },
        onError = { ImageSources.fallbackFor(current)?.let { current = it } },
    )
}

@Composable
fun RarityStars(rarity: Int, size: Dp = 12.dp) {
    Row {
        repeat(rarity) { Icon(Icons.Filled.Star, null, tint = rarityColor(rarity), modifier = Modifier.size(size)) }
    }
}

@Composable
fun ElementBadge(element: String, compact: Boolean = false) {
    val c = elementColor(element)
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(c.copy(alpha = 0.18f))
            .border(1.dp, c.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = 2.dp),
    ) {
        Text(element, color = c, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Tag(text: String, color: Color = MaterialTheme.colorScheme.secondary) {
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.15f)).padding(horizontal = 6.dp, vertical = 2.dp),
    ) { Text(text, color = color, style = MaterialTheme.typography.labelSmall) }
}

@Composable
fun SectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            if (title != null || action != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (title != null) {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    }
                    action?.invoke()
                }
                Spacer(Modifier.height(8.dp))
            }
            content()
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, message: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        action?.invoke()
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier, text: String = "Cargando datos…") {
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Spacer(Modifier.height(12.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Selector numérico grande con − y +, pensado para el dedo. */
@Composable
fun Stepper(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    display: (Int) -> String = { it.toString() },
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        FilledTonalIconButton(onClick = { onChange((value - 1).coerceIn(range)) }, enabled = value > range.first, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Filled.Remove, "Menos")
        }
        Text(
            display(value),
            modifier = Modifier.widthIn(min = 52.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        FilledTonalIconButton(onClick = { onChange((value + 1).coerceIn(range)) }, enabled = value < range.last, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Filled.Add, "Más")
        }
    }
}

/** Slider sobre una lista de opciones discretas (p. ej. hitos de nivel). */
@Composable
fun <T> StepSlider(label: String, options: List<T>, selected: Int, onSelect: (Int) -> Unit, display: (T) -> String) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(display(options[selected.coerceIn(options.indices)]), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = selected.toFloat(),
            onValueChange = { onSelect(it.roundToInt().coerceIn(options.indices)) },
            valueRange = 0f..(options.size - 1).coerceAtLeast(1).toFloat(),
            steps = (options.size - 2).coerceAtLeast(0),
        )
    }
}

@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    LinearProgressIndicator(
        progress = { fraction },
        modifier = modifier.height(6.dp).clip(RoundedCornerShape(3.dp)),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        drawStopIndicator = {},
    )
}

/** Filtro de selección múltiple con chips en scroll horizontal. */
@Composable
fun <T> ChipFilterRow(title: String, options: List<T>, selected: Set<T>, onToggle: (T) -> Unit, label: (T) -> String, color: (T) -> Color? = { null }) {
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { o ->
                val c = color(o)
                FilterChip(
                    selected = o in selected,
                    onClick = { onToggle(o) },
                    label = { Text(label(o), color = if (c != null && o !in selected) c else Color.Unspecified) },
                )
            }
        }
    }
}

// ------------------------------------------------------------------ materiales

/** Dónde y cuándo se consigue un material, en una línea. */
fun materialWhere(m: Material): String = when (m.kind) {
    MaterialKind.TALENT_BOOK, MaterialKind.WEAPON_DOMAIN -> buildString {
        append(m.domain?.name ?: "Dominio")
        m.domain?.region?.let { append(" ($it)") }
        if (m.days.isNotEmpty()) append(" · ").append(m.days.sorted().joinToString(", ") { GameClock.shortDayName(it) })
    }
    MaterialKind.LOCAL_SPECIALTY -> "Recolectar en ${m.region ?: "el mundo"}"
    MaterialKind.MORA -> "Irrigación de Mora, expediciones, cofres…"
    MaterialKind.EXP_BOOK -> "Irrigación de EXP, expediciones, eventos"
    MaterialKind.WEAPON_ORE -> "Forja con minerales, recompensas"
    MaterialKind.GEM -> "Jefes de mundo y jefes semanales (se pueden fabricar con el Alquimista)"
    else -> m.sources.firstOrNull() ?: m.typeText
}

/** Fila de material con icono, nombre, dónde se consigue y cantidades. */
@Composable
fun MaterialLine(
    material: Material?,
    imageUrl: String?,
    need: Long,
    have: Long? = null,
    availableToday: Boolean? = null,
    onClick: (() -> Unit)? = null,
) {
    val missing = have?.let { (need - it).coerceAtLeast(0) }
    Row(
        Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GameImage(imageUrl, Modifier.size(40.dp), rarity = material?.rarity, contentScale = ContentScale.Fit)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(material?.name ?: "Material", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (material != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (availableToday == true) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF6FCF97)))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        materialWhere(material),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            if (missing == null) {
                Text("×${need.fmt()}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            } else if (missing == 0L) {
                Text("✓ ${need.fmt()}", style = MaterialTheme.typography.titleSmall, color = Color(0xFF6FCF97), fontWeight = FontWeight.Bold)
            } else {
                Text("Faltan ${missing.fmt()}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                Text("${have.fmt()} / ${need.fmt()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Diálogo para introducir un número. */
@Composable
fun NumberInputDialog(title: String, initial: Long, max: Long = 99_999_999, onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    var text by remember { mutableStateOf(if (initial == 0L) "" else initial.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { v -> text = v.filter { it.isDigit() }.take(9) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text("Cantidad") },
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm((text.toLongOrNull() ?: 0L).coerceIn(0, max)) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

// ------------------------------------------------------------------ tabla

data class TableColumn<T>(
    val key: String,
    val title: String,
    val width: Dp,
    val sortable: Boolean = true,
    val cell: @Composable (T) -> Unit,
)

/**
 * Tabla con primera columna fija y el resto con scroll horizontal compartido.
 * Todas las filas usan el mismo ScrollState, así que se desplazan a la vez.
 */
@Composable
fun <T> StickyTable(
    rows: List<T>,
    rowKey: (T) -> Any,
    first: TableColumn<T>,
    columns: List<TableColumn<T>>,
    sortKey: String?,
    sortAsc: Boolean,
    onSort: (String) -> Unit,
    onRowClick: (T) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(bottom = 16.dp),
) {
    val h = rememberScrollState()
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh).height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderCell(first, sortKey, sortAsc, onSort)
            Row(Modifier.horizontalScroll(h)) { columns.forEach { HeaderCell(it, sortKey, sortAsc, onSort) } }
        }
        androidx.compose.foundation.lazy.LazyColumn(contentPadding = contentPadding) {
            items(rows.size, key = { rowKey(rows[it]) }) { i ->
                val r = rows[i]
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (i % 2 == 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { onRowClick(r) }
                        .height(60.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(first.width).padding(horizontal = 8.dp)) { first.cell(r) }
                    Row(Modifier.horizontalScroll(h), verticalAlignment = Alignment.CenterVertically) {
                        columns.forEach { c -> Box(Modifier.width(c.width).padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) { c.cell(r) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> HeaderCell(c: TableColumn<T>, sortKey: String?, asc: Boolean, onSort: (String) -> Unit) {
    val arrow = if (sortKey == c.key) (if (asc) " ▲" else " ▼") else ""
    Box(
        Modifier.width(c.width).let { if (c.sortable) it.clickable { onSort(c.key) } else it }.padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Text(
            c.title + arrow,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (sortKey == c.key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            fontSize = 13.sp,
        )
    }
}
