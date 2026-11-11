package com.genshintracker.domain

import com.genshintracker.data.AppJson
import com.genshintracker.data.Builds
import com.genshintracker.data.Character
import com.genshintracker.data.GameData
import com.genshintracker.data.Material
import com.genshintracker.data.Meta
import com.genshintracker.data.Progression
import com.genshintracker.data.Weapon
import com.genshintracker.data.db.CharacterProgress
import com.genshintracker.data.db.WeaponProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant

/** Comprueba que todos los JSON empaquetados se leen con los modelos de la app y son coherentes. */
class DataDecodingTest {
    private fun read(name: String) = File("src/main/assets/data/$name").readText()

    private val data = GameData(
        meta = AppJson.decodeFromString<Meta>(read("meta.json")),
        characters = AppJson.decodeFromString<List<Character>>(read("characters.json")),
        weapons = AppJson.decodeFromString<List<Weapon>>(read("weapons.json")),
        materials = AppJson.decodeFromString<List<Material>>(read("materials.json")),
        progression = AppJson.decodeFromString<Progression>(read("progression.json")),
        builds = AppJson.decodeFromString<Builds>(read("builds.json")),
    )

    @Test
    fun `todos los materiales referenciados existen`() {
        val ids = data.materialById.keys
        val used = data.characters.flatMap { c -> c.ascension.flatMap { it.items } + c.talentCosts.flatMap { it.items } } +
            data.weapons.flatMap { w -> w.ascension.flatMap { it.items } }
        val missing = used.map { it.id.toString() }.filter { it !in ids }.toSet()
        assertEquals(emptySet<String>(), missing)
        data.progression.extraLevels.forEach { assertTrue(it.itemId in ids) }
        assertTrue(HEROS_WIT_ID in ids && MYSTIC_ORE_ID in ids && MORA_ID in ids)
    }

    @Test
    fun `los builds apuntan a personajes y armas que existen`() {
        data.builds.characters.forEach { (id, b) ->
            assertTrue(id, id in data.characterById)
            (b.weapons.fiveStar + b.weapons.fourStar + b.weapons.f2p).forEach { assertTrue(it.name, it.id in data.weaponById) }
            b.teams.flatten().forEach { assertTrue(it, it in data.characterById) }
        }
    }

    @Test
    fun `cada personaje tiene 3 talentos subibles y 6 constelaciones`() {
        data.characters.forEach { c ->
            assertEquals(c.name, 3, c.levelableTalents.size)
            assertEquals(c.name, 6, c.constellations.size)
            assertEquals(c.name, 9, c.talentCosts.size)
        }
    }

    @Test
    fun `el planificador funciona con objetivos de personaje y arma`() {
        val furina = data.characters.first { it.nameEn == "Furina" }
        val weapon = data.weapons.first { it.rarity == 5 }
        val goals = GoalPlanner.goals(
            data,
            listOf(CharacterProgress(furina.id, owned = true, level = 60, ascended = false, goalEnabled = true, priority = 1)),
            listOf(WeaponProgress(weapon.id, owned = true, goalEnabled = true, priority = 0)),
        )
        assertEquals(listOf("w:${weapon.id}", "c:${furina.id}"), goals.map { it.key })
        val cov = GoalPlanner.coverage(goals, emptyMap())
        assertTrue(cov.all { it.coverage == 0f && it.missing.isNotEmpty() })
        // El domingo hay algún dominio con materiales que faltan
        assertTrue(GoalPlanner.domainsToday(data, goals, emptyMap(), 7).isNotEmpty())
        val resin = ResinEstimator.estimate(missing(GoalPlanner.totalNeeds(goals), emptyMap()), data.materialById, data.progression.resin)
        assertTrue(resin.total > 0)
    }

    @Test
    fun `resina estimada`() {
        val info = data.progression.resin
        val t0 = Instant.parse("2026-11-11T10:00:00Z")
        assertEquals(100, ResinClock.current(40, t0, t0.plusSeconds(60L * 8 * 60), info))
        assertEquals(info.max, ResinClock.current(190, t0, t0.plusSeconds(3600L * 24), info))
        assertEquals(t0.plusSeconds(60L * 8 * (info.max - 40)), ResinClock.fullAt(40, t0, info))
    }
}
