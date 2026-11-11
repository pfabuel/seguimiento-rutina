package com.genshintracker.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import com.genshintracker.domain.CharacterState
import com.genshintracker.domain.LevelState
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "character_progress")
data class CharacterProgress(
    @PrimaryKey val characterId: String,
    val owned: Boolean = false,
    val level: Int = 1,
    val ascended: Boolean = false,
    val constellation: Int = 0,
    val talent1: Int = 1,
    val talent2: Int = 1,
    val talent3: Int = 1,
    val weaponId: String? = null,
    val goalEnabled: Boolean = false,
    val goalLevel: Int = 90,
    val goalAscended: Boolean = false,
    val goalTalent1: Int = 8,
    val goalTalent2: Int = 8,
    val goalTalent3: Int = 8,
    val priority: Int = 0,
) {
    val current: CharacterState get() = CharacterState(LevelState(level, ascended), listOf(talent1, talent2, talent3))
    val goal: CharacterState get() = CharacterState(LevelState(goalLevel, goalAscended), listOf(goalTalent1, goalTalent2, goalTalent3))
    val talents: List<Int> get() = listOf(talent1, talent2, talent3)
}

@Serializable
@Entity(tableName = "weapon_progress")
data class WeaponProgress(
    @PrimaryKey val weaponId: String,
    val owned: Boolean = false,
    val level: Int = 1,
    val ascended: Boolean = false,
    val refinement: Int = 1,
    val goalEnabled: Boolean = false,
    val goalLevel: Int = 90,
    val goalAscended: Boolean = false,
    val goalRefinement: Int = 1,
    val priority: Int = 0,
) {
    val current: LevelState get() = LevelState(level, ascended)
    val goal: LevelState get() = LevelState(goalLevel, goalAscended)
}

@Serializable
@Entity(tableName = "inventory")
data class InventoryItem(@PrimaryKey val materialId: String, val count: Long)

@Serializable
@Entity(tableName = "build_notes")
data class BuildNote(@PrimaryKey val characterId: String, val text: String)

@Serializable
@Entity(tableName = "checklist")
data class ChecklistItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val position: Int = 0,
    /** Fecha de juego (ISO) en la que se marcó; si no es la de hoy, está pendiente. */
    val doneOnGameDate: String? = null,
)

@Dao
interface CharacterProgressDao {
    @Query("SELECT * FROM character_progress")
    fun observeAll(): Flow<List<CharacterProgress>>

    @Query("SELECT * FROM character_progress")
    suspend fun getAll(): List<CharacterProgress>

    @Query("SELECT * FROM character_progress WHERE characterId = :id")
    fun observe(id: String): Flow<CharacterProgress?>

    @Query("SELECT * FROM character_progress WHERE characterId = :id")
    suspend fun get(id: String): CharacterProgress?

    @Upsert
    suspend fun upsert(p: CharacterProgress)

    @Upsert
    suspend fun upsertAll(p: List<CharacterProgress>)

    @Query("DELETE FROM character_progress")
    suspend fun clear()
}

@Dao
interface WeaponProgressDao {
    @Query("SELECT * FROM weapon_progress")
    fun observeAll(): Flow<List<WeaponProgress>>

    @Query("SELECT * FROM weapon_progress")
    suspend fun getAll(): List<WeaponProgress>

    @Query("SELECT * FROM weapon_progress WHERE weaponId = :id")
    fun observe(id: String): Flow<WeaponProgress?>

    @Query("SELECT * FROM weapon_progress WHERE weaponId = :id")
    suspend fun get(id: String): WeaponProgress?

    @Upsert
    suspend fun upsert(p: WeaponProgress)

    @Upsert
    suspend fun upsertAll(p: List<WeaponProgress>)

    @Query("DELETE FROM weapon_progress")
    suspend fun clear()
}

@Dao
interface InventoryDao {
    @Query("SELECT * FROM inventory")
    fun observeAll(): Flow<List<InventoryItem>>

    @Query("SELECT * FROM inventory")
    suspend fun getAll(): List<InventoryItem>

    @Upsert
    suspend fun upsert(item: InventoryItem)

    @Upsert
    suspend fun upsertAll(items: List<InventoryItem>)

    @Query("DELETE FROM inventory")
    suspend fun clear()
}

@Dao
interface BuildNoteDao {
    @Query("SELECT * FROM build_notes WHERE characterId = :id")
    fun observe(id: String): Flow<BuildNote?>

    @Query("SELECT * FROM build_notes")
    suspend fun getAll(): List<BuildNote>

    @Upsert
    suspend fun upsert(n: BuildNote)

    @Upsert
    suspend fun upsertAll(n: List<BuildNote>)

    @Query("DELETE FROM build_notes")
    suspend fun clear()
}

@Dao
interface ChecklistDao {
    @Query("SELECT * FROM checklist ORDER BY position, id")
    fun observeAll(): Flow<List<ChecklistItem>>

    @Query("SELECT * FROM checklist ORDER BY position, id")
    suspend fun getAll(): List<ChecklistItem>

    @Query("SELECT COUNT(*) FROM checklist")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ChecklistItem): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ChecklistItem>)

    @Upsert
    suspend fun upsert(item: ChecklistItem)

    @Query("DELETE FROM checklist WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM checklist")
    suspend fun clear()
}

@Database(
    entities = [CharacterProgress::class, WeaponProgress::class, InventoryItem::class, BuildNote::class, ChecklistItem::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun characters(): CharacterProgressDao
    abstract fun weapons(): WeaponProgressDao
    abstract fun inventory(): InventoryDao
    abstract fun notes(): BuildNoteDao
    abstract fun checklist(): ChecklistDao
}
