package com.freefire.keymapper.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.annotation.NonNull
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.freefire.keymapper.R
import com.freefire.keymapper.databinding.ItemProfileBinding
import com.freefire.keymapper.model.MappingProfile

class ProfileAdapter(
    private val context: Context,
    private val onAction: (MappingProfile, Action) -> Unit
) : ListAdapter<MappingProfile, ProfileAdapter.ProfileViewHolder>(ProfileDiffCallback()) {

    enum class Action {
        ACTIVATE, EDIT, DUPLICATE, EXPORT, DELETE
    }

    class ProfileViewHolder(val binding: ItemProfileBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProfileViewHolder {
        val binding = ItemProfileBinding.inflate(LayoutInflater.from(context), parent, false)
        return ProfileViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ProfileViewHolder, position: Int) {
        val profile = getItem(position)
        holder.binding.apply {
            tvProfileName.text = profile.name
            tvProfileDescription.text = profile.description.ifEmpty { "No description" }
            tvProfileUpdated.text = "Updated: ${formatTimestamp(profile.updatedAt)}"
            tvControlCount.text = "${profile.id?.let { getControlCount(it) } ?: 0} controls"

            // Active/default indicators
            ivActive.visibility = if (profile.isActive) View.VISIBLE else View.GONE
            ivDefault.visibility = if (profile.isDefault) View.VISIBLE else View.GONE

            // Menu button
            btnMenu.setOnClickListener { showMenu(it, profile) }
        }
    }

    private fun showMenu(view: View, profile: MappingProfile) {
        val popup = PopupMenu(context, view)
        popup.menuInflater.inflate(R.menu.menu_profile_item, popup.menu)

        // Show/hide items based on profile state
        popup.menu.findItem(R.id.action_activate).isVisible = !profile.isActive
        popup.menu.findItem(R.id.action_deactivate).isVisible = profile.isActive
        popup.menu.findItem(R.id.action_set_default).isVisible = !profile.isDefault

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_activate, R.id.action_deactivate -> onAction(profile, Action.ACTIVATE)
                R.id.action_edit -> onAction(profile, Action.EDIT)
                R.id.action_duplicate -> onAction(profile, Action.DUPLICATE)
                R.id.action_export -> onAction(profile, Action.EXPORT)
                R.id.action_set_default -> {
                    // Would call repository.setDefaultProfile
                    true
                }
                R.id.action_delete -> onAction(profile, Action.DELETE)
                else -> false
            }
            true
        }
        popup.show()
    }

    private fun formatTimestamp(timestamp: Long): String {
        return android.text.format.DateFormat.format("MM/dd/yyyy HH:mm", timestamp).toString()
    }

    private fun getControlCount(profileId: Long): Int {
        // Would query database - placeholder
        return 0
    }

    class ProfileDiffCallback : DiffUtil.ItemCallback<MappingProfile>() {
        override fun areItemsTheSame(oldItem: MappingProfile, newItem: MappingProfile): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: MappingProfile, newItem: MappingProfile): Boolean {
            return oldItem == newItem
        }
    }
}