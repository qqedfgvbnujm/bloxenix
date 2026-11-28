package com.bloxenix.player.ui.admin

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.util.Constants
import com.bloxenix.player.data.session.SessionManager
import com.google.gson.JsonObject

class ReportsListActivity : BaseActivity() {

    private var reportsState = mutableStateOf<List<JsonObject>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            ReportsListScreen(
                reports = reportsState.value,
                onClose = { finish() },
                onViewRecording = { reportId ->
                    val intent = Intent(this, RecordingPlaybackActivity::class.java)
                    intent.putExtra("extra_report_id", reportId)
                    startActivity(intent)
                },
                onDismiss = { reportId ->
                    val moderatorId = SessionManager.currentUserId(this).orEmpty()
                    FirebaseClient.updateRecord(
                        collection = Constants.COLLECTION_REPORTS,
                        id = reportId,
                        dataMap = mapOf(
                            "resolved" to true,
                            "status" to "Dismissed",
                            "resolvedAt" to System.currentTimeMillis(),
                            "resolvedBy" to moderatorId
                        ),
                        onSuccess = { loadReports() },
                        onError = { error ->
                            android.widget.Toast.makeText(this, "Failed to dismiss report: $error", android.widget.Toast.LENGTH_LONG).show()
                        }
                    )
                }
            )
        }

        loadReports()
    }

    private fun loadReports() {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_REPORTS,
            sort = "-createdAt",
            perPage = 50,
            onSuccess = { items ->
                reportsState.value = items.filter { report ->
                    report.get("resolved")?.takeIf { !it.isJsonNull }?.asBoolean != true
                }
            },
            onError = {}
        )
    }
}

@Composable
fun ReportsListScreen(
    reports: List<JsonObject>,
    onClose: () -> Unit,
    onViewRecording: (String) -> Unit,
    onDismiss: (String) -> Unit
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
                    text = "Player Reports",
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

            if (reports.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "No pending reports", color = colorResource(R.color.text_secondary))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(reports) { doc ->
                        val id = doc.get("id")?.asString ?: ""
                        val reason = doc.get("reason")?.asString ?: "Report"
                        val description = doc.get("description")?.asString ?: ""
                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = reason,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorResource(R.color.text_primary)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = description,
                                    fontSize = 14.sp,
                                    color = colorResource(R.color.text_secondary)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(onClick = { onViewRecording(id) }) {
                                        Text("View")
                                    }
                                    Button(onClick = { onDismiss(id) }) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
