package com.bloxenix.player.ui.friends

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.bloxenix.player.data.model.User
import com.bloxenix.player.data.repository.FriendRepository
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.ui.profile.ProfileActivity
import com.bloxenix.player.util.Constants

class FriendsActivity : BaseActivity() {

    private var friendsState = mutableStateOf<List<User>>(emptyList())
    private var requestsState = mutableStateOf<List<User>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            FriendsScreen(
                friends = friendsState.value,
                requests = requestsState.value,
                onClose = { finish() },
                onFriendClick = { user -> openProfile(user.id) },
                onRequestClick = { user -> showRequestDialog(user) }
            )
        }

        loadFriends()
        loadRequests()
    }

    private fun loadFriends() {
        val uid = SessionManager.currentUserId() ?: return
        FriendRepository.getFriends(
            uid,
            onSuccess = { friendsState.value = it },
            onError = { }
        )
    }

    private fun loadRequests() {
        val uid = SessionManager.currentUserId() ?: return
        FriendRepository.getIncomingRequests(
            uid,
            onSuccess = { requestsState.value = it },
            onError = { }
        )
    }

    private fun showRequestDialog(user: User) {
        AppCustomDialog(
            context = this,
            title = user.nickname,
            message = "Accept friend request from @${user.username}?",
            positiveText = "Accept",
            negativeText = "Decline",
            onPositive = {
                val myId = SessionManager.currentUserId() ?: return@AppCustomDialog
                FirebaseClient.getRecordsList(
                    collection = Constants.COLLECTION_FRIEND_REQUESTS,
                    filter = "fromUserId = '${user.id}' && toUserId = '$myId'",
                    perPage = 1,
                    onSuccess = { items ->
                        val reqId = items.firstOrNull()?.get("id")?.asString ?: return@getRecordsList
                        FriendRepository.acceptFriendRequest(reqId, user.id, myId) {
                            loadFriends()
                            loadRequests()
                        }
                    },
                    onError = {}
                )
            },
            onNegative = { loadRequests() }
        ).show()
    }

    private fun openProfile(userId: String) {
        val intent = Intent(this, ProfileActivity::class.java)
        intent.putExtra("extra_profile_user_id", userId)
        startActivity(intent)
    }
}

@Composable
fun FriendsScreen(
    friends: List<User>,
    requests: List<User>,
    onClose: () -> Unit,
    onFriendClick: (User) -> Unit,
    onRequestClick: (User) -> Unit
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Friends",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                        contentDescription = "Close",
                        tint = colorResource(R.color.text_primary)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (requests.isNotEmpty()) {
                Text(
                    text = "Friend Requests",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(requests) { user ->
                        Card(
                            modifier = Modifier
                                .width(140.dp)
                                .clickable { onRequestClick(user) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = user.nickname,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = colorResource(R.color.text_primary),
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Accept",
                                    fontSize = 12.sp,
                                    color = colorResource(R.color.gold_bloxys)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            Text(
                text = "My Friends",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.text_primary)
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (friends.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "No friends added yet", color = colorResource(R.color.text_secondary))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(friends) { user ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onFriendClick(user) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = user.nickname,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorResource(R.color.text_primary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
