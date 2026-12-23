package com.freefire.keymapper.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import com.freefire.keymapper.model.MappingProfile
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class PreferencesManager(private val context: Context) {
    private val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
    private val gson = Gson()

    companion object {
        // Keys
        const val KEY_ACCESSIBILITY_ENABLED = "accessibility_enabled"
        const val KEY_OVERLAY_ENABLED = "overlay_enabled"
        const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
        const val KEY_GLOBAL_SENSITIVITY_X = "global_sensitivity_x"
        const val KEY_GLOBAL_SENSITIVITY_Y = "global_sensitivity_y"
        const val KEY_MOUSE_ACCELERATION = "mouse_acceleration"
        const val KEY_INVERT_MOUSE_X = "invert_mouse_x"
        const val KEY_INVERT_MOUSE_Y = "invert_mouse_y"
        const val KEY_POINTER_CAPTURE_MODE = "pointer_capture_mode"
        const val KEY_HAPTIC_FEEDBACK = "haptic_feedback"
        const val KEY_SHOW_TOUCH_FEEDBACK = "show_touch_feedback"
        const val KEY_EDITOR_GRID_ENABLED = "editor_grid_enabled"
        const val KEY_EDITOR_GRID_SIZE = "editor_grid_size"
        const val KEY_EDITOR_SNAP_TO_GRID = "editor_snap_to_grid"
        const val KEY_AUTO_START_SERVICE = "auto_start_service"
        const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        const val KEY_GAME_PACKAGE = "game_package"
        const val KEY_FIRST_LAUNCH = "first_launch"
        const val KEY_TUTORIAL_COMPLETED = "tutorial_completed"
        const val KEY_THEME = "theme"
        const val KEY_LANGUAGE = "language"
        const val KEY_BACKUP_AUTO = "backup_auto"
        const val KEY_BACKUP_FREQUENCY = "backup_frequency"
    }

    // Accessibility Service
    var isAccessibilityEnabled: Boolean
        get() = prefs.getBoolean(KEY_ACCESSIBILITY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_ACCESSIBILITY_ENABLED, value).apply()

    // Overlay Service
    var isOverlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_OVERLAY_ENABLED, value).apply()

    // Active Profile
    var activeProfileId: Long?
        get() {
            val id = prefs.getLong(KEY_ACTIVE_PROFILE_ID, -1)
            return if (id == -1L) null else id
        }
        set(value) = prefs.edit().putLong(KEY_ACTIVE_PROFILE_ID, value ?: -1L).apply()

    // Mouse Sensitivity
    var globalSensitivityX: Float
        get() = prefs.getFloat(KEY_GLOBAL_SENSITIVITY_X, 1.0f)
        set(value) = prefs.edit().putFloat(KEY_GLOBAL_SENSITIVITY_X, value).apply()

    var globalSensitivityY: Float
        get() = prefs.getFloat(KEY_GLOBAL_SENSITIVITY_Y, 1.0f)
        set(value) = prefs.edit().putFloat(KEY_GLOBAL_SENSITIVITY_Y, value).apply()

    var mouseAcceleration: Float
        get() = prefs.getFloat(KEY_MOUSE_ACCELERATION, 0.0f)
        set(value) = prefs.edit().putFloat(KEY_MOUSE_ACCELERATION, value).apply()

    var invertMouseX: Boolean
        get() = prefs.getBoolean(KEY_INVERT_MOUSE_X, false)
        set(value) = prefs.edit().putBoolean(KEY_INVERT_MOUSE_X, value).apply()

    var invertMouseY: Boolean
        get() = prefs.getBoolean(KEY_INVERT_MOUSE_Y, false)
        set(value) = prefs.edit().putBoolean(KEY_INVERT_MOUSE_Y, value).apply()

    // Pointer Capture
    var pointerCaptureMode: Int
        get() = prefs.getInt(KEY_POINTER_CAPTURE_MODE, 1) // 0=always, 1=hold right click, 2=hold key, 3=toggle
        set(value) = prefs.edit().putInt(KEY_POINTER_CAPTURE_MODE, value).apply()

    // Feedback
    var hapticFeedbackEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTIC_FEEDBACK, value).apply()

    var showTouchFeedback: Boolean
        get() = prefs.getBoolean(KEY_SHOW_TOUCH_FEEDBACK, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_TOUCH_FEEDBACK, value).apply()

    // Editor Settings
    var editorGridEnabled: Boolean
        get() = prefs.getBoolean(KEY_EDITOR_GRID_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_EDITOR_GRID_ENABLED, value).apply()

    var editorGridSize: Int
        get() = prefs.getInt(KEY_EDITOR_GRID_SIZE, 50)
        set(value) = prefs.edit().putInt(KEY_EDITOR_GRID_SIZE, value).apply()

    var editorSnapToGrid: Boolean
        get() = prefs.getBoolean(KEY_EDITOR_SNAP_TO_GRID, true)
        set(value) = prefs.edit().putBoolean(KEY_EDITOR_SNAP_TO_GRID, value).apply()

    // General Settings
    var autoStartService: Boolean
        get() = prefs.getBoolean(KEY_AUTO_START_SERVICE, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_START_SERVICE, value).apply()

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, value).apply()

    var gamePackage: String
        get() = prefs.getString(KEY_GAME_PACKAGE, "com.dts.freefireth")!!
        set(value) = prefs.edit().putString(KEY_GAME_PACKAGE, value).apply()

    var isFirstLaunch: Boolean
        get() = prefs.getBoolean(KEY_FIRST_LAUNCH, true)
        set(value) = prefs.edit().putBoolean(KEY_FIRST_LAUNCH, value).apply()

    var tutorialCompleted: Boolean
        get() = prefs.getBoolean(KEY_TUTORIAL_COMPLETED, false)
        set(value) = prefs.edit().putBoolean(KEY_TUTORIAL_COMPLETED, value).apply()

    // Theme
    var theme: Int
        get() = prefs.getInt(KEY_THEME, 0) // 0=system, 1=light, 2=dark
        set(value) = prefs.edit().putInt(KEY_THEME, value).apply()

    // Language
    var language: String
        get() = prefs.getString(KEY_LANGUAGE, "system")!!
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value).apply()

    // Backup
    var autoBackup: Boolean
        get() = prefs.getBoolean(KEY_BACKUP_AUTO, false)
        set(value) = prefs.edit().putBoolean(KEY_BACKUP_AUTO, value).apply()

    var backupFrequency: Int
        get() = prefs.getInt(KEY_BACKUP_FREQUENCY, 7) // days
        set(value) = prefs.edit().putInt(KEY_BACKUP_FREQUENCY, value).apply()

    // Custom object storage
    fun <T> putObject(key: String, object: T) {
        val json = gson.toJson(object)
        prefs.edit().putString(key, json).apply()
    }

    fun <T> getObject(key: String, type: Class<T>): T? {
        val json = prefs.getString(key, null)
        return json?.let { gson.fromJson(it, type) }
    }

    fun <T> getObject(key: String, typeToken: TypeToken<T>): T? {
        val json = prefs.getString(key, null)
        return json?.let { gson.fromJson(it, typeToken.type) }
    }

    fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}