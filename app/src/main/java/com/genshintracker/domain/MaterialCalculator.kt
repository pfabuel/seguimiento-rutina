package com.genshintracker.domain

import com.genshintracker.data.Character
import com.genshintracker.data.Progression
import com.genshintracker.data.Weapon
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToLong

const val MORA_ID = "202"
const val HEROS_WIT_ID = "104003"
const val MYSTIC_ORE_ID = "104013"

/** Estado de nivel: nivel numérico y si ya se ha ascendido en un nivel tope (20, 40, 50…). */
data class LevelState(val level: Int, val ascended: Boolean = false)

data class CharacterState(val level: LevelState, val talents: List<Int>)

/** Un bloque de materiales con título (p. ej. "Ascensión fase 3 (→ nivel 50)"). */
data class NeedSection(val title: String, val items: Map<String, Long>, val note: String? = null)

fun List<NeedSection>.total(): Map<String, Long> {
    val out = LinkedHashMap<String, Long>()
    for (s in this) for ((id, n) in s.items) out[id] = (out[id] ?: 0L) + n
    return out
}

/** Lo que falta tras descontar el inventario. Solo devuelve materiales con faltante > 0. */
fun missing(need: Map<String, Long>, inventory: Map<String, Long>): Map<String, Long> =
    need.mapValues { (id, n) -> max(0L, n - (inventory[id] ?: 0L)) }.filterValues { it > 0 }

object Leveling {
    /** Número de ascensiones completadas para un estado de nivel. */
    fun phaseOf(state: LevelState, caps: List<Int>): Int {
        val below = caps.count { it < state.level }
        val atCap = state.level in caps && state.ascended
        return (below + if (atCap) 1 else 0).coerceAtMost(caps.size)
    }

    /** Nivel máximo alcanzable con un número de ascensiones. */
    fun maxLevelForPhase(phase: Int, caps: List<Int>, finalMax: Int): Int =
        if (phase >= caps.size) finalMax else caps[phase]

    /** ¿Está en un tope pendiente de ascender? */
    fun canAscend(state: LevelState, caps: List<Int>): Boolean = state.level in caps && !state.ascended

    /** Hitos para elegir objetivos: 20, 20✦, 40, 40✦ … 80, 80✦, 90 (+95, 100 si procede). */
    fun milestones(caps: List<Int>, finalMax: Int, extra: List<Int> = emptyList()): List<LevelState> {
        val out = mutableListOf(LevelState(1))
        for (c in caps) {
            out += LevelState(c, false)
            out += LevelState(c, true)
        }
        out += LevelState(finalMax)
        extra.forEach { out += LevelState(it) }
        return out
    }

    fun label(state: LevelState): String = if (state.ascended) "${state.level}✦" else "${state.level}"
}

class MaterialCalculator(private val p: Progression) {

    private val charCaps get() = p.characterAscensionLevels

    fun weaponCaps(weapon: Weapon): List<Int> = p.weaponAscensionLevels.take(weapon.ascension.size)

    /** Materiales para llevar un personaje del estado [from] al objetivo [to]. */
    fun characterNeeds(c: Character, from: CharacterState, to: CharacterState): List<NeedSection> {
        val sections = mutableListOf<NeedSection>()
        sections += ascensionSections(c.ascension.map { it.phase to it }, from.level, to.level, charCaps) { ph ->
            ph.items.associate { it.id.toString() to it.count }
        }
        characterExpSection(from.level.level, to.level.level)?.let { sections += it }
        // Niveles 95 / 100 (Estrella Fugaz sin Dueño)
        for (extra in p.extraLevels) {
            if (from.level.level < extra.level && to.level.level >= extra.level) {
                sections += NeedSection("Nivel ${extra.level}", mapOf(extra.itemId to extra.count),
                    note = "Se obtiene con constelaciones sobrantes de un personaje en C6.")
            }
        }
        val names = c.levelableTalents.map { it.name }
        for (i in 0 until 3) {
            val a = from.talents.getOrElse(i) { 1 }
            val b = to.talents.getOrElse(i) { 1 }
            if (b <= a) continue
            val items = LinkedHashMap<String, Long>()
            for (lvl in (a + 1)..b) {
                c.talentCosts.firstOrNull { it.level == lvl }?.items?.forEach {
                    items[it.id.toString()] = (items[it.id.toString()] ?: 0L) + it.count
                }
            }
            sections += NeedSection("Talento: ${names.getOrElse(i) { "Talento ${i + 1}" }} ($a → $b)", items)
        }
        return sections
    }

