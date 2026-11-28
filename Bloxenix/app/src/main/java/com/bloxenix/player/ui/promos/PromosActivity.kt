package com.bloxenix.player.ui.promos

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import com.bloxenix.player.data.firebase.asDateMillis
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.ui.custom.CustomMenuDialog
import com.bloxenix.player.util.Constants

class PromosActivity : BaseActivity() {

    private var isAdminState = mutableStateOf(false)
    private var promoCodeState = mutableStateOf("")
    private var resultMessageState = mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            com.bloxenix.player.util.BloxenixTheme {
                PromosScreen(
                    isAdmin = isAdminState.value,
                    promoCode = promoCodeState.value,
                    resultMessage = resultMessageState.value,
                    onPromoCodeChange = { promoCodeState.value = it },
                    onClose = { finish() },
                    onCreatePromo = { openCreatePromoDialog() },
                    onRedeem = {
                        SessionManager.checkGuestRestriction(this) {
                            redeemPromo(promoCodeState.value.trim().uppercase())
                        }
                    }
                )
            }
        }

        SessionManager.getCurrentUserProfile { user ->
            isAdminState.value = user?.isAdmin == true
        }
    }

    private fun redeemPromo(code: String) {
        if (code.isBlank()) {
            Toast.makeText(this, "Enter a promo code", Toast.LENGTH_SHORT).show()
            return
        }

        FirebaseClient.getRecordsList(
            Constants.COLLECTION_PROMOS,
            filter = "code='$code'",
            onSuccess = { records ->
                if (records.isEmpty()) {
                    resultMessageState.value = "Invalid or expired promo code."
                    return@getRecordsList
                }

                val record = records[0]
                val maxUsers = record.get("maxUsers")?.asInt ?: 0
                val redeemedCount = record.get("redeemedCount")?.asInt ?: 0
                val expiry = record.get("expiry")?.asDateMillis() ?: 0L
                val rewardType = record.get("rewardType")?.asString ?: "Bloxys"
                val rewardAmount = record.get("rewardAmount")?.asLong ?: 0L
                val promoId = record.get("id")?.asString ?: ""

                if (System.currentTimeMillis() > expiry) {
                    resultMessageState.value = "This promo code has expired."
                    return@getRecordsList
                }

                if (redeemedCount >= maxUsers) {
                    resultMessageState.value = "This promo code has reached its maximum redemptions."
                    return@getRecordsList
                }

                val uid = SessionManager.currentUserId(this) ?: return@getRecordsList
                FirebaseClient.getRecordsList(
                    "promoRedemptions",
                    filter = "userId='$uid' && promoId='$promoId'",
                    onSuccess = { redemptions ->
                        if (redemptions.isNotEmpty()) {
                            resultMessageState.value = "You have already redeemed this promo code."
                            return@getRecordsList
                        }

                        val updates = mapOf<String, Any>("redeemedCount" to (redeemedCount + 1))
                        FirebaseClient.updateRecord(Constants.COLLECTION_PROMOS, promoId, updates, {
                            FirebaseClient.createRecord(
                                "promoRedemptions",
                                mapOf("userId" to uid, "promoId" to promoId),
                                {
                                    FirebaseClient.getRecord(Constants.COLLECTION_USERS, uid, { userJson ->
                                        val currentBloxys = userJson.get("bloxys")?.asLong ?: 0L
                                        val currentSubEnd = userJson.get("subscriptionEndDate")?.asDateMillis() ?: 0L

                                        if (rewardType == "Subscription") {
                                            val monthsMillis = rewardAmount * 30L * 24L * 60L * 60L * 1000L
                                            val newEnd = if (currentSubEnd > System.currentTimeMillis()) currentSubEnd + monthsMillis else System.currentTimeMillis() + monthsMillis
                                            FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("isSubscribed" to true, "subscriptionEndDate" to newEnd), {
                                                SessionManager.clearCache(this)
                                                resultMessageState.value = "Success! Redeemed $rewardAmount months of subscription."
                                            }, { err -> resultMessageState.value = "Failed: $err" })
                                        } else {
                                            FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, mapOf("bloxys" to currentBloxys + rewardAmount), {
                                                SessionManager.clearCache(this)
                                                resultMessageState.value = "Success! Redeemed $rewardAmount Bloxys."
                                            }, { err -> resultMessageState.value = "Failed: $err" })
                                        }
                                    }, { err -> resultMessageState.value = "Failed: $err" })
                                },
                                { err -> resultMessageState.value = "Redemption failed: $err" }
                            )
                        }, { err -> resultMessageState.value = "Redemption failed: $err" })
                    },
                    onError = { err -> resultMessageState.value = "Error: $err" }
                )
            },
            onError = { err -> resultMessageState.value = "Error: $err" }
        )
    }

    private fun openCreatePromoDialog() {
        val codeInput = EditText(this).apply { hint = "Promo Code (e.g. SUMMER2026)" }
        val maxUsersInput = EditText(this).apply { hint = "Max Redemptions (e.g. 500)"; inputType = android.text.InputType.TYPE_CLASS_NUMBER }

        var rewardType = "Bloxys"
        var rewardAmount = 10000L
        var selectedExpiryMillis = System.currentTimeMillis() + 86400000L * 7L

        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
            addView(codeInput)
            addView(maxUsersInput)

            addView(Button(this@PromosActivity).apply {
                text = "Reward Type: Bloxys (10,000)"
                setOnClickListener {
                    val options = listOf(
                        "Bloxys (10,000)" to {
                            rewardType = "Bloxys"
                            rewardAmount = 10000L
                            text = "Reward Type: Bloxys (10,000)"
                        },
                        "Bloxys (100,000)" to {
                            rewardType = "Bloxys"
                            rewardAmount = 100000L
                            text = "Reward Type: Bloxys (100,000)"
                        },
                        "Subscription (6 Months)" to {
                            rewardType = "Subscription"
                            rewardAmount = 6L
                            text = "Reward Type: Subscription (6 Months)"
                        }
                    )
                    CustomMenuDialog(this@PromosActivity, "Select Promo Reward", options).show()
                }
            })

            addView(Button(this@PromosActivity).apply {
                text = "Select Expiry Date"
                setOnClickListener {
                    val dates = listOf(
                        "1 Day" to 86400000L,
                        "1 Week" to 86400000L * 7L,
                        "1 Month" to 86400000L * 30L
                    )
                    val dateOptions = dates.map { (lbl, ms) ->
                        lbl to {
                            selectedExpiryMillis = System.currentTimeMillis() + ms
                            text = "Expiry: $lbl from now"
                        }
                    }
                    CustomMenuDialog(this@PromosActivity, "Select Expiry Date", dateOptions).show()
                }
            })
        }

        AppCustomDialog(
            context = this,
            title = "Create Promo Code",
            message = "",
            positiveText = "Create",
            onPositive = {
                val code = codeInput.text.toString().trim().uppercase()
                val maxUsers = maxUsersInput.text.toString().toIntOrNull() ?: 100
                if (code.isBlank()) {
                    Toast.makeText(this, "Enter code", Toast.LENGTH_SHORT).show()
                    return@AppCustomDialog
                }
                val data = mapOf(
                    "code" to code,
                    "maxUsers" to maxUsers,
                    "redeemedCount" to 0,
                    "expiry" to selectedExpiryMillis,
                    "rewardType" to rewardType,
                    "rewardAmount" to rewardAmount
                )
                FirebaseClient.createRecord(Constants.COLLECTION_PROMOS, data, {
                    Toast.makeText(this, "Promo created successfully!", Toast.LENGTH_SHORT).show()
                }, { err ->
                    Toast.makeText(this, "Error: $err", Toast.LENGTH_SHORT).show()
                })
            }
        ).show()
    }
}

@Composable
fun PromosScreen(
    isAdmin: Boolean,
    promoCode: String,
    resultMessage: String,
    onPromoCodeChange: (String) -> Unit,
    onClose: () -> Unit,
    onCreatePromo: () -> Unit,
    onRedeem: () -> Unit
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
                    text = "Promos",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isAdmin) {
                        IconButton(onClick = onCreatePromo) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = "Create Promo",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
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
                    value = promoCode,
                    onValueChange = onPromoCodeChange,
                    label = { Text("Enter promo code") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                        cursorColor = MaterialTheme.colorScheme.primary
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onRedeem,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Redeem")
                }

                if (resultMessage.isNotBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = resultMessage,
                        fontSize = 14.sp,
                        color = colorResource(R.color.text_primary),
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}
