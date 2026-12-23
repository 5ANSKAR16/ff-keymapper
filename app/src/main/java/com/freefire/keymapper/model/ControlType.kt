package com.freefire.keymapper.model

/**
 * Types of virtual controls that can be placed on screen
 */
enum class ControlType {
    SINGLE_TAP_BUTTON("Single Tap Button", "Tap once when key pressed"),
    HOLD_BUTTON("Hold Button", "Hold touch while key pressed"),
    VIRTUAL_JOYSTICK("Virtual Joystick", "Directional movement control"),
    MOUSE_LOOK_REGION("Mouse Look Region", "Mouse movement controls camera"),
    LEFT_CLICK_MAPPING("Left Click Mapping", "Left mouse button action"),
    RIGHT_CLICK_MAPPING("Right Click Mapping", "Right mouse button action"),
    SCROLL_WHEEL_MAPPING("Scroll Wheel Mapping", "Scroll wheel action"),
    MULTI_KEY_MAPPING("Multi-Key Mapping", "Multiple keys single action"),
    CUSTOM_TOUCH_ACTION("Custom Touch Action", "Custom touchscreen gesture");

    val displayName: String
    val description: String

    constructor(displayName: String, description: String) {
        this.displayName = displayName
        this.description = description
    }
}