package com.genshintracker.data

import kotlinx.serialization.Serializable

// Modelos de los JSON generados por /data-pipeline (app/src/main/assets/data).

@Serializable
data class Meta(
    val gameVersion: String,
    val generatedAt: String,
    val source: String,
    val imageBaseUrl: String,
    val imageFallbackUrl: String? = null,
)

@Serializable
data class ItemCount(val id: String, val count: Long) {
    companion object
}

@Serializable
data class RawItem(val id: Long, val count: Long) {
    fun toItem() = ItemCount(id.toString(), count)
}

@Serializable
data class AscensionPhase(val phase: Int, val toLevel: Int, val items: List<RawItem>)

@Serializable
data class TalentCost(val level: Int, val items: List<RawItem>)

@Serializable
data class Talent(val key: String, val name: String, val description: String)

@Serializable
data class Passive(val name: String, val description: String)

@Serializable
data class Constellation(val level: Int, val name: String, val description: String, val icon: String? = null)

@Serializable
data class EnkaInfo(val ids: List<String> = emptyList(), val skillOrder: List<Long> = emptyList())

@Serializable
data class Character(
    val id: String,
    val name: String,
    val nameEn: String,
    val title: String = "",
    val description: String = "",
    val rarity: Int,
    val element: String,
    val weaponType: String,
    val weaponText: String,
    val region: String,
    val affiliation: String = "",
    val substat: String = "",
    val birthday: String = "",
    val version: String = "",
    val icon: String? = null,
    val splash: String? = null,
    val traveler: Boolean = false,
    val roles: List<String> = emptyList(),
    val ascension: List<AscensionPhase>,
    val talents: List<Talent>,
    val passives: List<Passive>,
    val talentCosts: List<TalentCost>,
    val constellations: List<Constellation>,
    val enka: EnkaInfo = EnkaInfo(),
) {
    /** Talentos que se suben con materiales: ataque normal, habilidad y definitiva. */
    val levelableTalents: List<Talent> get() = talents.filter { it.key != "special" }
}

@Serializable
data class Weapon(
    val id: String,
    val name: String,
    val nameEn: String? = null,
    val rarity: Int,
    val weaponType: String,
    val weaponText: String,
    val description: String = "",
    val baseAtk: Int,
    val maxAtk: Int,
    val maxLevel: Int,
    val substat: String? = null,
    val substatBase: String? = null,
    val substatMax: String? = null,
    val passiveName: String? = null,
    val passiveR1: String? = null,
    val passiveR5: String? = null,
    val version: String = "",
    val icon: String? = null,
    val ascension: List<AscensionPhase>,
)

@Serializable
data class DomainInfo(val name: String, val region: String? = null, val entrance: String? = null)

@Serializable
data class Material(
    val id: String,
    val name: String,
    val rarity: Int,
    val kind: String,
    val typeText: String = "",
    val icon: String? = null,
    val sortRank: Int = 0,
    val sources: List<String> = emptyList(),
    val days: List<Int> = emptyList(),
    val domain: DomainInfo? = null,
    val region: String? = null,
    val usedByCharacters: List<String> = emptyList(),
    val usedByWeapons: List<String> = emptyList(),
)

object MaterialKind {
    const val MORA = "MORA"
    const val EXP_BOOK = "EXP_BOOK"
    const val WEAPON_ORE = "WEAPON_ORE"
    const val CROWN = "CROWN"
    const val SPECIAL = "SPECIAL"
    const val TALENT_BOOK = "TALENT_BOOK"
    const val WEAPON_DOMAIN = "WEAPON_DOMAIN"
    const val GEM = "GEM"
    const val BOSS = "BOSS"
    const val WEEKLY_BOSS = "WEEKLY_BOSS"
    const val LOCAL_SPECIALTY = "LOCAL_SPECIALTY"
    const val ELITE = "ELITE"
    const val COMMON = "COMMON"

    val ORDER = listOf(MORA, EXP_BOOK, WEAPON_ORE, CROWN, SPECIAL, TALENT_BOOK, WEAPON_DOMAIN, GEM, BOSS, WEEKLY_BOSS, LOCAL_SPECIALTY, ELITE, COMMON)

