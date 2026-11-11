package com.genshintracker.ui.characters

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.genshintracker.data.Character
import com.genshintracker.data.GameData
import com.genshintracker.data.GameDataRepository
import com.genshintracker.data.ProgressRepository
import com.genshintracker.data.SettingsRepository
import com.genshintracker.data.db.CharacterProgress
import com.genshintracker.data.db.WeaponProgress
import com.genshintracker.domain.GameClock
import com.genshintracker.domain.Leveling
import com.genshintracker.domain.MaterialCalculator
import com.genshintracker.domain.NeedSection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

data class CharacterDetailUi(
    val data: GameData,
    val c: Character,
    val p: CharacterProgress,
    val inventory: Map<String, Long>,
    val weapons: List<WeaponProgress>,
    val note: String,
    val today: Int,
) {
    val calc = MaterialCalculator(data.progression)
    val caps: List<Int> get() = data.progression.characterAscensionLevels
    val maxLevel: Int get() = data.progression.extraLevels.maxOfOrNull { it.level } ?: 90
    val goalSections: List<NeedSection> by lazy { if (p.goalEnabled) calc.characterNeeds(c, p.current, p.goal) else emptyList() }
    val progress: Float? by lazy { if (p.goalEnabled) calc.characterProgress(c, p.current, p.goal) else null }
}

/** Una acción que gasta materiales (ascender o subir un talento). */
data class SpendAction(val title: String, val items: Map<String, Long>, val apply: (CharacterProgress) -> CharacterProgress)

@HiltViewModel
class CharacterDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    gameRepo: GameDataRepository,
    private val repo: ProgressRepository,
    settingsRepo: SettingsRepository,
) : ViewModel() {
    val id: String = checkNotNull(savedState["id"])

    val ui: StateFlow<CharacterDetailUi?> = combine(
        flow { emit(gameRepo.get()) },
        repo.character(id),
        repo.inventory,
        combine(repo.weapons, repo.note(id)) { w, n -> w to (n?.text ?: "") },
        settingsRepo.settings,
    ) { d, p, inv, (weapons, note), s ->
        val c = d.characterById[id] ?: return@combine null
        CharacterDetailUi(d, c, p ?: CharacterProgress(characterId = id), inv, weapons, note, GameClock.gameDayNumber(Instant.now(), s.server))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun update(transform: (CharacterProgress) -> CharacterProgress) = viewModelScope.launch {
        repo.updateCharacter(id, transform)
    }

    fun setLevel(level: Int, caps: List<Int>) = update {
        // Al cambiar de nivel, "ascendido" solo tiene sentido en un nivel tope.
        it.copy(level = level, ascended = if (level in caps) it.ascended else false, owned = true)
    }

    fun saveNote(text: String) = viewModelScope.launch { repo.saveNote(id, text) }

    /** Acción de ascender a la siguiente fase, si se puede. */
    fun ascendAction(ui: CharacterDetailUi): SpendAction? {
        if (!Leveling.canAscend(ui.p.current.level, ui.caps)) return null
        val phase = Leveling.phaseOf(ui.p.current.level, ui.caps) + 1
        val ph = ui.c.ascension.firstOrNull { it.phase == phase } ?: return null
        return SpendAction(
            "Ascender a la fase $phase",
            ph.items.associate { it.id.toString() to it.count },
        ) { it.copy(ascended = true, owned = true) }
    }

    /** Acción de subir un talento un nivel, si se puede. */
    fun talentAction(ui: CharacterDetailUi, index: Int): SpendAction? {
        val cur = ui.p.talents[index]
        if (cur >= 10) return null
        val cost = ui.c.talentCosts.firstOrNull { it.level == cur + 1 } ?: return null
        val name = ui.c.levelableTalents.getOrNull(index)?.name ?: "Talento ${index + 1}"
        return SpendAction(
            "Subir \"$name\" a nivel ${cur + 1}",
            cost.items.associate { it.id.toString() to it.count },
        ) {
            when (index) {
                0 -> it.copy(talent1 = cur + 1, owned = true)
                1 -> it.copy(talent2 = cur + 1, owned = true)
                else -> it.copy(talent3 = cur + 1, owned = true)
            }
        }
    }

    fun perform(action: SpendAction, consume: Boolean) = viewModelScope.launch {
        if (consume) repo.consume(action.items)
        repo.updateCharacter(id, action.apply)
    }
}
