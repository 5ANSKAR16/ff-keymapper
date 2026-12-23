package com.freefire.keymapper.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import com.freefire.keymapper.storage.Converters
import com.google.gson.annotations.SerializedName
import java.util.Date

/**
 * A complete keymapping profile for Free Fire
 */
@Entity(tableName = "mapping_profiles")
data class MappingProfile(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @SerializedName("name")
    val name: String,

    @SerializedName("description")
    val description: String = "",

    @SerializedName("game_package")
    val gamePackage: String = "com.dts.freefireth",

    @SerializedName("created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @SerializedName("updated_at")
    val updatedAt: Long = System.currentTimeMillis(),

    @SerializedName("is_default")
    val isDefault: Boolean = false,

    @SerializedName("is_active")
    val isActive: Boolean = false,

    // Global settings
    @SerializedName("global_sensitivity_x")
    val globalSensitivityX: Float = 1.0f,

    @SerializedName("global_sensitivity_y")
    val globalSensitivityY: Float = 1.0f,

    @SerializedName("mouse_acceleration")
    val mouseAcceleration: Float = 0.0f,

    @SerializedName("pointer_capture_enabled")
    val pointerCaptureEnabled: Boolean = true,

    @SerializedName("haptic_feedback_enabled")
    val hapticFeedbackEnabled: Boolean = true,

    @SerializedName("show_touch_feedback")
    val showTouchFeedback: Boolean = true,

    // Screen calibration
    @SerializedName("screen_width")
    val screenWidth: Int = 0,

    @SerializedName("screen_height")
    val screenHeight: Int = 0,

    @SerializedName("dpi")
    val dpi: Int = 0,

    // Import/export metadata
    @SerializedName("version")
    val version: Int = 1,

    @SerializedName("author")
    val author: String = "",

    @SerializedName("tags")
    @TypeConverters(Converters::class)
    val tags: List<String> = emptyList()
) {
    fun copyWithUpdatedTimestamp(): MappingProfile {
        return copy(updatedAt = System.currentTimeMillis())
    }

    fun copyAsNew(name: String): MappingProfile {
        return copy(
            id = 0,
            name = name,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            isDefault = false,
            isActive = false
        )
    }
}

/**
 * Default profiles for quick setup
 */
object DefaultProfiles {
    fun createDefaultProfile(): MappingProfile {
        return MappingProfile(
            name = "Default Layout",
            description = "Standard WASD + Mouse layout for Free Fire",
            isDefault = true,
            isActive = true
        )
    }

    fun createSniperProfile(): MappingProfile {
        return MappingProfile(
            name = "Sniper Layout",
            description = "Optimized for sniping with hold breath and steady aim",
            isDefault = false
        )
    }

    fun createAggressiveProfile(): MappingProfile {
        return MappingProfile(
            name = "Aggressive Layout",
            description = "Close quarters combat optimized layout",
            isDefault = false
        )
    }

    fun createCustomProfile(name: String): MappingProfile {
        return MappingProfile(
            name = name,
            description = "Custom user layout",
            isDefault = false
        )
    }
}