package com.bloxenix.player.ui.plugins

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.bloxenix.player.data.model.Plugin
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.AppCustomDialog

class PluginsActivity : BaseActivity() {

    private var pluginsState = mutableStateOf<List<Plugin>>(emptyList())
    private var hideCreateState = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideCreateState = intent.getBooleanExtra("extra_hide_create_button", false)

        setContent {
            PluginsScreen(
                plugins = pluginsState.value,
                hideCreate = hideCreateState,
                onClose = { finish() },
                onCreatePlugin = { startActivity(Intent(this, CreatePluginActivity::class.java)) },
                onPluginClick = { plugin -> openPluginSandboxDialog(plugin) }
            )
        }

        loadPlugins("")
    }

    private fun openPluginSandboxDialog(plugin: Plugin) {
        val filesListStr = if (plugin.files.isNotEmpty()) plugin.files.keys.joinToString(", ") else "None"
        val activeName = com.bloxenix.player.util.PluginManager.getActivePluginName(this)
        val isCurrentActive = activeName == plugin.name

        val options = mutableListOf<Pair<String, () -> Unit>>()

        options.add("Apply Plugin to App ${if (isCurrentActive) "(Active)" else ""}" to {
            com.bloxenix.player.util.PluginManager.applyPlugin(this, plugin)
        })

        options.add("Run Sandbox Test" to {
            runSandboxTest(plugin)
        })

        if (activeName != null) {
            options.add("Disable All Plugins" to {
                com.bloxenix.player.util.PluginManager.disableAllPlugins(this)
            })
        }

        com.bloxenix.player.ui.custom.CustomMenuDialog(
            context = this,
            title = "Plugin: ${plugin.name}\nFiles: $filesListStr",
            options = options
        ).show()
    }

    private fun runSandboxTest(plugin: Plugin) {
        val luaEngine = com.bloxenix.player.engine.scripting.LuaScriptEngine()
        var logOutput = ""
        luaEngine.setLogListener { log -> logOutput += "$log\n" }

        val res = luaEngine.runScript(plugin.code)
        val execResultText = res.fold(
            onSuccess = { "Executed successfully. Output:\n$logOutput" },
            onFailure = { err -> "Script Error: ${err.message}" }
        )

        val filesListStr = if (plugin.files.isNotEmpty()) plugin.files.keys.joinToString(", ") else "None"

        AppCustomDialog(
            context = this,
            title = "Sandbox: ${plugin.name}",
            message = "Author: ${plugin.authorName}\nFiles Included: $filesListStr\n\n[Script Sandbox Test]\n$execResultText",
            positiveText = "Run Again",
            negativeText = "Close",
            onPositive = { runSandboxTest(plugin) }
        ).show()
    }

    override fun onResume() {
        super.onResume()
        loadPlugins("")
    }

    private fun loadPlugins(query: String) {
        val filter = if (query.isEmpty()) "isPublic = true" else "isPublic = true && name ~ '$query'"
        FirebaseClient.getRecordsList(
            collection = "plugins",
            filter = filter,
            perPage = 30,
            onSuccess = { items ->
                val list = items.mapNotNull { FirebaseClient.gson.fromJson(it, Plugin::class.java) }
                pluginsState.value = list
            },
            onError = { err ->
                Toast.makeText(this, "Failed to load plugins: $err", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun PluginsScreen(
    plugins: List<Plugin>,
    hideCreate: Boolean,
    onClose: () -> Unit,
    onCreatePlugin: () -> Unit,
    onPluginClick: (Plugin) -> Unit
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
                    text = "Plugins",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!hideCreate) {
                        IconButton(onClick = onCreatePlugin) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = "Create Plugin",
                                tint = colorResource(R.color.white)
                            )
                        }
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

            if (plugins.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "No public plugins found", color = colorResource(R.color.text_secondary))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(plugins) { plugin ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPluginClick(plugin) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = plugin.name,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorResource(R.color.text_primary)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "By ${plugin.authorName}",
                                    fontSize = 12.sp,
                                    color = colorResource(R.color.text_secondary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
