package com.genshintracker.domain

import com.genshintracker.data.Material
import com.genshintracker.data.MaterialKind
import com.genshintracker.data.ResinInfo
import java.time.Duration
import java.time.Instant
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

object ResinClock {
    /** Resina estimada ahora a partir de la última que introdujo el usuario. */
    fun current(stored: Int, storedAt: Instant, now: Instant, info: ResinInfo): Int {
        if (stored >= info.max) return stored
        val minutes = max(0L, Duration.between(storedAt, now).toMinutes())
        return min(info.max.toLong(), stored + minutes / info.minutesPerResin).toInt()
    }

    /** Momento en que la resina estará llena (o null si ya lo está). */
    fun fullAt(stored: Int, storedAt: Instant, info: ResinInfo): Instant? {
        if (stored >= info.max) return null
        return storedAt.plus(Duration.ofMinutes(((info.max - stored) * info.minutesPerResin).toLong()))
    }

    fun perDay(info: ResinInfo): Int = 24 * 60 / info.minutesPerResin
}

data class ResinLine(val label: String, val runs: Double, val resin: Int)

data class ResinEstimate(val lines: List<ResinLine>, val days: Double) {
    val total: Int get() = lines.sumOf { it.resin }
}

/** Estimación aproximada de resina para conseguir los materiales que faltan. */
object ResinEstimator {
    fun estimate(missing: Map<String, Long>, materials: Map<String, Material>, info: ResinInfo): ResinEstimate {
        val y = info.approxYield
        var talentEq = 0.0
        var weaponEq = 0.0
        var boss = 0.0
        var weekly = 0.0
        for ((id, n) in missing) {
            val m = materials[id] ?: continue
            when (m.kind) {
                MaterialKind.TALENT_BOOK -> talentEq += n * pow3(m.rarity - 2)
                MaterialKind.WEAPON_DOMAIN -> weaponEq += n * pow3(m.rarity - 2)
                MaterialKind.BOSS -> boss += n
                MaterialKind.WEEKLY_BOSS -> weekly += n
            }
        }
        val lines = mutableListOf<ResinLine>()
        fun add(label: String, runs: Double, cost: Int) {
            if (runs <= 0.0) return
            val r = ceil(runs)
            lines += ResinLine(label, r, (r * cost).toInt())
        }
        add("Dominios de talentos", talentEq / y.talentDomainGreenEquivalent, info.talentDomain)
        add("Dominios de armas", weaponEq / y.weaponDomainGreenEquivalent, info.weaponDomain)
        add("Jefes normales", boss / y.normalBossMaterials, info.normalBoss)
        add("Jefes semanales", weekly / y.weeklyBossMaterials, info.weeklyBossDiscounted)
        val exp = (missing[HEROS_WIT_ID] ?: 0L) * 20000.0
        add("Irrigación de EXP", exp / y.expPerLeyLine, info.leyLine)
        val mora = (missing[MORA_ID] ?: 0L).toDouble()
        add("Irrigación de Mora", mora / y.moraPerLeyLine, info.leyLine)
        val total = lines.sumOf { it.resin }
        return ResinEstimate(lines, total / ResinClock.perDay(info).toDouble())
    }

    private fun pow3(e: Int): Double {
        var r = 1.0
        repeat(max(0, e)) { r *= 3 }
        return r
    }
}
