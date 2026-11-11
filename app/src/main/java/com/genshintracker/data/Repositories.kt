package com.genshintracker.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.withTransaction
import com.genshintracker.data.db.AppDatabase
import com.genshintracker.data.db.BuildNote
import com.genshintracker.data.db.CharacterProgress
import com.genshintracker.data.db.ChecklistItem
import com.genshintracker.data.db.InventoryItem
import com.genshintracker.data.db.WeaponProgress
import com.genshintracker.domain.Server
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

val AppJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

/** Carga (una sola vez) los JSON empaquetados en assets/data. */
@Singleton
class GameDataRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val mutex = Mutex()
    @Volatile private var cached: GameData? = null

    suspend fun get(): GameData = cached ?: mutex.withLock {
        cached ?: withContext(Dispatchers.IO) { load() }.also { cached = it }
    }

    private fun read(name: String): String =
        context.assets.open("data/$name").bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun load(): GameData = GameData(
        meta = AppJson.decodeFromString(read("meta.json")),
        characters = AppJson.decodeFromString(read("characters.json")),
        weapons = AppJson.decodeFromString(read("weapons.json")),
        materials = AppJson.decodeFromString(read("materials.json")),
        progression = AppJson.decodeFromString(read("progression.json")),
        builds = AppJson.decodeFromString(read("builds.json")),
    )
}

/** Progreso del usuario (Room). */
@Singleton
class ProgressRepository @Inject constructor(private val db: AppDatabase) {
    val characters: Flow<List<CharacterProgress>> = db.characters().observeAll()
    val weapons: Flow<List<WeaponProgress>> = db.weapons().observeAll()
    val inventory: Flow<Map<String, Long>> = db.inventory().observeAll().map { list -> list.associate { it.materialId to it.count } }
    val checklist: Flow<List<ChecklistItem>> = db.checklist().observeAll()

    fun character(id: String): Flow<CharacterProgress?> = db.characters().observe(id)
    fun weapon(id: String): Flow<WeaponProgress?> = db.weapons().observe(id)
    fun note(characterId: String): Flow<BuildNote?> = db.notes().observe(characterId)

    suspend fun saveCharacter(p: CharacterProgress) = db.characters().upsert(p)
    suspend fun saveWeapon(p: WeaponProgress) = db.weapons().upsert(p)
    suspend fun saveNote(characterId: String, text: String) = db.notes().upsert(BuildNote(characterId, text))

    suspend fun updateCharacter(id: String, transform: (CharacterProgress) -> CharacterProgress) {
        db.withTransaction {
            val cur = db.characters().get(id) ?: CharacterProgress(characterId = id, priority = nextPriority())
            db.characters().upsert(transform(cur))
        }
    }

    suspend fun updateWeapon(id: String, transform: (WeaponProgress) -> WeaponProgress) {
        db.withTransaction {
            val cur = db.weapons().get(id) ?: WeaponProgress(weaponId = id, priority = nextPriority())
            db.weapons().upsert(transform(cur))
        }
    }

    private suspend fun nextPriority(): Int {
        val c = db.characters().getAll().maxOfOrNull { it.priority } ?: 0
        val w = db.weapons().getAll().maxOfOrNull { it.priority } ?: 0
        return maxOf(c, w) + 1
    }

    suspend fun setInventory(materialId: String, count: Long) =
        db.inventory().upsert(InventoryItem(materialId, count.coerceAtLeast(0)))

    /** Resta materiales del inventario (sin bajar de 0). */
    suspend fun consume(items: Map<String, Long>) {
        db.withTransaction {
            val inv = db.inventory().getAll().associate { it.materialId to it.count }
            db.inventory().upsertAll(items.map { (id, n) -> InventoryItem(id, ((inv[id] ?: 0L) - n).coerceAtLeast(0)) })
        }
    }

    /** Reordena las prioridades de los objetivos (lista de claves "c:<id>" / "w:<id>"). */
    suspend fun reorderGoals(keys: List<String>) {
        db.withTransaction {
            keys.forEachIndexed { index, key ->
                val (type, id) = key.split(":", limit = 2)
                if (type == "c") db.characters().get(id)?.let { db.characters().upsert(it.copy(priority = index)) }
                else db.weapons().get(id)?.let { db.weapons().upsert(it.copy(priority = index)) }
            }
        }
    }

