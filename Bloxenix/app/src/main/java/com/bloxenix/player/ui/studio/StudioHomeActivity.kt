package com.bloxenix.player.ui.studio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bloxenix.player.R
import com.bloxenix.player.data.model.StudioGame
import com.bloxenix.player.data.repository.StudioRepository
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.studio.editor.EditorActivity
import com.bloxenix.player.util.Constants
import java.io.File

class StudioHomeActivity : BaseActivity() {

    private lateinit var rvDrafts: RecyclerView
    private lateinit var rvPublished: RecyclerView
    private lateinit var draftsAdapter: StudioGameAdapter
    private lateinit var publishedAdapter: StudioGameAdapter

    private lateinit var btnCategoryFilter: Button

    private val filterModes = listOf(
        "GAME" to "Category: Games ▾",
        "ACCESSORY" to "Category: Accessories ▾",
        "EMOTE" to "Category: Emotes ▾"
    )
    private var filterIndex = 0

    private val importBxwFileLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            importBxwFileFromUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_studio_home)

        bindViews()
        setupCategoryFilter()
        setupRecyclerViews()
        setupActions()
    }

    override fun onResume() {
        super.onResume()
        loadMyGames()
    }

    private fun bindViews() {
        findViewById<View>(R.id.btnCloseStudio)?.setOnClickListener { finish() }

        btnCategoryFilter = findViewById(R.id.btnCategoryFilter)
        rvDrafts = findViewById(R.id.rvStudioDrafts)
        rvPublished = findViewById(R.id.rvStudioPublished)
    }

    private fun setupCategoryFilter() {
        updateCategoryFilterUI()
        btnCategoryFilter.setOnClickListener {
            filterIndex = (filterIndex + 1) % filterModes.size
            updateCategoryFilterUI()
            loadMyGames()
        }
    }

    private fun updateCategoryFilterUI() {
        btnCategoryFilter.text = filterModes[filterIndex].second
    }

    private fun currentFilter(): String = filterModes[filterIndex].first

    private fun setupRecyclerViews() {
        rvDrafts.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvPublished.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)

        draftsAdapter = StudioGameAdapter(
            emptyList(),
            onOpen = { game -> openEditorForGame(game) },
            onDelete = { game -> deleteGame(game) },
            onUnpublish = { game -> unpublishGame(game) },
            onExport = { game -> exportGame(game) }
        )
        publishedAdapter = StudioGameAdapter(
            emptyList(),
            onOpen = { game -> openEditorForGame(game) },
            onDelete = { game -> deleteGame(game) },
            onUnpublish = { game -> unpublishGame(game) },
            onExport = { game -> exportGame(game) }
        )

        rvDrafts.adapter = draftsAdapter
        rvPublished.adapter = publishedAdapter
    }

    private fun setupActions() {
        findViewById<Button>(R.id.btnCreateNewGame)?.setOnClickListener { createNewGame() }
        findViewById<Button>(R.id.btnImportGame)?.setOnClickListener { importBxwFileLauncher.launch("*/*") }
    }

    private fun loadMyGames() {
        val uid = SessionManager.currentUserId() ?: return
        val currentFilterType = currentFilter()
        StudioRepository.getMyGames(uid,
            onSuccess = { drafts, published ->
                val filteredDrafts = drafts.filter { it.creationType == currentFilterType }
                val filteredPublished = published.filter { it.creationType == currentFilterType }

                draftsAdapter.submitList(filteredDrafts)
                publishedAdapter.submitList(filteredPublished)
            },
            onError = {
                draftsAdapter.submitList(emptyList())
                publishedAdapter.submitList(emptyList())
            }
        )
    }

    private fun createNewGame() {
        val uid = SessionManager.currentUserId() ?: return
        StudioRepository.createNewGame(uid,
            onSuccess = { newGameId ->
                val intent = Intent(this, EditorActivity::class.java).apply {
                    putExtra(Constants.EXTRA_GAME_ID, newGameId)
                }
                startActivity(intent)
            },
            onError = { error ->
                android.util.Log.e("StudioHomeActivity", "World creation failed: $error")
                Toast.makeText(this, "Failed to create new game: $error", Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun openEditorForGame(game: StudioGame) {
        val intent = Intent(this, EditorActivity::class.java).apply {
            putExtra(Constants.EXTRA_GAME_ID, game.id)
        }
        startActivity(intent)
    }

    private fun deleteGame(game: StudioGame) {
        StudioRepository.deleteGame(game.id,
            onSuccess = {
                Toast.makeText(this, "Game deleted", Toast.LENGTH_SHORT).show()
                loadMyGames()
            },
            onError = { err ->
                Toast.makeText(this, "Error deleting game: $err", Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun unpublishGame(game: StudioGame) {
        StudioRepository.unpublishGame(game.id) {
            Toast.makeText(this, "Game unpublished", Toast.LENGTH_SHORT).show()
            loadMyGames()
        }
    }

    private fun exportGame(game: StudioGame) {
        StudioRepository.exportGameBundle(game.id,
            onSuccess = { json ->
                saveBxwFileToStorage(game.name, json)
            },
            onError = { err ->
                Toast.makeText(this, "Error exporting game: $err", Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun saveBxwFileToStorage(gameName: String, jsonContent: String) {
        try {
            val sanitizeName = gameName.replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { "world" }
            val fileName = "$sanitizeName.bxw"
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val file = File(downloadsDir, fileName)
            file.writeText(jsonContent)

            Toast.makeText(this, "Exported to Downloads/$fileName", Toast.LENGTH_LONG).show()
        } catch (_: Throwable) {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = android.content.ClipData.newPlainText("World JSON", jsonContent)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, "Exported to clipboard!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun importBxwFileFromUri(uri: Uri) {
        try {
            val inputStream = contentResolver.openInputStream(uri) ?: return
            val jsonStr = inputStream.bufferedReader().use { it.readText() }
            if (jsonStr.isNotBlank()) {
                importWorldJson(jsonStr)
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Error reading .bxw file: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun importWorldJson(jsonStr: String) {
        val uid = SessionManager.currentUserId() ?: return
        StudioRepository.importGameBundle(uid, jsonStr,
            onSuccess = { newGameId ->
                if (newGameId.isNotEmpty()) {
                    val intent = Intent(this, EditorActivity::class.java).apply {
                        putExtra(Constants.EXTRA_GAME_ID, newGameId)
                    }
                    startActivity(intent)
                }
            },
            onError = { err ->
                Toast.makeText(this, "Failed to import world: $err", Toast.LENGTH_SHORT).show()
            }
        )
    }
}
