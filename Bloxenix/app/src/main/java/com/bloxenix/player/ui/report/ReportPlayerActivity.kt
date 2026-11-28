package com.bloxenix.player.ui.report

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
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.ui.custom.CustomMenuDialog
import com.bloxenix.player.util.Constants

class ReportPlayerActivity : BaseActivity() {

    private var selectedReasonState = mutableStateOf("Cheating/Exploiting")
    private var descriptionState = mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val reportedUserId = intent.getStringExtra("extra_reported_user_id") ?: run { finish(); return }
        val reportedNickname = intent.getStringExtra("extra_reported_user_nickname") ?: "player"

        setContent {
            ReportScreen(
                reportedNickname = reportedNickname,
                selectedReason = selectedReasonState.value,
                description = descriptionState.value,
                onDescriptionChange = { descriptionState.value = it },
                onSelectReason = {
                    val reasons = listOf("Cheating/Exploiting", "Offensive avatar item", "Chat", "Voice chat")
                    val options = reasons.map { item ->
                        item to { selectedReasonState.value = item }
                    }
                    CustomMenuDialog(this, "Select Reason", options).show()
                },
                onClose = { finish() },
                onSubmit = {
                    val reporterId = SessionManager.currentUserId() ?: return@ReportScreen
                    val report = mapOf(
                        "type" to "player",
                        "reportedUserId" to reportedUserId,
                        "reporterId" to reporterId,
                        "reason" to selectedReasonState.value,
                        "description" to descriptionState.value,
                        "createdAt" to System.currentTimeMillis(),
                        "resolved" to false,
                        "recordingAvailable" to true
                    )
                    FirebaseClient.createRecord(Constants.COLLECTION_REPORTS, report, {
                        showPostReportOptions(reportedUserId)
                    }, {})
                }
            )
        }
    }

    private fun showPostReportOptions(reportedUserId: String) {
        AppCustomDialog(
            context = this,
            title = "Report sent",
            message = "Do you want to block this player as well?",
            positiveText = "Block",
            negativeText = "Continue playing",
            onPositive = {
                val uid = SessionManager.currentUserId()
                if (uid != null) {
                    SessionManager.getCurrentUserProfile { user ->
                        if (user != null) {
                            val blocked = user.blockedUserIds.toMutableList()
                            if (!blocked.contains(reportedUserId)) blocked.add(reportedUserId)
                            FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("blockedUserIds" to blocked), {}, {})
                        }
                    }
                }
                finish()
            },
            onNegative = { finish() }
        ).show()
    }
}

@Composable
fun ReportScreen(
    reportedNickname: String,
    selectedReason: String,
    description: String,
    onDescriptionChange: (String) -> Unit,
    onSelectReason: () -> Unit,
    onClose: () -> Unit,
    onSubmit: () -> Unit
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
                    text = "Report $reportedNickname",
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
                Button(
                    onClick = onSelectReason,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reason: $selectedReason")
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = onDescriptionChange,
                    label = { Text("Description (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onSubmit,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Submit Report")
                }
            }
        }
    }
}
