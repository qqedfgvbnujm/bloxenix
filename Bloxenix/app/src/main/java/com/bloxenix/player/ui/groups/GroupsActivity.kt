package com.bloxenix.player.ui.groups

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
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
import com.bloxenix.player.data.model.Group
import com.bloxenix.player.data.model.GroupRole
import com.bloxenix.player.data.repository.GroupRepository
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity

class GroupsActivity : BaseActivity() {

    private var groupsState = mutableStateOf<List<Pair<Group, GroupRole>>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SessionManager.checkGuestRestriction(this) {
            setContent {
                GroupsScreen(
                    groups = groupsState.value,
                    onClose = { finish() },
                    onCreateGroup = {
                        SessionManager.getCurrentUserProfile { user ->
                            if (user == null) return@getCurrentUserProfile
                            GroupRepository.createGroup(user, "New Group", "Description",
                                onSuccess = { loadGroups() },
                                onError = { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() }
                            )
                        }
                    },
                    onGroupClick = { group ->
                        val intent = Intent(this, GroupProfileActivity::class.java)
                        intent.putExtra("extra_group_id", group.id)
                        startActivity(intent)
                    }
                )
            }

            loadGroups()
        }
    }

    private fun loadGroups() {
        val uid = SessionManager.currentUserId() ?: return
        GroupRepository.getGroupsForUser(uid) { groups ->
            groupsState.value = groups
        }
    }
}

@Composable
fun GroupsScreen(
    groups: List<Pair<Group, GroupRole>>,
    onClose: () -> Unit,
    onCreateGroup: () -> Unit,
    onGroupClick: (Group) -> Unit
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
                    text = "Groups",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCreateGroup) {
                        Icon(
                            painter = painterResource(R.drawable.ic_add),
                            contentDescription = "Create Group",
                            tint = colorResource(R.color.white)
                        )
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

            if (groups.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "No groups found", color = colorResource(R.color.text_secondary))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(groups) { (group, role) ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onGroupClick(group) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = group.name,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorResource(R.color.text_primary)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Role: ${role.name}",
                                    fontSize = 14.sp,
                                    color = colorResource(R.color.gold_bloxys)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
