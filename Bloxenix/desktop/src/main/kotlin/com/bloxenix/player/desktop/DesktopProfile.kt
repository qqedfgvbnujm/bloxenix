package com.bloxenix.player.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.concurrent.CompletableFuture
import javax.swing.SwingUtilities

private const val PROFILE_SUPABASE_URL = "https://jnfggwdcicbayjttxuhd.supabase.co"
private const val PROFILE_DEFAULT_API_KEY = "sb_publishable_ycuk9TScDpH7l6byjHA1iw_8rdSVaS"

private data class DesktopProfile(
    val nickname: String,
    val username: String,
    val avatarUrl: String,
    val experience: Long,
    val bloxys: Double,
    val subscribed: Boolean,
    val verified: Boolean,
    val admin: Boolean,
    val moderator: Boolean,
    val privateAccount: Boolean
) {
    val level: Long get() = experience / 100
    val expInLevel: Long get() = experience % 100
}

private object DesktopProfileRepository {
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()

    fun load(session: DesktopAuthSession): DesktopProfile {
        val apiKey = System.getenv("SUPABASE_PUBLISHABLE_KEY")
            ?.takeIf { it.isNotBlank() } ?: PROFILE_DEFAULT_API_KEY
        val id = URLEncoder.encode(session.userId, StandardCharsets.UTF_8)
        val request = HttpRequest.newBuilder()
            .uri(URI("$PROFILE_SUPABASE_URL/rest/v1/users?select=*&id=eq.$id"))
            .timeout(Duration.ofSeconds(25))
            .header("apikey", apiKey)
            .header("Authorization", "Bearer ${session.accessToken}")
            .header("Accept", "application/json")
            .GET()
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) {
            throw IllegalStateException("Profile request failed (${response.statusCode()}). Check the account's data access policies.")
        }
        val rows = JsonParser.parseString(response.body()).asJsonArray
        if (rows.size() == 0) throw IllegalStateException("The account profile record was not found.")
        val json = rows[0].asJsonObject
        fun string(key: String) = json.get(key)?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        fun long(key: String) = runCatching { json.get(key)?.takeIf { !it.isJsonNull }?.asLong ?: 0L }.getOrDefault(0L)
        fun bool(key: String) = runCatching { json.get(key)?.takeIf { !it.isJsonNull }?.asBoolean ?: false }.getOrDefault(false)
        return DesktopProfile(
            nickname = string("nickname").ifBlank { string("username") },
            username = string("username"),
            avatarUrl = string("avatarUrl"),
            experience = long("experience"),
            bloxys = runCatching { json.get("bloxys")?.asDouble ?: 0.0 }.getOrDefault(0.0),
            subscribed = bool("isSubscribed"),
            verified = bool("verified"),
            admin = bool("isAdmin"),
            moderator = bool("isModerator"),
            privateAccount = bool("isPrivateAccount")
        )
    }
}

@Composable
internal fun DesktopProfilePage(session: DesktopAuthSession, selectedTab: String) {
    var profile by remember(session.userId) { mutableStateOf<DesktopProfile?>(null) }
    var error by remember(session.userId) { mutableStateOf<String?>(null) }
    var loading by remember(session.userId) { mutableStateOf(true) }

    LaunchedEffect(session.userId) {
        loading = true
        error = null
        CompletableFuture.supplyAsync { DesktopProfileRepository.load(session) }
            .whenComplete { result, failure ->
                SwingUtilities.invokeLater {
                    if (failure != null) {
                        error = (failure.cause?.message ?: failure.message ?: "Could not load profile").take(220)
                    } else {
                        profile = result
                    }
                    loading = false
                }
            }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Loading account profile…", color = Color(0xFF9BA0AE))
        } else if (error != null) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF222530))) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Profile could not be loaded", fontWeight = FontWeight.SemiBold)
                    Text(error!!, color = Color(0xFFFF9A91), fontSize = 13.sp)
                    Text("The app did not substitute sample account data.", color = Color(0xFF9BA0AE), fontSize = 12.sp)
                }
            }
        } else {
            val user = profile
            if (user != null) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF222530))) {
                    Row(
                        Modifier.fillMaxWidth().padding(22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(Modifier.size(76.dp).background(Color(0xFFE44855), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AccountCircle, null, tint = Color.White, modifier = Modifier.size(52.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(user.nickname.ifBlank { "Bloxenix player" }, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            Text("@${user.username}", color = Color(0xFF9BA0AE))
                            Text("Level ${user.level} · ${user.expInLevel}/100 Exp", color = Color(0xFF9BA0AE), fontSize = 13.sp)
                            if (user.avatarUrl.isNotBlank()) Text("Avatar image URL is set", color = Color(0xFF9BA0AE), fontSize = 11.sp)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileStat("Bloxys", user.bloxys.toString())
                    ProfileStat("Experience", user.experience.toString())
                    ProfileStat("Level", user.level.toString())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (user.verified) ProfileFlag("Verified", Icons.Default.Badge)
                    if (user.subscribed) ProfileFlag("Subscriber", Icons.Default.Star)
                    if (user.admin) ProfileFlag("Admin", Icons.Default.Badge)
                    if (user.moderator) ProfileFlag("Moderator", Icons.Default.Badge)
                    if (user.privateAccount) ProfileFlag("Private account", Icons.Default.AccountCircle)
                }
                when (selectedTab) {
                    "Statistics" -> ProfileStat("Total experience", user.experience.toString())
                    "Showcase" -> Text("Profile showcase data has not been loaded yet.", color = Color(0xFF9BA0AE))
                    "Inventory" -> Text("Inventory uses a separate repository and is not included in this profile request.", color = Color(0xFF9BA0AE))
                }
            }
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: String) {
    Card(Modifier.width(150.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF222530))) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, color = Color(0xFF9BA0AE), fontSize = 12.sp)
            Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
    }
}

@Composable
private fun ProfileFlag(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    AssistChip(onClick = {}, label = { Text(label) }, leadingIcon = { Icon(icon, null) })
}
