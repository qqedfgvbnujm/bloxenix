package com.bloxenix.player.ui.settings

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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.data.supabase.SupabaseAuthClient
import com.bloxenix.player.ui.base.BaseActivity

class ChangePasswordActivity : BaseActivity() {

    override fun onDestroy() {
        verifiedCurrentPassword = ""
        super.onDestroy()
    }

    private var stepTwoState = mutableStateOf(false)
    private var field1State = mutableStateOf("")
    private var field2State = mutableStateOf("")
    private var errorState = mutableStateOf("")
    private var titleState = mutableStateOf("Enter current password")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            ChangePasswordScreen(
                title = titleState.value,
                stepTwo = stepTwoState.value,
                field1 = field1State.value,
                field2 = field2State.value,
                errorText = errorState.value,
                onField1Change = { field1State.value = it },
                onField2Change = { field2State.value = it },
                onClose = { finish() },
                onSubmit = {
                    if (!stepTwoState.value) {
                        verifyCurrentPassword()
                    } else {
                        submitNewPassword()
                    }
                }
            )
        }
    }

    private fun verifyCurrentPassword() {
        val currentPassword = field1State.value
        if (currentPassword.isBlank()) {
            errorState.value = "Enter your current password"
            return
        }
        SessionManager.getCurrentUserProfile(this, forceRefresh = true) { user ->
            val email = user?.email.orEmpty()
            if (email.isBlank()) {
                errorState.value = "A verified email account is required to change the password"
                return@getCurrentUserProfile
            }
            SupabaseAuthClient.signIn(
                context = this,
                email = email,
                password = currentPassword,
                onSuccess = {
                    verifiedCurrentPassword = currentPassword
                    stepTwoState.value = true
                    titleState.value = "Enter new password"
                    field1State.value = ""
                    field2State.value = ""
                    errorState.value = ""
                },
                onError = { errorState.value = "Current password is incorrect: $it" }
            )
        }
    }

    private var verifiedCurrentPassword: String = ""

    private fun currentPasswordState(): String = verifiedCurrentPassword

    private fun submitNewPassword() {
        val newPassword = field1State.value
        val confirmPassword = field2State.value

        if (newPassword.length < 8) {
            errorState.value = "Password must be at least 8 characters"
            return
        }
        if (newPassword != confirmPassword) {
            errorState.value = "Passwords do not match"
            return
        }

        val currentPassword = currentPasswordState()
        SessionManager.getCurrentUserProfile(this, forceRefresh = true) { user ->
            val email = user?.email.orEmpty()
            if (email.isBlank()) {
                errorState.value = "Account email is unavailable"
                return@getCurrentUserProfile
            }
            SupabaseAuthClient.changePassword(
                context = this,
                email = email,
                currentPassword = currentPassword,
                newPassword = newPassword,
                onSuccess = {
                    SessionManager.clearCache(this)
                    finish()
                },
                onError = { errorState.value = it }
            )
        }
    }
}

@Composable
fun ChangePasswordScreen(
    title: String,
    stepTwo: Boolean,
    field1: String,
    field2: String,
    errorText: String,
    onField1Change: (String) -> Unit,
    onField2Change: (String) -> Unit,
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
                    text = "Change Password",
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
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary),
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                OutlinedTextField(
                    value = field1,
                    onValueChange = onField1Change,
                    label = { Text(if (!stepTwo) "Current password" else "New password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )

                if (stepTwo) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = field2,
                        onValueChange = onField2Change,
                        label = { Text("Confirm new password") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                }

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
                    Text("Submit")
                }
            }
        }
    }
}
