package com.bloxenix.player.ui.users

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
import com.bloxenix.player.data.model.User
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.profile.ProfileActivity
import com.bloxenix.player.util.Constants

class UsersActivity : BaseActivity() {

    private var usersState = mutableStateOf<List<User>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            UsersScreen(
                users = usersState.value,
                onClose = { finish() },
                onUserClick = { user -> openProfile(user.id) }
            )
        }

        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_USERS,
            filter = "isPrivateAccount = false",
            sort = "username",
            perPage = 100,
            onSuccess = { items ->
                val users = items.mapNotNull { FirebaseClient.gson.fromJson(it, User::class.java) }
                usersState.value = users
            },
            onError = {}
        )
    }

    private fun openProfile(userId: String) {
        val intent = Intent(this, ProfileActivity::class.java)
        intent.putExtra("extra_profile_user_id", userId)
        startActivity(intent)
    }
}

@Composable
fun UsersScreen(
    users: List<User>,
    onClose: () -> Unit,
    onUserClick: (User) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary))
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .padding(top = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Users",
                    fontSize = 18.sp,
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

            if (users.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "No users found", color = colorResource(R.color.text_secondary))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
}
