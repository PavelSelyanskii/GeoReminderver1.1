package com.example.georeminder.adapters

import android.content.Context
import android.content.SharedPreferences
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import com.example.georeminder.R
import com.example.georeminder.SettingsActivity
import com.example.georeminder.data.Reminder

class ReminderAdapter(
    private var reminders: List<Reminder>,
    private val onItemClick: (Reminder) -> Unit,
    private val onDeleteClick: (Reminder) -> Unit,
    private val context: Context
) : RecyclerView.Adapter<ReminderAdapter.ReminderViewHolder>() {

    private fun getFormattedRadius(radiusMeters: Float): String {
        val sharedPreferences = context.getSharedPreferences(SettingsActivity.PREF_NAME, Context.MODE_PRIVATE)
        val useMeters = sharedPreferences.getBoolean(SettingsActivity.KEY_UNIT_METRIC, true)

        return if (useMeters) {
            "${radiusMeters.toInt()} м"
        } else {
            val km = radiusMeters / 1000f
            if (km >= 1) {
                String.format("%.2f км", km)
            } else {
                "${radiusMeters.toInt()} м"
            }
        }
    }

    class ReminderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cardView: CardView = itemView.findViewById(R.id.cardView)
        val titleText: TextView = itemView.findViewById(R.id.titleText)
        val descriptionText: TextView = itemView.findViewById(R.id.descriptionText)
        val locationText: TextView = itemView.findViewById(R.id.locationText)
        val deleteButton: TextView = itemView.findViewById(R.id.deleteButton)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReminderViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_reminder, parent, false)
        return ReminderViewHolder(view)
    }

    override fun onBindViewHolder(holder: ReminderViewHolder, position: Int) {
        val reminder = reminders[position]

        holder.titleText.text = reminder.title
        holder.descriptionText.text = reminder.description
        holder.locationText.text = String.format("📍 %.4f, %.4f (радиус: %s)",
            reminder.latitude, reminder.longitude, getFormattedRadius(reminder.radius))

        holder.cardView.setOnClickListener {
            onItemClick(reminder)
        }

        holder.deleteButton.setOnClickListener {
            onDeleteClick(reminder)
        }

        if (!reminder.isActive) {
            holder.cardView.alpha = 0.5f
        } else {
            holder.cardView.alpha = 1.0f
        }
    }

    override fun getItemCount() = reminders.size

    fun updateReminders(newReminders: List<Reminder>) {
        reminders = newReminders
        notifyDataSetChanged()
    }
}