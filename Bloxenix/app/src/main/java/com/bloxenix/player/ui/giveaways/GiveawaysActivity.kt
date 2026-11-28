package com.bloxenix.player.ui.giveaways

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.bloxenix.player.util.Constants

data class Giveaway(
    var id: String = "",
    var title: String = "",
    var description: String = "",
    var bloxysPrize: Double = 0.0,
    var winnerCount: Int = 1,
    var startTimeMillis: Long = 0,
    var durationMillis: Long = 0,
    var participantIds: List<String> = emptyList(),
    var winnerIds: List<String> = emptyList(),
    var isCompleted: Boolean = false,
    var creatorId: String = ""
)

class GiveawaysActivity : BaseActivity() {

    private var giveawaysState = mutableStateOf<List<Giveaway>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            com.bloxenix.player.util.BloxenixTheme {
                GiveawaysScreen(
                    giveaways = giveawaysState.value,
                    onClose = { finish() },
                    onCreateGiveaway = {
                        SessionManager.checkGuestRestriction(this) { openCreateGiveawayDialog() }
                    },
                    onParticipate = { giveaway ->
                        participateInGiveaway(giveaway)
                    }
                )
            }
        }

        loadGiveaways()
    }

    private fun loadGiveaways() {
        FirebaseClient.getRecordsList(
            collection = Constants.COLLECTION_GIVEAWAYS,
            onSuccess = { items ->
                val list = items.mapNotNull { FirebaseClient.gson.fromJson(it, Giveaway::class.java) }
                val sorted = list.sortedWith(compareBy<Giveaway> { it.isCompleted }.thenBy { it.startTimeMillis })
                giveawaysState.value = sorted
            },
            onError = {}
        )
    }

    private fun participateInGiveaway(giveaway: Giveaway) {
        val uid = SessionManager.currentUserId() ?: return
        if (giveaway.participantIds.contains(uid)) {
            Toast.makeText(this, "You are already participating in this giveaway", Toast.LENGTH_SHORT).show()
            return
        }

        val updatedParticipants = giveaway.participantIds.toMutableList().apply { add(uid) }
        FirebaseClient.updateRecord(
            collection = Constants.COLLECTION_GIVEAWAYS,
            id = giveaway.id,
            dataMap = mapOf("participantIds" to updatedParticipants),
            onSuccess = {
                Toast.makeText(this, "You have entered the giveaway!", Toast.LENGTH_SHORT).show()
                loadGiveaways()
            },
            onError = { err ->
                Toast.makeText(this, "Failed to join: $err", Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun openCreateGiveawayDialog() {
        val context = this
        val layout = android.widget.LinearLayout(context).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(32, 16, 32, 16)
        }
        val etTitle = android.widget.EditText(context).apply {
            hint = "Giveaway Title"
            setTextColor(android.graphics.Color.WHITE)
            setHintTextColor(android.graphics.Color.GRAY)
        }
        val etPrize = android.widget.EditText(context).apply {
            hint = "Bloxys Prize (e.g. 100)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(android.graphics.Color.WHITE)
            setHintTextColor(android.graphics.Color.GRAY)
        }
        layout.addView(etTitle)
        layout.addView(etPrize)

        val dialog = AppCustomDialog(
            context = context,
            title = "Create Giveaway",
            message = "Enter details for your giveaway:",
            positiveText = "Create",
            negativeText = "Cancel",
            onPositive = {
                val currentUid = SessionManager.currentUserId() ?: return@AppCustomDialog
                val titleText = etTitle.text.toString().trim()
                val prizeText = etPrize.text.toString().trim()
                val prizeVal = com.bloxenix.player.util.CurrencyUtils.parseBloxys(prizeText)

                val giveawayMap = mapOf(
                    "title" to titleText.ifEmpty { "Bloxys Giveaway" },
                    "bloxysPrize" to prizeVal,
                    "startTimeMillis" to System.currentTimeMillis(),
                    "durationMillis" to 86400000L,
                    "isCompleted" to false,
                    "creatorId" to currentUid
                )

                FirebaseClient.createRecord(Constants.COLLECTION_GIVEAWAYS, giveawayMap, {
                    Toast.makeText(context, "Giveaway created!", Toast.LENGTH_SHORT).show()
                    loadGiveaways()
                }, { err ->
                    Toast.makeText(context, "Error: $err", Toast.LENGTH_SHORT).show()
                })
            }
        )
        dialog.customView = layout
        dialog.show()
    }
}

@Composable
fun GiveawaysScreen(
    giveaways: List<Giveaway>,
    onClose: () -> Unit,
    onCreateGiveaway: () -> Unit,
    onParticipate: (Giveaway) -> Unit
) {
    val currentUid = SessionManager.currentUserId()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colorResource(R.color.background_primary)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_giveaway),
                    contentDescription = null,
                    tint = colorResource(R.color.text_primary),
                    modifier = Modifier
                        .size(26.dp)
                        .padding(end = 4.dp)
                )

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = "Giveaways",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary),
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                        contentDescription = "Close",
                        tint = colorResource(R.color.text_primary)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (giveaways.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No active giveaways",
                            color = colorResource(R.color.text_secondary),
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(giveaways) { giveaway ->
                            GiveawayCard(
                                giveaway = giveaway,
                                currentUid = currentUid,
                                onParticipate = onParticipate
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colorResource(R.color.background_card)
            ) {
                Button(
                    onClick = onCreateGiveaway,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.gold_bloxys),
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                        .height(48.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Create Giveaway",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun GiveawayCard(
    giveaway: Giveaway,
    currentUid: String?,
    onParticipate: (Giveaway) -> Unit
) {
    val isParticipating = currentUid != null && giveaway.participantIds.contains(currentUid)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colorResource(R.color.divider), RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.background_card))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = giveaway.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary),
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colorResource(R.color.surface_elevated)
                ) {
                    Text(
                        text = "${com.bloxenix.player.util.CurrencyUtils.formatBloxys(giveaway.bloxysPrize)} Bloxys",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.gold_bloxys),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "${giveaway.participantIds.size} participants",
                fontSize = 12.sp,
                color = colorResource(R.color.text_secondary)
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (giveaway.isCompleted) {
                Text(
                    text = "Giveaway Ended",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_secondary)
                )
            } else if (isParticipating) {
                Button(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Participating ✓")
                }
            } else {
                Button(
                    onClick = { onParticipate(giveaway) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.gold_bloxys),
                        contentColor = Color.Black
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Enter Giveaway", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
