package com.bloxenix.player.ui.groups

import android.os.Bundle
import android.widget.Toast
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
import com.bloxenix.player.data.repository.GroupRepository
import com.bloxenix.player.ui.base.BaseActivity

class GroupSettingsActivity : BaseActivity() {
    private var groupId: String = ""
    private var nameState = mutableStateOf("")
    private var descState = mutableStateOf("")
    private var isPrivateState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        groupId = intent.getStringExtra("extra_group_id") ?: run { finish(); return }

        setContent {
            GroupSettingsScreen(
                name = nameState.value,
                desc = descState.value,
                isPrivate = isPrivateState.value,
                onNameChange = { nameState.value = it },
                onDescChange = { descState.value = it },
                onPrivateChange = { isPrivateState.value = it },
                onClose = { finish() },
                onSave = {
                    val name = nameState.value.trim()
                    val desc = descState.value.trim()
                    val isPrivate = isPrivateState.value

                    if (name.isNotEmpty()) {
                        GroupRepository.updateGroupInfo(groupId, name, desc, isPrivate) {
                            Toast.makeText(this, "Group settings saved", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    }
                }
            )
        }
    }
}

@Composable
fun GroupSettingsScreen(
    name: String,
    desc: String,
    isPrivate: Boolean,
    onNameChange: (String) -> Unit,
    onDescChange: (String) -> Unit,
    onPrivateChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit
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
                    text = "Group Settings",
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

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text("Group Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = desc,
                    onValueChange = onDescChange,
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Private Group", color = colorResource(R.color.text_primary))
                    Switch(
                        checked = isPrivate,
                        onCheckedChange = onPrivateChange
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onSave,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Group Settings")
                }
            }
        }
    }
}
