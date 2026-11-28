package com.bloxenix.player.ui.nointernet

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.local.DownloadedGamesManager
import com.bloxenix.player.data.model.Game
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.util.NetworkUtils

class NoInternetActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var isRetrying = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_no_internet)

        val containerMessage = findViewById<View>(R.id.containerMessage)
        val containerOfflineList = findViewById<View>(R.id.containerOfflineList)
        val tvOfflineEmpty = findViewById<TextView>(R.id.tvOfflineEmpty)
        val rvOfflineGames = findViewById<RecyclerView>(R.id.rvOfflineGames)
        val btnRetry = findViewById<Button>(R.id.btnRetry)
        val btnPlayOffline = findViewById<Button>(R.id.btnPlayOffline)
        val btnBackToMessage = findViewById<Button>(R.id.btnBackToMessage)

        rvOfflineGames?.layoutManager = LinearLayoutManager(this)

        btnRetry?.setOnClickListener {
            start5AttemptRetry()
        }

        btnPlayOffline?.setOnClickListener {
            val games = DownloadedGamesManager.getDownloadedGames(this)
            containerMessage?.visibility = View.GONE
            containerOfflineList?.visibility = View.VISIBLE

            if (games.isEmpty()) {
                tvOfflineEmpty?.visibility = View.VISIBLE
                rvOfflineGames?.visibility = View.GONE
            } else {
                tvOfflineEmpty?.visibility = View.GONE
                rvOfflineGames?.visibility = View.VISIBLE
                rvOfflineGames?.adapter = OfflineGamesAdapter(games) { game ->
                    Toast.makeText(this, getString(R.string.loading_offline_game, game.name), Toast.LENGTH_SHORT).show()
                }
            }
        }

        btnBackToMessage?.setOnClickListener {
            containerOfflineList?.visibility = View.GONE
            containerMessage?.visibility = View.VISIBLE
        }
    }

    private fun start5AttemptRetry() {
        if (isRetrying) return
        isRetrying = true
        attemptRetry(1)
    }

    private fun attemptRetry(attempt: Int) {
        Toast.makeText(this, "Reconnecting (Attempt #$attempt)...", Toast.LENGTH_SHORT).show()
        if (NetworkUtils.isInternetAvailable(this)) {
            isRetrying = false
            val destination = if (SessionManager.isLoggedIn(this)) {
                "com.bloxenix.player.ui.main.MainActivity"
            } else {
                "com.bloxenix.player.ui.auth.AuthActivity"
            }
            try {
                val clazz = Class.forName(destination)
                startActivity(Intent(this, clazz))
                finish()
            } catch (_: ClassNotFoundException) {
                Toast.makeText(this, "Screen not available yet", Toast.LENGTH_SHORT).show()
            }
        } else {
            if (attempt < 5) {
                handler.postDelayed({ attemptRetry(attempt + 1) }, 1000L)
            } else {
                isRetrying = false
                Toast.makeText(this, "Failed to connect to Servers after 5 attempts", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private class OfflineGamesAdapter(
        private val games: List<Game>,
        private val onGameClick: (Game) -> Unit
    ) : RecyclerView.Adapter<OfflineGamesAdapter.ViewHolder>() {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvName: TextView = view.findViewById(R.id.tvOfflineGameName)
            val tvAuthor: TextView = view.findViewById(R.id.tvOfflineGameAuthor)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_offline_game, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val game = games[position]
            holder.tvName.text = game.name
            holder.tvAuthor.text = game.authorUsername.ifEmpty { "Bloxenix" }
            holder.itemView.setOnClickListener { onGameClick(game) }
        }

        override fun getItemCount(): Int = games.size
    }
}