    // ---- Checklist diaria
    suspend fun ensureDefaultChecklist() {
        if (db.checklist().count() == 0) {
            db.checklist().insertAll(
                listOf(
                    "Comisiones diarias", "Recompensa de comisiones (Gremio de Aventureros)", "Gastar la resina",
                    "Expediciones", "Tetera: recoger moneda y confianza", "Tienda de Paimon / recompensas del Pase",
                    "Teatro Imaginario / Abismo (si toca)",
                ).mapIndexed { i, t -> ChecklistItem(title = t, position = i) },
            )
        }
    }

    suspend fun toggleChecklist(item: ChecklistItem, gameDate: String) =
        db.checklist().upsert(item.copy(doneOnGameDate = if (item.doneOnGameDate == gameDate) null else gameDate))

    suspend fun addChecklist(title: String) {
        val pos = (db.checklist().getAll().maxOfOrNull { it.position } ?: 0) + 1
        db.checklist().insert(ChecklistItem(title = title, position = pos))
    }

    suspend fun deleteChecklist(id: Long) = db.checklist().delete(id)

    // ---- Copia de seguridad
    suspend fun exportBackup(settings: Settings): Backup = Backup(
        version = 1,
        exportedAt = Instant.now().toString(),
        characters = db.characters().getAll(),
        weapons = db.weapons().getAll(),
        inventory = db.inventory().getAll(),
        notes = db.notes().getAll(),
        checklist = db.checklist().getAll(),
        server = settings.server.name,
    )

    suspend fun importBackup(b: Backup) {
        db.withTransaction {
            db.characters().clear(); db.characters().upsertAll(b.characters)
            db.weapons().clear(); db.weapons().upsertAll(b.weapons)
            db.inventory().clear(); db.inventory().upsertAll(b.inventory)
            db.notes().clear(); db.notes().upsertAll(b.notes)
            if (b.checklist.isNotEmpty()) { db.checklist().clear(); db.checklist().insertAll(b.checklist) }
        }
    }
}

@kotlinx.serialization.Serializable
data class Backup(
    val app: String = "GenshinTracker",
    val version: Int,
    val exportedAt: String,
    val characters: List<CharacterProgress> = emptyList(),
    val weapons: List<WeaponProgress> = emptyList(),
    val inventory: List<InventoryItem> = emptyList(),
    val notes: List<BuildNote> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val server: String? = null,
)

enum class ThemeMode(val label: String) { DARK("Oscuro"), LIGHT("Claro"), SYSTEM("Según el sistema") }

data class Settings(
    val server: Server = Server.EUROPE,
    val theme: ThemeMode = ThemeMode.DARK,
    val characterGrid: Boolean = false,
    val weaponGrid: Boolean = false,
    val resin: Int? = null,
    val resinAt: Instant? = null,
    val resinNotify: Boolean = false,
    val lastUid: String = "",
)

private val Context.dataStore by preferencesDataStore("settings")

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private object K {
        val server = stringPreferencesKey("server")
        val theme = stringPreferencesKey("theme")
        val charGrid = booleanPreferencesKey("char_grid")
        val weaponGrid = booleanPreferencesKey("weapon_grid")
        val resin = intPreferencesKey("resin")
        val resinAt = longPreferencesKey("resin_at")
        val resinNotify = booleanPreferencesKey("resin_notify")
        val lastUid = stringPreferencesKey("last_uid")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p -> p.toSettings() }

    private fun Preferences.toSettings() = Settings(
        server = this[K.server]?.let { runCatching { Server.valueOf(it) }.getOrNull() } ?: Server.EUROPE,
        theme = this[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
        characterGrid = this[K.charGrid] ?: false,
        weaponGrid = this[K.weaponGrid] ?: false,
        resin = this[K.resin],
        resinAt = this[K.resinAt]?.let { Instant.ofEpochMilli(it) },
        resinNotify = this[K.resinNotify] ?: false,
        lastUid = this[K.lastUid] ?: "",
    )

    suspend fun setServer(s: Server) = context.dataStore.edit { it[K.server] = s.name }
    suspend fun setTheme(t: ThemeMode) = context.dataStore.edit { it[K.theme] = t.name }
    suspend fun setCharacterGrid(v: Boolean) = context.dataStore.edit { it[K.charGrid] = v }
    suspend fun setWeaponGrid(v: Boolean) = context.dataStore.edit { it[K.weaponGrid] = v }
    suspend fun setResin(value: Int, at: Instant) = context.dataStore.edit {
        it[K.resin] = value
        it[K.resinAt] = at.toEpochMilli()
    }
    suspend fun setResinNotify(v: Boolean) = context.dataStore.edit { it[K.resinNotify] = v }
    suspend fun setLastUid(uid: String) = context.dataStore.edit { it[K.lastUid] = uid }
}
