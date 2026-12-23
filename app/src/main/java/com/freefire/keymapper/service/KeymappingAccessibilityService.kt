package com.freefire.keymapper.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.annotation.RequiresApi
import com.freefire.keymapper.engine.MappingEngine
import com.freefire.keymapper.model.TouchAction
import com.freefire.keymapper.model.VirtualControl
import com.freefire.keymapper.storage.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Accessibility Service for injecting touch events into games.
 * This is the core service that performs actual touch injection.
 */
class KeymappingAccessibilityService : AccessibilityService() {

    companion object {
        const val TAG = "KeymappingA11yService"
        const val ACTION_INJECT_TOUCH = "com.freefire.keymapper.INJECT_TOUCH"
        const val ACTION_INJECT_SWIPE = "com.freefire.keymapper.INJECT_SWIPE"
        const val ACTION_INJECT_MULTI_TOUCH = "com.freefire.keymapper.INJECT_MULTI_TOUCH"
        const val ACTION_SET_ACTIVE_PROFILE = "com.freefire.keymapper.SET_ACTIVE_PROFILE"
        const val ACTION_TOGGLE_SERVICE = "com.freefire.keymapper.TOGGLE_SERVICE"
        const val EXTRA_TOUCH_ACTION = "touch_action"
        const val EXTRA_PROFILE_ID = "profile_id"
        const val EXTRA_ENABLED = "enabled"
    }

    private lateinit var mappingEngine: MappingEngine
    private lateinit var preferencesManager: PreferencesManager
    private val handler = Handler(Looper.getMainLooper())
    private var isServiceActive = false
    private val coroutineScope = CoroutineScope(Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        mappingEngine = MappingEngine.getInstance(this)
        preferencesManager = PreferencesManager(this)
        Log.d(TAG, "Accessibility service created")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "Accessibility service connected")

