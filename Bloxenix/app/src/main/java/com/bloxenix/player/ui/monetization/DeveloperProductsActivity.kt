package com.bloxenix.player.ui.monetization

import android.os.Bundle
import android.widget.Toast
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
import com.bloxenix.player.data.model.DeveloperProduct
import com.bloxenix.player.data.repository.MonetizationRepository
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.util.Constants

class DeveloperProductsActivity : BaseActivity() {

    private var productsState = mutableStateOf<List<DeveloperProduct>>(emptyList())
    private lateinit var gameId: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        gameId = intent.getStringExtra(Constants.EXTRA_GAME_ID) ?: run { finish(); return }

        setContent {
            DeveloperProductsScreen(
                products = productsState.value,
                onClose = { finish() },
                onBuyProduct = { product -> confirmPurchase(product) }
            )
        }

        MonetizationRepository.getDeveloperProducts(
            gameId,
            onSuccess = { products -> productsState.value = products },
            onError = { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() }
        )
    }

    private fun confirmPurchase(product: DeveloperProduct) {
        AppCustomDialog(
            context = this,
            title = product.name,
            message = "Buy for ${com.bloxenix.player.util.CurrencyUtils.formatBloxys(product.priceBloxys)} Bloxys?",
            positiveText = "Buy",
            negativeText = "Cancel",
            onPositive = { purchase(product) }
        ).show()
    }

    private fun purchase(product: DeveloperProduct) {
        val uid = SessionManager.currentUserId() ?: return
        MonetizationRepository.purchaseDeveloperProduct(
            uid, product,
            onSuccess = {
                SessionManager.clearCache()
                Toast.makeText(this, "Purchased ${product.name}", Toast.LENGTH_SHORT).show()
            },
            onError = { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() }
        )
    }
}

@Composable
fun DeveloperProductsScreen(
    products: List<DeveloperProduct>,
    onClose: () -> Unit,
    onBuyProduct: (DeveloperProduct) -> Unit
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
                    text = "Developer Products",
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

            if (products.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "No products available", color = colorResource(R.color.text_secondary))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(products) { product ->
                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.name,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colorResource(R.color.text_primary)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${com.bloxenix.player.util.CurrencyUtils.formatBloxys(product.priceBloxys)} Bloxys",
                                        fontSize = 14.sp,
                                        color = colorResource(R.color.gold_bloxys)
                                    )
                                }
                                Button(onClick = { onBuyProduct(product) }) {
                                    Text("Buy")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
