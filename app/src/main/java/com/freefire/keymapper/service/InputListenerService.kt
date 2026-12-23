package com.freefire.keymapper.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.annotation.RequiresApi
import com.freefire.keymapper.engine.MappingEngine

/**
 * Service that listens for physical keyboard and mouse input events.
 * Forwards events to MappingEngine for processing.
 */
class InputListenerService : Service() {

    companion object {
        const val TAG = "InputListenerService"
        const val ACTION_START_LISTENING = "com.freefire.keymapper.START_LISTENING"
        const val ACTION_STOP_LISTENING = "com.freefire.keymapper.STOP_LISTENING"
    }

    private lateinit var mappingEngine: MappingEngine
    private var keyListener: KeyEvent.Callback? = null
    private var genericMotionListener: android.view.View.OnGenericMotionListener? = null

    override fun onCreate() {
        super.onCreate()
        mappingEngine = MappingEngine.getInstance(this)
        Log.d(TAG, "Input listener service created")
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.let {
            when (it.action) {
                ACTION_START_LISTENING -> startListening()
                ACTION_STOP_LISTENING -> stopListening()
            }
        }
        return START_STICKY
    }

    private fun startListening() {
        Log.d(TAG, "Starting input listening")

        // Note: On Android, we can't globally intercept input without accessibility service
        // or being an IME. This service works in conjunction with the accessibility service.
        // The actual key/mouse events are received by the accessibility service or
        // by the overlay view when it has focus.

        // For keyboard events, we'd typically use an InputMethodService (IME)
        // For mouse events, we can use OnGenericMotionListener on the overlay view
    }

    private fun stopListening() {
        Log.d(TAG, "Stopping input listening")
    }

    /**
     * Handle key event from accessibility service or IME
     */
    fun onKeyEvent(event: KeyEvent): Boolean {
        return when (event.action) {
            KeyEvent.ACTION_DOWN -> mappingEngine.onKeyDown(event.keyCode, event)
            KeyEvent.ACTION_UP -> mappingEngine.onKeyUp(event.keyCode, event)
            else -> false
        }
    }

    /**
     * Handle generic motion event (mouse movement, scroll, etc.)
     */
    fun onGenericMotionEvent(event: MotionEvent): Boolean {
        return when (event.action) {
            MotionEvent.ACTION_HOVER_MOVE,
            MotionEvent.ACTION_MOVE -> {
                // Mouse movement
                mappingEngine.onMouseMove(event.x, event.y)
            }
            MotionEvent.ACTION_BUTTON_PRESS -> {
                // Mouse button down
                val button = getButtonFromEvent(event)
                mappingEngine.onMouseButtonDown(button, event.x, event.y)
            }
            MotionEvent.ACTION_BUTTON_RELEASE -> {
                // Mouse button up
                val button = getButtonFromEvent(event)
                mappingEngine.onMouseButtonUp(button, event.x, event.y)
            }
            MotionEvent.ACTION_SCROLL -> {
                // Mouse wheel
                val delta = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                mappingEngine.onMouseWheel(delta)
            }
            else -> false
        }
    }

    private fun getButtonFromEvent(event: MotionEvent): Int {
        val buttonState = event.buttonState
        return when {
            buttonState and MotionEvent.BUTTON_PRIMARY != 0 -> MotionEvent.BUTTON_PRIMARY
            buttonState and MotionEvent.BUTTON_SECONDARY != 0 -> MotionEvent.BUTTON_SECONDARY
            buttonState and MotionEvent.BUTTON_TERTIARY != 0 -> MotionEvent.BUTTON_TERTIARY
            buttonState and MotionEvent.BUTTON_BACK != 0 -> MotionEvent.BUTTON_BACK
            buttonState and MotionEvent.BUTTON_FORWARD != 0 -> MotionEvent.BUTTON_FORWARD
            else -> MotionEvent.BUTTON_PRIMARY
        }
    }

    override fun onDestroy() {
        stopListening()
        super.onDestroy()
        Log.d(TAG, "Input listener service destroyed")
    }

    override fun onBind(intent: Intent?): IBinder? = null
}