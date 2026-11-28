package com.bloxenix.player.ui.plugins

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.util.ThemeManager

class CreatePluginActivity : BaseActivity() {

    private var pluginNameState = mutableStateOf("")
    private var pluginCodeState = mutableStateOf("// Plugin UI bridging functions & script\nfunction bridgeScreens(fromScreen, toScreen) {\n    // Custom logic between screens\n}")
    private var activeFilesState = mutableStateOf<Map<String, String>>(emptyMap())
    private var availableFilesState = mutableStateOf(mutableListOf(
        "auth_screen.xml", "main_screen.xml", "profile_screen.xml", "shop_screen.xml",
        "gameplay_screen.xml", "editor_screen.xml", "friends_screen.xml", "messages_screen.xml",
        "studio_screen.xml", "settings_screen.xml", "currency_screen.xml",
        "notifications_screen.xml", "search_screen.xml", "subscription_screen.xml", "ai_assistant_screen.xml",
        "lucky_wheel_screen.xml", "streak_screen.xml", "giveaways_screen.xml", "promos_screen.xml",
        "achievements_screen.xml", "more_screen.xml", "pause_menu.xml", "error_screen.xml",
        "activity_auth.xml", "activity_main.xml", "activity_profile.xml", "activity_shop.xml",
        "activity_gameplay.xml", "activity_editor.xml", "activity_friends.xml", "activity_messages.xml",
        "activity_studio_home.xml", "activity_settings.xml", "activity_currency.xml",
        "activity_notifications.xml", "activity_search.xml", "activity_subscription.xml", "activity_ai_assistant.xml",
        "activity_lucky_wheel.xml", "activity_streak.xml", "activity_giveaways.xml", "activity_promos.xml",
        "activity_achievements.xml", "activity_more.xml", "activity_pause_menu.xml", "activity_error_screen.xml",
        "dialog_app_custom.xml", "dialog_chat.xml", "dialog_color_picker.xml",
        "fragment_admin_settings.xml", "fragment_general_settings.xml", "fragment_ingame_settings.xml"
    ))
    private var showAddScreenPopupState = mutableStateOf(false)
    private var showCreateFileDialogState = mutableStateOf(false)
    private var newFileNameState = mutableStateOf("")

    private var bxAiPromptState = mutableStateOf("")
    private var bxAiLoadingState = mutableStateOf(false)
    private var bxAiResultState = mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.applyToActivity(this)

