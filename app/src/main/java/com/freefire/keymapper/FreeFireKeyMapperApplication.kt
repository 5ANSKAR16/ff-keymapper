package com.freefire.keymapper

import android.app.Application
import android.content.Context
import com.freefire.keymapper.engine.MappingEngine
import com.freefire.keymapper.storage.AppDatabase
import com.freefire.keymapper.storage.PreferencesManager
import com.freefire.keymapper.storage.ProfileRepository
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class FreeFireKeyMapperApplication : Application() {

    companion object {
        lateinit var instance: FreeFireKeyMapperApplication
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Initialize database
        AppDatabase.getInstance(this)

        // Initialize mapping engine
        MappingEngine.getInstance(this)

        // Initialize preferences
        PreferencesManager(this)

        // Initialize repository
        ProfileRepository(this)
    }

    override fun onTerminate() {
        MappingEngine.destroyInstance()
        AppDatabase.destroyInstance()
        super.onTerminate()
    }
}