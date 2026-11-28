package com.bloxenix.player.ui.settings

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.auth.AuthActivity
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.HoldToDeleteButton
import com.bloxenix.player.util.Constants

class DeleteAccountStep3Activity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            DeleteStep3Screen(
                onCancel = { finish() },
                onDelete = { deleteAccount() }
            )
        }
    }

    private fun deleteAccount() {
        val uid = SessionManager.currentUserId(this) ?: return
        FirebaseClient.deleteRecord(Constants.COLLECTION_USERS, uid, {
            SessionManager.logOut(this)
            val intent = Intent(this, AuthActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }, {
            SessionManager.logOut(this)
            val intent = Intent(this, AuthActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        })
    }
}

@Composable
fun DeleteStep3Screen(
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                text = "Final Warning",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.bloxenix_red)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "This is your final warning. Once deleted, your account cannot be recovered under any circumstances.",
                fontSize = 14.sp,
                color = colorResource(R.color.text_primary)
            )
            Spacer(modifier = Modifier.height(24.dp))
            HoldToDeleteButton(
                initialTimerSeconds = 5,
                holdDurationMs = 5000L,
                drainDurationMs = 1000L,
                buttonText = "Delete Account",
                holdText = "Hold to Delete Account (5s)",
                completedText = "Deleting Account...",
                onConfirm = onDelete,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel")
            }
        }
    }
}