        setContent {
            // Dark theme compliant MaterialTheme override
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF121212),
                    surface = Color(0xFF1E1E28),
                    primary = Color(0xFF1E88E5),
                    onPrimary = Color.White,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                CreatePluginScreen(
                    pluginName = pluginNameState.value,
                    pluginCode = pluginCodeState.value,
                    activeFiles = activeFilesState.value,
                    availableFiles = availableFilesState.value,
                    showAddScreenPopup = showAddScreenPopupState.value,
                    showCreateFileDialog = showCreateFileDialogState.value,
                    newFileName = newFileNameState.value,
                    bxAiPrompt = bxAiPromptState.value,
                    isBxAiLoading = bxAiLoadingState.value,
                    bxAiResult = bxAiResultState.value,
                    onNameChange = { pluginNameState.value = it },
                    onCodeChange = { pluginCodeState.value = it },
                    onBxAiPromptChange = { bxAiPromptState.value = it },
                    onToggleAddScreenPopup = { showAddScreenPopupState.value = it },
                    onToggleCreateFileDialog = { showCreateFileDialogState.value = it },
                    onNewFileNameChange = { newFileNameState.value = it },
                    onCreateNewFile = { fileName ->
                        if (!fileName.endsWith(".xml")) {
                            Toast.makeText(this, "Filename must end with .xml", Toast.LENGTH_SHORT).show()
                        } else {
                            if (!availableFilesState.value.contains(fileName)) {
                                availableFilesState.value.add(fileName)
                            }
                            val updated = activeFilesState.value.toMutableMap()
                            updated[fileName] = getDefaultFileContent(fileName)
                            activeFilesState.value = updated
                            newFileNameState.value = ""
                            showCreateFileDialogState.value = false
                            Toast.makeText(this, "File created: $fileName", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onAddFile = { fileName ->
                        val updated = activeFilesState.value.toMutableMap()
                        if (!updated.containsKey(fileName)) {
                            updated[fileName] = getDefaultFileContent(fileName)
                            activeFilesState.value = updated
                        }
                        showAddScreenPopupState.value = false
                    },
                    onFileContentChange = { fileName, content ->
                        val updated = activeFilesState.value.toMutableMap()
                        updated[fileName] = content
                        activeFilesState.value = updated
                    },
                    onResetFile = { fileName ->
                        val updated = activeFilesState.value.toMutableMap()
                        updated[fileName] = getDefaultFileContent(fileName)
                        activeFilesState.value = updated
                        Toast.makeText(this, "Reset $fileName to default content", Toast.LENGTH_SHORT).show()
                    },
                    onDeleteFile = { fileName ->
                        val updated = activeFilesState.value.toMutableMap()
                        updated.remove(fileName)
                        activeFilesState.value = updated
                        Toast.makeText(this, "Removed $fileName from plugin", Toast.LENGTH_SHORT).show()
                    },
                    onClose = { finish() },
                    onCreate = {
                        SessionManager.checkGuestRestriction(this) {
                            performCreatePlugin()
                        }
                    },
                    onBxAiCreateEdit = { prompt ->
                        SessionManager.checkGuestRestriction(this) {
                            performCreateEditWithBxAi(prompt)
                        }
                    }
                )
            }
        }
    }

    private fun getDefaultFileContent(fileName: String): String {
        return com.bloxenix.player.util.PluginLayoutProvider.getOriginalLayoutXml(this, fileName)
    }

    private fun performCreatePlugin() {
        val name = pluginNameState.value.trim()
        val code = pluginCodeState.value
        if (name.isBlank()) {
            Toast.makeText(this, "Enter plugin name", Toast.LENGTH_SHORT).show()
            return
        }

        val uid = SessionManager.currentUserId(this) ?: return
        SessionManager.getCurrentUserProfile { user ->
            val plugin = mapOf(
                "name" to name,
                "authorId" to uid,
                "authorName" to (user?.nickname ?: "Developer"),
                "description" to "Custom plugin with multiple screens",
                "type" to "GAME",
                "code" to code,
                "files" to activeFilesState.value,
                "isPublic" to true
            )
            com.bloxenix.player.data.firebase.FirebaseClient.createRecord("plugins", plugin, { created ->
                val createdPlugin = com.bloxenix.player.data.model.Plugin(
                    id = created.get("id")?.asString ?: "",
                    name = name,
                    code = code,
                    files = activeFilesState.value,
                    authorId = uid,
                    authorName = user?.nickname ?: "Developer"
                )
                Toast.makeText(this, "Plugin published successfully!", Toast.LENGTH_SHORT).show()
                com.bloxenix.player.util.PluginManager.applyPlugin(this, createdPlugin)
            }, { err ->
                Toast.makeText(this, "Error: $err", Toast.LENGTH_SHORT).show()
            })
        }
    }

