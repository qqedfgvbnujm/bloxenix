package com.bloxenix.player.desktop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

private val Bg = Color(0xFF101116)
private val Panel = Color(0xFF1A1C24)
private val Card = Color(0xFF222530)
private val Accent = Color(0xFFE44855)
private val Muted = Color(0xFF9BA0AE)

private data class NavItem(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private val menuItems = listOf(
    NavItem("Bloxys", Icons.Default.CurrencyExchange), NavItem("Subscription", Icons.Default.Star),
    NavItem("Search", Icons.Default.Search), NavItem("Messages", Icons.Default.Mail),
    NavItem("Friends", Icons.Default.People), NavItem("Groups", Icons.Default.Groups),
    NavItem("Notifications", Icons.Default.Notifications), NavItem("Streak", Icons.Default.LocalFireDepartment),
    NavItem("Exp", Icons.Default.Bolt), NavItem("Promos", Icons.Default.LocalOffer),
    NavItem("Lucky Wheel", Icons.Default.Casino), NavItem("Giveaways", Icons.Default.CardGiftcard),
    NavItem("Avatar Shop", Icons.Default.ShoppingBag), NavItem("Achievements", Icons.Default.EmojiEvents),
    NavItem("Studio", Icons.Default.Code), NavItem("Plugins", Icons.Default.Extension),
    NavItem("BxAI Assistant", Icons.Default.AutoAwesome), NavItem("Settings", Icons.Default.Settings)
)
private data class GameCard(val name: String, val creator: String, val players: String, val description: String)
private val games = listOf(
    GameCard("Bloxenix World", "Bloxenix", "1.2K", "Explore a world built by the community."),
    GameCard("Sky Islands", "Studio Team", "842", "Discover floating islands and hidden places."),
    GameCard("City Life", "Community", "526", "Build, explore and meet other players."),
    GameCard("Obby Challenge", "Bloxenix", "318", "A platform challenge with checkpoints."),
    GameCard("Racing Arena", "Community", "204", "Compete on creative racing tracks."),
    GameCard("Sandbox", "Studio Team", "96", "Create and experiment freely.")
)

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Bloxenix") {
        MaterialTheme(colorScheme = darkColorScheme(
            primary = Accent, background = Bg, surface = Panel,
            onBackground = Color.White, onSurface = Color.White
        )) {
            BloxenixDesktop()
        }
    }
}

@Composable
private fun BloxenixDesktop() {
    var page by remember { mutableStateOf("Home") }
    var selectedGame by remember { mutableStateOf<GameCard?>(null) }
    var gameRunning by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf<String?>(null) }
    var eventMessage by remember { mutableStateOf("No game events yet") }
    var search by remember { mutableStateOf("") }

    fun finishGame(silent: Boolean) {
        if (!silent) eventMessage = "PlayerExit event fired"
        gameRunning = false
        paused = false
        confirmation = null
        selectedGame = null
        page = "Home"
    }
    fun respawn(silent: Boolean) {
        if (!silent) eventMessage = "PlayerRespawn event fired"
        paused = false
        confirmation = null
    }

    val showMorePanel = !gameRunning && (page == "Home" || page == "Profile" || menuItems.any { it.title == page })

    Row(Modifier.fillMaxSize().background(Bg)) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            // The desktop home header intentionally retains the mobile top-bar structure.
            Row(
                Modifier.fillMaxWidth().height(68.dp).background(Panel).padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("BLOXENIX", color = Color.White, fontWeight = FontWeight.Black, fontSize = 21.sp)
                Spacer(Modifier.width(28.dp))
                if (page == "Home") {
                    Text("Discover games and experiences", color = Muted, fontSize = 13.sp)
                } else {
                    Text(page, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = { page = "Search" }) { Icon(Icons.Default.Search, null); Spacer(Modifier.width(6.dp)); Text("Search") }
                Spacer(Modifier.width(10.dp))
                OutlinedButton(onClick = { page = "Notifications" }) { Icon(Icons.Default.Notifications, null) }
                Spacer(Modifier.width(10.dp))
                Text("B  1,250", color = Color.White, modifier = Modifier.clickable { page = "Bloxys" }.padding(10.dp))
                Spacer(Modifier.width(12.dp))
                Text("Q", color = Color.White, modifier = Modifier.background(Accent, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 8.dp))
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (gameRunning && selectedGame != null) {
                    GameViewport(
                        game = selectedGame!!, paused = paused,
                        onPause = { paused = !paused },
                        onLeave = { confirmation = "leave" },
                        onRespawn = { confirmation = "respawn" },
                        onKey = { key ->
                            when (key) {
                                Key.Escape -> paused = !paused
                                else -> Unit
                            }
                        }
                    )
                } else if (page == "Home") {
                    HomePage(
                        games = games,
                        onOpen = { selectedGame = it; gameRunning = true; paused = false },
                        onPage = { page = it }
                    )
                } else {
                    SectionPage(page = page, search = search, onSearch = { search = it },
                        onBack = { page = "Home" },
                        onGame = { selectedGame = it; gameRunning = true; page = "Home" })
                }
            }
        }

        // The More sidebar is visible only on Home and pages opened from its navigation.
        if (showMorePanel) {
            Column(
                Modifier.width(244.dp).fillMaxHeight().background(Panel)
                    .border(BorderStroke(1.dp, Color(0xFF30333E))).padding(14.dp)
            ) {
                Text("WORKSPACE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                NavCard("Home", Icons.Default.Home, page == "Home") { page = "Home"; gameRunning = false }
                Spacer(Modifier.height(8.dp))
                Text("SECTIONS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(menuItems) { item ->
                        NavCard(item.title, item.icon, page == item.title) {
                            page = item.title
                            gameRunning = false
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                HorizontalDivider(color = Color(0xFF343744))
                NavCard("Profile", Icons.Default.AccountCircle, page == "Profile") { page = "Profile"; gameRunning = false }
            }
        }
    }

    if (confirmation != null) {
        val isLeave = confirmation == "leave"
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(if (isLeave) "Leave game?" else "Respawn?") },
            text = { Text(if (isLeave) "Choose how to leave this experience." else "Choose how to respawn in this experience.") },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { if (isLeave) finishGame(false) else respawn(false) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isLeave) "Leave game" else "Respawn")
                    }
                    OutlinedButton(onClick = { if (isLeave) finishGame(true) else respawn(true) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isLeave) "Leave silently" else "Respawn immediately")
                    }
                    TextButton(onClick = { confirmation = null }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isLeave) "Stay in game" else "Don't respawn")
                    }
                }
            },
            dismissButton = {},
            containerColor = Panel
        )
    }
}

