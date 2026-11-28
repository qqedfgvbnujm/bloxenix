package com.bloxenix.player.ui.main.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.Game
import com.bloxenix.player.ui.custom.CustomMenuDialog
import com.bumptech.glide.Glide

class GameAdapter(
    private var games: List<Game>,
    private val onGameClick: (Game) -> Unit,
    private val onFavorite: (Game) -> Unit,
    private val onReport: (Game) -> Unit,
    private val onDontRecommend: (Game) -> Unit,
    private val onDownloadGame: ((Game) -> Unit)? = null,
    private val onDelete: ((Game) -> Unit)? = null
) : RecyclerView.Adapter<GameAdapter.GameViewHolder>() {

    inner class GameViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivGameIcon)
        val tvName: TextView = view.findViewById(R.id.tvGameName)
        val tvAuthor: TextView = view.findViewById(R.id.tvGameAuthor)
        val tvLikesDislikes: TextView = view.findViewById(R.id.tvGameLikesDislikes)
        val tvPlayers: TextView = view.findViewById(R.id.tvGamePlayers)
        val btnMenu: ImageButton = view.findViewById(R.id.btnGameMenu)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GameViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_game_card, parent, false)
        return GameViewHolder(view)
    }

    override fun onBindViewHolder(holder: GameViewHolder, position: Int) {
        val game = games[position]

        Glide.with(holder.itemView.context)
            .load(game.iconUrl.ifEmpty { game.previewUrl })
            .placeholder(R.color.background_card)
            .centerCrop()
            .into(holder.ivIcon)

        holder.tvName.text = game.name
        holder.tvAuthor.text = if (game.authorUsername.isNotBlank()) "by ${game.authorUsername}" else "by Bloxenix"

        holder.tvLikesDislikes.text = game.formattedRating()

        val playing = if (game.maxPlayersPerServer > 0) (game.visits % game.maxPlayersPerServer).toInt() else 0
        holder.tvPlayers.text = "$playing playing"

        holder.itemView.setOnClickListener { onGameClick(game) }

        holder.btnMenu.setOnClickListener { anchor ->
            val context = anchor.context
            val options = mutableListOf<Pair<String, () -> Unit>>()
            options.add("Favorite" to { onFavorite(game) })
            options.add("Report" to { onReport(game) })
            options.add("Don't recommend this" to { onDontRecommend(game) })
            if (game.allowDownload && onDownloadGame != null) {
                options.add("Download game" to { onDownloadGame.invoke(game) })
            }
            if (onDelete != null) {
                options.add("Delete" to { onDelete.invoke(game) })
            }
            CustomMenuDialog(context, game.name, options).show()
        }
    }

    override fun getItemCount(): Int = games.size

    fun submitList(newGames: List<Game>) {
        games = newGames
        notifyDataSetChanged()
    }
}
