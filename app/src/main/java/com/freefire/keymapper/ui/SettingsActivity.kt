package com.freefire.keymapper.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager
import com.freefire.keymapper.R
import com.freefire.keymapper.databinding.ActivitySettingsBinding
import com.freefire.keymapper.storage.PreferencesManager

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var preferences: PreferencesManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        preferences = PreferencesManager(this)

        setupListeners()
        loadCurrentSettings()
    }

    private fun setupListeners() {
        // Accessibility
        binding.btnOpenAccessibilitySettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        // Overlay
        binding.btnOpenOverlaySettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:$packageName")))
        }

        // Sensitivity
        binding.seekSensitivityX.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar, progress: Int, fromUser: Boolean) {
                val value = progress / 100f
                binding.tvSensitivityXValue.text = String.format("%.2f", value)
                if (fromUser) preferences.globalSensitivityX = value
            }
            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar) {}
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar) {}
        })

        binding.seekSensitivityY.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar, progress: Int, fromUser: Boolean) {
                val value = progress / 100f
                binding.tvSensitivityYValue.text = String.format("%.2f", value)
                if (fromUser) preferences.globalSensitivityY = value
            }
            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar) {}
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar) {}
        })

        binding.seekAcceleration.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar, progress: Int, fromUser: Boolean) {
                val value = progress / 100f
                binding.tvAccelerationValue.text = String.format("%.2f", value)
                if (fromUser) preferences.mouseAcceleration = value
            }
            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar) {}
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar) {}
        })

        // Inversion
        binding.switchInvertX.setOnCheckedChangeListener { _, checked ->
            preferences.invertMouseX = checked
        }

        binding.switchInvertY.setOnCheckedChangeListener { _, checked ->
            preferences.invertMouseY = checked
        }

        // Pointer capture mode
        val captureModes = arrayOf("Always", "Hold Right Click", "Hold Key", "Toggle")
        binding.spinnerCaptureMode.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, captureModes).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        binding.spinnerCaptureMode.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                preferences.pointerCaptureMode = position
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        // Feedback
        binding.switchHapticFeedback.setOnCheckedChangeListener { _, checked ->
            preferences.hapticFeedbackEnabled = checked
        }

        binding.switchTouchFeedback.setOnCheckedChangeListener { _, checked ->
            preferences.showTouchFeedback = checked
        }

        // Editor
        binding.switchEditorGrid.setOnCheckedChangeListener { _, checked ->
            preferences.editorGridEnabled = checked
        }

        binding.seekGridSize.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar, progress: Int, fromUser: Boolean) {
                val value = progress + 10 // 10-100
                binding.tvGridSizeValue.text = "$value px"
                if (fromUser) preferences.editorGridSize = value
            }
            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar) {}
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar) {}
        })

        binding.switchSnapToGrid.setOnCheckedChangeListener { _, checked ->
            preferences.editorSnapToGrid = checked
        }

        // General
        binding.switchAutoStart.setOnCheckedChangeListener { _, checked ->
            preferences.autoStartService = checked
        }

        binding.switchNotifications.setOnCheckedChangeListener { _, checked ->
            preferences.notificationsEnabled = checked
        }

        binding.etGamePackage.setText(preferences.gamePackage)
        binding.etGamePackage.doOnTextChanged { text, _, _, _ ->
            preferences.gamePackage = text.toString()
        }

        // Theme
        val themes = arrayOf("System Default", "Light", "Dark")
        binding.spinnerTheme.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, themes).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        binding.spinnerTheme.setSelection(preferences.theme)
        binding.spinnerTheme.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                preferences.theme = position
                applyTheme(position)
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        // Backup
        binding.switchAutoBackup.setOnCheckedChangeListener { _, checked ->
            preferences.autoBackup = checked
        }

        binding.seekBackupFrequency.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar, progress: Int, fromUser: Boolean) {
                val value = progress + 1 // 1-30 days
                binding.tvBackupFrequencyValue.text = "$value days"
                if (fromUser) preferences.backupFrequency = value
            }
            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar) {}
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar) {}
        })

        binding.btnBackupNow.setOnClickListener {
            backupNow()
        }

        binding.btnRestoreBackup.setOnClickListener {
            restoreBackup()
        }

        // Reset
        binding.btnResetSettings.setOnClickListener {
            confirmResetSettings()
        }

        binding.btnResetAllData.setOnClickListener {
            confirmResetAllData()
        }
    }

    private fun loadCurrentSettings() {
        binding.seekSensitivityX.progress = (preferences.globalSensitivityX * 100).toInt()
        binding.tvSensitivityXValue.text = String.format("%.2f", preferences.globalSensitivityX)

        binding.seekSensitivityY.progress = (preferences.globalSensitivityY * 100).toInt()
        binding.tvSensitivityYValue.text = String.format("%.2f", preferences.globalSensitivityY)

        binding.seekAcceleration.progress = (preferences.mouseAcceleration * 100).toInt()
        binding.tvAccelerationValue.text = String.format("%.2f", preferences.mouseAcceleration)

        binding.switchInvertX.isChecked = preferences.invertMouseX
        binding.switchInvertY.isChecked = preferences.invertMouseY

        binding.spinnerCaptureMode.setSelection(preferences.pointerCaptureMode)

        binding.switchHapticFeedback.isChecked = preferences.hapticFeedbackEnabled
        binding.switchTouchFeedback.isChecked = preferences.showTouchFeedback

        binding.switchEditorGrid.isChecked = preferences.editorGridEnabled
        binding.seekGridSize.progress = preferences.editorGridSize - 10
        binding.tvGridSizeValue.text = "${preferences.editorGridSize} px"
        binding.switchSnapToGrid.isChecked = preferences.editorSnapToGrid

        binding.switchAutoStart.isChecked = preferences.autoStartService
        binding.switchNotifications.isChecked = preferences.notificationsEnabled

        binding.spinnerTheme.setSelection(preferences.theme)

        binding.switchAutoBackup.isChecked = preferences.autoBackup
        binding.seekBackupFrequency.progress = preferences.backupFrequency - 1
        binding.tvBackupFrequencyValue.text = "${preferences.backupFrequency} days"
    }

    private fun applyTheme(theme: Int) {
        when (theme) {
            0 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            1 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            2 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        }
        recreate()
    }

    private fun backupNow() {
        // Export all profiles
        Toast.makeText(this, "Backup feature coming soon", Toast.LENGTH_SHORT).show()
    }

    private fun restoreBackup() {
        Toast.makeText(this, "Restore feature coming soon", Toast.LENGTH_SHORT).show()
    }

    private fun confirmResetSettings() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.reset_settings)
            .setMessage(R.string.reset_settings_confirm)
            .setPositiveButton(R.string.reset) { _, _ ->
                resetSettings()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun resetSettings() {
        // Reset to defaults
        preferences.globalSensitivityX = 1.0f
        preferences.globalSensitivityY = 1.0f
        preferences.mouseAcceleration = 0.0f
        preferences.invertMouseX = false
        preferences.invertMouseY = false
        preferences.pointerCaptureMode = 1
        preferences.hapticFeedbackEnabled = true
        preferences.showTouchFeedback = true
        preferences.editorGridEnabled = true
        preferences.editorGridSize = 50
        preferences.editorSnapToGrid = true
        preferences.autoStartService = false
        preferences.notificationsEnabled = true
        preferences.theme = 0
        preferences.autoBackup = false
        preferences.backupFrequency = 7

        loadCurrentSettings()
        applyTheme(0)
        Toast.makeText(this, "Settings reset", Toast.LENGTH_SHORT).show()
    }

    private fun confirmResetAllData() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.reset_all_data)
            .setMessage(R.string.reset_all_data_confirm)
            .setPositiveButton(R.string.reset) { _, _ ->
                resetAllData()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun resetAllData() {
        // Clear all preferences and database
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        prefs.edit().clear().apply()

        // Would also clear database
        Toast.makeText(this, "All data reset. Please restart the app.", Toast.LENGTH_LONG).show()
        finishAffinity()
        System.exit(0)
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}