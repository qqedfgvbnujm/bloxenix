package com.bloxenix.player.ui.bxai

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.CustomMenuDialog

data class BxAiChatLine(val isUser: Boolean, val text: String)

class AiAssistantActivity : BaseActivity() {

    private val history = mutableStateOf<List<BxAiChatLine>>(emptyList())
    private var modeState = mutableStateOf("Ask BxAI")
    private var inputState = mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SessionManager.checkGuestRestriction(this) {
            setContent {
                com.bloxenix.player.util.BloxenixTheme {
                    AiAssistantScreen(
                        history = history.value,
                        mode = modeState.value,
                        inputText = inputState.value,
                        onInputChange = { inputState.value = it },
                        onClose = { finish() },
                        onSelectMode = {
                            val modes = listOf("Ask BxAI", "Create/edit with BxAI")
                            val options = modes.map { item ->
                                item to { modeState.value = item }
                            }
                            CustomMenuDialog(this, "Select AI Mode", options).show()
                        },
                        onSendMessage = { text ->
                            if (text.isNotBlank()) {
                                sendMessage(text)
                                inputState.value = ""
                            }
                        }
                    )
                }
            }
        }
    }

    private fun sendMessage(text: String) {
        val currentList = history.value.toMutableList()
        currentList.add(BxAiChatLine(isUser = true, text = text))
        history.value = currentList

        val isAsk = modeState.value == "Ask BxAI"
        val systemPrompt = if (isAsk) {
            "You are BxAI, the intelligent AI assistant for Bloxenix. Answer the user's question clearly, concisely, and accurately about games, items, friends, or studio."
        } else {
            "You are BxAI Studio & World Creation Assistant for Bloxenix. Generate detailed Lua scripts, 3D object definitions, or plugin code according to the user's instructions."
        }

        com.bloxenix.player.util.GroqApiClient.askGroq(
            context = this,
            prompt = text,
            systemInstruction = systemPrompt,
            onSuccess = { answer ->
                runOnUiThread {
                    val updated = history.value.toMutableList()
                    updated.add(BxAiChatLine(isUser = false, text = answer))
                    history.value = updated
                }
            },
            onError = { err ->
                runOnUiThread {
                    val updated = history.value.toMutableList()
                    updated.add(BxAiChatLine(isUser = false, text = err))
                    history.value = updated
                }
            }
        )
    }
}

@Composable
fun AiAssistantScreen(
    history: List<BxAiChatLine>,
    mode: String,
    inputText: String,
    onInputChange: (String) -> Unit,
    onClose: () -> Unit,
    onSelectMode: () -> Unit,
    onSendMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val accentColor = remember { com.bloxenix.player.util.ThemeManager.getCachedAccentColor(context) }
    val composeAccentColor = Color(accentColor)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colorResource(R.color.background_primary)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Standard Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_bxai),
                    contentDescription = null,
                    tint = colorResource(R.color.text_primary),
                    modifier = Modifier.size(26.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "AI Assistant",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )

                Spacer(modifier = Modifier.width(8.dp))

                // Mode Selector Pill Button
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colorResource(R.color.surface_elevated),
                    modifier = Modifier
                        .border(1.dp, colorResource(R.color.divider), RoundedCornerShape(20.dp))
                        .clickable { onSelectMode() }
                ) {
                    Text(
                        text = "Mode: $mode",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.gold_bloxys),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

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

            // Chat History
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (history.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Ask BxAI anything about Bloxenix or Studio!",
                            color = colorResource(R.color.text_secondary),
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(history) { line ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, colorResource(R.color.divider), RoundedCornerShape(12.dp)),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = colorResource(R.color.background_card))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = if (line.isUser) "You" else "BxAI",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (line.isUser) colorResource(R.color.gold_bloxys) else composeAccentColor
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = line.text,
                                        fontSize = 14.sp,
                                        color = colorResource(R.color.text_primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Input Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colorResource(R.color.background_card)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        placeholder = { Text("Ask BxAI…", color = colorResource(R.color.text_secondary)) },
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colorResource(R.color.surface_elevated),
                            unfocusedContainerColor = colorResource(R.color.surface_elevated),
                            focusedBorderColor = colorResource(R.color.gold_bloxys),
                            unfocusedBorderColor = colorResource(R.color.divider),
                            focusedTextColor = colorResource(R.color.text_primary),
                            unfocusedTextColor = colorResource(R.color.text_primary)
                        )
                    )

                    Button(
                        onClick = { onSendMessage(inputText) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorResource(R.color.bloxenix_red),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text("Send", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
