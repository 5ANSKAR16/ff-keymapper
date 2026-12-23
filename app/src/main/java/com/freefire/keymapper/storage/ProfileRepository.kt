package com.freefire.keymapper.storage

import android.content.Context
import com.freefire.keymapper.model.MappingProfile
import com.freefire.keymapper.model.VirtualControl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProfileRepository(private val context: Context) {
    private val database = AppDatabase.getInstance(context)
    private val profileDao = database.profileDao()
    private val controlDao = database.controlDao()

    // Profile operations
    suspend fun createProfile(profile: MappingProfile): Long {
        return profileDao.insert(profile)
    }

    suspend fun createProfileWithControls(profile: MappingProfile, controls: List<VirtualControl>): Long {
        val profileId = profileDao.insert(profile)
        val controlsWithProfileId = controls.map { it.copy(profileId = profileId) }
        controlDao.insertAll(controlsWithProfileId)
        return profileId
    }

    suspend fun updateProfile(profile: MappingProfile) {
        profileDao.update(profile.copyWithUpdatedTimestamp())
    }

    suspend fun updateProfileWithControls(profile: MappingProfile, controls: List<VirtualControl>) {
        profileDao.update(profile.copyWithUpdatedTimestamp())
        controlDao.deleteByProfileId(profile.id!!)
        controlDao.insertAll(controls.map { it.copy(profileId = profile.id!!) })
    }

    suspend fun deleteProfile(profileId: Long) {
        controlDao.deleteByProfileId(profileId)
        profileDao.deleteById(profileId)
    }

    fun getProfile(profileId: Long): Flow<MappingProfile?> = profileDao.getById(profileId)

    suspend fun getProfileSync(profileId: Long): MappingProfile? = profileDao.getByIdSync(profileId)

    fun getAllProfiles(): Flow<List<MappingProfile>> = profileDao.getAll()

    suspend fun getAllProfilesSync(): List<MappingProfile> = profileDao.getAllSync()

    fun getActiveProfile(): Flow<MappingProfile?> = profileDao.getActive()

    suspend fun getActiveProfileSync(): MappingProfile? = profileDao.getActiveSync()

    fun getDefaultProfile(): Flow<MappingProfile?> = profileDao.getDefault()

    suspend fun getDefaultProfileSync(): MappingProfile? = profileDao.getDefaultSync()

    suspend fun setActiveProfile(profileId: Long) {
        profileDao.deactivateAll()
        profileDao.setActive(profileId)
    }

    suspend fun setDefaultProfile(profileId: Long) {
        profileDao.clearDefault()
        profileDao.setDefault(profileId)
    }

    suspend fun duplicateProfile(profileId: Long, newName: String): Long {
        val originalProfile = profileDao.getByIdSync(profileId)
            ?: throw IllegalArgumentException("Profile not found: $profileId")
        val originalControls = controlDao.getByProfileIdSync(profileId)

        val newProfile = originalProfile.copyAsNew(newName)
        return createProfileWithControls(newProfile, originalControls)
    }

    // Control operations
    suspend fun addControl(control: VirtualControl): Long = controlDao.insert(control)

    suspend fun addControls(controls: List<VirtualControl>) = controlDao.insertAll(controls)

    suspend fun updateControl(control: VirtualControl) = controlDao.update(control)

    suspend fun deleteControl(controlId: Long) = controlDao.deleteById(controlId)

    fun getControlsForProfile(profileId: Long): Flow<List<VirtualControl>> = controlDao.getByProfileId(profileId)

    suspend fun getControlsForProfileSync(profileId: Long): List<VirtualControl> = controlDao.getByProfileIdSync(profileId)

    fun getEnabledControlsForProfile(profileId: Long): Flow<List<VirtualControl>> = controlDao.getEnabledByProfileId(profileId)

    // Import/Export
    suspend fun exportProfile(profileId: Long): String {
        val profile = profileDao.getByIdSync(profileId)
            ?: throw IllegalArgumentException("Profile not found: $profileId")
        val controls = controlDao.getByProfileIdSync(profileId)

        val exportData = ProfileExportData(profile, controls)
        return com.google.gson.Gson().toJson(exportData)
    }

    suspend fun importProfile(json: String, newName: String? = null): Long {
        val exportData = com.google.gson.Gson().fromJson(json, ProfileExportData::class.java)
        val profile = exportData.profile.copyAsNew(newName ?: "${exportData.profile.name} (Imported)")
        return createProfileWithControls(profile, exportData.controls)
    }

    data class ProfileExportData(
        val profile: MappingProfile,
        val controls: List<VirtualControl>
    )
}