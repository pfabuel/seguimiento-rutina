package com.genshintracker.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.genshintracker.data.AppJson
import com.genshintracker.data.Backup
import com.genshintracker.data.EnkaException
import com.genshintracker.data.EnkaImporter
import com.genshintracker.data.GameDataRepository
import com.genshintracker.data.Meta
import com.genshintracker.data.ProgressRepository
import com.genshintracker.data.Settings
import com.genshintracker.data.SettingsRepository
import com.genshintracker.data.ThemeMode
import com.genshintracker.domain.Server
import com.genshintracker.ui.characters.InfoRow
import com.genshintracker.ui.components.ScreenScaffold
import com.genshintracker.ui.components.SectionCard
import com.genshintracker.ui.navigation.Nav
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    private val progress: ProgressRepository,
    private val gameRepo: GameDataRepository,
    private val enka: EnkaImporter,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val settings: StateFlow<Settings> = settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val meta = MutableStateFlow<Meta?>(null)
    val message = MutableStateFlow<String?>(null)
    val importing = MutableStateFlow(false)
    val enkaResult = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch { meta.value = gameRepo.get().meta }
    }

    fun setServer(s: Server) = viewModelScope.launch { settingsRepo.setServer(s) }
    fun setTheme(t: ThemeMode) = viewModelScope.launch { settingsRepo.setTheme(t) }

    fun exportTo(uri: Uri) = viewModelScope.launch {
        runCatching {
            val backup = progress.exportBackup(settingsRepo.settings.first())
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(AppJson.encodeToString(Backup.serializer(), backup).toByteArray()) }
                    ?: error("No se pudo abrir el archivo")
            }
        }.onSuccess { message.value = "Copia de seguridad guardada." }
            .onFailure { message.value = "Error al exportar: ${it.message}" }
    }

    fun importFrom(uri: Uri) = viewModelScope.launch {
        runCatching {
            val text = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: error("No se pudo abrir el archivo")
            }
            val backup = AppJson.decodeFromString(Backup.serializer(), text)
            require(backup.app == "GenshinTracker") { "El archivo no es una copia de Genshin Tracker" }
            progress.importBackup(backup)
            backup.server?.let { s -> runCatching { Server.valueOf(s) }.getOrNull()?.let { settingsRepo.setServer(it) } }
            backup
        }.onSuccess { b -> message.value = "Importado: ${b.characters.size} personajes, ${b.weapons.size} armas, ${b.inventory.size} materiales." }
            .onFailure { message.value = "Error al importar: ${it.message}" }
    }

    fun importEnka(uid: String) = viewModelScope.launch {
        importing.value = true
        settingsRepo.setLastUid(uid)
        try {
            val r = enka.import(uid)
            enkaResult.value = buildString {
                if (r.nickname.isNotBlank()) append("Jugador: ${r.nickname}\n\n")
                append("Importados ${r.imported.size} personajes:\n")
                r.imported.forEach { append("• $it\n") }
                if (r.skipped > 0) append("\n${r.skipped} no se reconocieron (puede que sean muy nuevos).")
                append("\n\nSolo se importan los personajes del escaparate de tu perfil (máx. 12).")
            }
        } catch (e: EnkaException) {
            enkaResult.value = e.message
        } catch (e: Exception) {
            enkaResult.value = "Error inesperado: ${e.message}"
        } finally {
            importing.value = false
        }
    }
}

@Composable
fun SettingsScreen(nav: Nav, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val importing by vm.importing.collectAsStateWithLifecycle()
    val enkaResult by vm.enkaResult.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.message.value = null } }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(vm::exportTo) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importFrom) }
    var confirmImport by remember { mutableStateOf(false) }

    ScreenScaffold(title = "Ajustes", onBack = { nav.back() }, snackbar = snackbar) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SectionCard("Servidor") {
                    Text("Se usa para saber el día de juego (reinicio a las 04:00 hora del servidor).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Server.entries.forEach { sv -> RadioRow(sv.label, s.server == sv) { vm.setServer(sv) } }
                }
            }
            item {
                SectionCard("Tema") { ThemeMode.entries.forEach { t -> RadioRow(t.label, s.theme == t) { vm.setTheme(t) } } }
            }
            item {
                SectionCard("Copia de seguridad") {
                    Text(
                        "Guarda tu progreso (personajes, armas, inventario, notas y checklist) en un archivo JSON. Úsalo para no perder nada al reinstalar o cambiar de móvil.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { exportLauncher.launch("genshin-tracker-${LocalDate.now()}.json") }) {
                            Icon(Icons.Filled.FileDownload, null); Spacer(Modifier.width(6.dp)); Text("Exportar")
                        }
                        OutlinedButton(onClick = { confirmImport = true }) {
                            Icon(Icons.Filled.FileUpload, null); Spacer(Modifier.width(6.dp)); Text("Importar")
                        }
                    }
                }
            }
            item { EnkaCard(s.lastUid, importing, vm::importEnka) }
            item {
                SectionCard("Datos del juego") {
                    val m = meta
                    if (m != null) {
                        InfoRow("Versión del juego", m.gameVersion)
                        InfoRow("Datos generados", runCatching {
                            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(m.generatedAt))
                        }.getOrDefault(m.generatedAt))
                        InfoRow("Fuente", m.source)
                    }
                    Text(
                        "Cuando salga una versión nueva del juego, actualiza los datos con el script de /data-pipeline y recompila (ver README).",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                SectionCard("Aviso") {
                    Text(
                        "Genshin Tracker es una herramienta no oficial de uso personal, sin relación con HoYoverse. " +
                            "Genshin Impact, sus imágenes y textos son propiedad de HoYoverse / COGNOSPHERE. " +
                            "Las imágenes se descargan de Project Amber (gi.yatta.moe), o de Enka.Network como respaldo, y se guardan en caché; la app no hace otras llamadas a internet salvo la importación por UID.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }

    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text("¿Importar copia de seguridad?") },
            text = { Text("Se reemplazará tu progreso actual por el del archivo.") },
            confirmButton = { TextButton(onClick = { confirmImport = false; importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("Elegir archivo") } },
            dismissButton = { TextButton(onClick = { confirmImport = false }) { Text("Cancelar") } },
        )
    }
    enkaResult?.let { text ->
        AlertDialog(
            onDismissRequest = { vm.enkaResult.value = null },
            title = { Text("Importación desde Enka.Network") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { vm.enkaResult.value = null }) { Text("Vale") } },
        )
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}

@Composable
private fun EnkaCard(lastUid: String, importing: Boolean, onImport: (String) -> Unit) {
    var uid by remember(lastUid) { mutableStateOf(lastUid) }
    SectionCard("Importar desde mi UID (Enka.Network)") {
        Text(
            "Importa nivel, constelación, talentos y arma de los personajes que tengas en el escaparate de tu perfil del juego. " +
                "Necesita internet y que tengas activado «Mostrar detalles de personajes».",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = uid,
                onValueChange = { v -> uid = v.filter { it.isDigit() }.take(10) },
                label = { Text("UID") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onImport(uid) }, enabled = !importing && uid.length >= 9) {
                if (importing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else { Icon(Icons.Filled.CloudDownload, null); Spacer(Modifier.width(4.dp)); Text("Importar") }
            }
        }
    }
}
