package com.bloxenix.player.ui.groups

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import com.bloxenix.player.data.model.Group
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.util.Constants

class GroupProfileActivity : BaseActivity() {
    private var groupId: String = ""
    private var groupState = mutableStateOf<Group?>(null)
    private var isOwnerState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        groupId = intent.getStringExtra("extra_group_id") ?: run { finish(); return }

        setContent {
            GroupProfileScreen(
                group = groupState.value,
                isOwner = isOwnerState.value,
                onClose = { finish() },
                onSettings = {
                    val intent = Intent(this, GroupSettingsActivity::class.java)
                    intent.putExtra("extra_group_id", groupId)
                    startActivity(intent)
                }
            )
        }

        loadGroupData()
    }

    private fun loadGroupData() {
        FirebaseClient.getRecord(Constants.COLLECTION_GROUPS, groupId, { json ->
            val group = FirebaseClient.gson.fromJson(json, Group::class.java) ?: return@getRecord
            groupState.value = group
            val myId = SessionManager.currentUserId()
            isOwnerState.value = group.ownerId == myId
        }, {})
    }
}

@Composable
fun GroupProfileScreen(
    group: Group?,
    isOwner: Boolean,
    onClose: () -> Unit,
    onSettings: () -> Unit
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
                    text = group?.name ?: "Group Profile",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isOwner) {
                        Button(onClick = onSettings) {
                            Text("Settings")
                        }
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                            contentDescription = "Close",
                            tint = colorResource(R.color.text_primary)
                        )
                    }
                }
            }

            if (group == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = group.name,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.text_primary)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = group.description,
                        fontSize = 16.sp,
                        color = colorResource(R.color.text_secondary)
                    )
                }
            }
        }
    }
}
