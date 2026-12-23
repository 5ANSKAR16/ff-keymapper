package com.freefire.keymapper.engine

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import com.freefire.keymapper.model.ControlType
import com.freefire.keymapper.model.InputSource
import com.freefire.keymapper.model.MappingProfile
import com.freefire.keymapper.model.TouchAction
import com.freefire.keymapper.model.VirtualControl
import com.freefire.keymapper.service.KeymappingAccessibilityService
import com.freefire.keymapper.storage.PreferencesManager
import com.freefire.keymapper.storage.ProfileRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Core engine that maps physical input (keyboard, mouse) to touchscreen actions.
 * Coordinates between input listeners, accessibility service, and profile data.
 */
class MappingEngine private constructor(private val context: Context) {

    companion object {
        const val TAG = "MappingEngine"
        @Volatile private var INSTANCE: MappingEngine? = null

        fun getInstance(context: Context): MappingEngine {
            return INSTANCE ?: synchronized(this) {
                val instance = MappingEngine(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }

        fun destroyInstance() {
            INSTANCE?.shutdown()
            INSTANCE = null
        }
    }

    // Dependencies
    private val repository = ProfileRepository(context)
    private val preferences = PreferencesManager(context)
    private val handler = Handler(Looper.getMainLooper())
    private val coroutineScope = CoroutineScope(Dispatchers.IO)

    // State
    private var accessibilityService: KeymappingAccessibilityService? = null
    private var activeProfile: MappingProfile? = null
    private var activeControls: List<VirtualControl> = emptyList()
    private var keyStates = mutableMapOf<Int, Boolean>()
    private var mouseButtonStates = mutableMapOf<Int, Boolean>()
    private var isMouseLookActive = false
    private var lastMouseX = 0f
    private var lastMouseY = 0f

    // Mouse Look Engine
    private lateinit var mouseLookEngine: MouseLookEngine

    // Observables
    private val _activeProfileFlow = MutableStateFlow<MappingProfile?>(null)
    val activeProfileFlow = _activeProfileFlow.asStateFlow()

    private val _mouseLookActiveFlow = MutableStateFlow<Boolean>(false)
    val mouseLookActiveFlow = _mouseLookActiveFlow.asStateFlow()

    private val _connectedGameFlow = MutableStateFlow<String?>(null)
    val connectedGameFlow = _connectedGameFlow.asStateFlow()

    init {
        mouseLookEngine = MouseLookEngine(this)
        loadActiveProfile()
    }

    /**
     * Called when accessibility service connects
     */
    fun onServiceConnected(service: KeymappingAccessibilityService) {
        accessibilityService = service
        Log.d(TAG, "Accessibility service connected to mapping engine")
        reloadActiveProfile()
    }

    fun onServiceInterrupted() {
        accessibilityService = null
        Log.w(TAG, "Accessibility service interrupted")
    }

    fun onServiceDestroyed() {
        accessibilityService = null
        Log.d(TAG, "Accessibility service destroyed")
    }

    fun onWindowChanged(packageName: String) {
        _connectedGameFlow.value = packageName
        // Auto-switch profile if game matches
        if (activeProfile?.gamePackage == packageName) {
            Log.d(TAG, "Game window detected: $packageName")
        }
    }

    fun onConfigurationChanged(config: android.content.res.Configuration) {
        // Handle screen rotation, density changes
        reloadActiveProfile()
    }

    /**
     * Load the active profile from preferences
     */
    private fun loadActiveProfile() {
        coroutineScope.launch {
            val profileId = preferences.activeProfileId
            if (profileId != null) {
                val profile = repository.getProfileSync(profileId)
                if (profile != null) {
                    setActiveProfileInternal(profile)
                } else {
                    // Fallback to default
                    val defaultProfile = repository.getDefaultProfileSync()
                    defaultProfile?.let { setActiveProfileInternal(it) }
                }
            } else {
                // No active profile, try default
                val defaultProfile = repository.getDefaultProfileSync()
                defaultProfile?.let { setActiveProfileInternal(it) }
            }
        }
    }

    /**
     * Reload active profile with latest controls
     */
    fun reloadActiveProfile() {
        activeProfile?.let { profile ->
            coroutineScope.launch {
                val controls = repository.getControlsForProfileSync(profile.id!!)
                activeControls = controls.filter { it.enabled }
                mouseLookEngine.updateControls(activeControls)
                Log.d(TAG, "Reloaded profile: ${profile.name} with ${activeControls.size} controls")
            }
        }
    }

    /**
     * Set active profile by ID
     */
    fun setActiveProfile(profileId: Long) {
        coroutineScope.launch {
            val profile = repository.getProfileSync(profileId)
            profile?.let { setActiveProfileInternal(it) }
        }
    }

    private fun setActiveProfileInternal(profile: MappingProfile) {
        activeProfile = profile
        preferences.activeProfileId = profile.id
        _activeProfileFlow.value = profile

        coroutineScope.launch {
            val controls = repository.getControlsForProfileSync(profile.id!!)
            activeControls = controls.filter { it.enabled }
            mouseLookEngine.updateControls(activeControls)

            // Apply global settings from profile
            preferences.globalSensitivityX = profile.globalSensitivityX
            preferences.globalSensitivityY = profile.globalSensitivityY
            preferences.mouseAcceleration = profile.mouseAcceleration
            preferences.invertMouseX = false // Would be in profile
            preferences.invertMouseY = false

            Log.d(TAG, "Active profile set: ${profile.name}")
        }
    }

    /**
     * Handle keyboard key down event
     */
    fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event?.isCtrlPressed == true || event?.isAltPressed == true || event?.isMetaPressed == true) {
            return false // Don't intercept modifier combinations
        }

        keyStates[keyCode] = true

        // Check for multi-key mappings first
        if (handleMultiKeyMapping(keyCode)) {
            return true
        }

        // Find controls mapped to this key
        val controls = activeControls.filter { control ->
            control.inputSource is InputSource.KeyboardKey &&
                (control.inputSource as InputSource.KeyboardKey).keyCode == keyCode
        }

        var handled = false
        for (control in controls) {
            if (executeControl(control)) {
                handled = true
            }
        }

        // Handle mouse look toggle keys
        if (handleMouseLookToggle(keyCode)) {
            handled = true
        }

        return handled
    }

