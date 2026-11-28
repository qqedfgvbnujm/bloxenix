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
import com.bloxenix.player.data.model.GamePass
import com.bloxenix.player.data.repository.MonetizationRepository
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.util.Constants

class GamePassesActivity : BaseActivity() {

    private var passesState = mutableStateOf<List<GamePass>>(emptyList())
    private var ownedIdsState = mutableStateOf<Set<String>>(emptySet())
    private lateinit var gameId: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        gameId = intent.getStringExtra(Constants.EXTRA_GAME_ID) ?: run { finish(); return }

        setContent {
            GamePassesScreen(
                passes = passesState.value,
                ownedIds = ownedIdsState.value,
                onClose = { finish() },
                onBuyPass = { pass -> confirmPurchase(pass) }
            )
        }

        loadPasses()
    }

    private fun loadPasses() {
        val uid = SessionManager.currentUserId() ?: return
        MonetizationRepository.getGamePasses(
            gameId,
            onSuccess = { passes ->
                MonetizationRepository.getOwnedGamePassIds(uid, gameId) { ownedIds ->
                    passesState.value = passes
                    ownedIdsState.value = ownedIds
                }
            },
            onError = { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() }
        )
    }

    private fun confirmPurchase(pass: GamePass) {
        AppCustomDialog(
            context = this,
            title = pass.name,
            message = "Buy this game pass for ${com.bloxenix.player.util.CurrencyUtils.formatBloxys(pass.priceBloxys)} Bloxys?",
            positiveText = "Buy",
            negativeText = "Cancel",
            onPositive = { purchase(pass) }
        ).show()
    }

    private fun purchase(pass: GamePass) {
        val uid = SessionManager.currentUserId() ?: return
        MonetizationRepository.purchaseGamePass(
            uid, pass,
            onSuccess = {
                SessionManager.clearCache()
                Toast.makeText(this, "Purchased ${pass.name}", Toast.LENGTH_SHORT).show()
                loadPasses()
            },
            onError = { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() }
        )
    }
}

@Composable
fun GamePassesScreen(
    passes: List<GamePass>,
    ownedIds: Set<String>,
    onClose: () -> Unit,
    onBuyPass: (GamePass) -> Unit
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
                    text = "Game Passes",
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

            if (passes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "No game passes available", color = colorResource(R.color.text_secondary))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(passes) { pass ->
                        val isOwned = ownedIds.contains(pass.id)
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
                                        text = pass.name,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colorResource(R.color.text_primary)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${com.bloxenix.player.util.CurrencyUtils.formatBloxys(pass.priceBloxys)} Bloxys",
                                        fontSize = 14.sp,
                                        color = colorResource(R.color.gold_bloxys)
                                    )
                                }
                                Button(
                                    onClick = { onBuyPass(pass) },
                                    enabled = !isOwned
                                ) {
                                    Text(if (isOwned) "Owned" else "Buy")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
