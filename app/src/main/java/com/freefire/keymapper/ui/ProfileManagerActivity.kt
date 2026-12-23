package com.freefire.keymapper.ui

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.freefire.keymapper.R
import com.freefire.keymapper.databinding.ActivityProfileManagerBinding
import com.freefire.keymapper.model.MappingProfile
import com.freefire.keymapper.storage.ProfileRepository
import kotlinx.coroutines.launch

class ProfileManagerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileManagerBinding
    private lateinit var repository: ProfileRepository
    private var profileAdapter: ProfileAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileManagerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        repository = ProfileRepository(this)

        setupRecyclerView()
        setupListeners()
        loadProfiles()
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
        binding.btnImportProfile.setOnClickListener { importProfile() }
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

    private fun onProfileAction(profile: MappingProfile, action: ProfileAdapter.Action) {
        when (action) {
            ProfileAdapter.Action.ACTIVATE -> {
                lifecycleScope.launch {
                    repository.setActiveProfile(profile.id!!)
                    Toast.makeText(this, "Activated: ${profile.name}", Toast.LENGTH_SHORT).show()
                    loadProfiles()
                }
            }
            ProfileAdapter.Action.EDIT -> {
                val intent = Intent(this, EditorActivity::class.java).apply {
                    putExtra(EditorActivity.EXTRA_PROFILE_ID, profile.id!!)
                }
                startActivity(intent)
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
                        Toast.makeText(this@ProfileManagerActivity, "Profile created", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.show()
    }

    private fun addDefaultControls(profileId: Long) {
        val controls = createDefaultControls(profileId)
        lifecycleScope.launch {
            repository.addControls(controls)
        }
    }

    private fun createDefaultControls(profileId: Long): List<com.freefire.keymapper.model.VirtualControl> {
        val controls = mutableListOf<com.freefire.keymapper.model.VirtualControl>()
        // Same as MainActivity.createDefaultControls
        val screenW = resources.displayMetrics.widthPixels.toFloat()
        val screenH = resources.displayMetrics.heightPixels.toFloat()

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

        addControl(com.freefire.keymapper.model.ControlType.VIRTUAL_JOYSTICK, 0.08f, 0.65f, 0.25f, 0.25f, "Move")
        addControl(com.freefire.keymapper.model.ControlType.LEFT_CLICK_MAPPING, 0.85f, 0.75f, 0.12f, 0.12f, "Fire")
        addControl(com.freefire.keymapper.model.ControlType.RIGHT_CLICK_MAPPING, 0.70f, 0.75f, 0.12f, 0.12f, "Aim")
        addControl(com.freefire.keymapper.model.ControlType.SINGLE_TAP_BUTTON, 0.85f, 0.55f, 0.1f, 0.1f, "Jump")
        addControl(com.freefire.keymapper.model.ControlType.HOLD_BUTTON, 0.70f, 0.55f, 0.1f, 0.1f, "Crouch")
        addControl(com.freefire.keymapper.model.ControlType.SINGLE_TAP_BUTTON, 0.55f, 0.75f, 0.1f, 0.1f, "Reload")

        for (i in 0..3) {
            addControl(com.freefire.keymapper.model.ControlType.SINGLE_TAP_BUTTON, 0.15f + i * 0.12f, 0.9f, 0.09f, 0.09f, "W${i + 1}")
        }

        addControl(com.freefire.keymapper.model.ControlType.MOUSE_LOOK_REGION, 0.25f, 0.15f, 0.5f, 0.45f, "Mouse Look")

        return controls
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
                Toast.makeText(this, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun importProfile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "application/json"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(Intent.createChooser(intent, "Select profile file"), 1004)
    }

    private fun confirmDeleteProfile(profile: MappingProfile) {
        AlertDialog.Builder(this)
            .setTitle(R.string.delete_profile)
            .setMessage(getString(R.string.delete_profile_confirm, profile.name))
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    repository.deleteProfile(profile.id!!)
                    loadProfiles()
                    Toast.makeText(this@ProfileManagerActivity, "Profile deleted", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1004 && resultCode == RESULT_OK) {
            data?.data?.let { uri ->
                importProfileFromUri(uri)
            }
        }
    }

    private fun importProfileFromUri(uri: android.net.Uri) {
        lifecycleScope.launch {
            try {
                val content = contentResolver.openInputStream(uri)?.readBytes()?.let { String(it) }
                content?.let { json ->
                    val newName = "Imported Profile ${System.currentTimeMillis()}"
                    val profileId = repository.importProfile(json, newName)
                    loadProfiles()
                    Toast.makeText(this, "Profile imported", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Import failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_profile_manager, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                onBackPressed()
                true
            }
            R.id.action_create_defaults -> {
                createDefaultProfiles()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun createDefaultProfiles() {
        lifecycleScope.launch {
            val defaults = listOf(
                com.freefire.keymapper.model.DefaultProfiles.createDefaultProfile(),
                com.freefire.keymapper.model.DefaultProfiles.createSniperProfile(),
                com.freefire.keymapper.model.DefaultProfiles.createAggressiveProfile()
            )
            for (profile in defaults) {
                val id = repository.createProfile(profile)
                addDefaultControls(id)
            }
            loadProfiles()
            Toast.makeText(this, "Default profiles created", Toast.LENGTH_SHORT).show()
        }
    }
}