    fun label(kind: String) = when (kind) {
        MORA -> "Mora"
        EXP_BOOK -> "Libros de EXP"
        WEAPON_ORE -> "Minerales de mejora"
        CROWN -> "Corona de la Sabiduría"
        SPECIAL -> "Especiales"
        TALENT_BOOK -> "Libros de talento"
        WEAPON_DOMAIN -> "Materiales de dominio de armas"
        GEM -> "Gemas elementales"
        BOSS -> "Materiales de jefe"
        WEEKLY_BOSS -> "Materiales de jefe semanal"
        LOCAL_SPECIALTY -> "Especialidades locales"
        ELITE -> "Drops de élite"
        COMMON -> "Drops comunes"
        else -> kind
    }
}

@Serializable
data class LevelTableEntry(val id: String, val exp: Long)

@Serializable
data class ExtraLevel(val level: Int, val itemId: String, val count: Long)

@Serializable
data class ResinYield(
    val talentDomainGreenEquivalent: Double,
    val weaponDomainGreenEquivalent: Double,
    val normalBossMaterials: Double,
    val weeklyBossMaterials: Double,
    val expPerLeyLine: Double,
    val moraPerLeyLine: Double,
)

@Serializable
data class ResinInfo(
    val max: Int,
    val minutesPerResin: Int,
    val talentDomain: Int,
    val weaponDomain: Int,
    val normalBoss: Int,
    val weeklyBossDiscounted: Int,
    val weeklyBoss: Int,
    val weeklyBossDiscountedRuns: Int,
    val leyLine: Int,
    val approxYield: ResinYield,
)

@Serializable
data class Progression(
    val characterAscensionLevels: List<Int>,
    val weaponAscensionLevels: List<Int>,
    val characterExpPerLevel: List<Long>,
    val weaponExpPerLevelByRarity: List<List<Long>>,
    val expBooks: List<LevelTableEntry>,
    val weaponOres: List<LevelTableEntry>,
    val moraPerCharacterExp: Double,
    val moraPerWeaponExp: Double,
    val extraLevels: List<ExtraLevel> = emptyList(),
    val resin: ResinInfo,
)

@Serializable
data class WeaponRef(val id: String, val name: String, val rarity: Int)

@Serializable
data class SetPiece(val set: String, val count: Int)

@Serializable
data class ArtifactSetOption(val pieces: List<SetPiece>, val note: String = "")

@Serializable
data class MainStats(val sands: List<String> = emptyList(), val goblet: List<String> = emptyList(), val circlet: List<String> = emptyList())

@Serializable
data class BuildWeapons(val fiveStar: List<WeaponRef> = emptyList(), val fourStar: List<WeaponRef> = emptyList(), val f2p: List<WeaponRef> = emptyList())

@Serializable
data class Build(
    val artifactSets: List<ArtifactSetOption> = emptyList(),
    val mainStats: MainStats? = null,
    val substats: List<String> = emptyList(),
    val weapons: BuildWeapons = BuildWeapons(),
    val talentPriority: String = "",
    val teams: List<List<String>> = emptyList(),
    val notes: String = "",
)

@Serializable
data class Builds(val fuente: String, val versionJuego: String, val characters: Map<String, Build>)

/** Todos los datos del juego cargados en memoria. */
data class GameData(
    val meta: Meta,
    val characters: List<Character>,
    val weapons: List<Weapon>,
    val materials: List<Material>,
    val progression: Progression,
    val builds: Builds,
) {
    val characterById: Map<String, Character> = characters.associateBy { it.id }
    val weaponById: Map<String, Weapon> = weapons.associateBy { it.id }
    val materialById: Map<String, Material> = materials.associateBy { it.id }

    /** URL de una imagen. Si falla, [GameImage] reintenta con [fallbackImageUrl]. */
    fun imageUrl(name: String?): String? = name?.let { "${meta.imageBaseUrl}$it.png" }

    init {
        ImageSources.primary = meta.imageBaseUrl
        ImageSources.fallback = meta.imageFallbackUrl
    }

    /** Personajes que suelen usar un arma (según los builds). */
    fun charactersRecommendingWeapon(weaponId: String): List<Character> =
        builds.characters.filter { (_, b) ->
            (b.weapons.fiveStar + b.weapons.fourStar + b.weapons.f2p).any { it.id == weaponId }
        }.keys.mapNotNull { characterById[it] }
}

/** Servidores de imágenes (principal y de respaldo), configurados desde meta.json. */
object ImageSources {
    @Volatile var primary: String = "https://gi.yatta.moe/assets/UI/"
    @Volatile var fallback: String? = "https://enka.network/ui/"

    fun fallbackFor(url: String?): String? {
        val fb = fallback ?: return null
        return if (url != null && url.startsWith(primary)) fb + url.removePrefix(primary) else null
    }
}
