package com.bloxenix.player.ui.gift

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.billing.BillingManager
import com.bloxenix.player.data.repository.GiftRecipient
import com.bloxenix.player.data.repository.GiftRepository
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.util.ThemeManager

/**
 * Square "send as gift" button placed to the right of a buy/subscribe button.
 * Its color is always the opposite (RGB-inverted) of the user's main accent color.
 */
@Composable
fun GiftSquareButton(
    accentColor: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val opposite = ThemeManager.oppositeColor(accentColor)
    val content = ThemeManager.contentColorFor(opposite)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(opposite))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_gift),
            contentDescription = "Send as gift",
            tint = Color(content),
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

/**
 * Full gift flow for one product:
 * 1) enter username / UID, 2) account check, 3) payment, 4) recipient is notified.
 * Show it while [productId] is not null; [onClose] hides it.
 */
@Composable
fun GiftFlowHost(productId: String?, onClose: () -> Unit) {
    if (productId == null) return
    val context = LocalContext.current
    GiftRecipientDialog(
        productLabel = BillingManager.offerLabel(productId),
        onDismiss = onClose,
        onRecipientConfirmed = { recipient ->
            onClose()
            val activity = context as? Activity ?: return@GiftRecipientDialog
            BillingManager.launchGiftPurchase(
                activity,
                productId,
                recipient,
                onSent = {
                    Toast.makeText(
                        context,
                        "Gift sent to @${it.username}. They will get a notification to accept it.",
                        Toast.LENGTH_LONG
                    ).show()
                },
                onError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
            )
        }
    )
}

@Composable
fun GiftRecipientDialog(
    productLabel: String,
    onDismiss: () -> Unit,
    onRecipientConfirmed: (GiftRecipient) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<GiftRecipient?>(null) }

    fun check() {
        if (query.isBlank() || loading) return
        loading = true
        error = null
        GiftRepository.findRecipient(
            context,
            query,
            onResult = { recipient ->
                loading = false
                when {
                    recipient == null -> error = "Account not found. Check the username or UID."
                    recipient.id == SessionManager.currentUserId() -> error = "You can't send a gift to yourself."
                    else -> found = recipient
                }
            },
            onError = {
                loading = false
                error = "Could not check the account: $it"
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colorResource(R.color.surface_elevated),
        title = {
            Text(
                text = "Send as gift",
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.text_primary)
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = productLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.gold_bloxys)
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        found = null
                        error = null
                    },
                    label = { Text("Username or UID") },
                    placeholder = { Text("@username or user ID") },
                    singleLine = true,
                    enabled = !loading,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { check() }),
                    modifier = Modifier.fillMaxWidth()
                )
                if (loading) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                error?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = it, fontSize = 13.sp, color = colorResource(R.color.bloxenix_red))
                }
                found?.let { recipient ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colorResource(R.color.background_card))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Account found",
                            fontSize = 12.sp,
                            color = colorResource(R.color.text_secondary)
                        )
                        Text(
                            text = recipient.nickname.ifBlank { recipient.username },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorResource(R.color.text_primary)
                        )
                        Text(
                            text = "@${recipient.username}",
                            fontSize = 13.sp,
                            color = colorResource(R.color.text_secondary)
                        )
                    }
                }
            }
        },
        confirmButton = {
            val recipient = found
            Button(
                onClick = { if (recipient != null) onRecipientConfirmed(recipient) else check() },
                enabled = !loading && query.isNotBlank()
            ) {
                Text(if (recipient != null) "Continue to payment" else "Check account")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colorResource(R.color.text_secondary))
            }
        }
    )
}