    /**
     * Handle keyboard key up event
     */
    fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        keyStates[keyCode] = false

        // Find hold-type controls mapped to this key
        val controls = activeControls.filter { control ->
            control.inputSource is InputSource.KeyboardKey &&
                (control.inputSource as InputSource.KeyboardKey).keyCode == keyCode &&
                control.controlType == ControlType.HOLD_BUTTON
        }

        var handled = false
        for (control in controls) {
            if (releaseControl(control)) {
                handled = true
            }
        }

        return handled
    }

    /**
     * Handle mouse button down
     */
    fun onMouseButtonDown(button: Int, x: Float, y: Float): Boolean {
        mouseButtonStates[button] = true
        lastMouseX = x
        lastMouseY = y

        // Handle mouse look capture
        if (button == MotionEvent.BUTTON_SECONDARY && shouldCaptureMouseLook()) {
            activateMouseLook()
            return true
        }

        // Find controls mapped to this mouse button
        val controls = activeControls.filter { control ->
            control.inputSource is InputSource.MouseButton &&
                (control.inputSource as InputSource.MouseButton).button == button
        }

        var handled = false
        for (control in controls) {
            if (executeControl(control)) {
                handled = true
            }
        }

        return handled
    }

    /**
     * Handle mouse button up
     */
    fun onMouseButtonUp(button: Int, x: Float, y: Float): Boolean {
        mouseButtonStates[button] = false

        // Release mouse look if captured by right click
        if (button == MotionEvent.BUTTON_SECONDARY && isMouseLookActive &&
            preferences.pointerCaptureMode == 1) { // HOLD_RIGHT_CLICK
            deactivateMouseLook()
            return true
        }

        // Find hold-type controls mapped to this mouse button
        val controls = activeControls.filter { control ->
            control.inputSource is InputSource.MouseButton &&
                (control.inputSource as InputSource.MouseButton).button == button &&
                control.controlType == ControlType.HOLD_BUTTON
        }

        var handled = false
        for (control in controls) {
            if (releaseControl(control)) {
                handled = true
            }
        }

        return handled
    }

    /**
     * Handle mouse movement
     */
    fun onMouseMove(x: Float, y: Float): Boolean {
        val deltaX = x - lastMouseX
        val deltaY = y - lastMouseY
        lastMouseX = x
        lastMouseY = y

        // Handle mouse look
        if (isMouseLookActive) {
            mouseLookEngine.processMouseMovement(deltaX, deltaY)
            return true
        }

        // Check for mouse movement mappings
        val controls = activeControls.filter { control ->
            control.controlType == ControlType.MOUSE_LOOK_REGION
        }

        var handled = false
        for (control in controls) {
            if (control.mouseLookConfig?.regionBounds?.let { bounds ->
                x >= bounds.left && x <= bounds.right && y >= bounds.top && y <= bounds.bottom
            } == true) {
                mouseLookEngine.processMouseMovement(deltaX, deltaY)
                handled = true
            }
        }

        return handled
    }

    /**
     * Handle mouse wheel scroll
     */
    fun onMouseWheel(delta: Float): Boolean {
        val direction = if (delta > 0) 1 else -1

        val controls = activeControls.filter { control ->
            control.inputSource is InputSource.MouseWheel &&
                (control.inputSource as InputSource.MouseWheel).direction == direction
        }

        var handled = false
        for (control in controls) {
            if (executeControl(control)) {
                handled = true
            }
        }

        return handled
    }

    /**
     * Execute a control's touch action
     */
    private fun executeControl(control: VirtualControl): Boolean {
        val service = accessibilityService ?: return false
        val action = control.touchAction ?: return false

        // Haptic feedback
        if (preferences.hapticFeedbackEnabled) {
            performHapticFeedback(control.controlType)
        }

        return service.injectTouchAction(action)
    }

    /**
     * Release a hold-type control
     */
    private fun releaseControl(control: VirtualControl): Boolean {
        val service = accessibilityService ?: return false
        val action = control.touchAction

        // For hold buttons, we inject an up action at the same position
        action?.let { touchAction ->
            when (touchAction) {
                is TouchAction.HoldTouch -> {
                    val upAction = TouchAction.SingleTap(touchAction.x, touchAction.y)
                    return service.injectTouchAction(upAction)
                }
                is TouchAction.SingleTap -> {
                    // Single tap doesn't need release
                    return true
                }
                else -> {
                    // For other types, inject up at current position
                    val upAction = TouchAction.SingleTap(
                        control.getScreenX(1080).toFloat(), // Would use actual screen size
                        control.getScreenY(1920).toFloat()
                    )
                    return service.injectTouchAction(upAction)
                }
            }
        }
        return false
    }

    /**
     * Handle multi-key mappings
     */
    private fun handleMultiKeyMapping(pressedKey: Int): Boolean {
        val multiKeyControls = activeControls.filter { control ->
            control.controlType == ControlType.MULTI_KEY_MAPPING &&
                control.multiKeyConfig != null
        }

        for (control in multiKeyControls) {
            val config = control.multiKeyConfig!!
            val keys = config.keys.map { it.keyCode }

            val triggered = when (config.triggerMode) {
                MultiKeyConfig.TriggerMode.ALL_PRESSED -> keys.all { keyStates[it] == true }
                MultiKeyConfig.TriggerMode.ANY_PRESSED -> keys.any { keyStates[it] == true }
                MultiKeyConfig.TriggerMode.SEQUENCE -> checkSequence(keys)
                MultiKeyConfig.TriggerMode.CHORD -> keys.all { keyStates[it] == true } && keys.contains(pressedKey)
            }

            if (triggered) {
                executeMultiKeyAction(control, config)
                return true
            }
        }
        return false
    }

    private fun checkSequence(keys: List<Int>): Boolean {
        // Simplified sequence check - would need more sophisticated tracking
        return keys.all { keyStates[it] == true }
    }

    private fun executeMultiKeyAction(control: VirtualControl, config: MultiKeyConfig) {
        val service = accessibilityService ?: return
        for (action in config.actionSequence) {
            service.injectTouchAction(action)
        }
    }

    /**
     * Handle mouse look toggle
     */
    private fun handleMouseLookToggle(keyCode: Int): Boolean {
        // Check for dedicated mouse look toggle key
        val toggleControls = activeControls.filter { control ->
            control.controlType == ControlType.MOUSE_LOOK_REGION &&
                control.mouseLookConfig?.captureMode == MouseLookConfig.CaptureMode.TOGGLE &&
                control.inputSource is InputSource.KeyboardKey &&
                (control.inputSource as InputSource.KeyboardKey).keyCode == keyCode
        }

        if (toggleControls.isNotEmpty()) {
            if (isMouseLookActive) {
                deactivateMouseLook()
            } else {
                activateMouseLook()
            }
            return true
        }
        return false
    }

    private fun shouldCaptureMouseLook(): Boolean {
        return when (preferences.pointerCaptureMode) {
            0 -> true // ALWAYS
            1 -> true // HOLD_RIGHT_CLICK (handled in onMouseButtonDown)
            2 -> false // HOLD_KEY (would check key state)
            3 -> isMouseLookActive // TOGGLE
            else -> false
        }
    }

    private fun activateMouseLook() {
        if (!isMouseLookActive) {
            isMouseLookActive = true
            _mouseLookActiveFlow.value = true
            mouseLookEngine.activate()
            Log.d(TAG, "Mouse look activated")
        }
    }

    private fun deactivateMouseLook() {
        if (isMouseLookActive) {
            isMouseLookActive = false
            _mouseLookActiveFlow.value = false
            mouseLookEngine.deactivate()
            Log.d(TAG, "Mouse look deactivated")
        }
    }

    fun isMouseLookActive(): Boolean = isMouseLookActive

    fun getActiveProfile(): MappingProfile? = activeProfile

    fun getActiveControls(): List<VirtualControl> = activeControls

    fun getAccessibilityService(): KeymappingAccessibilityService? = accessibilityService

    private fun performHapticFeedback(controlType: ControlType) {
        // Would use Vibrator service
    }

    fun shutdown() {
        coroutineScope.cancel()
        handler.removeCallbacksAndMessages(null)
        deactivateMouseLook()
        accessibilityService = null
        activeProfile = null
        activeControls.clear()
    }
}