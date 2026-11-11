package com.genshintracker.domain

import com.genshintracker.data.AppJson
import com.genshintracker.data.Character
import com.genshintracker.data.Material
import com.genshintracker.data.MaterialKind
import com.genshintracker.data.Progression
import com.genshintracker.data.Weapon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Tests de la calculadora usando los datos reales empaquetados en assets. */
class MaterialCalculatorTest {

    private fun read(name: String) = File("src/main/assets/data/$name").readText()
    private val characters: List<Character> = AppJson.decodeFromString(read("characters.json"))
    private val weapons: List<Weapon> = AppJson.decodeFromString(read("weapons.json"))
    private val materials: Map<String, Material> =
        AppJson.decodeFromString<List<Material>>(read("materials.json")).associateBy { it.id }
    private val progression: Progression = AppJson.decodeFromString(read("progression.json"))
    private val calc = MaterialCalculator(progression)
    private val furina = characters.first { it.nameEn == "Furina" }

    private fun sumBy(items: Map<String, Long>, kind: String): List<Long> =
        items.filterKeys { materials[it]?.kind == kind }.entries
            .groupBy { materials[it.key]!!.rarity }.toSortedMap().values.map { e -> e.sumOf { it.value } }

    private val lvl1 = CharacterState(LevelState(1), listOf(1, 1, 1))

    @Test
    fun `ascension completa de un 5 estrellas de 1 a 90`() {
        val sections = calc.characterNeeds(furina, lvl1, CharacterState(LevelState(90), listOf(1, 1, 1)))
        val asc = sections.filter { it.title.startsWith("Ascensión") }.total()
        assertEquals(listOf(1L, 9L, 9L, 6L), sumBy(asc, MaterialKind.GEM))
        assertEquals(listOf(46L), sumBy(asc, MaterialKind.BOSS))
        assertEquals(listOf(168L), sumBy(asc, MaterialKind.LOCAL_SPECIALTY))
        assertEquals(listOf(18L, 30L, 36L), sumBy(asc, MaterialKind.COMMON))
        assertEquals(420_000L, asc[MORA_ID])
    }

    @Test
    fun `un talento de 1 a 10`() {
        val sections = calc.characterNeeds(furina, lvl1, CharacterState(LevelState(1), listOf(10, 1, 1)))
        val t = sections.total()
        assertEquals(listOf(3L, 21L, 38L), sumBy(t, MaterialKind.TALENT_BOOK))
        assertEquals(listOf(6L, 22L, 31L), sumBy(t, MaterialKind.COMMON))
        assertEquals(listOf(6L), sumBy(t, MaterialKind.WEEKLY_BOSS))
        assertEquals(listOf(1L), sumBy(t, MaterialKind.CROWN))
        assertEquals(1_652_500L, t[MORA_ID])
    }

    @Test
    fun `EXP de 1 a 90 en Experiencias del heroe y Mora`() {
        assertEquals(8_362_650L, calc.characterExp(1, 90))
        val t = calc.characterNeeds(furina, lvl1, CharacterState(LevelState(90), listOf(1, 1, 1))).total()
        assertEquals(419L, t[HEROS_WIT_ID]) // ceil(8.362.650 / 20.000)
        assertEquals(420_000L + 1_672_530L, t[MORA_ID])
    }

    @Test
    fun `80 ascendido a 90 no necesita ascension, solo EXP`() {
        val from = CharacterState(LevelState(80, ascended = true), listOf(1, 1, 1))
        val sections = calc.characterNeeds(furina, from, CharacterState(LevelState(90), listOf(1, 1, 1)))
        assertTrue(sections.none { it.title.startsWith("Ascensión") })
        assertEquals(calc.characterExp(80, 90), sections.single().note!!.filter { it.isDigit() }.toLong())
    }

    @Test
    fun `80 sin ascender a 90 necesita la ultima fase`() {
        val from = CharacterState(LevelState(80, ascended = false), listOf(1, 1, 1))
        val sections = calc.characterNeeds(furina, from, CharacterState(LevelState(90), listOf(1, 1, 1)))
        assertEquals(1, sections.count { it.title.startsWith("Ascensión fase 6") })
    }

    @Test
    fun `objetivo 80 sin ascender necesita 5 fases y objetivo 80 ascendido 6`() {
        assertEquals(5, calc.targetPhase(LevelState(80, false), progression.characterAscensionLevels))
        assertEquals(6, calc.targetPhase(LevelState(80, true), progression.characterAscensionLevels))
        assertEquals(6, calc.targetPhase(LevelState(90), progression.characterAscensionLevels))
    }

    @Test
    fun `talentos 8-8-8 a 9-9-9 suman tres veces el nivel 9`() {
        val from = CharacterState(LevelState(90), listOf(8, 8, 8))
        val to = CharacterState(LevelState(90), listOf(9, 9, 9))
        val t = calc.characterNeeds(furina, from, to).total()
        val lvl9 = furina.talentCosts.first { it.level == 9 }.items.associate { it.id.toString() to it.count * 3 }
        assertEquals(lvl9, t)
    }

    @Test
    fun `nivel 95 y 100 usan la Estrella Fugaz sin Duenno`() {
        val extra = progression.extraLevels
        assertEquals(2, extra.size)
        val t = calc.characterNeeds(furina, CharacterState(LevelState(90), listOf(1, 1, 1)), CharacterState(LevelState(100), listOf(1, 1, 1))).total()
        assertEquals(3L, t[extra.first().itemId])
    }

    @Test
    fun `el inventario se descuenta y no hay faltantes negativos`() {
        val need = mapOf("a" to 10L, "b" to 5L, "c" to 1L)
        val inv = mapOf("a" to 4L, "b" to 9L)
        assertEquals(mapOf("a" to 6L, "c" to 1L), missing(need, inv))
    }

    @Test
    fun `progreso hacia el objetivo`() {
        val goal = CharacterState(LevelState(90), listOf(8, 8, 8))
        assertEquals(0f, calc.characterProgress(furina, lvl1, goal), 0.0001f)
        assertEquals(1f, calc.characterProgress(furina, goal, goal), 0.0001f)
        val mid = calc.characterProgress(furina, CharacterState(LevelState(70, true), listOf(6, 6, 6)), goal)
        assertTrue(mid in 0.2f..0.9f)
    }

    @Test
    fun `arma 5 estrellas de 1 a 90`() {
        val w = weapons.first { it.rarity == 5 }
        val t = calc.weaponNeeds(w, LevelState(1), LevelState(90)).total()
        // Ascensión de arma 5★: 5+5+9+5+9+6 = 39 materiales de dominio... comprobamos la Mora de ascensión + EXP.
        val ascMora = w.ascension.sumOf { ph -> ph.items.filter { it.id == 202L }.sumOf { it.count } }
        val exp = calc.weaponExp(5, 1, 90)
        assertEquals(ascMora + Math.round(exp * 0.1), t[MORA_ID])
        assertTrue(t[MYSTIC_ORE_ID]!! > 0)
    }

    @Test
    fun `fases de nivel`() {
        val caps = progression.characterAscensionLevels
        assertEquals(0, Leveling.phaseOf(LevelState(20, false), caps))
        assertEquals(1, Leveling.phaseOf(LevelState(20, true), caps))
        assertEquals(1, Leveling.phaseOf(LevelState(35), caps))
        assertEquals(6, Leveling.phaseOf(LevelState(90), caps))
        assertTrue(Leveling.canAscend(LevelState(40, false), caps))
    }
}
