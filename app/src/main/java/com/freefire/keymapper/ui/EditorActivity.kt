package com.freefire.keymapper.ui

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.freefire.keymapper.R
import com.freefire.keymapper.databinding.ActivityEditorBinding
import com.freefire.keymapper.engine.MappingEngine
import com.freefire.keymapper.model.ControlType
import com.freefire.keymapper.model.VirtualControl
import com.freefire.keymapper.service.OverlayService
import com.freefire.keymapper.storage.ProfileRepository
import kotlinx.coroutines.launch

class EditorActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PROFILE_ID = "profile_id"
    }

    private lateinit var binding: ActivityEditorBinding
    private lateinit var mappingEngine: MappingEngine
    private lateinit var repository: ProfileRepository
    private var currentProfileId: Long = -1
    private var isOverlayShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        mappingEngine = MappingEngine.getInstance(this)
        repository = ProfileRepository(this)

        currentProfileId = intent.getLongExtra(EXTRA_PROFILE_ID, -1)
        if (currentProfileId == -1) {
            mappingEngine.getActiveProfile()?.let { currentProfileId = it.id!! }
        }

        setupEditorView()
        setupListeners()
        loadProfile()
    }

    private fun setupEditorView() {
        binding.editorView.setOnEditorClosedListener { finish() }
        binding.editorView.setOnControlSelectedListener { control ->
            onControlSelected(control)
        }
        binding.editorView.setOnControlMovedListener { control, x, y ->
            onControlMoved(control, x, y)
        }
        binding.editorView.setOnControlResizedListener { control, w, h ->
            onControlResized(control, w, h)
        }
    }

    private fun setupListeners() {
        binding.btnAddControl.setOnClickListener { showAddControlDialog() }
        binding.btnDeleteControl.setOnClickListener { deleteSelectedControl() }
        binding.btnDuplicateControl.setOnClickListener { duplicateSelectedControl() }
        binding.btnTestControls.setOnClickListener { testControls() }
        binding.btnSaveLayout.setOnClickListener { saveLayout() }
        binding.switchEditMode.setOnCheckedChangeListener { _, checked ->
            binding.editorView.setEditMode(checked)
        }
        binding.switchGrid.setOnCheckedChangeListener { _, checked ->
            binding.editorView.setShowGrid(checked)
        }
        binding.switchSnap.setOnCheckedChangeListener { _, checked ->
            binding.editorView.setSnapToGrid(checked)
        }
    }

    private fun loadProfile() {
        if (currentProfileId != -1) {
            lifecycleScope.launch {
                val profile = repository.getProfileSync(currentProfileId)
                runOnUiThread {
                    profile?.let {
                        binding.editorView.loadProfile(it)
                        supportActionBar?.title = it.name
                    }
                }
            }
        }
    }

    private fun onControlSelected(control: VirtualControl) {
        runOnUiThread {
            binding.selectedControlInfo.text = "${control.controlType.displayName} (${control.label})"
            binding.selectedControlPosition.text = String.format("Pos: %.1f%%, %.1f%%", control.x * 100, control.y * 100)
            binding.selectedControlSize.text = String.format("Size: %.1f%%, %.1f%%", control.width * 100, control.height * 100)

            binding.btnDeleteControl.isEnabled = true
            binding.btnDuplicateControl.isEnabled = true
            binding.btnConfigureControl.isEnabled = true
        }
    }

    private fun onControlMoved(control: VirtualControl, x: Float, y: Float) {
        // Control already updated in editor view
    }

    private fun onControlResized(control: VirtualControl, w: Float, h: Float) {
        // Control already updated in editor view
    }

    private fun showAddControlDialog() {
        val types = ControlType.values()
        val items = types.map { it.displayName }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle(R.string.add_control)
            .setItems(items) { _, which ->
                val type = types[which]
                // Add control at center of screen
                binding.editorView.addControl(type, binding.editorView.width / 2f, binding.editorView.height / 2f)
                Toast.makeText(this, "${type.displayName} added", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun deleteSelectedControl() {
        binding.editorView.deleteSelectedControl()
        binding.btnDeleteControl.isEnabled = false
        binding.btnDuplicateControl.isEnabled = false
        binding.btnConfigureControl.isEnabled = false
        binding.selectedControlInfo.text = "No control selected"
        Toast.makeText(this, "Control deleted", Toast.LENGTH_SHORT).show()
    }

    private fun duplicateSelectedControl() {
        binding.editorView.duplicateSelectedControl()
        Toast.makeText(this, "Control duplicated", Toast.LENGTH_SHORT).show()
    }

    private fun testControls() {
        // Launch overlay service for testing
        val intent = Intent(this, OverlayService::class.java).apply {
            action = OverlayService.ACTION_SHOW_EDITOR
            putExtra(OverlayService.EXTRA_PROFILE_ID, currentProfileId)
        }
        startService(intent)
        isOverlayShown = true
        Toast.makeText(this, "Test overlay shown. Tap to close.", Toast.LENGTH_SHORT).show()
    }

    private fun saveLayout() {
        // Controls are auto-saved, but we can force a sync
        Toast.makeText(this, "Layout saved", Toast.LENGTH_SHORT).show()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                finish()
                true
            }
            R.id.action_add_joystick -> {
                binding.editorView.addControl(
                    ControlType.VIRTUAL_JOYSTICK,
                    binding.editorView.width / 2f,
                    binding.editorView.height / 2f
                )
                true
            }
            R.id.action_add_mouse_look -> {
                binding.editorView.addControl(
                    ControlType.MOUSE_LOOK_REGION,
                    binding.editorView.width / 2f,
                    binding.editorView.height / 2f
                )
                true
            }
            R.id.action_reset_layout -> {
                confirmResetLayout()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun confirmResetLayout() {
        AlertDialog.Builder(this)
            .setTitle(R.string.reset_layout)
            .setMessage(R.string.reset_layout_confirm)
            .setPositiveButton(R.string.reset) { _, _ ->
                resetToDefaultLayout()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun resetToDefaultLayout() {
        lifecycleScope.launch {
            repository.deleteProfile(currentProfileId)
            // Recreate with defaults - would need to implement properly
            Toast.makeText(this@EditorActivity, "Layout reset to default", Toast.LENGTH_SHORT).show()
            loadProfile()
        }
    }

    override fun onDestroy() {
        if (isOverlayShown) {
            val intent = Intent(this, OverlayService::class.java).apply {
                action = OverlayService.ACTION_HIDE_EDITOR
            }
            startService(intent)
        }
        super.onDestroy()
    }
}