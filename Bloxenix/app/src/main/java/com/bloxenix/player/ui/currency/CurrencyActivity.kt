package com.bloxenix.player.ui.currency

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import com.bloxenix.player.billing.CurrencyOffer
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.gift.GiftFlowHost
import com.bloxenix.player.ui.gift.GiftSquareButton
import com.bloxenix.player.util.ThemeManager

class CurrencyActivity : BaseActivity() {

    // Accent color is re-read on resume so the gift button follows theme changes.
    private var accentState = mutableIntStateOf(0)
    private var giftProductState = mutableStateOf<String?>(null)

    private var balanceState = mutableStateOf("0 Bloxys")
    private var offersState = mutableStateOf<List<CurrencyOffer>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        accentState.intValue = ThemeManager.getCachedAccentColor(this)

        SessionManager.checkGuestRestriction(this) {
            setContent {
                com.bloxenix.player.util.BloxenixTheme {
                    CurrencyScreen(
                        balance = balanceState.value,
                        offers = offersState.value,
                        onClose = { finish() },
                        accentColor = accentState.intValue,
                        onGiftOffer = { offer -> giftProductState.value = offer.productId },
                        onBuyOffer = { offer ->
                            BillingManager.launchCurrencyPurchase(this, offer)
                        }
                    )
                    GiftFlowHost(productId = giftProductState.value, onClose = { giftProductState.value = null })
                }
            }

            SessionManager.getCurrentUserProfile { user ->
                balanceState.value = if (user?.isBloxysUnlimited == true) "∞ Bloxys" else "${user?.bloxys?.let { com.bloxenix.player.util.CurrencyUtils.formatBloxys(it) } ?: "0"} Bloxys"
            }

            BillingManager.initialize(this) {
                offersState.value = BillingManager.currencyOffers
            }
            offersState.value = BillingManager.currencyOffers
        }
    }

    override fun onResume() {
        super.onResume()
        accentState.intValue = ThemeManager.getCachedAccentColor(this)
    }
}

@Composable
fun CurrencyScreen(
    balance: String,
    offers: List<CurrencyOffer>,
    onClose: () -> Unit,
    accentColor: Int,
    onGiftOffer: (CurrencyOffer) -> Unit,
    onBuyOffer: (CurrencyOffer) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary))
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .padding(top = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Bloxys Shop",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Balance
            Text(
                text = balance,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.gold_bloxys),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Offers Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(offers) { offer ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.surface_elevated))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${offer.bloxysAmount} Bloxys",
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
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onBuyOffer(offer) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Buy")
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
        }
    }
}
