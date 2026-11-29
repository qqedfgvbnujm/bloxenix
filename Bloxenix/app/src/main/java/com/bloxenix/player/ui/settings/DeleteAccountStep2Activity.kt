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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.data.supabase.SupabaseAuthClient

class DeleteAccountStep2Activity : BaseActivity() {

    private var passwordState = mutableStateOf("")
    private var errorState = mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            DeleteStep2Screen(
                password = passwordState.value,
                errorText = errorState.value,
                onPasswordChange = { passwordState.value = it },
                onCancel = { finish() },
                onConfirm = { verifyPassword() }
            )
        }
    }

    private fun verifyPassword() {
        SessionManager.getCurrentUserProfile(this, forceRefresh = true) { user ->
            if (user?.isGuest == true) {
                android.app.AlertDialog.Builder(this)
                    .setTitle("Delete guest account?")
                    .setMessage("This guest account will be permanently deleted. This action cannot be undone.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Continue") { _, _ ->
                        startActivity(Intent(this, DeleteAccountStep3Activity::class.java))
                    }
                    .show()
                return@getCurrentUserProfile
            }

            val password = passwordState.value
            if (password.isEmpty()) {
                errorState.value = "Please enter your password"
                return@getCurrentUserProfile
            }

            val email = user?.email.orEmpty()
            if (email.isBlank()) {
                errorState.value = "This account cannot be verified. Please sign in again and retry."
                return@getCurrentUserProfile
            }

            SupabaseAuthClient.signIn(
                context = this,
                email = email,
                password = password,
                onSuccess = {
                    startActivity(Intent(this, DeleteAccountStep3Activity::class.java))
                },
                onError = { errorState.value = "Password verification failed: $it" }
            )
        }
    }
}

@Composable
fun DeleteStep2Screen(
    password: String,
    errorText: String,
    onPasswordChange: (String) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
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
                text = "Confirm Password",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.text_primary)
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = { Text("Enter your password") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation()
            )
            if (errorText.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorText,
                    color = colorResource(R.color.bloxenix_red),
                    fontSize = 14.sp
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = onConfirm, modifier = Modifier.fillMaxWidth()) {
                Text("Confirm")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel")
            }
        }
    }
}
