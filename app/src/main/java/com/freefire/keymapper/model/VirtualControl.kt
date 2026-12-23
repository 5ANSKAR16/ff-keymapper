package com.freefire.keymapper.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import com.freefire.keymapper.storage.Converters
import com.google.gson.annotations.SerializedName

/**
 * Base class for all virtual controls on screen
 */
@Entity(tableName = "virtual_controls")
data class VirtualControl(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @SerializedName("profile_id")
    val profileId: Long,

    @SerializedName("control_type")
    val controlType: ControlType,

    // Position (relative to screen dimensions 0.0-1.0)
    @SerializedName("x")
    val x: Float,

    @SerializedName("y")
    val y: Float,

    // Size (relative to screen dimensions 0.0-1.0)
    @SerializedName("width")
    val width: Float,

    @SerializedName("height")
    val height: Float,

    // Input mapping
    @SerializedName("input_source")
    @TypeConverters(Converters::class)
    val inputSource: InputSource?,

    @SerializedName("touch_action")
    @TypeConverters(Converters::class)
    val touchAction: TouchAction?,

    // Visual properties
    @SerializedName("icon_resource")
    val iconResource: String? = null,

    @SerializedName("background_color")
    val backgroundColor: Int = 0x80FFFFFF.toInt(),

    @SerializedName("border_color")
    val borderColor: Int = 0xFFFFFFFF.toInt(),

    @SerializedName("label")
    val label: String = "",

    // Behavior settings
    @SerializedName("enabled")
    val enabled: Boolean = true,

    @SerializedName("opacity")
    val opacity: Float = 0.7f,

    @SerializedName("scale")
    val scale: Float = 1.0f,

    // Joystick specific
    @SerializedName("joystick_config")
    @TypeConverters(Converters::class)
    val joystickConfig: JoystickConfig? = null,

    // Mouse look specific
    @SerializedName("mouse_look_config")
    @TypeConverters(Converters::class)
    val mouseLookConfig: MouseLookConfig? = null,

    // Multi-key specific
    @SerializedName("multi_key_config")
    @TypeConverters(Converters::class)
    val multiKeyConfig: MultiKeyConfig? = null,

    // Display order
    @SerializedName("z_index")
    val zIndex: Int = 0
) {
    // Computed properties for screen coordinates
    fun getScreenX(screenWidth: Int): Int = (x * screenWidth).toInt()
    fun getScreenY(screenHeight: Int): Int = (y * screenHeight).toInt()
    fun getScreenWidth(screenWidth: Int): Int = (width * screenWidth).toInt()
    fun getScreenHeight(screenHeight: Int): Int = (height * screenHeight).toInt()

    fun containsPoint(px: Float, py: Float, screenWidth: Int, screenHeight: Int): Boolean {
        val left = getScreenX(screenWidth)
        val top = getScreenY(screenHeight)
        val right = left + getScreenWidth(screenWidth)
        val bottom = top + getScreenHeight(screenHeight)
        return px in left..right && py in top..bottom
    }
}

/**
 * Joystick configuration
 */
data class JoystickConfig(
    @SerializedName("dead_zone")
    val deadZone: Float = 0.15f,

    @SerializedName("max_radius")
    val maxRadius: Float = 0.12f,

    @SerializedName("return_to_center")
    val returnToCenter: Boolean = true,

    @SerializedName("sensitivity")
    val sensitivity: Float = 1.0f,

    @SerializedName("mode")
    val mode: JoystickMode = JoystickMode.DYNAMIC,

    @SerializedName("output_type")
    val outputType: JoystickOutputType = JoystickOutputType.TOUCH_SWIPE
) {
    enum class JoystickMode {
        FIXED,      // Fixed position
        DYNAMIC,    // Appears where first touch occurs
        FOLLOW      // Follows finger
    }

    enum class JoystickOutputType {
        TOUCH_SWIPE,    // Simulate swipe gestures
        KEY_REPEAT,     // Repeat key presses
        MOUSE_MOVE      // Move mouse cursor (if supported)
    }
}

/**
 * Mouse look region configuration
 */
data class MouseLookConfig(
    @SerializedName("sensitivity_x")
    val sensitivityX: Float = 1.0f,

    @SerializedName("sensitivity_y")
    val sensitivityY: Float = 1.0f,

    @SerializedName("acceleration")
    val acceleration: Float = 0.0f,

    @SerializedName("invert_x")
    val invertX: Boolean = false,

    @SerializedName("invert_y")
    val invertY: Boolean = false,

    @SerializedName("capture_mode")
    val captureMode: CaptureMode = CaptureMode.HOLD_RIGHT_CLICK,

    @SerializedName("region_bounds")
    val regionBounds: RegionBounds? = null,

    @SerializedName("smoothing")
    val smoothing: Float = 0.1f
) {
    enum class CaptureMode {
        ALWAYS,              // Always capture mouse
        HOLD_RIGHT_CLICK,    // Capture while right mouse held
        HOLD_KEY,            // Capture while specific key held
        TOGGLE               // Toggle with key press
    }

    data class RegionBounds(
        @SerializedName("left")
        val left: Float = 0f,
        @SerializedName("top")
        val top: Float = 0f,
        @SerializedName("right")
        val right: Float = 1f,
        @SerializedName("bottom")
        val bottom: Float = 1f
    )
}

/**
 * Multi-key mapping configuration
 */
data class MultiKeyConfig(
    @SerializedName("keys")
    @TypeConverters(Converters::class)
    val keys: List<InputSource.KeyboardKey>,

    @SerializedName("action_sequence")
    @TypeConverters(Converters::class)
    val actionSequence: List<TouchAction>,

    @SerializedName("trigger_mode")
    val triggerMode: TriggerMode = TriggerMode.ALL_PRESSED,

    @SerializedName("cooldown_ms")
    val cooldownMs: Long = 100
) {
    enum class TriggerMode {
        ALL_PRESSED,      // All keys must be pressed
        ANY_PRESSED,      // Any key triggers
        SEQUENCE,         // Keys pressed in sequence
        CHORD             // Keys pressed simultaneously (chord)
    }
}