@Composable
private fun NavCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(42.dp)
            .background(if (selected) Accent.copy(alpha = .18f) else Card, RoundedCornerShape(11.dp))
            .border(1.dp, if (selected) Accent.copy(alpha = .55f) else Color.Transparent, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick).padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (selected) Accent else Muted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(11.dp))
        Text(title, color = if (selected) Color.White else Color(0xFFD8DAE1), fontSize = 13.sp)
    }
}

@Composable
private fun HomePage(games: List<GameCard>, onOpen: (GameCard) -> Unit, onPage: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 34.dp, vertical = 26.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Welcome to Bloxenix", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Find your next experience.", color = Muted)
            }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = { onPage("Profile") }) { Icon(Icons.Default.AccountCircle, null); Spacer(Modifier.width(7.dp)); Text("Your profile") }
        }
        Spacer(Modifier.height(24.dp))
        Text("CONTINUE PLAYING", color = Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GameTile(GameCard("Recently played", "Bloxenix", "—", "Your recent experiences appear here."), onOpen)
            GameTile(GameCard("Your favorites", "Library", "—", "Your favorite games appear here."), onOpen)
        }
        Spacer(Modifier.height(25.dp))
        Text("RECOMMENDED", color = Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { games.take(3).forEach { GameTile(it, onOpen) } }
        Spacer(Modifier.height(25.dp))
        Text("ALL GAMES", color = Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            games.chunked(3).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { row.forEach { GameTile(it, onOpen) } } }
        }
    }
}

