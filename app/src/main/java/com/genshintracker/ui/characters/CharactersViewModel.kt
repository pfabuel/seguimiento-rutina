package com.genshintracker.ui.characters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.genshintracker.data.Character
import com.genshintracker.data.GameData
import com.genshintracker.data.GameDataRepository
import com.genshintracker.data.MaterialKind
import com.genshintracker.data.ProgressRepository
import com.genshintracker.data.Settings
import com.genshintracker.data.SettingsRepository
import com.genshintracker.data.db.CharacterProgress
import com.genshintracker.domain.GameClock
import com.genshintracker.domain.MaterialCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

enum class OwnedFilter(val label: String) { ALL("Todos"), OWNED("Los tengo"), NOT_OWNED("No los tengo") }

data class CharacterFilters(
    val query: String = "",
    val elements: Set<String> = emptySet(),
    val weapons: Set<String> = emptySet(),
    val rarities: Set<Int> = emptySet(),
    val regions: Set<String> = emptySet(),
    val roles: Set<String> = emptySet(),
    val owned: OwnedFilter = OwnedFilter.ALL,
    val pendingGoal: Boolean = false,
    val farmableToday: Boolean = false,
    val sortKey: String = "name",
    val asc: Boolean = true,
) {
    val activeCount: Int get() = listOf(elements, weapons, rarities, regions, roles).count { it.isNotEmpty() } +
        (if (owned != OwnedFilter.ALL) 1 else 0) + (if (pendingGoal) 1 else 0) + (if (farmableToday) 1 else 0)
}

data class CharacterRow(
    val c: Character,
    val p: CharacterProgress?,
    val progress: Float?,
    val farmableToday: Boolean,
) {
    val owned get() = p?.owned == true
}

data class CharactersUi(
    val data: GameData? = null,
    val rows: List<CharacterRow> = emptyList(),
    val total: Int = 0,
    val filters: CharacterFilters = CharacterFilters(),
    val grid: Boolean = false,
    val today: Int = 1,
)

val ELEMENTS = listOf("Pyro", "Hydro", "Anemo", "Electro", "Dendro", "Cryo", "Geo")
val WEAPON_TYPES = listOf("SWORD" to "Espada ligera", "CLAYMORE" to "Mandoble", "POLEARM" to "Lanza", "BOW" to "Arco", "CATALYST" to "Catalizador")
val ROLES = listOf("DPS principal", "Sub-DPS", "Soporte", "Curación", "Escudo")

@HiltViewModel
class CharactersViewModel @Inject constructor(
    gameRepo: GameDataRepository,
    progressRepo: ProgressRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {
    private val filters = MutableStateFlow(CharacterFilters())
    private val data = flow { emit(gameRepo.get()) }

    val ui: StateFlow<CharactersUi> = combine(data, progressRepo.characters, settingsRepo.settings, filters) { d, progress, s, f ->
        build(d, progress, s, f)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CharactersUi())

    private fun build(d: GameData, progress: List<CharacterProgress>, s: Settings, f: CharacterFilters): CharactersUi {
        val today = GameClock.gameDayNumber(Instant.now(), s.server)
        val calc = MaterialCalculator(d.progression)
        val byId = progress.associateBy { it.characterId }
        val all = d.characters.map { c ->
            val p = byId[c.id]
            val books = c.talentCosts.flatMap { it.items }.map { it.id.toString() }.toSet()
                .mapNotNull { d.materialById[it] }.filter { it.kind == MaterialKind.TALENT_BOOK }
            CharacterRow(
                c = c,
                p = p,
                progress = if (p?.goalEnabled == true) calc.characterProgress(c, p.current, p.goal) else null,
                farmableToday = books.any { GameClock.isAvailable(it.days, today) },
            )
        }
        val q = f.query.trim().lowercase()
        val filtered = all.filter { r ->
            (q.isEmpty() || r.c.name.lowercase().contains(q) || r.c.nameEn.lowercase().contains(q)) &&
                (f.elements.isEmpty() || r.c.element in f.elements) &&
                (f.weapons.isEmpty() || r.c.weaponType in f.weapons) &&
                (f.rarities.isEmpty() || r.c.rarity in f.rarities) &&
                (f.regions.isEmpty() || r.c.region in f.regions) &&
                (f.roles.isEmpty() || r.c.roles.any { it in f.roles }) &&
                when (f.owned) {
                    OwnedFilter.ALL -> true
                    OwnedFilter.OWNED -> r.owned
                    OwnedFilter.NOT_OWNED -> !r.owned
                } &&
                (!f.pendingGoal || (r.progress != null && r.progress < 1f)) &&
                (!f.farmableToday || r.farmableToday)
        }
        val comparator: Comparator<CharacterRow> = when (f.sortKey) {
            "rarity" -> compareBy { it.c.rarity }
            "element" -> compareBy { it.c.element }
            "weapon" -> compareBy { it.c.weaponText }
            "region" -> compareBy { it.c.region }
            "substat" -> compareBy { it.c.substat }
            "role" -> compareBy { it.c.roles.firstOrNull() ?: "~" }
            "owned" -> compareBy { it.owned }
            "level" -> compareBy { it.p?.level ?: 0 }
            "const" -> compareBy { it.p?.constellation ?: -1 }
            "talents" -> compareBy { it.p?.talents?.sum() ?: 0 }
            "progress" -> compareBy { it.progress ?: -1f }
            "version" -> compareBy { it.c.version.toDoubleOrNull() ?: 0.0 }
            else -> compareBy { it.c.name.lowercase() }
        }
        val sorted = filtered.sortedWith(if (f.asc) comparator.thenBy { it.c.name } else comparator.reversed().thenBy { it.c.name })
        return CharactersUi(d, sorted, all.size, f, s.characterGrid, today)
    }

    fun setQuery(q: String) = filters.update { it.copy(query = q) }
    fun update(transform: (CharacterFilters) -> CharacterFilters) = filters.update(transform)
    fun clearFilters() = filters.update { CharacterFilters(query = it.query, sortKey = it.sortKey, asc = it.asc) }
    fun sort(key: String) = filters.update { if (it.sortKey == key) it.copy(asc = !it.asc) else it.copy(sortKey = key, asc = key == "name") }
    fun setGrid(v: Boolean) = viewModelScope.launch { settingsRepo.setCharacterGrid(v) }
}

fun <T> Set<T>.toggle(v: T): Set<T> = if (v in this) this - v else this + v
