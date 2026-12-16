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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.AppNotification
import com.bloxenix.player.data.repository.GiftRepository
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.util.Constants

class NotificationsActivity : BaseActivity() {

    private var notificationsState = mutableStateOf<List<AppNotification>>(emptyList())
    private var busyGiftIdState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            com.bloxenix.player.util.BloxenixTheme {
                NotificationsScreen(
                    notifications = notificationsState.value,
                    busyGiftId = busyGiftIdState.value,
                    onClose = { finish() },
                    onNotificationClick = { notification -> handleClick(notification) },
                    onGiftResponse = { notification, accept -> respondToGift(notification, accept) }
                )
            }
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

    private fun respondToGift(notification: AppNotification, accept: Boolean) {
        if (notification.giftId.isBlank() || busyGiftIdState.value != null) return
        val doRespond = {
            busyGiftIdState.value = notification.giftId
            GiftRepository.respondToGift(
                this,
                notification.giftId,
                accept,
                onSuccess = { status ->
                    busyGiftIdState.value = null
                    notificationsState.value = notificationsState.value.map {
                        if (it.giftId == notification.giftId && it.category == "gift") it.copy(giftStatus = status, read = true) else it
                    }
                    SessionManager.clearCache()
                    android.widget.Toast.makeText(
                        this,
                        if (accept) "Gift accepted and added to your account" else "Gift declined and returned to the sender",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                },
                onError = { message ->
                    busyGiftIdState.value = null
                    android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show()
                    loadNotifications()
                }
            )
        }
        if (accept) {
            doRespond()
        } else {
            AppCustomDialog(
                context = this,
                title = "Decline gift?",
                message = "The gift will be returned to the sender. This can't be undone.",
                positiveText = "Decline",
                negativeText = "Keep it",
                onPositive = { doRespond() }
            ).show()
        }
    }

    private fun handleClick(notification: AppNotification) {
        if (notification.category == "gift" && notification.giftStatus == "pending") {
            AppCustomDialog(
                context = this,
                title = notification.title,
                message = notification.body,
                positiveText = "Accept",
                negativeText = "Decline",
                onPositive = { respondToGift(notification, true) },
                onNegative = { respondToGift(notification, false) }
            ).show()
            return
        }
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
    busyGiftId: String?,
    onClose: () -> Unit,
    onNotificationClick: (AppNotification) -> Unit,
    onGiftResponse: (AppNotification, Boolean) -> Unit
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
                                if (notification.category == "gift") {
                                    GiftNotificationActions(
                                        notification = notification,
                                        busy = busyGiftId == notification.giftId,
                                        onRespond = { accept -> onGiftResponse(notification, accept) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GiftNotificationActions(
    notification: AppNotification,
    busy: Boolean,
    onRespond: (Boolean) -> Unit
) {
    Spacer(modifier = Modifier.height(12.dp))
    when (notification.giftStatus) {
        "pending", "" -> {
            if (busy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onRespond(true) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        )
                    ) { Text("Accept") }
                    OutlinedButton(
                        onClick = { onRespond(false) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Decline", color = colorResource(R.color.text_primary)) }
                }
            }
        }
        "accepted" -> Text(
            text = "Accepted",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = colorResource(R.color.gold_bloxys)
        )
        "declined" -> Text(
            text = "Declined, returned to the sender",
            fontSize = 13.sp,
            color = colorResource(R.color.text_secondary)
        )
    }
}
