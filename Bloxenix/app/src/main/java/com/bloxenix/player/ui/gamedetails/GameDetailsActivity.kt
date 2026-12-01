package com.bloxenix.player.ui.gamedetails

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import android.widget.ImageView
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.Game
import com.bloxenix.player.data.model.User
import com.bloxenix.player.data.repository.GameRepository
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.achievements.AchievementsActivity
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.ui.gameloading.GameLoadingActivity
import com.bloxenix.player.ui.monetization.GamePassesActivity
import com.bloxenix.player.ui.servers.ActiveServersActivity
import com.bloxenix.player.util.Constants
import com.bloxenix.player.util.formatBloxys

class GameDetailsActivity : BaseActivity() {

    private var gameState = mutableStateOf<Game?>(null)
    private var currentUserState = mutableStateOf<User?>(null)

    private fun extractGameId(intent: Intent?): String? {
        return com.bloxenix.player.util.DeepLinkUtils.extractGameId(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val gameId = extractGameId(intent) ?: run {
            finish()
            return
        }

        setContent {
            com.bloxenix.player.util.BloxenixTheme {
                GameDetailsScreen(
                    game = gameState.value,
                    currentUser = currentUserState.value,
                    onClose = { finish() },
                    onPlay = {
                        val loadedGame = gameState.value
                        val user = currentUserState.value
                        if (loadedGame != null && user != null && !loadedGame.isAccessibleToUser(user)) {
                            Toast.makeText(this, "This game is exclusive to the ${loadedGame.ageCategory} category.", Toast.LENGTH_SHORT).show()
                        } else {
                            val intent = Intent(this, GameLoadingActivity::class.java)
                            intent.putExtra(Constants.EXTRA_GAME_ID, gameId)
                            startActivity(intent)
                        }
                    },
                    onUnlockGame = { game, user ->
                        promptUnlockGame(game, user)
                    },
                    onUseTicket = { game, user ->
                        useTicketToJoin(game, user)
                    },
                    onBuyTicket = { game, user ->
                        buyTicketForGame(game, user)
                    },
                    onActiveServers = {
                        val intent = Intent(this, ActiveServersActivity::class.java)
                        intent.putExtra(Constants.EXTRA_GAME_ID, gameId)
                        startActivity(intent)
                    },
                    onGamePasses = {
                        val intent = Intent(this, GamePassesActivity::class.java)
                        intent.putExtra(Constants.EXTRA_GAME_ID, gameId)
                        startActivity(intent)
                    },
                    onAchievements = {
                        val intent = Intent(this, AchievementsActivity::class.java)
                        intent.putExtra(Constants.EXTRA_GAME_ID, gameId)
                        startActivity(intent)
                    }
                )
            }
        }

        loadData(gameId)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val gameId = extractGameId(intent)
        if (!gameId.isNullOrBlank()) {
            loadData(gameId)
        }
    }

    private fun loadData(gameId: String) {
        SessionManager.getCurrentUserProfile(forceRefresh = true) { u ->
            runOnUiThread { currentUserState.value = u }
        }

        GameRepository.getGameById(
            gameId,
            onSuccess = { loadedGame ->
                runOnUiThread {
                    if (loadedGame == null) {
                        Toast.makeText(this, "Game not found", Toast.LENGTH_SHORT).show()
                        finish()
                        return@runOnUiThread
                    }
                    gameState.value = loadedGame
                }
            },
            onError = { message ->
                runOnUiThread {
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        )
    }

    private fun promptUnlockGame(game: Game, user: User) {
        val price = game.payToJoinPrice
        AppCustomDialog(
            context = this,
            title = "Unlock ${game.name}",
            message = "Pay ${price.formatBloxys()} Bloxys to unlock this game? Once paid, you will have permanent access to this game (including private servers) and never need to pay again.",
            positiveText = "Unlock for ${price.formatBloxys()} Bl",
            negativeText = "Cancel",
            onPositive = {
                if (!user.isBloxysUnlimited && user.bloxys < price) {
                    Toast.makeText(this, "Not enough Bloxys!", Toast.LENGTH_SHORT).show()
                    return@AppCustomDialog
                }
                val newUnlocked = user.unlockedGameIds.orEmpty().toMutableList()
                if (!newUnlocked.contains(game.id)) {
                    newUnlocked.add(game.id)
                }
                val updates = mutableMapOf<String, Any>(
                    "unlockedGameIds" to newUnlocked
                )
                if (!user.isBloxysUnlimited) {
                    updates["bloxys"] = user.bloxys - price
                }
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, user.id, updates, {
                    SessionManager.clearCache()
                    Toast.makeText(this, "Game unlocked successfully!", Toast.LENGTH_SHORT).show()
                    loadData(game.id)
                }, { err ->
                    Toast.makeText(this, "Failed to unlock: $err", Toast.LENGTH_SHORT).show()
                })
            }
        ).show()
    }

    private fun useTicketToJoin(game: Game, user: User) {
        val currentTickets = user.gameTickets.orEmpty()[game.id] ?: 0
        if (currentTickets <= 0) {
            Toast.makeText(this, "No tickets available for this game!", Toast.LENGTH_SHORT).show()
            return
        }
        val newTicketsMap = user.gameTickets.orEmpty().toMutableMap()
        newTicketsMap[game.id] = currentTickets - 1
        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, user.id, mapOf("gameTickets" to newTicketsMap), {
            SessionManager.clearCache()
            Toast.makeText(this, "Ticket used! Starting game...", Toast.LENGTH_SHORT).show()
            val intent = Intent(this, GameLoadingActivity::class.java)
            intent.putExtra(Constants.EXTRA_GAME_ID, game.id)
            startActivity(intent)
        }, { err ->
            Toast.makeText(this, "Failed: $err", Toast.LENGTH_SHORT).show()
        })
    }

    private fun buyTicketForGame(game: Game, user: User) {
        val price = game.ticketPriceBloxys
        AppCustomDialog(
            context = this,
            title = "Buy Game Ticket",
            message = "Buy 1 ticket for ${price.formatBloxys()} Bloxys?",
            positiveText = "Buy Ticket",
            negativeText = "Cancel",
            onPositive = {
                if (!user.isBloxysUnlimited && user.bloxys < price) {
                    Toast.makeText(this, "Not enough Bloxys!", Toast.LENGTH_SHORT).show()
                    return@AppCustomDialog
                }
                val currentTickets = user.gameTickets[game.id] ?: 0
                val newTicketsMap = user.gameTickets.toMutableMap()
                newTicketsMap[game.id] = currentTickets + 1

                val updates = mutableMapOf<String, Any>(
                    "gameTickets" to newTicketsMap
                )
                if (!user.isBloxysUnlimited) {
                    updates["bloxys"] = user.bloxys - price
                }
                FirebaseClient.updateRecord(Constants.COLLECTION_USERS, user.id, updates, {
                    SessionManager.clearCache()
                    Toast.makeText(this, "Ticket purchased!", Toast.LENGTH_SHORT).show()
                    loadData(game.id)
                }, { err ->
                    Toast.makeText(this, "Failed to buy ticket: $err", Toast.LENGTH_SHORT).show()
                })
            }
        ).show()
    }
}

@Composable
fun GameDetailsScreen(
    game: Game?,
    currentUser: User?,
    onClose: () -> Unit,
    onPlay: () -> Unit,
    onUnlockGame: (Game, User) -> Unit,
    onUseTicket: (Game, User) -> Unit,
    onBuyTicket: (Game, User) -> Unit,
    onActiveServers: () -> Unit,
    onGamePasses: () -> Unit,
    onAchievements: () -> Unit
) {
    val isOwnerOrAdmin = game != null && currentUser != null && (game.authorId == currentUser.id || currentUser.isAdmin)
    val isUnlocked = isOwnerOrAdmin || (game != null && currentUser != null && (currentUser.unlockedGameIds ?: emptyList()).contains(game.id))
    val isPayToJoinLocked = game != null && game.payToJoin && !isUnlocked

    val ticketCount = if (game != null && currentUser != null) (currentUser.gameTickets.orEmpty()[game.id] ?: 0) else 0

    var showBxAiDialog by remember { mutableStateOf(false) }
    var aiQuery by remember { mutableStateOf("") }
    var aiResponse by remember { mutableStateOf("") }
    var isAiLoading by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colorResource(R.color.background_primary)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colorResource(R.color.background_card)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.mipmap.ic_launcher),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                        text = game?.name ?: "Game Details",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.text_primary)
                    )
                }

                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (game == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    val shots = remember(game) {
                        val list = game.screenshots.orEmpty().filter { it.isNotBlank() }.toMutableList()
                        val preview = game.previewUrl.orEmpty()
                        if (list.isEmpty() && preview.isNotBlank()) {
                            list.add(preview)
                        }
                        list
                    }

                    if (shots.isNotEmpty()) {
                        Text(
                            text = "Screenshots",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorResource(R.color.text_secondary),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            shots.forEach { url ->
                                Card(
                                    modifier = Modifier
                                        .width(220.dp)
                                        .height(124.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(colorResource(R.color.background_card)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AndroidView(
                                            modifier = Modifier.fillMaxSize(),
                                            factory = { viewContext ->
                                                ImageView(viewContext).apply {
                                                    scaleType = ImageView.ScaleType.CENTER_CROP
                                                    layoutParams = ViewGroup.LayoutParams(
                                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                                        ViewGroup.LayoutParams.MATCH_PARENT
                                                    )
                                                    com.bumptech.glide.Glide.with(viewContext)
                                                        .load(url)
                                                        .placeholder(R.mipmap.ic_launcher)
                                                        .error(R.mipmap.ic_launcher)
                                                        .into(this)
                                                }
                                            },
                                            update = { imageView ->
                                                com.bumptech.glide.Glide.with(imageView)
                                                    .load(url)
                                                    .placeholder(R.mipmap.ic_launcher)
                                                    .error(R.mipmap.ic_launcher)
                                                    .into(imageView)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.surface_elevated))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "By ${game.authorUsername.orEmpty().ifBlank { "Bloxenix Author" }}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = colorResource(R.color.gold_bloxys)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = game.description.orEmpty().ifBlank { "No description provided for this game." },
                                fontSize = 14.sp,
                                color = colorResource(R.color.text_primary)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.surface_elevated))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Game Rating: ${game.formattedRating()}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = colorResource(R.color.gold_bloxys)
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            var userRatingValue by remember(game) { mutableStateOf((game.ratings ?: emptyMap())[currentUser?.id ?: ""] ?: 5.0) }
                            Text(
                                text = "Your Rating: ★ ${String.format(java.util.Locale.US, "%.1f", userRatingValue)} / 10.0",
                                fontSize = 14.sp,
                                color = colorResource(R.color.text_primary)
                            )
                            Slider(
                                value = userRatingValue.toFloat(),
                                onValueChange = { userRatingValue = (Math.round(it * 2.0) / 2.0).toDouble() },
                                valueRange = 0f..10f,
                                steps = 19,
                                colors = SliderDefaults.colors(
                                    thumbColor = colorResource(R.color.gold_bloxys),
                                    activeTrackColor = colorResource(R.color.gold_bloxys)
                                )
                            )
                            Button(
                                onClick = {
                                    if (currentUser != null) {
                                        GameRepository.submitRating(game.id, currentUser.id, userRatingValue, onSuccess = {
                                            Toast.makeText(context, "Rating submitted: ${String.format(java.util.Locale.US, "%.1f", userRatingValue)} ★", Toast.LENGTH_SHORT).show()
                                        }, onError = {})
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colorResource(R.color.gold_bloxys), contentColor = Color.Black)
                            ) {
                                Text("Submit Rating (0.0 - 10.0 Stars)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    if (isPayToJoinLocked && currentUser != null) {
                        Button(
                            onClick = { onUnlockGame(game, currentUser) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorResource(R.color.gold_bloxys),
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("🔒 Pay ${game.payToJoinPrice.formatBloxys()} Bloxys to unlock this game", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }

                        if (game.allowJoiningWithTickets) {
                            Spacer(modifier = Modifier.height(10.dp))

                            if (ticketCount > 0) {
                                Button(
                                    onClick = { onUseTicket(game, currentUser) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("🎟 Join with Ticket ($ticketCount left)", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            if (game.payForTickets) {
                                Button(
                                    onClick = { onBuyTicket(game, currentUser) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colorResource(R.color.background_card),
                                        contentColor = colorResource(R.color.gold_bloxys)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("🎟 Buy Ticket for ${game.ticketPriceBloxys.formatBloxys()} Bloxys", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    } else {
                        Button(
                            onClick = onPlay,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("▶ Play game", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    Button(
                        onClick = { showBxAiDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorResource(R.color.surface_elevated),
                            contentColor = colorResource(R.color.gold_bloxys)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("🤖 BxAI Game Assistant", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = onActiveServers,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorResource(R.color.background_card),
                            contentColor = colorResource(R.color.text_primary)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Active servers", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = onAchievements,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorResource(R.color.background_card),
                            contentColor = colorResource(R.color.text_primary)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Achievements", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = onGamePasses,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorResource(R.color.background_card),
                            contentColor = colorResource(R.color.text_primary)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Gamepasses", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (showBxAiDialog && game != null) {
            AlertDialog(
                onDismissRequest = { showBxAiDialog = false },
                title = { Text("BxAI Game Assistant", color = colorResource(R.color.gold_bloxys)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Ask BxAI anything about ${game.name}:", fontSize = 13.sp, color = colorResource(R.color.text_secondary))
                        OutlinedTextField(
                            value = aiQuery,
                            onValueChange = { aiQuery = it },
                            placeholder = { Text("How do I play / secrets?") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (isAiLoading) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                        }
                        if (aiResponse.isNotBlank()) {
                            Text(aiResponse, fontSize = 13.sp, color = colorResource(R.color.text_primary))
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (aiQuery.isNotBlank()) {
                            isAiLoading = true
                            val formattedPrompt = com.bloxenix.player.util.GroqApiClient.buildGameDetailsPrompt(context, game, aiQuery)
                            com.bloxenix.player.util.GroqApiClient.askGroq(context, formattedPrompt, onSuccess = { text ->
                                isAiLoading = false
                                aiResponse = text
                            }, onError = { err ->
                                isAiLoading = false
                                aiResponse = "Error: $err"
                            })
                        }
                    }) {
                        Text("Ask BxAI")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showBxAiDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }
    }
}
