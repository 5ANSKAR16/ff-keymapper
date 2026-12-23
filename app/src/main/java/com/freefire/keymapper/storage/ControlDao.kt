package com.freefire.keymapper.storage

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.freefire.keymapper.model.VirtualControl
import kotlinx.coroutines.flow.Flow

@Dao
interface ControlDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(control: VirtualControl): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(controls: List<VirtualControl>)

    @Update
    suspend fun update(control: VirtualControl): Int

    @Delete
    suspend fun delete(control: VirtualControl): Int

    @Query("DELETE FROM virtual_controls WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM virtual_controls WHERE profile_id = :profileId")
    suspend fun deleteByProfileId(profileId: Long): Int

    @Query("SELECT * FROM virtual_controls WHERE id = :id")
    fun getById(id: Long): Flow<VirtualControl?>

    @Query("SELECT * FROM virtual_controls WHERE id = :id")
    suspend fun getByIdSync(id: Long): VirtualControl?

    @Query("SELECT * FROM virtual_controls WHERE profile_id = :profileId ORDER BY z_index ASC")
    fun getByProfileId(profileId: Long): Flow<List<VirtualControl>>

    @Query("SELECT * FROM virtual_controls WHERE profile_id = :profileId ORDER BY z_index ASC")
    suspend fun getByProfileIdSync(profileId: Long): List<VirtualControl>

    @Query("SELECT * FROM virtual_controls WHERE profile_id = :profileId AND control_type = :type")
    fun getByProfileIdAndType(profileId: Long, type: com.freefire.keymapper.model.ControlType): Flow<List<VirtualControl>>

    @Query("SELECT * FROM virtual_controls WHERE profile_id = :profileId AND enabled = 1 ORDER BY z_index ASC")
    fun getEnabledByProfileId(profileId: Long): Flow<List<VirtualControl>>

    @Query("SELECT COUNT(*) FROM virtual_controls WHERE profile_id = :profileId")
    suspend fun countByProfileId(profileId: Long): Int
}