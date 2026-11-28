package com.bloxenix.player.ui.studio

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.StudioGame
import com.bloxenix.player.util.Constants
import com.bumptech.glide.Glide

class StudioGameAdapter(
    private var games: List<StudioGame>,
    private val onOpen: (StudioGame) -> Unit,
    private val onDelete: (StudioGame) -> Unit,
    private val onUnpublish: (StudioGame) -> Unit,
    private val onExport: (StudioGame) -> Unit
) : RecyclerView.Adapter<StudioGameAdapter.GameViewHolder>() {

    inner class GameViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.ivStudioGameIcon)
        val name: TextView = view.findViewById(R.id.tvStudioGameName)
        val stats: TextView = view.findViewById(R.id.tvStudioGameStats)
        val status: TextView = view.findViewById(R.id.tvStudioGameStatus)
        val menuButton: ImageButton = view.findViewById(R.id.btnStudioGameMenu)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GameViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_studio_game_card, parent, false)
        return GameViewHolder(view)
    }

    override fun onBindViewHolder(holder: GameViewHolder, position: Int) {
        val game = games[position]

        Glide.with(holder.itemView.context).load(game.iconUrl).into(holder.icon)
        holder.name.text = game.name
        holder.stats.text = "${game.visits} visits · ★ ${String.format(java.util.Locale.US, "%.1f", game.averageRating())}"

        if (game.published && !game.isPrivate) {
            holder.status.text = "Public"
            holder.status.setTextColor(holder.itemView.context.getColor(R.color.online_green))
        } else {
            holder.status.text = "Private"
            holder.status.setTextColor(holder.itemView.context.getColor(R.color.bloxenix_red))
        }

        holder.itemView.setOnClickListener { onOpen(game) }

        holder.menuButton.setOnClickListener { anchor ->
            val context = anchor.context
            val options = mutableListOf<Pair<String, () -> Unit>>()
            options.add("Edit game" to {
                val intent = android.content.Intent(context, GameSettingsActivity::class.java)
                intent.putExtra(Constants.EXTRA_GAME_ID, game.id)
                context.startActivity(intent)
            })
            options.add("Export game" to { onExport(game) })
            if (game.published) {
                options.add("Unpublish" to { onUnpublish(game) })
            } else {
                options.add("Delete game" to { onDelete(game) })
            }
            com.bloxenix.player.ui.custom.CustomMenuDialog(context, game.name, options).show()
        }
    }

    override fun getItemCount(): Int = games.size

    fun submitList(newGames: List<StudioGame>) {
        games = newGames
        notifyDataSetChanged()
    }
}