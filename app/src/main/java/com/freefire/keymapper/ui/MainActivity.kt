package com.freefire.keymapper.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.freefire.keymapper.R
import com.freefire.keymapper.databinding.ActivityMainBinding
import com.freefire.keymapper.engine.MappingEngine
import com.freefire.keymapper.model.MappingProfile
import com.freefire.keymapper.service.KeymappingAccessibilityService
import com.freefire.keymapper.service.OverlayService
import com.freefire.keymapper.storage.PreferencesManager
import com.freefire.keymapper.storage.ProfileRepository
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    companion object {
        const val TAG = "MainActivity"
        const val REQUEST_OVERLAY_PERMISSION = 1001
        const val REQUEST_ACCESSIBILITY_SETTINGS = 1002
        const val REQUEST_NOTIFICATION_PERMISSION = 1003
    }

    private lateinit var binding: ActivityMainBinding
    private lateinit var mappingEngine: MappingEngine
    private lateinit var preferences: PreferencesManager
    private lateinit var repository: ProfileRepository
    private var profileAdapter: ProfileAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)

        mappingEngine = MappingEngine.getInstance(this)
        preferences = PreferencesManager(this)
        repository = ProfileRepository(this)

        setupRecyclerView()
        setupListeners()
        checkPermissions()
        loadProfiles()
        observeEngineState()

        // First launch tutorial
        if (preferences.isFirstLaunch) {
            showTutorial()
            preferences.isFirstLaunch = false
        }
    }

    private fun setupRecyclerView() {
        profileAdapter = ProfileAdapter(this) { profile, action ->
            onProfileAction(profile, action)
        }
        binding.profilesRecyclerView.layoutManager = LinearLayoutManager(this)
        binding.profilesRecyclerView.adapter = profileAdapter
    }

    private fun setupListeners() {
        binding.fabAddProfile.setOnClickListener { createNewProfile() }
        binding.btnStartService.setOnClickListener { toggleService() }
        binding.btnOpenEditor.setOnClickListener { openEditor() }
        binding.btnLaunchGame.setOnClickListener { launchGame() }

        binding.swipeRefresh.setOnRefreshListener { loadProfiles() }
    }

    private fun checkPermissions() {
        // Check overlay permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(this)) {
                binding.overlayPermissionWarning.visibility = View.VISIBLE
                binding.btnGrantOverlay.setOnClickListener {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName"))
                    startActivityForResult(intent, REQUEST_OVERLAY_PERMISSION)
                }
            } else {
                binding.overlayPermissionWarning.visibility = View.GONE
            }
        }

        // Check accessibility service
        checkAccessibilityService()

        // Check notification permission (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this,
                    android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                    REQUEST_NOTIFICATION_PERMISSION)
            }
        }
    }

    private fun checkAccessibilityService() {
        val enabled = isAccessibilityServiceEnabled()
        binding.accessibilityStatus.text = if (enabled) {
            getString(R.string.accessibility_enabled)
        } else {
            getString(R.string.accessibility_disabled)
        }
        binding.accessibilityStatus.setTextColor(
            ContextCompat.getColor(this, if (enabled) R.color.success else R.color.warning)
        )

        binding.btnEnableAccessibility.setOnClickListener {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivityForResult(intent, REQUEST_ACCESSIBILITY_SETTINGS)
        }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val accessibilityManager = getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as android.view.accessibility.AccessibilityManager
        val services = accessibilityManager.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_GENERIC)
        return services.any { it.id.contains(packageName) }
    }

    private fun loadProfiles() {
        lifecycleScope.launch {
            val profiles = repository.getAllProfilesSync()
            runOnUiThread {
                profileAdapter?.submitList(profiles)
                binding.swipeRefresh.isRefreshing = false
                updateEmptyState(profiles.isEmpty())
            }
        }
    }

    private fun updateEmptyState(isEmpty: Boolean) {
        binding.emptyStateContainer.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.profilesRecyclerView.visibility = if (isEmpty) View.GONE else View.VISIBLE
    }

    private fun observeEngineState() {
        lifecycleScope.launch {
            mappingEngine.activeProfileFlow.collect { profile ->
                runOnUiThread {
                    updateActiveProfileUI(profile)
                }
            }
        }

        lifecycleScope.launch {
            mappingEngine.mouseLookActiveFlow.collect { active ->
                runOnUiThread {
                    binding.mouseLookStatus.text = if (active) {
                        getString(R.string.mouse_look_active)
                    } else {
                        getString(R.string.mouse_look_inactive)
                    }
                    binding.mouseLookStatus.setTextColor(
                        ContextCompat.getColor(this@MainActivity,
                            if (active) R.color.success else R.color.text_secondary)
                    )
                }
            }
        }

        lifecycleScope.launch {
            mappingEngine.connectedGameFlow.collect { packageName ->
                runOnUiThread {
                    binding.connectedGame.text = packageName?.let {
                        getString(R.string.connected_game, it)
                    } ?: getString(R.string.no_game_connected)
                }
            }
        }
    }

    private fun updateActiveProfileUI(profile: MappingProfile?) {
        profile?.let {
            binding.activeProfileName.text = it.name
            binding.activeProfileName.visibility = View.VISIBLE
            binding.noActiveProfileText.visibility = View.GONE
            binding.btnOpenEditor.isEnabled = true
        } ?: run {
            binding.activeProfileName.visibility = View.GONE
            binding.noActiveProfileText.visibility = View.VISIBLE
            binding.btnOpenEditor.isEnabled = false
        }

        val isServiceActive = mappingEngine.getAccessibilityService()?.isActive() == true
        binding.btnStartService.text = if (isServiceActive) {
            getString(R.string.stop_service)
        } else {
            getString(R.string.start_service)
        }
        binding.serviceStatusIndicator.setBackgroundColor(
            ContextCompat.getColor(this, if (isServiceActive) R.color.success else R.color.error)
        )
    }

    private fun onProfileAction(profile: MappingProfile, action: ProfileAdapter.Action) {
        when (action) {
            ProfileAdapter.Action.ACTIVATE -> {
                lifecycleScope.launch {
                    repository.setActiveProfile(profile.id!!)
                    Toast.makeText(this, "Activated: ${profile.name}", Toast.LENGTH_SHORT).show()
                }
            }
            ProfileAdapter.Action.EDIT -> {
                openEditor(profile.id!!)
            }
            ProfileAdapter.Action.DUPLICATE -> {
                lifecycleScope.launch {
                    val newId = repository.duplicateProfile(profile.id!!, "${profile.name} (Copy)")
                    Toast.makeText(this, "Duplicated profile", Toast.LENGTH_SHORT).show()
                    loadProfiles()
                }
            }
            ProfileAdapter.Action.EXPORT -> {
                exportProfile(profile.id!!)
            }
            ProfileAdapter.Action.DELETE -> {
                confirmDeleteProfile(profile)
            }
        }
    }

    private fun createNewProfile() {
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.create_profile)
            .setView(layoutInflater.inflate(R.layout.dialog_create_profile, null))
            .setPositiveButton(R.string.create) { dialog, _ ->
                val input = dialog.findViewById<android.widget.EditText>(R.id.etProfileName)
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    lifecycleScope.launch {
                        val profile = com.freefire.keymapper.model.DefaultProfiles.createCustomProfile(name)
                        val id = repository.createProfile(profile)
                        // Add default controls
                        addDefaultControls(id)
                        loadProfiles()
                        Toast.makeText(this@MainActivity, "Profile created", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.show()
    }

    private fun addDefaultControls(profileId: Long) {
        val defaultControls = createDefaultControls(profileId)
        lifecycleScope.launch {
            repository.addControls(defaultControls)
        }
    }

    private fun createDefaultControls(profileId: Long): List<com.freefire.keymapper.model.VirtualControl> {
        val controls = mutableListOf<com.freefire.keymapper.model.VirtualControl>()
        val screenW = resources.displayMetrics.widthPixels.toFloat()
        val screenH = resources.displayMetrics.heightPixels.toFloat()

        // Helper to create control with relative coordinates
        fun addControl(
            type: com.freefire.keymapper.model.ControlType,
            xPercent: Float, yPercent: Float,
            widthPercent: Float = 0.1f, heightPercent: Float = 0.1f,
            label: String = ""
        ) {
            controls.add(com.freefire.keymapper.model.VirtualControl(
                profileId = profileId,
                controlType = type,
                x = xPercent, y = yPercent,
                width = widthPercent, height = heightPercent,
                label = label.ifEmpty { type.displayName }
            ))
        }

        // Movement joystick (left side)
        addControl(
            com.freefire.keymapper.model.ControlType.VIRTUAL_JOYSTICK,
            0.08f, 0.65f, 0.25f, 0.25f, "Move"
        )

        // Fire button (right side)
        addControl(
            com.freefire.keymapper.model.ControlType.LEFT_CLICK_MAPPING,
            0.85f, 0.75f, 0.12f, 0.12f, "Fire"
        )

        // Aim/Scope button
        addControl(
            com.freefire.keymapper.model.ControlType.RIGHT_CLICK_MAPPING,
            0.70f, 0.75f, 0.12f, 0.12f, "Aim"
        )

        // Jump
        addControl(
            com.freefire.keymapper.model.ControlType.SINGLE_TAP_BUTTON,
            0.85f, 0.55f, 0.1f, 0.1f, "Jump"
        )

        // Crouch/Prone
        addControl(
            com.freefire.keymapper.model.ControlType.HOLD_BUTTON,
            0.70f, 0.55f, 0.1f, 0.1f, "Crouch"
        )

        // Reload
        addControl(
            com.freefire.keymapper.model.ControlType.SINGLE_TAP_BUTTON,
            0.55f, 0.75f, 0.1f, 0.1f, "Reload"
        )

        // Weapon 1-4
        for (i in 0..3) {
            addControl(
                com.freefire.keymapper.model.ControlType.SINGLE_TAP_BUTTON,
                0.15f + i * 0.12f, 0.9f, 0.09f, 0.09f, "W${i + 1}"
            )
        }

        // Mouse look region (center area)
        addControl(
            com.freefire.keymapper.model.ControlType.MOUSE_LOOK_REGION,
            0.25f, 0.15f, 0.5f, 0.45f, "Mouse Look"
        )

        return controls
    }

    private fun toggleService() {
        val isActive = mappingEngine.getAccessibilityService()?.isActive() == true
        if (isActive) {
            // Stop service - disable accessibility
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
            Toast.makeText(this, "Disable accessibility service to stop", Toast.LENGTH_SHORT).show()
        } else {
            // Start service - enable accessibility
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
            Toast.makeText(this, "Enable 'Free Fire KeyMapper' in accessibility settings", Toast.LENGTH_LONG).show()
        }
    }

    private fun openEditor(profileId: Long? = null) {
        val intent = Intent(this, EditorActivity::class.java)
        profileId?.let { intent.putExtra(EditorActivity.EXTRA_PROFILE_ID, it) }
        startActivity(intent)
    }

    private fun launchGame() {
        val packageName = preferences.gamePackage
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            startActivity(launchIntent)
        } else {
            // Open Play Store
            val storeIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
            startActivity(storeIntent)
        }
    }

    private fun exportProfile(profileId: Long) {
        lifecycleScope.launch {
            try {
                val json = repository.exportProfile(profileId)
                val fileName = "freefire_keymapper_profile_${System.currentTimeMillis()}.json"
                val file = android.os.File(filesDir, fileName)
                file.writeText(json)
                Toast.makeText(this, "Exported to $fileName", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Log.e(TAG, "Export failed", e)
                Toast.makeText(this, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun confirmDeleteProfile(profile: MappingProfile) {
        AlertDialog.Builder(this)
            .setTitle(R.string.delete_profile)
            .setMessage(getString(R.string.delete_profile_confirm, profile.name))
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    repository.deleteProfile(profile.id!!)
                    loadProfiles()
                    Toast.makeText(this@MainActivity, "Profile deleted", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showTutorial() {
        AlertDialog.Builder(this)
            .setTitle(R.string.welcome)
            .setMessage(R.string.tutorial_message)
            .setPositiveButton(R.string.got_it) { _, _ ->
                preferences.tutorialCompleted = true
            }
            .setNegativeButton(R.string.skip, null)
            .show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQUEST_OVERLAY_PERMISSION -> checkPermissions()
            REQUEST_ACCESSIBILITY_SETTINGS -> checkAccessibilityService()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATION_PERMISSION) {
            // Permission handled
        }
    }

    override fun onResume() {
        super.onResume()
        loadProfiles()
        checkAccessibilityService()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_settings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }
            R.id.action_profiles -> {
                startActivity(Intent(this, ProfileManagerActivity::class.java))
                true
            }
            R.id.action_import -> {
                importProfile()
                true
            }
            R.id.action_help -> {
                showHelp()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun importProfile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "application/json"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(Intent.createChooser(intent, "Select profile file"), 1004)
    }

    private fun showHelp() {
        AlertDialog.Builder(this)
            .setTitle(R.string.help)
            .setMessage(R.string.help_message)
            .setPositiveButton(R.string.ok, null)
            .show()
    }
}