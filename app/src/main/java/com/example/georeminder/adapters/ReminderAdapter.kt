package com.example.georeminder.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import com.example.georeminder.R
import com.example.georeminder.data.Reminder

class ReminderAdapter(
    private var reminders: List<Reminder>,
    private val onItemClick: (Reminder) -> Unit,
    private val onDeleteClick: (Reminder) -> Unit
) : RecyclerView.Adapter<ReminderAdapter.ReminderViewHolder>() {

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
        holder.locationText.text = String.format("📍 %.4f, %.4f (радиус: %.0fм)",
            reminder.latitude, reminder.longitude, reminder.radius)

        holder.cardView.setOnClickListener {
            onItemClick(reminder)
        }

        holder.deleteButton.setOnClickListener {
            onDeleteClick(reminder)
        }

        // Визуальное отличие неактивных напоминаний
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