    /** Materiales para llevar un arma del nivel [from] al [to]. */
    fun weaponNeeds(w: Weapon, from: LevelState, to: LevelState): List<NeedSection> {
        val sections = mutableListOf<NeedSection>()
        sections += ascensionSections(w.ascension.map { it.phase to it }, from, to, weaponCaps(w)) { ph ->
            ph.items.associate { it.id.toString() to it.count }
        }
        val exp = weaponExp(w.rarity, from.level, to.level)
        if (exp > 0) {
            val ores = ceil(exp / 10000.0).toLong()
            sections += NeedSection(
                "Subir de nivel (${from.level} → ${to.level})",
                linkedMapOf(MYSTIC_ORE_ID to ores, MORA_ID to (exp * p.moraPerWeaponExp).roundToLong()),
                note = "${"%,d".format(exp)} EXP de arma",
            )
        }
        return sections
    }

    fun characterExp(fromLevel: Int, toLevel: Int): Long {
        val a = fromLevel.coerceIn(1, 90)
        val b = toLevel.coerceIn(1, 90)
        if (b <= a) return 0
        return (a until b).sumOf { p.characterExpPerLevel.getOrElse(it - 1) { 0L } }
    }

    fun weaponExp(rarity: Int, fromLevel: Int, toLevel: Int): Long {
        val table = p.weaponExpPerLevelByRarity.getOrNull(rarity - 1) ?: return 0
        if (toLevel <= fromLevel) return 0
        return (fromLevel until toLevel).sumOf { table.getOrElse(it - 1) { 0L } }
    }

    private fun characterExpSection(fromLevel: Int, toLevel: Int): NeedSection? {
        val exp = characterExp(fromLevel, toLevel)
        if (exp <= 0) return null
        val wits = ceil(exp / 20000.0).toLong()
        return NeedSection(
            "Subir de nivel (${fromLevel.coerceAtMost(90)} → ${toLevel.coerceAtMost(90)})",
            linkedMapOf(HEROS_WIT_ID to wits, MORA_ID to (exp * p.moraPerCharacterExp).roundToLong()),
            note = "${"%,d".format(exp)} EXP (expresado en Experiencias del héroe)",
        )
    }

    private fun <T> ascensionSections(
        phases: List<Pair<Int, T>>,
        from: LevelState,
        to: LevelState,
        caps: List<Int>,
        itemsOf: (T) -> Map<String, Long>,
    ): List<NeedSection> {
        val fromPhase = Leveling.phaseOf(from, caps)
        val toPhase = targetPhase(to, caps)
        if (toPhase <= fromPhase) return emptyList()
        return phases.filter { (n, _) -> n in (fromPhase + 1)..toPhase }.map { (n, ph) ->
            NeedSection("Ascensión fase $n (nivel ${caps.getOrElse(n - 1) { 0 }} → ${Leveling.maxLevelForPhase(n, caps, 90)})", itemsOf(ph))
        }
    }

    /** Ascensiones necesarias para alcanzar un objetivo: para llegar a 90 hacen falta las 6. */
    fun targetPhase(to: LevelState, caps: List<Int>): Int {
        val below = caps.count { it < to.level }
        val atCap = to.level in caps && to.ascended
        return (below + if (atCap) 1 else 0).coerceAtMost(caps.size)
    }

    /**
     * % de progreso hacia el objetivo, usando la Mora como medida del "trabajo" total
     * (es el único recurso que aparece en todos los pasos).
     */
    fun characterProgress(c: Character, current: CharacterState, goal: CharacterState): Float {
        val base = CharacterState(LevelState(1), listOf(1, 1, 1))
        val total = progressWeight(characterNeeds(c, base, goal).total())
        if (total <= 0.0) return 1f
        val remaining = progressWeight(characterNeeds(c, current, goal).total())
        return (1.0 - remaining / total).coerceIn(0.0, 1.0).toFloat()
    }

    fun weaponProgress(w: Weapon, current: LevelState, goal: LevelState): Float {
        val total = progressWeight(weaponNeeds(w, LevelState(1), goal).total())
        if (total <= 0.0) return 1f
        val remaining = progressWeight(weaponNeeds(w, current, goal).total())
        return (1.0 - remaining / total).coerceIn(0.0, 1.0).toFloat()
    }

    private fun progressWeight(items: Map<String, Long>): Double =
        (items[MORA_ID] ?: 0L).toDouble() + items.filterKeys { it != MORA_ID }.size * 1.0
}
