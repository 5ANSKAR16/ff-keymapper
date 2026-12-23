package com.freefire.keymapper.model

/**
 * Source of physical input (keyboard key, mouse button, etc.)
 */
sealed interface InputSource {
    data class KeyboardKey(val keyCode: Int, val keyName: String) : InputSource
    data class MouseButton(val button: Int, val buttonName: String) : InputSource
    data class MouseWheel(val direction: Int) : InputSource  // 1 = up, -1 = down
    data class MouseMovement(val axis: MouseAxis) : InputSource

    enum class MouseAxis {
        X, Y
    }

    companion object {
        fun fromKeyCode(keyCode: Int): InputSource {
            val keyName = android.view.KeyEvent.keyCodeToString(keyCode)
            return KeyboardKey(keyCode, keyName)
        }

        fun fromMouseButton(button: Int): InputSource {
            val buttonName = when (button) {
                0 -> "Left Click"
                1 -> "Right Click"
                2 -> "Middle Click"
                3 -> "Back"
                4 -> "Forward"
                else -> "Button $button"
            }
            return MouseButton(button, buttonName)
        }
    }
}

/**
 * Action to perform on touchscreen
 */
sealed interface TouchAction {
    data class SingleTap(val x: Float, val y: Float) : TouchAction
    data class HoldTouch(val x: Float, val y: Float, val durationMs: Long) : TouchAction
    data class Swipe(
        val startX: Float, val startY: Float,
        val endX: Float, val endY: Float,
        val durationMs: Long
    ) : TouchAction
    data class MultiTouch(val pointers: List<Pointer>) : TouchAction
    data class CustomGesture(val points: List<GesturePoint>) : TouchAction

    data class Pointer(val id: Int, val x: Float, val y: Float, val action: Int)
    data class GesturePoint(val x: Float, val y: Float, val timeOffsetMs: Long)

    // Action constants matching MotionEvent
    companion object {
        const val ACTION_DOWN = 0
        const val ACTION_UP = 1
        const val ACTION_MOVE = 2
        const val ACTION_CANCEL = 3
        const val ACTION_POINTER_DOWN = 5
        const val ACTION_POINTER_UP = 6
    }
}