        // Configure service info
        val info = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_CLICKED or
                AccessibilityEvent.TYPE_VIEW_FOCUSED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
            flags = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
                AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE or
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        }
        setServiceInfo(info)

        isServiceActive = true
        mappingEngine.onServiceConnected(this)
        notifyServiceStateChanged(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Monitor window changes to detect game launch
        event?.let {
            if (it.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                val packageName = it.packageName?.toString()
                if (packageName != null) {
                    mappingEngine.onWindowChanged(packageName)
                }
            }
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "Accessibility service interrupted")
        isServiceActive = false
        mappingEngine.onServiceInterrupted()
        notifyServiceStateChanged(false)
    }

    override fun onDestroy() {
        Log.d(TAG, "Accessibility service destroyed")
        isServiceActive = false
        mappingEngine.onServiceDestroyed()
        handler.removeCallbacksAndMessages(null)
        coroutineScope.cancel()
        super.onDestroy()
    }

    /**
     * Inject a single tap at specified coordinates
     */
    fun injectTap(x: Float, y: Float): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            injectTapNougat(x, y)
        } else {
            injectTapLegacy(x, y)
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun injectTapNougat(x: Float, y: Float): Boolean {
        val path = android.graphics.Path().apply {
            moveTo(x, y)
        }
        val stroke = android.graphics.Path().apply {
            moveTo(x, y)
        }
        val builder = android.accessibilityservice.GestureDescription.Builder()
        builder.addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(
            path, 0, 50
        ))
        return dispatchGesture(builder.build(), object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: android.accessibilityservice.GestureDescription) {
                Log.d(TAG, "Tap injection completed at ($x, $y)")
            }

            override fun onCancelled(gestureDescription: android.accessibilityservice.GestureDescription) {
                Log.w(TAG, "Tap injection cancelled at ($x, $y)")
            }
        }, handler)
    }

    @Suppress("DEPRECATION")
    private fun injectTapLegacy(x: Float, y: Float): Boolean {
        // For older API levels, we can't inject gestures easily
        // This is a fallback - in practice, minSdk 24 supports gestures
        Log.w(TAG, "Legacy tap injection not fully supported")
        return false
    }

    /**
     * Inject a swipe gesture
     */
    fun injectSwipe(
        startX: Float, startY: Float,
        endX: Float, endY: Float,
        durationMs: Long
    ): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            injectSwipeNougat(startX, startY, endX, endY, durationMs)
        } else {
            false
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun injectSwipeNougat(
        startX: Float, startY: Float,
        endX: Float, endY: Float,
        durationMs: Long
    ): Boolean {
        val path = android.graphics.Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val builder = android.accessibilityservice.GestureDescription.Builder()
        builder.addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(
            path, 0, durationMs
        ))
        return dispatchGesture(builder.build(), object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: android.accessibilityservice.GestureDescription) {
                Log.d(TAG, "Swipe injection completed: ($startX, $startY) -> ($endX, $endY)")
            }

            override fun onCancelled(gestureDescription: android.accessibilityservice.GestureDescription) {
                Log.w(TAG, "Swipe injection cancelled")
            }
        }, handler)
    }

    /**
     * Inject multi-touch gesture
     */
    fun injectMultiTouch(pointers: List<TouchAction.Pointer>): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            injectMultiTouchNougat(pointers)
        } else {
            false
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun injectMultiTouchNougat(pointers: List<TouchAction.Pointer>): Boolean {
        val builder = android.accessibilityservice.GestureDescription.Builder()

        for (pointer in pointers) {
            val path = android.graphics.Path().apply {
                moveTo(pointer.x, pointer.y)
            }
            val action = when (pointer.action) {
                TouchAction.ACTION_DOWN -> 0
                TouchAction.ACTION_UP -> 50
                TouchAction.ACTION_MOVE -> 100
                else -> 50
            }
            builder.addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(
                path, action.toLong(), 50
            ))
        }

        return dispatchGesture(builder.build(), object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: android.accessibilityservice.GestureDescription) {
                Log.d(TAG, "Multi-touch injection completed with ${pointers.size} pointers")
            }

            override fun onCancelled(gestureDescription: android.accessibilityservice.GestureDescription) {
                Log.w(TAG, "Multi-touch injection cancelled")
            }
        }, handler)
    }

    /**
     * Inject a custom touch action
     */
    fun injectTouchAction(action: TouchAction): Boolean {
        return when (action) {
            is TouchAction.SingleTap -> injectTap(action.x, action.y)
            is TouchAction.HoldTouch -> injectHoldTouch(action.x, action.y, action.durationMs)
            is TouchAction.Swipe -> injectSwipe(action.startX, action.startY, action.endX, action.endY, action.durationMs)
            is TouchAction.MultiTouch -> injectMultiTouch(action.pointers)
            is TouchAction.CustomGesture -> injectCustomGesture(action)
        }
    }

    private fun injectHoldTouch(x: Float, y: Float, durationMs: Long): Boolean {
        // For hold, we inject a down gesture, then after duration inject up
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val path = android.graphics.Path().apply {
                moveTo(x, y)
            }
            val builder = android.accessibilityservice.GestureDescription.Builder()
            builder.addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(
                path, 0, durationMs
            ))
            dispatchGesture(builder.build(), object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: android.accessibilityservice.GestureDescription) {
                    Log.d(TAG, "Hold touch completed at ($x, $y) for ${durationMs}ms")
                }

                override fun onCancelled(gestureDescription: android.accessibilityservice.GestureDescription) {
                    Log.w(TAG, "Hold touch cancelled")
                }
            }, handler)
        } else {
            false
        }
    }

    private fun injectCustomGesture(gesture: TouchAction.CustomGesture): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val builder = android.accessibilityservice.GestureDescription.Builder()

            for (point in gesture.points) {
                val path = android.graphics.Path().apply {
                    moveTo(point.x, point.y)
                }
                builder.addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(
                    path, point.timeOffsetMs, 50
                ))
            }

            dispatchGesture(builder.build(), object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: android.accessibilityservice.GestureDescription) {
                    Log.d(TAG, "Custom gesture completed with ${gesture.points.size} points")
                }

                override fun onCancelled(gestureDescription: android.accessibilityservice.GestureDescription) {
                    Log.w(TAG, "Custom gesture cancelled")
                }
            }, handler)
        } else {
            false
        }
    }

    /**
     * Check if service is active and can inject touches
     */
    fun isActive(): Boolean = isServiceActive

    /**
     * Set active profile for mapping engine
     */
    fun setActiveProfile(profileId: Long) {
        mappingEngine.setActiveProfile(profileId)
    }

    private fun notifyServiceStateChanged(active: Boolean) {
        val intent = Intent("com.freefire.keymapper.SERVICE_STATE_CHANGED")
        intent.putExtra("active", active)
        sendBroadcast(intent)
    }

    // Broadcast receiver for external commands
    private val commandReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            intent?.let {
                when (it.action) {
                    ACTION_INJECT_TOUCH -> {
                        val action = it.getParcelableExtra<TouchAction>(EXTRA_TOUCH_ACTION)
                        action?.let { injectTouchAction(it) }
                    }
                    ACTION_SET_ACTIVE_PROFILE -> {
                        val profileId = it.getLongExtra(EXTRA_PROFILE_ID, -1)
                        if (profileId != -1L) setActiveProfile(profileId)
                    }
                    ACTION_TOGGLE_SERVICE -> {
                        val enabled = it.getBooleanExtra(EXTRA_ENABLED, true)
                        // Service enable/disable handled by system
                    }
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        mappingEngine.onConfigurationChanged(newConfig)
    }
}