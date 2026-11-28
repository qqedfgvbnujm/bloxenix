package com.bloxenix.player.ui.admin

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.data.remote.ApiClient
import com.bloxenix.player.data.remote.VerifyActivationCodeRequest
import com.bloxenix.player.data.remote.VerifyActivationCodeResponse
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.util.Constants
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class ActivationCodeActivity : BaseActivity() {

    private var codeState = mutableStateOf("")
    private var errorState = mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            ActivationCodeScreen(
                code = codeState.value,
                errorText = errorState.value,
                onCodeChange = { codeState.value = it },
                onClose = { finish() },
                onSubmit = { verifyAndSubmit() }
            )
        }
    }

    private fun verifyAndSubmit() {
        val code = codeState.value.trim().uppercase()
        val uid = SessionManager.currentUserId()

        if (uid == null) {
            errorState.value = "You must be logged in"
            return
        }
        if (code.isBlank()) {
            errorState.value = "Enter an activation code"
            return
        }

        errorState.value = "Verifying code..."
        ApiClient.cloudFunctions.verifyActivationCode(
            VerifyActivationCodeRequest(code = code, userId = uid)
        ).enqueue(object : Callback<VerifyActivationCodeResponse> {
            override fun onResponse(
                call: Call<VerifyActivationCodeResponse>,
                response: Response<VerifyActivationCodeResponse>
            ) {
                val result = response.body()
                if (!response.isSuccessful || result == null) {
                    errorState.value = "Activation verification failed"
                    return
                }

                val grantedRole = result.role?.lowercase() ?: run {
                    errorState.value = "Invalid or expired activation code"
                    return
                }
                if (!result.granted || (grantedRole != "admin" && grantedRole != "moderator")) {
                    errorState.value = "Invalid or expired activation code"
                    return
                }

                applyRole(grantedRole)
            }

            override fun onFailure(call: Call<VerifyActivationCodeResponse>, t: Throwable) {
                errorState.value = "Could not verify activation code. Check your connection and try again."
            }
        })
    }

    private fun applyRole(role: String) {
        val uid = SessionManager.currentUserId() ?: return
        val currentMonthYear = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date())
        val updates = when (role) {
            "admin" -> mapOf("isAdmin" to true, "isModerator" to false, "isBloxysUnlimited" to true)
            "moderator" -> mapOf("isModerator" to true, "bloxys" to 1_000_000L, "lastBloxysResetMonth" to currentMonthYear)
            else -> emptyMap()
        }
        if (updates.isEmpty()) return

        FirebaseClient.updateRecord(Constants.COLLECTION_USERS, uid, updates, {
            SessionManager.clearCache()
            finish()
        }, { error ->
            errorState.value = "Could not update account: $error"
        })
    }
}

@Composable
fun ActivationCodeScreen(
    code: String,
    errorText: String,
    onCodeChange: (String) -> Unit,
    onClose: () -> Unit,
    onSubmit: () -> Unit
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
                    text = "Activation Code",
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

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = onCodeChange,
                    label = { Text("Enter Code") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                if (errorText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorText,
                        color = colorResource(R.color.bloxenix_red),
                        fontSize = 14.sp
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onSubmit,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Submit Code")
                }
            }
        }
    }
}
