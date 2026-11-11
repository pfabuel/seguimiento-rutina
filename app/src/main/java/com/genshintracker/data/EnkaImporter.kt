package com.genshintracker.data

import com.genshintracker.domain.Leveling
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class EnkaResponse(val avatarInfoList: List<EnkaAvatar> = emptyList(), val playerInfo: EnkaPlayer? = null)

@Serializable
private data class EnkaPlayer(val nickname: String = "", val level: Int = 0)

@Serializable
private data class EnkaProp(val `val`: String? = null)

@Serializable
private data class EnkaAvatar(
    val avatarId: Long,
    val skillDepotId: Long = 0,
    val propMap: Map<String, EnkaProp> = emptyMap(),
    val talentIdList: List<Long> = emptyList(),
    val skillLevelMap: Map<String, Int> = emptyMap(),
    val equipList: List<EnkaEquip> = emptyList(),
)

@Serializable
private data class EnkaEquip(val itemId: Long, val weapon: EnkaWeapon? = null)

@Serializable
private data class EnkaWeapon(val level: Int = 1, val promoteLevel: Int = 0, val affixMap: Map<String, Int> = emptyMap())

data class EnkaImportResult(val nickname: String, val imported: List<String>, val skipped: Int)

class EnkaException(message: String) : Exception(message)

/**
 * Importa los personajes del escaparate de un perfil usando la API pública de Enka.Network.
 * Solo se usa cuando el usuario lo pide desde Ajustes.
 */
@Singleton
class EnkaImporter @Inject constructor(
    private val gameData: GameDataRepository,
    private val progress: ProgressRepository,
) {
    suspend fun import(uid: String): EnkaImportResult {
        if (!uid.matches(Regex("\\d{9,10}"))) throw EnkaException("El UID debe tener 9 o 10 cifras.")
        val body = withContext(Dispatchers.IO) { fetch("https://enka.network/api/uid/$uid/") }
        val resp = AppJson.decodeFromString<EnkaResponse>(body)
        if (resp.avatarInfoList.isEmpty()) {
            throw EnkaException("El perfil no muestra personajes. En el juego, activa \"Mostrar detalles de personajes\" en tu Tarjeta de perfil y añade personajes al escaparate.")
        }
        val data = gameData.get()
        val caps = data.progression.characterAscensionLevels
        val imported = mutableListOf<String>()
        var skipped = 0
        for (a in resp.avatarInfoList) {
            val key = if (a.avatarId == 10000005L || a.avatarId == 10000007L) "${a.avatarId}-${a.skillDepotId}" else a.avatarId.toString()
            val character = data.characters.firstOrNull { key in it.enka.ids }
            if (character == null) { skipped++; continue }
            val level = a.propMap["4001"]?.`val`?.toIntOrNull() ?: 1
            val promote = a.propMap["1002"]?.`val`?.toIntOrNull() ?: 0
            val ascended = level in caps && promote > caps.count { it < level }
            val talents = character.enka.skillOrder.map { a.skillLevelMap[it.toString()] ?: 1 }
            val weaponEquip = a.equipList.firstOrNull { it.weapon != null }
            val weapon = weaponEquip?.let { data.weaponById[it.itemId.toString()] }

            progress.updateCharacter(character.id) { cur ->
                cur.copy(
                    owned = true,
                    level = level,
                    ascended = ascended,
                    constellation = a.talentIdList.size.coerceIn(0, 6),
                    talent1 = talents.getOrElse(0) { cur.talent1 },
                    talent2 = talents.getOrElse(1) { cur.talent2 },
                    talent3 = talents.getOrElse(2) { cur.talent3 },
                    weaponId = weapon?.id ?: cur.weaponId,
                )
            }
            if (weapon != null && weaponEquip.weapon != null) {
                val w = weaponEquip.weapon
                val wCaps = data.progression.weaponAscensionLevels.take(weapon.ascension.size)
                progress.updateWeapon(weapon.id) { cur ->
                    cur.copy(
                        owned = true,
                        level = w.level,
                        ascended = w.level in wCaps && w.promoteLevel > wCaps.count { it < w.level },
                        refinement = ((w.affixMap.values.firstOrNull() ?: 0) + 1).coerceIn(1, 5),
                    )
                }
            }
            imported += "${character.name} (Nv. ${Leveling.label(com.genshintracker.domain.LevelState(level, ascended))})"
        }
        return EnkaImportResult(resp.playerInfo?.nickname ?: "", imported, skipped)
    }

    private fun fetch(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("User-Agent", "GenshinTracker-Android/1.0")
            setRequestProperty("Accept", "application/json")
        }
        try {
            when (val code = conn.responseCode) {
                200 -> return conn.inputStream.bufferedReader().use { it.readText() }
                400 -> throw EnkaException("Formato de UID no válido.")
                404 -> throw EnkaException("No existe ningún jugador con ese UID.")
                424 -> throw EnkaException("Enka.Network está en mantenimiento tras una actualización del juego. Prueba más tarde.")
                429 -> throw EnkaException("Demasiadas peticiones. Espera un minuto y vuelve a intentarlo.")
                500, 503 -> throw EnkaException("Enka.Network no está disponible ahora mismo ($code).")
                else -> throw EnkaException("Error inesperado de Enka.Network ($code).")
            }
        } catch (e: java.io.IOException) {
            throw EnkaException("No hay conexión a internet o no se pudo contactar con Enka.Network.")
        } finally {
            conn.disconnect()
        }
    }
}
