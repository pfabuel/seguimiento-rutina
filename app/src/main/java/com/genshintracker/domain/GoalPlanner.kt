package com.genshintracker.domain

import com.genshintracker.data.GameData
import com.genshintracker.data.MaterialKind
import com.genshintracker.data.db.CharacterProgress
import com.genshintracker.data.db.WeaponProgress

/** Un objetivo activo (personaje o arma) con lo que necesita. */
data class Goal(
    val key: String,
    val isCharacter: Boolean,
    val id: String,
    val name: String,
    val icon: String?,
    val rarity: Int,
    val priority: Int,
    val sections: List<NeedSection>,
    val progress: Float,
    val summary: String,
) {
    val needs: Map<String, Long> by lazy { sections.total() }
}

/** Cobertura de un objetivo tras repartir el inventario por orden de prioridad. */
data class GoalCoverage(val goal: Goal, val coverage: Float, val missing: Map<String, Long>)

data class DomainToday(
    val domainName: String,
    val region: String?,
    val materials: List<Pair<String, Long>>, // materialId -> faltan
    val forWhom: List<String>,
)

object GoalPlanner {

    fun goals(data: GameData, chars: List<CharacterProgress>, weapons: List<WeaponProgress>): List<Goal> {
        val calc = MaterialCalculator(data.progression)
        val out = mutableListOf<Goal>()
        for (p in chars) {
            if (!p.goalEnabled) continue
            val c = data.characterById[p.characterId] ?: continue
            val sections = calc.characterNeeds(c, p.current, p.goal)
            out += Goal(
                key = "c:${c.id}", isCharacter = true, id = c.id, name = c.name, icon = c.icon, rarity = c.rarity,
                priority = p.priority, sections = sections,
                progress = calc.characterProgress(c, p.current, p.goal),
                summary = "Nv. ${Leveling.label(p.current.level)} → ${Leveling.label(p.goal.level)} · " +
                    "${p.talents.joinToString("/")} → ${p.goal.talents.joinToString("/")}",
            )
        }
        for (p in weapons) {
            if (!p.goalEnabled) continue
            val w = data.weaponById[p.weaponId] ?: continue
            val sections = calc.weaponNeeds(w, p.current, p.goal)
            out += Goal(
                key = "w:${w.id}", isCharacter = false, id = w.id, name = w.name, icon = w.icon, rarity = w.rarity,
                priority = p.priority, sections = sections,
                progress = calc.weaponProgress(w, p.current, p.goal),
                summary = "Nv. ${Leveling.label(p.current)} → ${Leveling.label(p.goal)}",
            )
        }
        return out.sortedWith(compareBy({ it.priority }, { it.name }))
    }

    fun totalNeeds(goals: List<Goal>): Map<String, Long> {
        val out = LinkedHashMap<String, Long>()
        for (g in goals) for ((id, n) in g.needs) out[id] = (out[id] ?: 0L) + n
        return out
    }

    /** Reparte el inventario entre los objetivos por orden de prioridad. */
    fun coverage(goals: List<Goal>, inventory: Map<String, Long>): List<GoalCoverage> {
        val left = inventory.toMutableMap()
        return goals.map { g ->
            val miss = LinkedHashMap<String, Long>()
            var sum = 0f
            var count = 0
            for ((id, need) in g.needs) {
                if (need <= 0) continue
                val have = left[id] ?: 0L
                val used = minOf(have, need)
                left[id] = have - used
                if (need - used > 0) miss[id] = need - used
                sum += used.toFloat() / need
                count++
            }
            GoalCoverage(g, if (count == 0) 1f else sum / count, miss)
        }
    }

    /** Dominios abiertos hoy con los materiales que faltan para los objetivos. */
    fun domainsToday(data: GameData, goals: List<Goal>, inventory: Map<String, Long>, today: Int): List<DomainToday> {
        val missingTotal = missing(totalNeeds(goals), inventory)
        val byDomain = LinkedHashMap<String, MutableList<Pair<String, Long>>>()
        for ((id, n) in missingTotal) {
            val m = data.materialById[id] ?: continue
            if (m.kind != MaterialKind.TALENT_BOOK && m.kind != MaterialKind.WEAPON_DOMAIN) continue
            if (!GameClock.isAvailable(m.days, today)) continue
            byDomain.getOrPut(m.domain?.name ?: "Dominio") { mutableListOf() } += id to n
        }
        return byDomain.map { (domain, mats) ->
            val ids = mats.map { it.first }.toSet()
            val whom = goals.filter { g -> g.needs.keys.any { it in ids } }.map { it.name }
            val first = data.materialById[mats.first().first]
            DomainToday(domain, first?.domain?.region, mats.sortedBy { data.materialById[it.first]?.rarity ?: 0 }, whom)
        }.sortedBy { it.domainName }
    }
}
