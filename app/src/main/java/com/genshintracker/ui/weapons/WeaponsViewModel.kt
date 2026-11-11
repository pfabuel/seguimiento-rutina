package com.genshintracker.ui.weapons

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.genshintracker.data.Character
import com.genshintracker.data.GameData
import com.genshintracker.data.GameDataRepository
import com.genshintracker.data.MaterialKind
import com.genshintracker.data.ProgressRepository
import com.genshintracker.data.SettingsRepository
import com.genshintracker.data.Weapon
import com.genshintracker.data.db.CharacterProgress
import com.genshintracker.data.db.WeaponProgress
import com.genshintracker.domain.GameClock
import com.genshintracker.domain.Leveling
import com.genshintracker.domain.MaterialCalculator
import com.genshintracker.domain.NeedSection
import com.genshintracker.ui.characters.OwnedFilter
import com.genshintracker.ui.characters.SpendAction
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

data class WeaponFilters(
    val query: String = "",
    val types: Set<String> = emptySet(),
    val rarities: Set<Int> = setOf(5, 4),
    val owned: OwnedFilter = OwnedFilter.ALL,
    val pendingGoal: Boolean = false,
    val farmableToday: Boolean = false,
    val sortKey: String = "rarity",
    val asc: Boolean = false,
) {
    val activeCount: Int get() = listOf(types, rarities).count { it.isNotEmpty() } +
        (if (owned != OwnedFilter.ALL) 1 else 0) + (if (pendingGoal) 1 else 0) + (if (farmableToday) 1 else 0)
}

data class WeaponRow(val w: Weapon, val p: WeaponProgress?, val progress: Float?, val farmableToday: Boolean) {
    val owned get() = p?.owned == true
}

data class WeaponsUi(
    val data: GameData? = null,
    val rows: List<WeaponRow> = emptyList(),
    val total: Int = 0,
    val filters: WeaponFilters = WeaponFilters(),
    val grid: Boolean = false,
)

