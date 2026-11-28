package com.bloxenix.player.ui.admin

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.asDateMillis
import com.google.gson.JsonObject
import java.text.SimpleDateFormat
import java.util.*

class ReportAdapter(
    private var reports: List<JsonObject>,
    private val onViewRecording: (String) -> Unit,
    private val onDismiss: (String) -> Unit
) : RecyclerView.Adapter<ReportAdapter.ReportViewHolder>() {

    inner class ReportViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val reason: TextView = view.findViewById(R.id.tvReportReason)
        val detail: TextView = view.findViewById(R.id.tvReportDetail)
        val reporter: TextView = view.findViewById(R.id.tvReportReporter)
        val date: TextView = view.findViewById(R.id.tvReportDate)
        val btnPlay: ImageButton = view.findViewById(R.id.btnViewRecording)
        val btnDismiss: ImageButton = view.findViewById(R.id.btnDismissReport)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReportViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_report_card, parent, false)
        return ReportViewHolder(view)
    }

    override fun onBindViewHolder(holder: ReportViewHolder, position: Int) {
        val doc = reports[position]
        val id = doc.get("id")?.asString ?: ""
        val reason = doc.get("reason")?.asString ?: "Other"
        holder.reason.text = reason

        holder.detail.text = doc.get("description")?.asString ?: ""
        val reporterId = doc.get("reporterId")?.asString ?: ""
        holder.reporter.text = "Reported by: $reporterId"

        val timestamp = doc.get("createdAt")?.asDateMillis() ?: 0L
        val sdf = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
        holder.date.text = sdf.format(Date(timestamp))

        holder.btnPlay.setOnClickListener { onViewRecording(id) }
        holder.btnDismiss.setOnClickListener { onDismiss(id) }
    }

    override fun getItemCount(): Int = reports.size

    fun submitList(newReports: List<JsonObject>) {
        reports = newReports
        notifyDataSetChanged()
    }
}
