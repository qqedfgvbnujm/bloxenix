package com.bloxenix.player.ui.notifications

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
import com.bloxenix.player.data.model.AppNotification
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.util.Constants

class NotificationsActivity : BaseActivity() {

    private var notificationsState = mutableStateOf<List<AppNotification>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            NotificationsScreen(
                notifications = notificationsState.value,
                onClose = { finish() },
                onNotificationClick = { notification -> handleClick(notification) }
            )
        }

        loadNotifications()
    }

    private fun loadNotifications() {
        val uid = SessionManager.currentUserId() ?: return
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_NOTIFICATIONS,
            filter = "userId = '$uid'",
            sort = "-createdAt",
            perPage = 50,
            onSuccess = { items ->
                val notifications = items.mapNotNull { FirebaseClient.gson.fromJson(it, AppNotification::class.java) }
                notificationsState.value = notifications
            },
            onError = {}
        )
    }

    private fun handleClick(notification: AppNotification) {
        if (notification.category == "payNotification") {
            AppCustomDialog(
                context = this,
                title = "Cancel auto-pay?",
                message = "Do you want to cancel your subscription auto-pay?",
                positiveText = "Cancel auto-pay",
                negativeText = "Keep it",
                onPositive = {
                    val uid = SessionManager.currentUserId() ?: return@AppCustomDialog
                    FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("autoPaySubscription" to false), {}, {})
                }
            ).show()
        }
        FirebaseClient.updateRecord(Constants.COLLECTION_NOTIFICATIONS, notification.id, mapOf("read" to true), {}, {})
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    onClose: () -> Unit,
    onNotificationClick: (AppNotification) -> Unit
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
                    text = "Notifications",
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

            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "No notifications", color = colorResource(R.color.text_secondary))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications) { notification ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNotificationClick(notification) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = notification.title,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorResource(R.color.text_primary)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = notification.body,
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