@HiltViewModel
class WeaponsViewModel @Inject constructor(
    gameRepo: GameDataRepository,
    progressRepo: ProgressRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {
    private val filters = MutableStateFlow(WeaponFilters())

    val ui: StateFlow<WeaponsUi> = combine(flow { emit(gameRepo.get()) }, progressRepo.weapons, settingsRepo.settings, filters) { d, progress, s, f ->
        val today = GameClock.gameDayNumber(Instant.now(), s.server)
        val calc = MaterialCalculator(d.progression)
        val byId = progress.associateBy { it.weaponId }
        val all = d.weapons.map { w ->
            val p = byId[w.id]
            val domainMats = w.ascension.flatMap { it.items }.mapNotNull { d.materialById[it.id.toString()] }.filter { it.kind == MaterialKind.WEAPON_DOMAIN }
            WeaponRow(
                w, p,
                if (p?.goalEnabled == true) calc.weaponProgress(w, p.current, p.goal) else null,
                domainMats.any { GameClock.isAvailable(it.days, today) },
            )
        }
        val q = f.query.trim().lowercase()
        val filtered = all.filter { r ->
            (q.isEmpty() || r.w.name.lowercase().contains(q) || (r.w.nameEn?.lowercase()?.contains(q) == true)) &&
                (f.types.isEmpty() || r.w.weaponType in f.types) &&
                (f.rarities.isEmpty() || r.w.rarity in f.rarities) &&
                when (f.owned) {
                    OwnedFilter.ALL -> true
                    OwnedFilter.OWNED -> r.owned
                    OwnedFilter.NOT_OWNED -> !r.owned
                } &&
                (!f.pendingGoal || (r.progress != null && r.progress < 1f)) &&
                (!f.farmableToday || r.farmableToday)
        }
        val cmp: Comparator<WeaponRow> = when (f.sortKey) {
            "rarity" -> compareBy { it.w.rarity }
            "type" -> compareBy { it.w.weaponText }
            "atk" -> compareBy { it.w.maxAtk }
            "substat" -> compareBy { it.w.substat ?: "~" }
            "owned" -> compareBy { it.owned }
            "level" -> compareBy { it.p?.level ?: 0 }
            "refinement" -> compareBy { it.p?.refinement ?: 0 }
            "progress" -> compareBy { it.progress ?: -1f }
            else -> compareBy { it.w.name.lowercase() }
        }
        val sorted = filtered.sortedWith(if (f.asc) cmp.thenBy { it.w.name } else cmp.reversed().thenBy { it.w.name })
        WeaponsUi(d, sorted, all.size, f, s.weaponGrid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WeaponsUi())

    fun setQuery(q: String) = filters.update { it.copy(query = q) }
    fun update(transform: (WeaponFilters) -> WeaponFilters) = filters.update(transform)
    fun clearFilters() = filters.update { WeaponFilters(query = it.query, sortKey = it.sortKey, asc = it.asc, rarities = emptySet()) }
    fun sort(key: String) = filters.update { if (it.sortKey == key) it.copy(asc = !it.asc) else it.copy(sortKey = key, asc = key == "name") }
    fun setGrid(v: Boolean) = viewModelScope.launch { settingsRepo.setWeaponGrid(v) }
}

data class WeaponDetailUi(
    val data: GameData,
    val w: Weapon,
    val p: WeaponProgress,
    val inventory: Map<String, Long>,
    val equippedBy: List<Character>,
    val today: Int,
) {
    val calc = MaterialCalculator(data.progression)
    val caps: List<Int> get() = calc.weaponCaps(w)
    val goalSections: List<NeedSection> by lazy { if (p.goalEnabled) calc.weaponNeeds(w, p.current, p.goal) else emptyList() }
    val progress: Float? by lazy { if (p.goalEnabled) calc.weaponProgress(w, p.current, p.goal) else null }
    val recommendedFor: List<Character> by lazy { data.charactersRecommendingWeapon(w.id) }
}

@HiltViewModel
class WeaponDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    gameRepo: GameDataRepository,
    private val repo: ProgressRepository,
    settingsRepo: SettingsRepository,
) : ViewModel() {
    val id: String = checkNotNull(savedState["id"])

    val ui: StateFlow<WeaponDetailUi?> = combine(
        flow { emit(gameRepo.get()) }, repo.weapon(id), repo.inventory, repo.characters, settingsRepo.settings,
    ) { d, p, inv, chars: List<CharacterProgress>, s ->
        val w = d.weaponById[id] ?: return@combine null
        val defaultGoal = w.maxLevel
        WeaponDetailUi(
            d, w, p ?: WeaponProgress(weaponId = id, goalLevel = defaultGoal), inv,
            chars.filter { it.weaponId == id }.mapNotNull { d.characterById[it.characterId] },
            GameClock.gameDayNumber(Instant.now(), s.server),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun update(transform: (WeaponProgress) -> WeaponProgress) = viewModelScope.launch {
        val w = ui.value?.w
        repo.updateWeapon(id) { cur ->
            // Las armas de 1-2★ llegan solo a 70: ajusta el objetivo por defecto.
            val base = if (w != null && cur.goalLevel > w.maxLevel) cur.copy(goalLevel = w.maxLevel) else cur
            transform(base)
        }
    }

    fun setLevel(level: Int, caps: List<Int>) = update { it.copy(level = level, ascended = if (level in caps) it.ascended else false, owned = true) }

    fun ascendAction(ui: WeaponDetailUi): SpendAction? {
        if (!Leveling.canAscend(ui.p.current, ui.caps)) return null
        val phase = Leveling.phaseOf(ui.p.current, ui.caps) + 1
        val ph = ui.w.ascension.firstOrNull { it.phase == phase } ?: return null
        return SpendAction("Ascender a la fase $phase", ph.items.associate { it.id.toString() to it.count }) { it }
    }

    fun performAscend(action: SpendAction, consume: Boolean) = viewModelScope.launch {
        if (consume) repo.consume(action.items)
        repo.updateWeapon(id) { it.copy(ascended = true, owned = true) }
    }
}
