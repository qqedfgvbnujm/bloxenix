package com.bloxenix.player.ui.errors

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
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.main.MainActivity
import com.bloxenix.player.ui.nointernet.NoInternetActivity
import com.bloxenix.player.util.Constants

class ErrorScreenActivity : BaseActivity() {

    companion object {
        const val EXTRA_ERROR_CODE = "extra_error_code"
        const val EXTRA_JOIN_ANYWAY_MODE = "extra_join_anyway_mode"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val code = intent.getIntExtra(EXTRA_ERROR_CODE, 0)
        val joinAnywayMode = intent.getBooleanExtra(EXTRA_JOIN_ANYWAY_MODE, false)

        var title = "Something went wrong"
        var errorCode = ""
        var secondaryActionText: String? = null
        var onSecondary: (() -> Unit)? = null
        var tertiaryActionText: String? = null
        var onTertiary: (() -> Unit)? = null
        var quaternaryActionText: String? = null
        var onQuaternary: (() -> Unit)? = null

        when (code) {
            Constants.ERROR_SERVER_SHUTDOWN -> {
                title = "Server was shut down by the creator"
                errorCode = "Error 443"
                secondaryActionText = "Retry"
                onSecondary = { finish() }
            }
            Constants.ERROR_CONNECTION_LOST -> {
                title = "Internet connection appears to be offline"
                errorCode = "Error 323"
                secondaryActionText = "Reconnect"
                onSecondary = { finish() }
                tertiaryActionText = "Wait for connection"
                onTertiary = { finish() }
                quaternaryActionText = "Play offline games"
                onQuaternary = {
                    startActivity(Intent(this, NoInternetActivity::class.java))
                    finish()
                }
            }
            Constants.ERROR_ANOTHER_DEVICE -> {
                title = "Your account joined the game from another device"
                errorCode = "Error 476"
                secondaryActionText = if (joinAnywayMode) "Join anyway" else "Stay here"
                onSecondary = { finish() }
            }
        }

        setContent {
            ErrorScreen(
                title = title,
                errorCode = errorCode,
                secondaryActionText = secondaryActionText,
                onSecondary = onSecondary,
                tertiaryActionText = tertiaryActionText,
                onTertiary = onTertiary,
                quaternaryActionText = quaternaryActionText,
                onQuaternary = onQuaternary,
                onLeave = {
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                }
            )
        }
    }
}

@Composable
fun ErrorScreen(
    title: String,
    errorCode: String,
    secondaryActionText: String?,
    onSecondary: (() -> Unit)?,
    tertiaryActionText: String?,
    onTertiary: (() -> Unit)?,
    quaternaryActionText: String?,
    onQuaternary: (() -> Unit)?,
    onLeave: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary).copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
                if (errorCode.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorCode,
                        fontSize = 14.sp,
                        color = colorResource(R.color.text_secondary)
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onLeave,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Leave Game")
                }
                if (secondaryActionText != null && onSecondary != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onSecondary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(secondaryActionText)
                    }
                }
                if (tertiaryActionText != null && onTertiary != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onTertiary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(tertiaryActionText)
                    }
                }
                if (quaternaryActionText != null && onQuaternary != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onQuaternary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(quaternaryActionText)
                    }
                }
            }
        }
    }
}
