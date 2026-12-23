package com.freefire.keymapper.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.freefire.keymapper.service.OverlayService
import com.freefire.keymapper.storage.PreferencesManager

/**
 * Broadcast receiver for boot completion and auto-start
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        const val TAG = "BootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_QUICKBOOT_POWERON -> {
                Log.d(TAG, "Boot completed, checking auto-start")
                val preferences = PreferencesManager(context)
                if (preferences.autoStartService) {
                    // Start overlay service
                    val serviceIntent = Intent(context, OverlayService::class.java)
                    serviceIntent.action = OverlayService.ACTION_SHOW_EDITOR
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        context.startForegroundService(serviceIntent)
                    } else {
                        context.startService(serviceIntent)
                    }
                    Log.d(TAG, "Auto-started overlay service")
                }
            }
        }
    }
}