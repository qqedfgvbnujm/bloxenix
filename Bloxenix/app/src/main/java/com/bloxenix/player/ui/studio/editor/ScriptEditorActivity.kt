package com.bloxenix.player.ui.studio.editor

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.appcompat.app.AppCompatActivity
import com.bloxenix.player.R
import com.bloxenix.player.data.repository.ScriptRepository
import com.bloxenix.player.engine.scripting.LuaScriptEngine
import com.bloxenix.player.util.Constants

class ScriptEditorActivity : AppCompatActivity() {

    private lateinit var luaEngine: LuaScriptEngine
    private lateinit var gameId: String
    private lateinit var objectIds: Array<String>
    private var scriptSourceState = mutableStateOf("")
    private var scriptOutputState = mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        gameId = intent.getStringExtra(Constants.EXTRA_GAME_ID) ?: ""
        objectIds = intent.getStringArrayExtra("extra_object_ids") ?: emptyArray()

        luaEngine = LuaScriptEngine()
        luaEngine.setLogListener { log ->
            runOnUiThread {
                scriptOutputState.value += "$log\n"
            }
        }

        setContent {
            ScriptEditorScreen(
                targetInfo = "Editing script for: ${objectIds.joinToString(", ")}",
                source = scriptSourceState.value,
                output = scriptOutputState.value,
                onSourceChange = { scriptSourceState.value = it },
                onClose = { finish() },
                onRun = {
                    scriptOutputState.value = ""
                    val result = luaEngine.runScript(scriptSourceState.value)
                    result.onSuccess { value ->
                        if (value != null && !value.isnil()) {
                            scriptOutputState.value += "Return: $value\n"
                        }
                    }.onFailure { error ->
                        scriptOutputState.value += "Error: ${error.message}\n"
                    }
                },
                onSave = { saveScript() },
                onBxAiGenerate = {
                    scriptSourceState.value += "\n\n-- AI Generated Lua Script:\nfunction onTouch()\n    print('Object touched!')\nend"
                    Toast.makeText(this, "BxAI generated script snippet", Toast.LENGTH_SHORT).show()
                }
            )
        }

        loadExistingScript()
    }

    private fun loadExistingScript() {
        if (gameId.isEmpty() || objectIds.isEmpty()) return
        val firstObjectId = objectIds.first()
        ScriptRepository.loadScript(gameId, firstObjectId) { source ->
            if (source != null) {
                scriptSourceState.value = source
            }
        }
    }

    private fun saveScript() {
        if (gameId.isEmpty() || objectIds.isEmpty()) {
            Toast.makeText(this, "Missing game context, cannot save", Toast.LENGTH_SHORT).show()
            return
        }
        val source = scriptSourceState.value
        var remaining = objectIds.size
        var anyFailed = false

        for (objectId in objectIds) {
            ScriptRepository.saveScript(gameId, objectId, source) { success ->
                if (!success) anyFailed = true
                remaining--
                if (remaining == 0) {
                    if (anyFailed) {
                        Toast.makeText(this, "Some scripts failed to save", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Script saved", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }
            }
        }
    }
}

@Composable
fun ScriptEditorScreen(
    targetInfo: String,
    source: String,
    output: String,
    onSourceChange: (String) -> Unit,
    onClose: () -> Unit,
    onRun: () -> Unit,
    onSave: () -> Unit,
    onBxAiGenerate: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary))
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Desktop Top Toolbar
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .padding(top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = targetInfo,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.text_primary),
                        modifier = Modifier.weight(1f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onBxAiGenerate) {
                            Text("BxAI Generate")
                        }
                        Button(onClick = onRun) {
                            Text("Run Code")
                        }
                        Button(onClick = onSave) {
                            Text("Save")
                        }
                        IconButton(onClick = onClose) {
                            Icon(
                                painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                                contentDescription = "Close",
                                tint = colorResource(R.color.text_primary)
                            )
                        }
                    }
                }
            }

            // Desktop IDE Body
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            ) {
                // Code Editor Workspace
                OutlinedTextField(
                    value = source,
                    onValueChange = onSourceChange,
                    label = { Text("Lua Source Code Editor") },
                    textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(2f)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Console / Log Output Panel
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Console / Log Output:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorResource(R.color.gold_bloxys)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = output.ifEmpty { "Console output will appear here after running script..." },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = colorResource(R.color.text_secondary)
                        )
                    }
                }
            }
        }
    }
}