    private fun performCreateEditWithBxAi(customPrompt: String = "") {
        val name = pluginNameState.value.trim()
        val code = pluginCodeState.value
        if (name.isBlank()) {
            Toast.makeText(this, "Enter plugin name", Toast.LENGTH_SHORT).show()
            return
        }

        val uid = SessionManager.currentUserId(this) ?: return
        bxAiLoadingState.value = true
        bxAiResultState.value = ""

        val availableScreensList = "activity_main.xml, activity_gameplay.xml, activity_studio_home.xml, activity_shop.xml, activity_profile.xml"
        val addedScreensList = activeFilesState.value.entries.joinToString("\n") { "${it.key}:\n${it.value}" }

        val formattedPrompt = com.bloxenix.player.util.GroqApiClient.buildPluginPrompt(
            context = this,
            functionsLanguage = "Kotlin / Java",
            availableScreens = availableScreensList,
            addedScreens = addedScreensList,
            userPrompt = customPrompt.ifBlank { "Create or edit plugin $name" }
        )

        com.bloxenix.player.util.GroqApiClient.askGroq(
            context = this,
            prompt = formattedPrompt,
            onSuccess = { answer ->
                runOnUiThread {
                    bxAiLoadingState.value = false
                    bxAiResultState.value = answer
                    Toast.makeText(this@CreatePluginActivity, "BxAI: Plugin generated/updated", Toast.LENGTH_SHORT).show()
                }
            },
            onError = { err ->
                runOnUiThread {
                    bxAiLoadingState.value = false
                    bxAiResultState.value = err
                    Toast.makeText(this@CreatePluginActivity, err, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

@Composable
fun CreatePluginScreen(
    pluginName: String,
    pluginCode: String,
    activeFiles: Map<String, String>,
    availableFiles: List<String>,
    showAddScreenPopup: Boolean,
    showCreateFileDialog: Boolean,
    newFileName: String,
    bxAiPrompt: String,
    isBxAiLoading: Boolean,
    bxAiResult: String,
    onNameChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onBxAiPromptChange: (String) -> Unit,
    onToggleAddScreenPopup: (Boolean) -> Unit,
    onToggleCreateFileDialog: (Boolean) -> Unit,
    onNewFileNameChange: (String) -> Unit,
    onCreateNewFile: (String) -> Unit,
    onAddFile: (String) -> Unit,
    onFileContentChange: (String, String) -> Unit,
    onResetFile: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onClose: () -> Unit,
    onCreate: () -> Unit,
    onBxAiCreateEdit: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Create Plugin",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = pluginName,
                        onValueChange = onNameChange,
                        label = { Text("Plugin Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = Color.Gray,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            unfocusedLabelColor = Color.Gray,
                            focusedTextColor = MaterialTheme.colorScheme.onBackground,
                            unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Plugin UI Bridging & Functions Script",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.LightGray
                        )
                        Box {
                            Button(
                                onClick = { onToggleAddScreenPopup(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = colorResource(R.color.bloxenix_blue))
                            ) {
                                Text("Add new screen")
                            }

                            // Popup menu next to button
                            DropdownMenu(
                                expanded = showAddScreenPopup,
                                onDismissRequest = { onToggleAddScreenPopup(false) },
                                modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Button(
                                            onClick = { onToggleCreateFileDialog(true) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("+ Create New File")
                                        }
                                    },
                                    onClick = {}
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("--- Screens ---", fontWeight = FontWeight.Bold, color = Color.Gray) },
                                    onClick = {}
                                )
                                availableFiles.filter { it.endsWith(".xml") }.forEach { file ->
                                    DropdownMenuItem(
                                        text = { Text(file, color = MaterialTheme.colorScheme.onSurface) },
                                        onClick = { onAddFile(file) }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("--- Other Files ---", fontWeight = FontWeight.Bold, color = Color.Gray) },
                                    onClick = {}
                                )
                                availableFiles.filter { !it.endsWith(".xml") }.forEach { file ->
                                    DropdownMenuItem(
                                        text = { Text(file, color = MaterialTheme.colorScheme.onSurface) },
                                        onClick = { onAddFile(file) }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = pluginCode,
                        onValueChange = onCodeChange,
                        label = { Text("Bridging Functions / Script Code") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = Color.Gray,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            unfocusedLabelColor = Color.Gray,
                            focusedTextColor = MaterialTheme.colorScheme.onBackground,
                            unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                }

                // Added file cards below standard menu
                items(activeFiles.entries.toList()) { (fileName, content) ->
                    PluginFileCard(
                        fileName = fileName,
                        content = content,
                        onContentChange = { onFileContentChange(fileName, it) },
                        onReset = { onResetFile(fileName) },
                        onDelete = { onDeleteFile(fileName) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onCreate,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = colorResource(R.color.bloxenix_red))
                    ) {
                        Text("Publish Plugin")
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // BxAI Block for creating / editing plugin
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_bxai),
                                    contentDescription = "BxAI",
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = "BxAI Plugin Assistant",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Describe what plugin features, scripts, or screens you want BxAI to create or edit.",
                                fontSize = 12.sp,
                                color = Color.LightGray
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = bxAiPrompt,
                                onValueChange = onBxAiPromptChange,
                                label = { Text("Instructions for BxAI") },
                                placeholder = { Text("e.g. 'Create a shop screen plugin with Lua script'") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = Color.Gray,
                                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                                    unfocusedLabelColor = Color.Gray,
                                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                                )
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { onBxAiCreateEdit(bxAiPrompt) },
                                enabled = !isBxAiLoading,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = colorResource(R.color.bloxenix_blue))
                            ) {
                                if (isBxAiLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("BxAI Processing...")
                                } else {
                                    Text("Create / Edit with BxAI")
                                }
                            }

                            if (bxAiResult.isNotBlank()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF252538))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "BxAI Response:",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colorResource(R.color.gold_bloxys)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = bxAiResult,
                                            fontSize = 12.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }

        // Create New File Dialog
        if (showCreateFileDialog) {
            AlertDialog(
                onDismissRequest = { onToggleCreateFileDialog(false) },
                title = { Text("Create New File", color = MaterialTheme.colorScheme.onSurface) },
                text = {
                    Column {
                        Text("Enter filename (must end with .xml):", fontSize = 12.sp, color = Color.LightGray)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newFileName,
                            onValueChange = onNewFileNameChange,
                            placeholder = { Text("e.g. custom_screen.xml") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.Gray,
                                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                            )
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = { onCreateNewFile(newFileName) }) {
                        Text("Create")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onToggleCreateFileDialog(false) }) {
                        Text("Cancel", color = Color.LightGray)
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface
            )
        }
    }
}

@Composable
fun PluginFileCard(
    fileName: String,
    content: String,
    onContentChange: (String) -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit
) {
    val status = remember(content) {
        when {
            content.isBlank() -> FileStatus.ERROR
            content.contains("<!-- error") -> FileStatus.ERROR
            content.contains("TODO") -> FileStatus.WARNING
            else -> FileStatus.GOOD
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FileStatusIcon(status = status)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = fileName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onReset) {
                        Text("Reset", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    TextButton(onClick = onDelete) {
                        Text("Delete", fontSize = 12.sp, color = colorResource(R.color.bloxenix_red))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = content,
                onValueChange = onContentChange,
                label = { Text("XML Code for $fileName") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Gray,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor = Color.Gray,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                )
            )

            val statusText = when (status) {
                FileStatus.GOOD -> "All checks passed (No errors)"
                FileStatus.WARNING -> "Warning: Unused or TODO item detected"
                FileStatus.ERROR -> "Error: File content is empty or malformed"
            }
            val statusColor = when (status) {
                FileStatus.GOOD -> Color(0xFF4CAF50)
                FileStatus.WARNING -> Color(0xFFFFC107)
                FileStatus.ERROR -> Color(0xFFF44336)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = statusText,
                fontSize = 11.sp,
                color = statusColor
            )
        }
    }
}

enum class FileStatus {
    GOOD, WARNING, ERROR
}

@Composable
fun FileStatusIcon(status: FileStatus) {
    Canvas(modifier = Modifier.size(20.dp)) {
        when (status) {
            FileStatus.GOOD -> {
                drawCircle(color = Color(0xFF4CAF50))
                drawCircle(color = Color.White, radius = 3.dp.toPx())
            }
            FileStatus.WARNING -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width / 2f, 0f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(path = path, color = Color(0xFFFFC107))
            }
            FileStatus.ERROR -> {
                drawRect(color = Color(0xFFF44336))
            }
        }
    }
}
