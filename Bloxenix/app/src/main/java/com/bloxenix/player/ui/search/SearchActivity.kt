package com.bloxenix.player.ui.search

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.Game
import com.bloxenix.player.data.model.User
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.gamedetails.GameDetailsActivity
import com.bloxenix.player.ui.profile.ProfileActivity
import com.bloxenix.player.util.Constants

class SearchActivity : BaseActivity() {

    private var queryState = mutableStateOf("")
    private var gamesState = mutableStateOf<List<Game>>(emptyList())
    private var usersState = mutableStateOf<List<User>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            com.bloxenix.player.util.BloxenixTheme {
                SearchScreen(
                    query = queryState.value,
                    games = gamesState.value,
                    users = usersState.value,
                    onQueryChange = {
                        queryState.value = it
                        performSearch(it.trim())
                    },
                    onClose = { finish() },
                    onGameClick = { game -> openGameDetails(game) },
                    onUserClick = { user -> openProfile(user.id) }
                )
            }
        }

        loadGlobalLeaderboards()
    }

    private fun loadGlobalLeaderboards() {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_USERS,
            sort = "-experience",
            perPage = 10,
            onSuccess = { items ->
                val topUsers = items.mapNotNull { FirebaseClient.gson.fromJson(it, User::class.java) }
                usersState.value = topUsers
            },
            onError = {}
        )
    }

    private fun performSearch(query: String) {
        if (query.isEmpty()) {
            gamesState.value = emptyList()
            loadGlobalLeaderboards()
            return
        }

        com.bloxenix.player.data.repository.GameRepository.getAllGames(
            onSuccess = { all ->
                val localMatches = all.filter {
                    it.name.contains(query, ignoreCase = true) || it.description.contains(query, ignoreCase = true)
                }
                gamesState.value = localMatches
            },
            onError = {}
        )

        SessionManager.getCurrentUserProfile(this) { currentUser ->
            FirebaseClient.getRecordsList(
                collection = Constants.COLLECTION_WORLDS,
                filter = "published = true && (name ~ '$query' || description ~ '$query')",
                perPage = 20,
                onSuccess = { items ->
                    val remoteGames = items.mapNotNull { FirebaseClient.gson.fromJson(it, Game::class.java) }
                    val accessible = remoteGames.filter { it.isAccessibleToUser(currentUser) }
                    val combined = (gamesState.value + accessible).distinctBy { it.id }
                    gamesState.value = combined
                },
                onError = {}
            )
        }

        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_USERS,
            filter = "isPrivateAccount = false && (username ~ '$query' || nickname ~ '$query')",
            perPage = 20,
            onSuccess = { items ->
                val fetched = items.mapNotNull { FirebaseClient.gson.fromJson(it, User::class.java) }
                if (fetched.isNotEmpty()) {
                    usersState.value = fetched
                } else {
                    usersState.value = usersState.value.filter {
                        it.username.contains(query, ignoreCase = true) || it.nickname.contains(query, ignoreCase = true)
                    }
                }
            },
            onError = {}
        )
    }

    private fun openGameDetails(game: Game) {
        val intent = Intent(this, GameDetailsActivity::class.java)
        intent.putExtra(Constants.EXTRA_GAME_ID, game.id)
        startActivity(intent)
    }

    private fun openProfile(userId: String) {
        val intent = Intent(this, ProfileActivity::class.java)
        intent.putExtra("extra_profile_user_id", userId)
        startActivity(intent)
    }
}

@Composable
fun SearchScreen(
    query: String,
    games: List<Game>,
    users: List<User>,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onGameClick: (Game) -> Unit,
    onUserClick: (User) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = colorResource(R.color.text_primary),
                    modifier = Modifier
                        .size(26.dp)
                        .padding(end = 4.dp)
                )

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = "Search",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary),
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                        contentDescription = "Close",
                        tint = colorResource(R.color.text_primary)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text("Search games or users") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (games.isNotEmpty()) {
                    item {
                        Text(
                            text = "Games",
                            fontWeight = FontWeight.Bold,
                            color = colorResource(R.color.text_primary),
                            fontSize = 16.sp
                        )
                    }
                    items(games) { game ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onGameClick(game) }
                        ) {
                            Text(
                                text = game.name,
                                modifier = Modifier.padding(16.dp),
                                fontSize = 16.sp,
                                color = colorResource(R.color.text_primary)
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = if (query.isEmpty()) "Top Players" else "Users",
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.text_primary),
                        fontSize = 16.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                items(users) { user ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUserClick(user) }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = user.nickname,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = colorResource(R.color.text_primary)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "@${user.username}",
                                fontSize = 14.sp,
                                color = colorResource(R.color.text_secondary)
                            )
                        }
                    }
                }
            }
        }
    }
}