@Composable
private fun GameTile(game: GameCard, onOpen: (GameCard) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val scale by animateFloatAsState(if (hovered) 1.035f else 1f, label = "gameCardHover")
    Column(
        Modifier.width(220.dp).scale(scale).background(Card, RoundedCornerShape(16.dp))
            .border(1.dp, if (hovered) Accent.copy(alpha = .7f) else Color(0xFF343744), RoundedCornerShape(16.dp))
            .hoverable(interactionSource = interaction).clickable { onOpen(game) }
            .padding(12.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(104.dp).background(Color(0xFF343B50), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.SportsEsports, null, tint = Color(0xFFB8C6EA), modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(game.name, fontWeight = FontWeight.Bold)
        Text(game.creator, color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("●  ${game.players} online", color = Color(0xFF7CD99B), fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            if (hovered) Button(onClick = { onOpen(game) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) { Text("Play", fontSize = 12.sp) }
        }
    }
}

@Composable
private fun SectionPage(page: String, search: String, onSearch: (String) -> Unit, onBack: () -> Unit, onGame: (GameCard) -> Unit) {
    val descriptions = mapOf(
        "Bloxys" to "Currency balance, earning history and available offers.",
        "Subscription" to "Subscription plans, benefits and renewal information.",
        "Search" to "Find games, players and community content.",
        "Messages" to "Your conversations and direct messages.",
        "Friends" to "Friends list, requests and online status.",
        "Groups" to "Discover groups and manage your memberships.",
        "Notifications" to "System, social and game notifications.",
        "Streak" to "Daily activity and streak rewards.",
        "Exp" to "Experience points, levels and progression.",
        "Promos" to "Redeem promotional codes and view active promotions.",
        "Lucky Wheel" to "Daily prize wheel and reward history.",
        "Giveaways" to "Browse active giveaways and your entries.",
        "Avatar Shop" to "Browse avatar items and customization options.",
        "Achievements" to "Milestones, badges and completed achievements.",
        "Studio" to "Your creations, projects and game settings.",
        "Plugins" to "Installed tools and available plugins.",
        "BxAI Assistant" to "AI assistant conversations and tools.",
        "Settings" to "Account, privacy, appearance and in-game settings.",
        "Profile" to "Player identity, avatar, statistics and profile showcase."
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 1000.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(page, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onBack) { Text("Home") }
            }
            Spacer(Modifier.height(8.dp))
            Text(descriptions[page] ?: "Bloxenix $page", color = Muted)
            Spacer(Modifier.height(20.dp))
            if (page == "Search") {
                OutlinedTextField(value = search, onValueChange = onSearch, modifier = Modifier.fillMaxWidth(), label = { Text("Search games and players") }, leadingIcon = { Icon(Icons.Default.Search, null) })
                Spacer(Modifier.height(18.dp))
                games.filter { it.name.contains(search, true) }.forEach { GameTile(it, onGame) }
            } else {
                val actions = when (page) {
                    "Studio" -> listOf("My games", "Create new game", "Drafts", "Published games")
                    "Settings" -> listOf("General", "Privacy", "Theme & appearance", "In-game settings", "Studio settings", "Security")
                    "Friends" -> listOf("All friends", "Requests", "Find players")
                    "Groups" -> listOf("Discover groups", "My groups", "Create group")
                    "Messages" -> listOf("Inbox", "Unread", "Archived")
                    "Avatar Shop" -> listOf("Featured", "Characters", "Clothing", "Accessories", "Inventory")
                    "Achievements" -> listOf("All achievements", "Unlocked", "Progress")
                    "Notifications" -> listOf("All", "Unread", "Mentions")
                    "Plugins" -> listOf("Installed", "Discover", "Create plugin")
                    else -> listOf("Overview", "Recent activity", "View all")
                }
                actions.forEach { action ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).background(Card, RoundedCornerShape(12.dp)).clickable { }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(action, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.ChevronRight, null, tint = Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun GameViewport(
    game: GameCard, paused: Boolean, onPause: () -> Unit, onLeave: () -> Unit,
    onRespawn: () -> Unit, onKey: (Key) -> Unit
) {
    var held by remember { mutableStateOf(setOf<String>()) }
    Box(
        Modifier.fillMaxSize().background(Color(0xFF111827))
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    val ctrl = event.isCtrlPressed
                    when {
                        ctrl && event.key == Key.L -> { onLeave(); true }
                        ctrl && event.key == Key.R -> { onRespawn(); true }
                        event.key == Key.Escape -> { onKey(event.key); true }
                        event.key == Key.W || event.key == Key.A || event.key == Key.S || event.key == Key.D || event.key == Key.Spacebar -> {
                            held = held + when (event.key) { Key.Spacebar -> "SPACE"; else -> event.key.toString().substringAfterLast(".").uppercase() }; true
                        }
                        else -> false
                    }
                } else if (event.type == KeyEventType.KeyUp) {
                    held = held - when (event.key) { Key.Spacebar -> "SPACE"; else -> event.key.toString().substringAfterLast(".").uppercase() }
                    false
                } else false
            }.focusable()
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Landscape, null, tint = Color(0xFF8DA7C7), modifier = Modifier.size(100.dp))
            Text(game.name, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("Game world viewport", color = Muted)
        }
        Row(Modifier.align(Alignment.TopEnd).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HudButton("Mic") {}
            HudButton("Chat") {}
            HudButton("Actions") {}
            HudButton(if (paused) "Resume" else "Pause", onPause)
        }
        Column(Modifier.align(Alignment.TopStart).padding(14.dp)) {
            Text("60 FPS  |  Ping: -- ms", color = Color(0xFF79F2A5), fontSize = 12.sp)
            Text("W A S D: move   Space: jump", color = Color.White, fontSize = 12.sp)
            Text("Esc: pause   Ctrl+L: leave   Ctrl+R: respawn", color = Color.White, fontSize = 12.sp)
        }
        Text("Keys: ${held.sorted().joinToString("  ")}", color = Color.White, modifier = Modifier.align(Alignment.BottomStart).padding(16.dp))
        if (paused) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .72f)), contentAlignment = Alignment.Center) {
                Column(Modifier.width(320.dp).background(Panel, RoundedCornerShape(18.dp)).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Paused", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = onPause, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
                    OutlinedButton(onClick = onLeave, modifier = Modifier.fillMaxWidth()) { Text("Leave game") }
                    OutlinedButton(onClick = onRespawn, modifier = Modifier.fillMaxWidth()) { Text("Respawn") }
                }
            }
        }
    }
}

@Composable
private fun HudButton(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) { Text(label, fontSize = 12.sp) }
}
