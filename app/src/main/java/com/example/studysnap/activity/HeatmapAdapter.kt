package com.example.studysnap.activity

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.example.studysnap.R
import com.google.android.material.card.MaterialCardView
import java.text.SimpleDateFormat
import java.util.Locale

data class HeatmapDay(
    val date: String,
    val count: Int
)

class HeatmapAdapter(
    private var daysList: List<HeatmapDay>
) : RecyclerView.Adapter<HeatmapAdapter.HeatmapViewHolder>() {

    class HeatmapViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cardCell: MaterialCardView = itemView.findViewById(R.id.cardHeatmapCell)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HeatmapViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_heatmap, parent, false)
        return HeatmapViewHolder(view)
    }

    override fun onBindViewHolder(holder: HeatmapViewHolder, position: Int) {
        val day = daysList[position]

        // Cap visually for intensity, but real count remains for tooltip
        val visualCount = Math.min(day.count, 10)
        
        // Color intensity based on activity count
        val colorHex = when {
            visualCount == 0 -> "#EBEDF0" // gray
            visualCount in 1..2 -> "#9BE9A8" // light green
            visualCount in 3..5 -> "#40C463" // medium green
            visualCount >= 6 -> "#216E39" // dark green
            else -> "#EBEDF0"
        }
        holder.cardCell.setCardBackgroundColor(Color.parseColor(colorHex))

        val formatInput = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply { timeZone = java.util.TimeZone.getDefault() }
        val todayStr = formatInput.format(java.util.Date())
        if (day.date == todayStr) {
            holder.cardCell.strokeWidth = 4
            holder.cardCell.setStrokeColor(Color.parseColor("#3B82F6")) // Highlight with blue outline
        } else {
            holder.cardCell.strokeWidth = 0
            holder.cardCell.setStrokeColor(Color.TRANSPARENT)
        }

        holder.itemView.setOnClickListener {
            val formatInputStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply { timeZone = java.util.TimeZone.getDefault() }
            val formatOutput = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH).apply { timeZone = java.util.TimeZone.getDefault() }
            val dateStr = try {
                val d = formatInputStr.parse(day.date)
                if (d != null) formatOutput.format(d) else day.date
            } catch (e: Exception) {
                day.date
            }
            val activityText = if (day.count == 0) "No activity" else "${day.count} activities"
            Toast.makeText(holder.itemView.context, "$dateStr – $activityText", Toast.LENGTH_SHORT).show()
        }
    }

    override fun getItemCount(): Int = daysList.size

    fun updateData(newList: List<HeatmapDay>) {
        val diffCallback = HeatmapDiffCallback(daysList, newList)
        val diffResult = androidx.recyclerview.widget.DiffUtil.calculateDiff(diffCallback)
        daysList = ArrayList(newList)
        diffResult.dispatchUpdatesTo(this)
    }

    private class HeatmapDiffCallback(
        private val oldList: List<HeatmapDay>,
        private val newList: List<HeatmapDay>
    ) : androidx.recyclerview.widget.DiffUtil.Callback() {
        override fun getOldListSize(): Int = oldList.size
        override fun getNewListSize(): Int = newList.size

        override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldList[oldItemPosition].date == newList[newItemPosition].date
        }

        override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldList[oldItemPosition] == newList[newItemPosition]
        }
    }
}
