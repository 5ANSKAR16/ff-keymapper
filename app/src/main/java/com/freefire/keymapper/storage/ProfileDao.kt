package com.freefire.keymapper.storage

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.freefire.keymapper.model.MappingProfile
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: MappingProfile): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(profiles: List<MappingProfile>)

    @Update
    suspend fun update(profile: MappingProfile): Int

    @Delete
    suspend fun delete(profile: MappingProfile): Int

    @Query("DELETE FROM mapping_profiles WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT * FROM mapping_profiles WHERE id = :id")
    fun getById(id: Long): Flow<MappingProfile?>

    @Query("SELECT * FROM mapping_profiles WHERE id = :id")
    suspend fun getByIdSync(id: Long): MappingProfile?

    @Query("SELECT * FROM mapping_profiles ORDER BY is_default DESC, updated_at DESC")
    fun getAll(): Flow<List<MappingProfile>>

    @Query("SELECT * FROM mapping_profiles ORDER BY is_default DESC, updated_at DESC")
    suspend fun getAllSync(): List<MappingProfile>

    @Query("SELECT * FROM mapping_profiles WHERE is_active = 1")
    fun getActive(): Flow<MappingProfile?>

    @Query("SELECT * FROM mapping_profiles WHERE is_active = 1")
    suspend fun getActiveSync(): MappingProfile?

    @Query("SELECT * FROM mapping_profiles WHERE is_default = 1")
    fun getDefault(): Flow<MappingProfile?>

    @Query("SELECT * FROM mapping_profiles WHERE is_default = 1")
    suspend fun getDefaultSync(): MappingProfile?

    @Query("SELECT * FROM mapping_profiles WHERE game_package = :packageName ORDER BY updated_at DESC")
    fun getByGamePackage(packageName: String): Flow<List<MappingProfile>>

    @Query("UPDATE mapping_profiles SET is_active = 0 WHERE is_active = 1")
    suspend fun deactivateAll(): Int

    @Query("UPDATE mapping_profiles SET is_active = 1 WHERE id = :id")
    suspend fun setActive(id: Long): Int

    @Query("UPDATE mapping_profiles SET is_default = 0 WHERE is_default = 1")
    suspend fun clearDefault(): Int

    @Query("UPDATE mapping_profiles SET is_default = 1 WHERE id = :id")
    suspend fun setDefault(id: Long): Int

    @Query("SELECT COUNT(*) FROM mapping_profiles")
    suspend fun count(): Int
}