package com.bloxenix.player.ui.subscription

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import com.bloxenix.player.billing.BillingManager
import com.bloxenix.player.billing.SubscriptionOffer
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.gift.GiftFlowHost
import com.bloxenix.player.ui.gift.GiftSquareButton
import com.bloxenix.player.util.ThemeManager
import com.bloxenix.player.util.Constants
import java.text.SimpleDateFormat
import java.util.*

class SubscriptionActivity : BaseActivity() {

    // Accent color is re-read on resume so the gift button follows theme changes.
    private var accentState = mutableIntStateOf(0)
    private var giftProductState = mutableStateOf<String?>(null)

    private var statusState = mutableStateOf("Checking subscription...")
    private var autoPayState = mutableStateOf(false)
    private var offersState = mutableStateOf<List<SubscriptionOffer>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        accentState.intValue = ThemeManager.getCachedAccentColor(this)

        SessionManager.checkGuestRestriction(this) {
            setContent {
                com.bloxenix.player.util.BloxenixTheme {
                    SubscriptionScreen(
                        statusText = statusState.value,
                        autoPay = autoPayState.value,
                        offers = offersState.value,
                        onClose = { finish() },
                        onAutoPayChange = { checked ->
                            autoPayState.value = checked
                            val uid = SessionManager.currentUserId() ?: return@SubscriptionScreen
                            FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("autoPaySubscription" to checked), {}, {})
                        },
                        accentColor = accentState.intValue,
                        onGiftOffer = { offer -> giftProductState.value = offer.productId },
                        onBuyOffer = { offer ->
                            BillingManager.launchSubscriptionPurchase(this, offer)
                        }
                    )
                    GiftFlowHost(productId = giftProductState.value, onClose = { giftProductState.value = null })
                }
            }

            BillingManager.initialize(this) {
                offersState.value = BillingManager.subscriptionOffers
            }
            offersState.value = BillingManager.subscriptionOffers

            SessionManager.getCurrentUserProfile { user ->
                autoPayState.value = user?.autoPaySubscription == true
                updateStatus(user?.isSubscribed == true, user?.subscriptionEndDate ?: 0)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        accentState.intValue = ThemeManager.getCachedAccentColor(this)
    }

    private fun updateStatus(isSubscribed: Boolean, endDate: Long) {
        if (isSubscribed && endDate > System.currentTimeMillis()) {
            val sdf = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
            statusState.value = "Active until ${sdf.format(Date(endDate))}"
        } else {
            statusState.value = "No active subscription"
        }
    }
}

@Composable
fun SubscriptionScreen(
    statusText: String,
    autoPay: Boolean,
    offers: List<SubscriptionOffer>,
    onClose: () -> Unit,
    accentColor: Int,
    onGiftOffer: (SubscriptionOffer) -> Unit,
    onAutoPayChange: (Boolean) -> Unit,
    onBuyOffer: (SubscriptionOffer) -> Unit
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.ic_subscription_x),
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Subscription",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.text_primary)
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_subscription_x),
                    contentDescription = "Subscription Banner",
                    modifier = Modifier.size(80.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = statusText,
                    fontSize = 14.sp,
                    color = colorResource(R.color.text_secondary)
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(offers) { offer ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.surface_elevated))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = offer.durationLabel,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorResource(R.color.gold_bloxys)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "$${String.format("%.2f", offer.priceUsd)}",
                                    fontSize = 14.sp,
                                    color = colorResource(R.color.text_secondary)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    onClick = { onBuyOffer(offer) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text("Subscribe")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                GiftSquareButton(
                                    accentColor = accentColor,
                                    onClick = { onGiftOffer(offer) }
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Auto-pay after end of subscription",
                    fontSize = 14.sp,
                    color = colorResource(R.color.text_primary),
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = autoPay,
                    onCheckedChange = onAutoPayChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }
    }
}
