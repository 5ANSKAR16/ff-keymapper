package com.freefire.keymapper.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.annotation.RequiresApi
import com.freefire.keymapper.R
import com.freefire.keymapper.engine.MappingEngine
import com.freefire.keymapper.ui.editor.MappingEditorView
import com.freefire.keymapper.storage.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Overlay service that displays the mapping editor on top of games.
 * Uses SYSTEM_ALERT_WINDOW permission for floating window.
 */
class OverlayService : Service() {

    companion object {
        const val TAG = "OverlayService"
        const val ACTION_SHOW_EDITOR = "com.freefire.keymapper.SHOW_EDITOR"
        const val ACTION_HIDE_EDITOR = "com.freefire.keymapper.HIDE_EDITOR"
        const val ACTION_TOGGLE_EDITOR = "com.freefire.keymapper.TOGGLE_EDITOR"
        const val EXTRA_PROFILE_ID = "profile_id"
    }

    private var windowManager: WindowManager? = null
    private var editorView: MappingEditorView? = null
    private var windowParams: WindowManager.LayoutParams? = null
    private var isShowing = false
    private lateinit var mappingEngine: MappingEngine
    private lateinit var preferences: PreferencesManager
    private val coroutineScope = CoroutineScope(Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        mappingEngine = MappingEngine.getInstance(this)
        preferences = PreferencesManager(this)
        createEditorView()
        Log.d(TAG, "Overlay service created")
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.let {
            when (it.action) {
                ACTION_SHOW_EDITOR -> {
                    val profileId = it.getLongExtra(EXTRA_PROFILE_ID, -1)
                    showEditor(profileId)
                }
                ACTION_HIDE_EDITOR -> hideEditor()
                ACTION_TOGGLE_EDITOR -> {
                    if (isShowing) hideEditor() else showEditor(-1)
                }
            }
        }
        return START_STICKY
    }

    private fun createEditorView() {
        editorView = MappingEditorView(this).apply {
            setOnEditorClosedListener { hideEditor() }
            setOnControlSelectedListener { control ->
                // Handle control selection for key binding
                Log.d(TAG, "Control selected: ${control.id}")
            }
        }
    }

    fun showEditor(profileId: Long = -1) {
        if (isShowing) return

        // Check overlay permission
        if (!hasOverlayPermission()) {
            Log.w(TAG, "Overlay permission not granted")
            return
        }

        val profile = if (profileId != -1) {
            mappingEngine.getActiveProfile()
        } else {
            mappingEngine.getActiveProfile()
        }

        profile?.let {
            editorView?.loadProfile(it)
        }

        addViewToWindow()
        isShowing = true
        Log.d(TAG, "Editor shown")
    }

    fun hideEditor() {
        if (!isShowing) return

        removeViewFromWindow()
        isShowing = false
        Log.d(TAG, "Editor hidden")
    }

    private fun addViewToWindow() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val displayMetrics = DisplayMetrics()
        windowManager?.defaultDisplay?.getMetrics(displayMetrics)

        windowParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            getWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }

        editorView?.let { view ->
            windowManager?.addView(view, windowParams!!)
        }
    }

    private fun removeViewFromWindow() {
        editorView?.let { view ->
            windowManager?.removeView(view)
        }
    }

    private fun getWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun hasOverlayPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            android.provider.Settings.canDrawOverlays(this)
        } else {
            true
        }
    }

    override fun onDestroy() {
        hideEditor()
        coroutineScope.cancel()
        super.onDestroy()
        Log.d(TAG, "Overlay service destroyed")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    fun isEditorShowing(): Boolean = isShowing

    fun getEditorView(): MappingEditorView? = editorView
}