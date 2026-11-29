package com.bloxenix.player.ui.info

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.BuildConfig
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.util.AppRulesHelper
import com.bloxenix.player.util.Constants
import com.bloxenix.player.util.TelegramChannelHelper

class InfoActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            com.bloxenix.player.util.BloxenixTheme {
                InfoScreen(
                    versionName = BuildConfig.VERSION_NAME,
                    onClose = { finish() },
                    onViewWhatsNew = {
                        AppCustomDialog(
                            context = this,
                            title = "What's new in ${BuildConfig.VERSION_NAME}?",
                            message = "Bloxenix release!",
                            positiveText = "OK",
                            onPositive = {}
                        ).show()
                    },
                    onViewRules = { AppRulesHelper.showRulesDialog(this) },
                    onViewTelegram = { TelegramChannelHelper.showDialog(this) },
                    onViewAuthors = {
                        AppCustomDialog(
                            context = this,
                            title = "Authors",
                            message = "App creator:\nQqedfgvbnujm",
                            positiveText = "OK",
                            onPositive = {}
                        ).show()
                    },
                    onActivateAdmin = {
                        val uid = SessionManager.currentUserId(this)
                        if (uid != null) {
                            FirebaseClient.updateRecord(
                                Constants.COLLECTION_USERS,
                                uid,
                                mapOf("isAdmin" to true, "admin" to true),
                                {
                                    SessionManager.clearCache()
                                    Toast.makeText(this, "Admin mode activated!", Toast.LENGTH_SHORT).show()
                                },
                                { err ->
                                    Toast.makeText(this, "Error activating admin: $err", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun InfoScreen(
    versionName: String,
    onClose: () -> Unit,
    onViewWhatsNew: () -> Unit,
    onViewRules: () -> Unit,
    onViewTelegram: () -> Unit,
    onViewAuthors: () -> Unit,
    onActivateAdmin: () -> Unit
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_b),
                    contentDescription = null,
                    tint = colorResource(R.color.text_primary),
                    modifier = Modifier
                        .size(26.dp)
                        .padding(end = 4.dp)
                )

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = "About Bloxenix",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary),
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_b),
                    contentDescription = "App Logo",
                    modifier = Modifier
                        .size(80.dp)
                        .padding(top = 8.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Bloxenix",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Version $versionName",
                    fontSize = 14.sp,
                    color = colorResource(R.color.text_secondary)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onViewWhatsNew,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.surface_elevated),
                        contentColor = colorResource(R.color.text_primary)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("What's new in $versionName?")
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 20.dp),
                    color = colorResource(R.color.background_secondary)
                )

                Text(
                    text = "Bloxenix is an immersive social platform and 3D creation engine where users can build games, socialize with friends, customize avatars, script plugins, and explore virtual worlds created by the community.",
                    fontSize = 14.sp,
                    color = colorResource(R.color.text_primary),
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Key Features:",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary),
                    modifier = Modifier.align(Alignment.Start)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "• Built-in 3D Studio & Object Editor\n• Lua Scripting & UI Plugin Ecosystem\n• Multiplayer Servers & Real-time Chat\n• Marketplace & Developer Monetization\n• Full Customization & Theme Engine",
                    fontSize = 14.sp,
                    color = colorResource(R.color.text_secondary),
                    lineHeight = 20.sp,
                    modifier = Modifier.align(Alignment.Start)
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 20.dp),
                    color = colorResource(R.color.background_secondary)
                )

                Button(
                    onClick = onViewRules,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.surface_elevated),
                        contentColor = colorResource(R.color.text_primary)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Rules & Guidelines")
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onViewTelegram,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.surface_elevated),
                        contentColor = colorResource(R.color.text_primary)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("View Bloxenix channel")
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onViewAuthors,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.surface_elevated),
                        contentColor = colorResource(R.color.text_primary)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Authors")
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onActivateAdmin,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.gold_bloxys),
                        contentColor = Color.Black
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Activate admin", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "© 2026 Bloxenix. All rights reserved.",
                    fontSize = 12.sp,
                    color = colorResource(R.color.text_secondary)
                )
            }
        }
    }
}
