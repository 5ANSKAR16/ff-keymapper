package com.freefire.keymapper.engine

import android.accessibilityservice.AccessibilityService
import android.util.Log
import com.freefire.keymapper.model.ControlType
import com.freefire.keymapper.model.MouseLookConfig
import com.freefire.keymapper.model.VirtualControl
import com.freefire.keymapper.storage.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Engine for converting physical mouse movement into camera control touch gestures.
 * Uses swipe gestures to simulate mouse look in games.
 */
class MouseLookEngine(private val mappingEngine: MappingEngine) {

    companion object {
        const val TAG = "MouseLookEngine"
        // Minimum movement threshold to avoid jitter
        const val MIN_MOVEMENT_THRESHOLD = 0.5f
        // Maximum swipe distance per frame
        const val MAX_SWIPE_DISTANCE = 500f
        // Default swipe duration for smooth movement
        const val DEFAULT_SWIPE_DURATION = 16L // ~60fps
    }

    private val preferences = PreferencesManager(mappingEngine.context)
    private val coroutineScope = CoroutineScope(Dispatchers.IO)
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())

    // State
    private var isActive = false
    private var currentControl: VirtualControl? = null
    private var accumulatedDeltaX = 0f
    private var accumulatedDeltaY = 0f
    private var lastSwipeTime = 0L
    private var swipeCoroutine: kotlinx.coroutines.Job? = null

    // Configuration (updated from active profile/control)
    private var sensitivityX = 1.0f
    private var sensitivityY = 1.0f
    private var acceleration = 0.0f
    private var invertX = false
    private var invertY = false
    private var smoothing = 0.1f
    private var regionBounds: MouseLookConfig.RegionBounds? = null

    // Screen dimensions (updated on configuration change)
    private var screenWidth = 1080
    private var screenHeight = 1920

    /**
     * Update controls - find mouse look region control
     */
    fun updateControls(controls: List<VirtualControl>) {
        currentControl = controls.firstOrNull { it.controlType == ControlType.MOUSE_LOOK_REGION }
        currentControl?.let { control ->
            control.mouseLookConfig?.let { config ->
                updateConfig(config)
            }
            // Update region bounds in screen coordinates
            if (config?.regionBounds != null) {
                regionBounds = config.regionBounds
            }
        }
    }

    private fun updateConfig(config: MouseLookConfig) {
        sensitivityX = config.sensitivityX * preferences.globalSensitivityX
        sensitivityY = config.sensitivityY * preferences.globalSensitivityY
        acceleration = config.acceleration + preferences.mouseAcceleration
        invertX = config.invertX
        invertY = config.invertY
        smoothing = config.smoothing
        regionBounds = config.regionBounds
    }

    /**
     * Activate mouse look
     */
    fun activate() {
        isActive = true
        accumulatedDeltaX = 0f
        accumulatedDeltaY = 0f
        startSwipeLoop()
        Log.d(TAG, "Mouse look engine activated")
    }

    /**
     * Deactivate mouse look
     */
    fun deactivate() {
        isActive = false
        swipeCoroutine?.cancel()
        swipeCoroutine = null
        // Inject final swipe if there's accumulated movement
        if (accumulatedDeltaX != 0f || accumulatedDeltaY != 0f) {
            injectSwipe(accumulatedDeltaX, accumulatedDeltaY)
        }
        accumulatedDeltaX = 0f
        accumulatedDeltaY = 0f
        Log.d(TAG, "Mouse look engine deactivated")
    }

    /**
     * Process mouse movement delta
     */
    fun processMouseMovement(deltaX: Float, deltaY: Float) {
        if (!isActive) return

        // Apply inversion
        val processedDeltaX = if (invertX) -deltaX else deltaX
        val processedDeltaY = if (invertY) -deltaY else deltaY

        // Apply sensitivity
        val scaledDeltaX = processedDeltaX * sensitivityX
        val scaledDeltaY = processedDeltaY * sensitivityY

        // Apply acceleration
        val acceleratedDeltaX = applyAcceleration(scaledDeltaX)
        val acceleratedDeltaY = applyAcceleration(scaledDeltaY)

        // Accumulate for smooth swipes
        accumulatedDeltaX += acceleratedDeltaX
        accumulatedDeltaY += acceleratedDeltaY

        // Clamp to maximum
        val magnitude = kotlin.math.hypot(accumulatedDeltaX, accumulatedDeltaY)
        if (magnitude > MAX_SWIPE_DISTANCE) {
            val factor = MAX_SWIPE_DISTANCE / magnitude
            accumulatedDeltaX *= factor
            accumulatedDeltaY *= factor
        }
    }

    private fun applyAcceleration(delta: Float): Float {
        if (acceleration <= 0) return delta
        val absDelta = kotlin.math.abs(delta)
        val sign = if (delta >= 0) 1f else -1f
        return sign * (absDelta + acceleration * absDelta * absDelta)
    }

    /**
     * Start the continuous swipe injection loop
     */
    private fun startSwipeLoop() {
        swipeCoroutine = coroutineScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val timeSinceLastSwipe = now - lastSwipeTime

                // Inject swipe at regular intervals (60fps = ~16ms)
                if (timeSinceLastSwipe >= DEFAULT_SWIPE_DURATION) {
                    val deltaX = accumulatedDeltaX
                    val deltaY = accumulatedDeltaY

                    if (kotlin.math.abs(deltaX) > MIN_MOVEMENT_THRESHOLD ||
                        kotlin.math.abs(deltaY) > MIN_MOVEMENT_THRESHOLD) {

                        // Apply smoothing
                        val smoothedDeltaX = deltaX * (1f - smoothing)
                        val smoothedDeltaY = deltaY * (1f - smoothing)

                        injectSwipe(smoothedDeltaX, smoothedDeltaY)

                        // Reduce accumulated values after swipe
                        accumulatedDeltaX -= smoothedDeltaX
                        accumulatedDeltaY -= smoothedDeltaY

                        lastSwipeTime = now
                    }
                }

                delay(DEFAULT_SWIPE_DURATION)
            }
        }
    }

    /**
     * Inject a swipe gesture for camera movement
     */
    private fun injectSwipe(deltaX: Float, deltaY: Float) {
        val service = mappingEngine.getAccessibilityService() ?: return
        val control = currentControl ?: return

        // Calculate swipe start and end points
        val centerX = control.getScreenX(screenWidth).toFloat()
        val centerY = control.getScreenY(screenHeight).toFloat()

        // For mouse look, we swipe from center outward
        // The direction and distance represent camera movement
        val endX = centerX + deltaX
        val endY = centerY + deltaY

        // Clamp to screen bounds
        val clampedEndX = kotlin.math.max(0f, kotlin.math.min(screenWidth.toFloat(), endX))
        val clampedEndY = kotlin.math.max(0f, kotlin.math.min(screenHeight.toFloat(), endY))

        // Calculate actual swipe distance after clamping
        val actualDeltaX = clampedEndX - centerX
        val actualDeltaY = clampedEndY - centerY

        // Only inject if there's meaningful movement
        if (kotlin.math.abs(actualDeltaX) > MIN_MOVEMENT_THRESHOLD ||
            kotlin.math.abs(actualDeltaY) > MIN_MOVEMENT_THRESHOLD) {

            val duration = (DEFAULT_SWIPE_DURATION * 2).toLong() // Slightly longer for smoothness

            handler.post {
                service.injectSwipe(centerX, centerY, clampedEndX, clampedEndY, duration)
            }
        }
    }

    /**
     * Update screen dimensions (call on rotation/config change)
     */
    fun updateScreenDimensions(width: Int, height: Int) {
        screenWidth = width
        screenHeight = height
    }

    /**
     * Update sensitivity at runtime
     */
    fun setSensitivity(x: Float, y: Float) {
        sensitivityX = x * preferences.globalSensitivityX
        sensitivityY = y * preferences.globalSensitivityY
    }

    /**
     * Set inversion
     */
    fun setInversion(invertX: Boolean, invertY: Boolean) {
        this.invertX = invertX
        this.invertY = invertY
    }

    /**
     * Set acceleration
     */
    fun setAcceleration(acceleration: Float) {
        this.acceleration = acceleration + preferences.mouseAcceleration
    }

    /**
     * Set smoothing factor
     */
    fun setSmoothing(smoothing: Float) {
        this.smoothing = kotlin.math.max(0f, kotlin.math.min(1f, smoothing))
    }

    fun isActive(): Boolean = isActive

    fun getCurrentControl(): VirtualControl? = currentControl
}