package com.bloxenix.player.desktop

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import kotlinx.coroutines.delay

enum class DesktopScreen {
    SPLASH, AUTH, MAIN, PROFILE, SHOP, STUDIO, MESSAGES, FRIENDS,
    CURRENCY, PROMOS, STREAK, LUCKY_WHEEL, GIVEAWAYS, GROUPS,
    ACTIVE_SERVERS, ACHIEVEMENTS, SUBSCRIPTION, GAMEPASSES, EXP,
    PLUGINS, AI_ASSISTANT, SETTINGS, INFO, SEARCH, NOTIFICATIONS,
    REPORTS
}

val BloxenixRed = Color(0xFFFF4B4B)
val BackgroundPrimary = Color(0xFF0A0A0A)
val BackgroundSecondary = Color(0xFF141414)
val BackgroundCard = Color(0xFF1E1E1E)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFF9E9E9E)
val GoldBloxys = Color(0xFFFFD700)

data class DesktopUserData(
    val nickname: String,
    val username: String,
    val level: Int,
    val exp: Int,
    val bloxys: Long
)

data class DesktopGameItem(
    val id: String,
    val title: String,
    val author: String,
    val onlineCount: Int,
    val rating: Float,
    val category: String,
    val colorHex: String
)

val sampleGames = listOf(
    DesktopGameItem("1", "Bloxenix World Tycoon", "DevTeam", 1420, 4.8f, "Tycoon", "#FF4B4B"),
    DesktopGameItem("2", "Cyber Survival 3D", "AlexBuilder", 980, 4.6f, "Action", "#1E88E5"),
    DesktopGameItem("3", "Obby Parkour Legends", "ObstacleKing", 2300, 4.9f, "Obby", "#43A047"),
    DesktopGameItem("4", "City Life Simulator", "SimMaster", 750, 4.5f, "Roleplay", "#FB8C00"),
    DesktopGameItem("5", "Space Exploration RPG", "AstroDev", 610, 4.7f, "Adventure", "#8E24AA"),
    DesktopGameItem("6", "Magic Arena Legends", "SpellCaster", 1150, 4.8f, "PVP", "#00ACC1")
)

fun parseHexColor(hex: String, defaultColor: Color): Color {
    val clean = hex.trim().let { if (it.startsWith("#")) it.substring(1) else it }
    return try {
        val longVal = clean.toLong(16)
        if (clean.length == 6) {
            Color(0xFF000000 or longVal)
        } else if (clean.length == 8) {
            Color(longVal)
        } else defaultColor
    } catch (_: Exception) {
        defaultColor
    }
}

@Composable
fun DesktopVectorIcon(type: String, modifier: Modifier = Modifier.size(18.dp), tint: Color = TextPrimary) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.12f

        when (type) {
            "SEARCH" -> {
                val r = w * 0.3f
                val center = Offset(w * 0.4f, h * 0.4f)
                drawCircle(color = tint, radius = r, center = center, style = Stroke(width = stroke))
                drawLine(color = tint, start = Offset(w * 0.62f, h * 0.62f), end = Offset(w * 0.9f, h * 0.9f), strokeWidth = stroke * 1.3f)
            }
            "NOTIFICATIONS" -> {
                drawCircle(color = tint, radius = w * 0.3f, center = Offset(w * 0.5f, h * 0.4f), style = Stroke(width = stroke))
                drawCircle(color = tint, radius = w * 0.1f, center = Offset(w * 0.5f, h * 0.82f))
            }
            "MESSAGES" -> {
                drawRect(color = tint, topLeft = Offset(w * 0.1f, h * 0.2f), size = Size(w * 0.8f, h * 0.6f), style = Stroke(width = stroke))
                drawLine(color = tint, start = Offset(w * 0.1f, h * 0.2f), end = Offset(w * 0.5f, h * 0.5f), strokeWidth = stroke)
                drawLine(color = tint, start = Offset(w * 0.9f, h * 0.2f), end = Offset(w * 0.5f, h * 0.5f), strokeWidth = stroke)
            }
            "PROFILE" -> {
                drawCircle(color = tint, radius = w * 0.25f, center = Offset(w * 0.5f, h * 0.32f), style = Stroke(width = stroke))
                drawArc(color = tint, startAngle = 180f, sweepAngle = 180f, useCenter = false, topLeft = Offset(w * 0.15f, h * 0.52f), size = Size(w * 0.7f, h * 0.4f), style = Stroke(width = stroke))
            }
            "FRIENDS" -> {
                drawCircle(color = tint, radius = w * 0.18f, center = Offset(w * 0.35f, h * 0.3f))
                drawCircle(color = tint, radius = w * 0.18f, center = Offset(w * 0.65f, h * 0.3f))
                drawArc(color = tint, startAngle = 0f, sweepAngle = 180f, useCenter = true, topLeft = Offset(w * 0.15f, h * 0.55f), size = Size(w * 0.7f, h * 0.35f))
            }
            "SHOP" -> {
                drawRect(color = tint, topLeft = Offset(w * 0.15f, h * 0.3f), size = Size(w * 0.7f, h * 0.45f), style = Stroke(width = stroke))
                drawCircle(color = tint, radius = w * 0.08f, center = Offset(w * 0.3f, h * 0.85f))
                drawCircle(color = tint, radius = w * 0.08f, center = Offset(w * 0.7f, h * 0.85f))
            }
            "STUDIO" -> {
                drawLine(color = tint, start = Offset(w * 0.2f, h * 0.8f), end = Offset(w * 0.8f, h * 0.2f), strokeWidth = stroke * 1.5f)
                drawCircle(color = tint, radius = w * 0.12f, center = Offset(w * 0.8f, h * 0.2f))
            }
            "CURRENCY" -> {
                drawCircle(color = tint, radius = w * 0.35f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = stroke))
                drawLine(color = tint, start = Offset(w * 0.35f, h * 0.35f), end = Offset(w * 0.65f, h * 0.35f), strokeWidth = stroke)
                drawLine(color = tint, start = Offset(w * 0.35f, h * 0.65f), end = Offset(w * 0.65f, h * 0.65f), strokeWidth = stroke)
            }
            "PROMOS" -> {
                drawRect(color = tint, topLeft = Offset(w * 0.15f, h * 0.25f), size = Size(w * 0.7f, h * 0.5f), style = Stroke(width = stroke))
                drawLine(color = tint, start = Offset(w * 0.5f, h * 0.25f), end = Offset(w * 0.5f, h * 0.75f), strokeWidth = stroke)
            }
            "STREAK" -> {
                drawRect(color = tint, topLeft = Offset(w * 0.2f, h * 0.25f), size = Size(w * 0.6f, h * 0.6f), style = Stroke(width = stroke))
                drawLine(color = tint, start = Offset(w * 0.35f, h * 0.15f), end = Offset(w * 0.35f, h * 0.35f), strokeWidth = stroke)
                drawLine(color = tint, start = Offset(w * 0.65f, h * 0.15f), end = Offset(w * 0.65f, h * 0.35f), strokeWidth = stroke)
            }
            "LUCKY_WHEEL" -> {
                drawCircle(color = tint, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = stroke))
                drawLine(color = tint, start = Offset(w * 0.5f, h * 0.5f), end = Offset(w * 0.8f, h * 0.2f), strokeWidth = stroke)
            }
            "GIVEAWAYS" -> {
                drawRect(color = tint, topLeft = Offset(w * 0.2f, h * 0.35f), size = Size(w * 0.6f, h * 0.5f), style = Stroke(width = stroke))
                drawArc(color = tint, startAngle = 180f, sweepAngle = 180f, useCenter = false, topLeft = Offset(w * 0.25f, h * 0.15f), size = Size(w * 0.5f, h * 0.4f), style = Stroke(width = stroke))
            }
            "GROUPS" -> {
                drawCircle(color = tint, radius = w * 0.15f, center = Offset(w * 0.5f, h * 0.3f))
                drawCircle(color = tint, radius = w * 0.12f, center = Offset(w * 0.25f, h * 0.35f))
                drawCircle(color = tint, radius = w * 0.12f, center = Offset(w * 0.75f, h * 0.35f))
                drawArc(color = tint, startAngle = 0f, sweepAngle = 180f, useCenter = true, topLeft = Offset(w * 0.2f, h * 0.55f), size = Size(w * 0.6f, h * 0.35f))
            }
            "ACTIVE_SERVERS" -> {
                drawRect(color = tint, topLeft = Offset(w * 0.15f, h * 0.15f), size = Size(w * 0.7f, h * 0.25f), style = Stroke(width = stroke))
                drawRect(color = tint, topLeft = Offset(w * 0.15f, h * 0.55f), size = Size(w * 0.7f, h * 0.25f), style = Stroke(width = stroke))
            }
            "ACHIEVEMENTS" -> {
                drawRect(color = tint, topLeft = Offset(w * 0.25f, h * 0.15f), size = Size(w * 0.5f, h * 0.4f), style = Stroke(width = stroke))
                drawLine(color = tint, start = Offset(w * 0.5f, h * 0.55f), end = Offset(w * 0.5f, h * 0.85f), strokeWidth = stroke * 1.5f)
                drawLine(color = tint, start = Offset(w * 0.3f, h * 0.85f), end = Offset(w * 0.7f, h * 0.85f), strokeWidth = stroke * 1.5f)
            }
            "SUBSCRIPTION" -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.5f, h * 0.15f)
                    lineTo(w * 0.62f, h * 0.38f)
                    lineTo(w * 0.88f, h * 0.38f)
                    lineTo(w * 0.67f, h * 0.54f)
                    lineTo(w * 0.75f, h * 0.82f)
                    lineTo(w * 0.5f, h * 0.65f)
                    lineTo(w * 0.25f, h * 0.82f)
                    lineTo(w * 0.33f, h * 0.54f)
                    lineTo(w * 0.12f, h * 0.38f)
                    lineTo(w * 0.38f, h * 0.38f)
                    close()
                }
                drawPath(path = path, color = tint, style = Stroke(width = stroke))
            }
            "GAMEPASSES" -> {
                drawCircle(color = tint, radius = w * 0.35f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = stroke))
                drawRect(color = tint, topLeft = Offset(w * 0.35f, h * 0.35f), size = Size(w * 0.3f, h * 0.3f))
            }
            "PLUGINS" -> {
                drawRect(color = tint, topLeft = Offset(w * 0.25f, h * 0.2f), size = Size(w * 0.5f, h * 0.45f), style = Stroke(width = stroke))
                drawLine(color = tint, start = Offset(w * 0.38f, h * 0.65f), end = Offset(w * 0.38f, h * 0.85f), strokeWidth = stroke)
                drawLine(color = tint, start = Offset(w * 0.62f, h * 0.65f), end = Offset(w * 0.62f, h * 0.85f), strokeWidth = stroke)
            }
            "AI_ASSISTANT" -> {
                drawRect(color = tint, topLeft = Offset(w * 0.2f, h * 0.25f), size = Size(w * 0.6f, h * 0.5f), style = Stroke(width = stroke))
                drawCircle(color = tint, radius = w * 0.08f, center = Offset(w * 0.38f, h * 0.45f))
                drawCircle(color = tint, radius = w * 0.08f, center = Offset(w * 0.62f, h * 0.45f))
                drawLine(color = tint, start = Offset(w * 0.35f, h * 0.62f), end = Offset(w * 0.65f, h * 0.62f), strokeWidth = stroke)
            }
            "SETTINGS" -> {
                drawCircle(color = tint, radius = w * 0.35f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = stroke))
                drawCircle(color = tint, radius = w * 0.12f, center = Offset(w * 0.5f, h * 0.5f))
            }
            "REPORTS" -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.5f, h * 0.15f)
                    lineTo(w * 0.88f, h * 0.82f)
                    lineTo(w * 0.12f, h * 0.82f)
                    close()
                }
                drawPath(path = path, color = tint, style = Stroke(width = stroke))
                drawLine(color = tint, start = Offset(w * 0.5f, h * 0.4f), end = Offset(w * 0.5f, h * 0.6f), strokeWidth = stroke)
                drawCircle(color = tint, radius = w * 0.05f, center = Offset(w * 0.5f, h * 0.72f))
            }
            "INFO" -> {
                drawCircle(color = tint, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = stroke))
                drawCircle(color = tint, radius = w * 0.06f, center = Offset(w * 0.5f, h * 0.32f))
                drawLine(color = tint, start = Offset(w * 0.5f, h * 0.45f), end = Offset(w * 0.5f, h * 0.72f), strokeWidth = stroke)
            }
            "LOGOUT" -> {
                drawRect(color = tint, topLeft = Offset(w * 0.1f, h * 0.2f), size = Size(w * 0.45f, h * 0.6f), style = Stroke(width = stroke))
                drawLine(color = tint, start = Offset(w * 0.45f, h * 0.5f), end = Offset(w * 0.9f, h * 0.5f), strokeWidth = stroke * 1.2f)
            }
            else -> {
                drawCircle(color = tint, radius = w * 0.35f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = stroke))
            }
        }
    }
}

fun main() = application {
    var currentScreen by remember { mutableStateOf(DesktopScreen.SPLASH) }
    var isLoggedIn by remember { mutableStateOf(false) }
    var hideAnimation by remember { mutableStateOf(false) }
    var currentUser by remember { mutableStateOf(DesktopUserData("Player", "bloxenix_user", 5, 45, 1000L)) }
    var primaryHex by remember { mutableStateOf("#FF4B4B") }

    val appIconPath = "drawable/ic_launcher.png"
    val primaryColor = remember(primaryHex) { parseHexColor(primaryHex, BloxenixRed) }

    LaunchedEffect(Unit) {
        delay(1500L)
        currentScreen = if (isLoggedIn) DesktopScreen.MAIN else DesktopScreen.AUTH
    }

    Window(
        onCloseRequest = ::exitApplication,
        title = "Bloxenix",
        icon = painterResource(appIconPath),
        state = WindowState(size = DpSize(1280.dp, 800.dp))
    ) {
        LaunchedEffect(appIconPath) {
            try {
                val cl = Thread.currentThread().contextClassLoader
                var resourceStream = cl.getResourceAsStream(appIconPath)
                if (resourceStream == null) resourceStream = cl.getResourceAsStream("/$appIconPath")
                if (resourceStream == null) resourceStream = cl.getResourceAsStream("drawable/ic_launcher_red.png")
                if (resourceStream != null) {
                    val bufferedImage = javax.imageio.ImageIO.read(resourceStream)
                    resourceStream.close()
                    if (bufferedImage != null) {
                        val images = listOf(16, 32, 48, 64, 128, 256).map { size ->
                            val img = bufferedImage.getScaledInstance(size, size, java.awt.Image.SCALE_SMOOTH)
                            if (img is java.awt.image.BufferedImage) img else {
                                val bimage = java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB)
                                val g2d = bimage.createGraphics()
                                g2d.drawImage(img, 0, 0, null)
                                g2d.dispose()
                                bimage
                            }
                        }
                        window.setIconImages(images)
                    }
                }
            } catch (_: Exception) {}
        }

        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = primaryColor,
                background = BackgroundPrimary,
                surface = BackgroundCard,
                onBackground = TextPrimary,
                onSurface = TextPrimary
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BackgroundPrimary)
            ) {
                if (!hideAnimation) {
                    DesktopBackgroundAnimation(
                        primaryColor = primaryColor,
                        onCollectExp = {
                            currentUser = currentUser.copy(exp = currentUser.exp + 20)
                        }
                    )
                }

                when (currentScreen) {
                    DesktopScreen.SPLASH -> DesktopSplashScreen(iconPath = appIconPath)
                    DesktopScreen.AUTH -> {
                        var showThemeDialog by remember { mutableStateOf(false) }

                        DesktopAuthScreen(
                            onLoginSuccess = { user ->
                                currentUser = user
                                isLoggedIn = true
                                currentScreen = DesktopScreen.MAIN
                            },
                            hideAnimation = hideAnimation,
                            onHideAnimationChange = { hideAnimation = it },
                            onOpenThemeManager = { showThemeDialog = true },
                            iconPath = appIconPath,
                            primaryColor = primaryColor
                        )

                        if (showThemeDialog) {
                            AlertDialog(
                                onDismissRequest = { showThemeDialog = false },
                                confirmButton = {
                                    Button(
                                        onClick = { showThemeDialog = false },
                                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor)
                                    ) {
                                        Text("Close", color = TextPrimary)
                                    }
                                },
                                title = { Text("App Theme Settings", color = TextPrimary, fontWeight = FontWeight.Bold) },
                                text = {
                                    DesktopThemeCustomizationContent(
                                        primaryHex = primaryHex,
                                        onPrimaryHexChange = { primaryHex = it }
                                    )
                                },
                                containerColor = BackgroundCard
                            )
                        }
                    }
                    DesktopScreen.STUDIO -> DesktopBloxenixStudioIDE(
                        onBackToMain = { currentScreen = DesktopScreen.MAIN }
                    )
                    else -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Centered TopBar Layout
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(BackgroundSecondary),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(modifier = Modifier.widthIn(max = 1000.dp).fillMaxWidth()) {
                                    DesktopTopBar(
                                        bloxys = currentUser.bloxys,
                                        onSearch = { currentScreen = DesktopScreen.SEARCH },
                                        onNotifications = { currentScreen = DesktopScreen.NOTIFICATIONS },
                                        onMessages = { currentScreen = DesktopScreen.MESSAGES },
                                        onCurrency = { currentScreen = DesktopScreen.CURRENCY },
                                        onLogoClick = { currentScreen = DesktopScreen.MAIN },
                                        iconPath = appIconPath
                                    )
                                }
                            }

                            // Centered Screen Content Area
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                when (currentScreen) {
                                    DesktopScreen.MAIN -> DesktopMainContent(
                                        currentUser = currentUser,
                                        onNavigate = { currentScreen = it },
                                        onLogOut = {
                                            isLoggedIn = false
                                            currentScreen = DesktopScreen.AUTH
                                        }
                                    )
                                    DesktopScreen.PROFILE -> DesktopCenteredScreen(title = "User Profile", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopProfileScreenContent(currentUser)
                                    }
                                    DesktopScreen.MESSAGES -> DesktopCenteredScreen(title = "Messages & Chats", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopMessagesScreenContent()
                                    }
                                    DesktopScreen.SEARCH -> DesktopCenteredScreen(title = "Search Games & Players", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopSearchScreenContent()
                                    }
                                    DesktopScreen.NOTIFICATIONS -> DesktopCenteredScreen(title = "Notifications Center", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopNotificationsScreenContent()
                                    }
                                    DesktopScreen.FRIENDS -> DesktopCenteredScreen(title = "Friends & Social", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopFriendsScreenContent()
                                    }
                                    DesktopScreen.SHOP -> DesktopCenteredScreen(title = "Avatar Shop & Customization", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopShopScreenContent(currentUser)
                                    }
                                    DesktopScreen.CURRENCY -> DesktopCenteredScreen(title = "Bloxys Shop & Balance", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopCurrencyScreenContent(currentUser)
                                    }
                                    DesktopScreen.PROMOS -> DesktopCenteredScreen(title = "Promo Codes & Rewards", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopPromosScreenContent()
                                    }
                                    DesktopScreen.STREAK -> DesktopCenteredScreen(title = "Daily Login Streak", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopStreakScreenContent()
                                    }
                                    DesktopScreen.LUCKY_WHEEL -> DesktopCenteredScreen(title = "Lucky Wheel Spin", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopLuckyWheelScreenContent()
                                    }
                                    DesktopScreen.GIVEAWAYS -> DesktopCenteredScreen(title = "Community Giveaways", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopGiveawaysScreenContent()
                                    }
                                    DesktopScreen.GROUPS -> DesktopCenteredScreen(title = "Groups & Communities", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopGroupsScreenContent()
                                    }
                                    DesktopScreen.ACTIVE_SERVERS -> DesktopCenteredScreen(title = "Active Game Servers", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopActiveServersScreenContent()
                                    }
                                    DesktopScreen.ACHIEVEMENTS -> DesktopCenteredScreen(title = "Achievements & Badges", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopAchievementsScreenContent()
                                    }
                                    DesktopScreen.EXP -> DesktopCenteredScreen(title = "Experience & Level", onBack = { currentScreen = DesktopScreen.MAIN }) {
                        DesktopExpScreenContent(currentUser)
                    }
                    DesktopScreen.SUBSCRIPTION -> DesktopCenteredScreen(title = "Bloxenix Premium Subscription", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopSubscriptionScreenContent()
                                    }
                                    DesktopScreen.GAMEPASSES -> DesktopCenteredScreen(title = "Game Passes & Store", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopGamepassesScreenContent()
                                    }
                                    DesktopScreen.PLUGINS -> DesktopCenteredScreen(title = "Studio Plugins Marketplace", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopPluginsScreenContent()
                                    }
                                    DesktopScreen.AI_ASSISTANT -> DesktopCenteredScreen(title = "BxAI Script Assistant", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopAiAssistantScreenContent()
                                    }
                                    DesktopScreen.SETTINGS -> DesktopCenteredScreen(title = "Settings & Theme", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopSettingsScreenContent(primaryHex = primaryHex, onPrimaryHexChange = { primaryHex = it })
                                    }
                                    DesktopScreen.INFO -> DesktopCenteredScreen(title = "App Information & Help", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopInfoScreenContent()
                                    }
                                    DesktopScreen.REPORTS -> DesktopCenteredScreen(title = "Moderation Reports", onBack = { currentScreen = DesktopScreen.MAIN }) {
                                        DesktopReportsScreenContent()
                                    }
                                    else -> {}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// TOPBAR & MAIN CONTENT (PC LAYOUT)
// ==========================================

@Composable
fun DesktopTopBar(
    bloxys: Long,
    onSearch: () -> Unit,
    onNotifications: () -> Unit,
    onMessages: () -> Unit,
    onCurrency: () -> Unit,
    onLogoClick: () -> Unit,
    iconPath: String = "drawable/ic_launcher_red.png"
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { onLogoClick() }
        ) {
            Image(
                painter = painterResource(iconPath),
                contentDescription = "Logo",
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "Bloxenix", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onSearch,
                colors = ButtonDefaults.buttonColors(containerColor = BackgroundCard),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DesktopVectorIcon("SEARCH", modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Search", color = TextPrimary, fontSize = 13.sp)
                }
            }
            Button(
                onClick = onNotifications,
                colors = ButtonDefaults.buttonColors(containerColor = BackgroundCard),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DesktopVectorIcon("NOTIFICATIONS", modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Alerts", color = TextPrimary, fontSize = 13.sp)
                }
            }
            Button(
                onClick = onMessages,
                colors = ButtonDefaults.buttonColors(containerColor = BackgroundCard),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DesktopVectorIcon("MESSAGES", modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chats", color = TextPrimary, fontSize = 13.sp)
                }
            }
            Button(
                onClick = onCurrency,
                colors = ButtonDefaults.buttonColors(containerColor = BackgroundCard),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DesktopVectorIcon("CURRENCY", modifier = Modifier.size(15.dp), tint = GoldBloxys)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("$bloxys Bl", color = GoldBloxys, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun DesktopMainContent(
    currentUser: DesktopUserData,
    onNavigate: (DesktopScreen) -> Unit,
    onLogOut: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 1000.dp)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Left Main Content (Games Feed & User Header)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(end = 16.dp)
            ) {
                // Compact User Profile Header Card
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = BackgroundCard),
                    modifier = Modifier.fillMaxWidth().clickable { onNavigate(DesktopScreen.PROFILE) }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(BloxenixRed),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = currentUser.nickname.take(1).uppercase(),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = currentUser.nickname, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = "Lvl ${currentUser.level}", fontSize = 12.sp, color = GoldBloxys, fontWeight = FontWeight.Bold)
                            }
                            Text(text = "@${currentUser.username}", fontSize = 13.sp, color = TextSecondary)
                            Spacer(modifier = Modifier.height(6.dp))
                            // EXP Progress bar
                            LinearProgressIndicator(
                                progress = { (currentUser.exp % 100) / 100f },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = BloxenixRed,
                                trackColor = BackgroundSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Games Catalog Feed
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Popular Games & Worlds", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text(text = "See All", fontSize = 13.sp, color = BloxenixRed, modifier = Modifier.clickable { onNavigate(DesktopScreen.SEARCH) })
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(sampleGames) { game ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = BackgroundCard),
                            modifier = Modifier.fillMaxWidth().height(160.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp).fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(75.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(parseHexColor(game.colorHex, BloxenixRed)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(game.category, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(game.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary, maxLines = 1)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("by ${game.author}", fontSize = 11.sp, color = TextSecondary)
                                    Text("👥 ${game.onlineCount}", fontSize = 11.sp, color = GoldBloxys)
                                }
                            }
                        }
                    }
                }
            }

            // Right Sidebar ("More" Menu on Main Screen - PC Layout)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = BackgroundCard),
                modifier = Modifier.width(280.dp).fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Text(text = "More", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))

                    val menuItems = listOf(
                        "Bloxys" to ("CURRENCY" to DesktopScreen.CURRENCY),
                        "Subscription" to ("SUBSCRIPTION" to DesktopScreen.SUBSCRIPTION),
                        "Search" to ("SEARCH" to DesktopScreen.SEARCH),
                        "Messages" to ("MESSAGES" to DesktopScreen.MESSAGES),
                        "Friends" to ("FRIENDS" to DesktopScreen.FRIENDS),
                        "Avatar Shop" to ("SHOP" to DesktopScreen.SHOP),
                        "Bloxenix Studio" to ("STUDIO" to DesktopScreen.STUDIO),
                        "Currency Shop" to ("CURRENCY" to DesktopScreen.CURRENCY),
                        "Promo Codes" to ("PROMOS" to DesktopScreen.PROMOS),
                        "Daily Streak" to ("STREAK" to DesktopScreen.STREAK),
                        "Lucky Wheel" to ("LUCKY_WHEEL" to DesktopScreen.LUCKY_WHEEL),
                        "Giveaways" to ("GIVEAWAYS" to DesktopScreen.GIVEAWAYS),
                        "Groups" to ("GROUPS" to DesktopScreen.GROUPS),
                        "Notifications" to ("NOTIFICATIONS" to DesktopScreen.NOTIFICATIONS),
                        "EXP" to ("ACHIEVEMENTS" to DesktopScreen.EXP),
                        "Active Servers" to ("ACTIVE_SERVERS" to DesktopScreen.ACTIVE_SERVERS),
                        "Achievements" to ("ACHIEVEMENTS" to DesktopScreen.ACHIEVEMENTS),
                        "Game Passes" to ("GAMEPASSES" to DesktopScreen.GAMEPASSES),
                        "Studio Plugins" to ("PLUGINS" to DesktopScreen.PLUGINS),
                        "BxAI Assistant" to ("AI_ASSISTANT" to DesktopScreen.AI_ASSISTANT),
                        "Settings & Theme" to ("SETTINGS" to DesktopScreen.SETTINGS),
                        "Help & Info" to ("INFO" to DesktopScreen.INFO)
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(menuItems) { (title, iconAndScreen) ->
                            val (iconType, screen) = iconAndScreen
                            Button(
                                onClick = { onNavigate(screen) },
                                colors = ButtonDefaults.buttonColors(containerColor = BackgroundSecondary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Start
                                ) {
                                    DesktopVectorIcon(iconType, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(title, color = TextPrimary, fontSize = 13.sp)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onLogOut,
                        colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            DesktopVectorIcon("LOGOUT", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Log Out", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// CENTERED CONTAINER & SUB-SCREENS (COMPACT PC UI)
// ==========================================

@Composable
fun DesktopCenteredScreen(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = BackgroundCard),
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(containerColor = BackgroundSecondary),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("← Back to Main", color = TextPrimary, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                content()
            }
        }
    }
}


@Composable
fun DesktopExpScreenContent(currentUser: DesktopUserData) {
    val progress = (currentUser.exp % 100) / 100f
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Level ${currentUser.level}", color = GoldBloxys, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("${currentUser.exp % 100} / 100 EXP to next level", color = TextSecondary, fontSize = 14.sp)
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(0.82f).height(10.dp).clip(RoundedCornerShape(8.dp)),
            color = BloxenixRed,
            trackColor = BackgroundSecondary
        )
        Card(
            colors = CardDefaults.cardColors(containerColor = BackgroundSecondary),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(0.82f)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Experience points", color = TextPrimary, fontWeight = FontWeight.Bold)
                Text("Earn EXP by playing games and participating in Bloxenix activities.", color = TextSecondary, fontSize = 13.sp)
            }
        }
    }
}

// ------------------------------------------
// PROFILE SCREEN
// ------------------------------------------
@Composable
fun DesktopProfileScreenContent(currentUser: DesktopUserData) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = BackgroundSecondary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(70.dp).clip(CircleShape).background(BloxenixRed),
                    contentAlignment = Alignment.Center
                ) {
                    Text(currentUser.nickname.take(1).uppercase(), fontSize = 32.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(currentUser.nickname, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text("@${currentUser.username}", fontSize = 14.sp, color = TextSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Level ${currentUser.level} · ${currentUser.bloxys} Bloxys", fontSize = 13.sp, color = GoldBloxys, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text("About Me", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 16.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text("Welcome to my Bloxenix profile! I love building 3D tycoon games and parkour obbies.", fontSize = 13.sp, color = TextSecondary)

        Spacer(modifier = Modifier.height(16.dp))
        Text("Badges & Accomplishments", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 16.sp)
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("🏆 Early Access", "👑 VIP Member", "🔨 World Builder", "⚡ Streak Master")) { badge ->
                Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), shape = RoundedCornerShape(12.dp)) {
                    Text(badge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), fontSize = 12.sp, color = TextPrimary)
                }
            }
        }
    }
}

// ------------------------------------------
// MESSAGES SCREEN
// ------------------------------------------
@Composable
fun DesktopMessagesScreenContent() {
    var selectedUser by remember { mutableStateOf("AlexBuilder") }
    var inputMessage by remember { mutableStateOf("") }
    val messages = remember { mutableStateListOf("AlexBuilder: Hey, want to test my new obby game?", "You: Sure! Send me the link.", "AlexBuilder: Launching server now!") }

    Row(modifier = Modifier.fillMaxWidth().height(420.dp)) {
        // Chat Contacts List
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = BackgroundSecondary),
            modifier = Modifier.width(180.dp).fillMaxHeight()
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Text("Contacts", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(8.dp))
                listOf("AlexBuilder", "BloxenixAdmin", "ObstacleKing", "AstroDev").forEach { contact ->
                    Button(
                        onClick = { selectedUser = contact },
                        colors = ButtonDefaults.buttonColors(containerColor = if (selectedUser == contact) BloxenixRed else Color.Transparent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(contact, fontSize = 12.sp, color = TextPrimary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Active Chat Box
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Text("Chat with $selectedUser", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().background(BackgroundSecondary, RoundedCornerShape(12.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages) { msg ->
                    Text(msg, fontSize = 13.sp, color = if (msg.startsWith("You:")) BloxenixRed else TextPrimary)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = inputMessage,
                    onValueChange = { inputMessage = it },
                    placeholder = { Text("Type a message...") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (inputMessage.isNotBlank()) {
                            messages.add("You: $inputMessage")
                            inputMessage = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed)
                ) {
                    Text("Send", color = TextPrimary)
                }
            }
        }
    }
}

// ------------------------------------------
// SEARCH SCREEN
// ------------------------------------------
@Composable
fun DesktopSearchScreenContent() {
    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf("GAMES") }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Search games, worlds, or players...") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )

    Spacer(modifier = Modifier.height(12.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { selectedTab = "GAMES" },
            colors = ButtonDefaults.buttonColors(containerColor = if (selectedTab == "GAMES") BloxenixRed else BackgroundSecondary)
        ) { Text("Games") }
        Button(
            onClick = { selectedTab = "PLAYERS" },
            colors = ButtonDefaults.buttonColors(containerColor = if (selectedTab == "PLAYERS") BloxenixRed else BackgroundSecondary)
        ) { Text("Players") }
    }

    Spacer(modifier = Modifier.height(16.dp))

    val filteredGames = sampleGames.filter { it.title.contains(query, ignoreCase = true) || it.author.contains(query, ignoreCase = true) }

    if (selectedTab == "GAMES") {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            items(filteredGames) { game ->
                Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(44.dp).background(parseHexColor(game.colorHex, BloxenixRed), RoundedCornerShape(8.dp)))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(game.title, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                            Text("by ${game.author} · 👥 ${game.onlineCount} online", fontSize = 12.sp, color = TextSecondary)
                        }
                        Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed)) {
                            Text("Play", color = TextPrimary)
                        }
                    }
                }
            }
        }
    } else {
        Text("Search players functionality active. Type username above.", color = TextSecondary, fontSize = 13.sp)
    }
}

// ------------------------------------------
// NOTIFICATIONS SCREEN
// ------------------------------------------
@Composable
fun DesktopNotificationsScreenContent() {
    val alerts = listOf(
        "🎉 Welcome to Bloxenix! You claimed 500 Bloxys.",
        "👥 AlexBuilder sent you a friend request.",
        "🎁 Community Giveaway Golden Crown ends in 2 hours!",
        "🏆 You unlocked achievement 'First Steps'."
    )

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        items(alerts) { alert ->
            Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
                Text(alert, modifier = Modifier.padding(14.dp), fontSize = 13.sp, color = TextPrimary)
            }
        }
    }
}

// ------------------------------------------
// FRIENDS SCREEN
// ------------------------------------------
@Composable
fun DesktopFriendsScreenContent() {
    var activeTab by remember { mutableStateOf("MY_FRIENDS") }
    val friendsList = listOf("AlexBuilder" to "Playing Obby Legends", "ObstacleKing" to "Online", "SimMaster" to "Offline")

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { activeTab = "MY_FRIENDS" },
            colors = ButtonDefaults.buttonColors(containerColor = if (activeTab == "MY_FRIENDS") BloxenixRed else BackgroundSecondary)
        ) { Text("My Friends (3)") }
        Button(
            onClick = { activeTab = "REQUESTS" },
            colors = ButtonDefaults.buttonColors(containerColor = if (activeTab == "REQUESTS") BloxenixRed else BackgroundSecondary)
        ) { Text("Requests (1)") }
    }

    Spacer(modifier = Modifier.height(16.dp))

    if (activeTab == "MY_FRIENDS") {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            items(friendsList) { (name, status) ->
                Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(38.dp).clip(CircleShape).background(BloxenixRed), contentAlignment = Alignment.Center) {
                            Text(name.take(1), fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                            Text(status, fontSize = 12.sp, color = if (status.contains("Offline")) TextSecondary else GoldBloxys)
                        }
                        Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed)) {
                            Text("Join Game", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    } else {
        Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Gamer99 requested to be your friend", modifier = Modifier.weight(1f), fontSize = 13.sp, color = TextPrimary)
                Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed)) {
                    Text("Accept", fontSize = 12.sp)
                }
            }
        }
    }
}

// ------------------------------------------
// SHOP SCREEN
// ------------------------------------------
@Composable
fun DesktopShopScreenContent(currentUser: DesktopUserData) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundSecondary),
        modifier = Modifier.fillMaxWidth().height(140.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("3D Avatar Viewport & Fitting Room", fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Current Avatar: ${currentUser.nickname}", fontSize = 12.sp, color = TextSecondary)
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    Text("Avatar Proportions & Parts", fontWeight = FontWeight.Bold, color = TextPrimary)
    Spacer(modifier = Modifier.height(8.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf("Head", "Torso", "Left Arm", "Right Arm", "Left Leg", "Right Leg")) { part ->
            Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BackgroundSecondary)) {
                Text(part, fontSize = 12.sp)
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    Text("Catalog Items", fontWeight = FontWeight.Bold, color = TextPrimary)
    Spacer(modifier = Modifier.height(8.dp))

    val items = listOf("Golden Crown" to "500 Bl", "Cyber Wings" to "800 Bl", "Red Hoodie" to "150 Bl", "Ninja Mask" to "250 Bl")
    LazyVerticalGrid(columns = GridCells.Fixed(2), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items) { (name, price) ->
            Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(name, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 13.sp)
                    Text(price, color = GoldBloxys, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed), modifier = Modifier.fillMaxWidth()) {
                        Text("Buy", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

// ------------------------------------------
// CURRENCY SCREEN
// ------------------------------------------
@Composable
fun DesktopCurrencyScreenContent(currentUser: DesktopUserData) {
    Text("Current Balance: ${currentUser.bloxys} Bloxys", color = GoldBloxys, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    Spacer(modifier = Modifier.height(16.dp))

    val offers = listOf("400 Bloxys" to "$4.99", "800 Bloxys (+80 Bonus)" to "$9.99", "2,000 Bloxys (+300 Bonus)" to "$19.99", "10,000 Bloxys (+2000 Bonus)" to "$49.99")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        offers.forEach { (amount, price) ->
            Card(
                colors = CardDefaults.cardColors(containerColor = BackgroundSecondary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(amount, fontWeight = FontWeight.Bold, color = GoldBloxys)
                    Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed)) {
                        Text(price, color = TextPrimary)
                    }
                }
            }
        }
    }
}

// ------------------------------------------
// PROMOS SCREEN
// ------------------------------------------
@Composable
fun DesktopPromosScreenContent() {
    var code by remember { mutableStateOf("") }
    var resultText by remember { mutableStateOf<String?>(null) }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = code,
            onValueChange = { code = it },
            label = { Text("Enter Promo Code") },
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            singleLine = true
        )
        Button(
            onClick = {
                resultText = if (code.trim().uppercase() == "BLOXENIX2025") "Success! Added +200 Bloxys!" else "Invalid or expired promo code"
            },
            colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed)
        ) {
            Text("Redeem")
        }
    }

    if (resultText != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(resultText!!, color = if (resultText!!.startsWith("Success")) GoldBloxys else Color(0xFFFF5252), fontSize = 13.sp)
    }

    Spacer(modifier = Modifier.height(20.dp))
    Text("Active Promo Events", fontWeight = FontWeight.Bold, color = TextPrimary)
    Spacer(modifier = Modifier.height(8.dp))
    Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Code: BLOXENIX2025", fontWeight = FontWeight.Bold, color = GoldBloxys)
            Text("Reward: 200 Free Bloxys for all players", fontSize = 12.sp, color = TextSecondary)
        }
    }
}

// ------------------------------------------
// STREAK SCREEN
// ------------------------------------------
@Composable
fun DesktopStreakScreenContent() {
    Text("Current Login Streak: 5 Days", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BloxenixRed)
    Spacer(modifier = Modifier.height(16.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        (1..7).forEach { day ->
            Card(
                colors = CardDefaults.cardColors(containerColor = if (day <= 5) BloxenixRed else BackgroundSecondary),
                modifier = Modifier.weight(1f).height(65.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Day $day", fontSize = 11.sp, color = TextPrimary)
                        Text(if (day == 7) "🎁 Big" else "+50 Bl", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GoldBloxys)
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(20.dp))
    Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed), modifier = Modifier.fillMaxWidth()) {
        Text("Claim Today's Bonus (+100 Bloxys)")
    }
}

// ------------------------------------------
// LUCKY WHEEL SCREEN
// ------------------------------------------
@Composable
fun DesktopLuckyWheelScreenContent() {
    Box(modifier = Modifier.size(160.dp).background(BackgroundSecondary, RoundedCornerShape(80.dp)), contentAlignment = Alignment.Center) {
        Text("🎡 Spin Wheel", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = GoldBloxys)
    }
    Spacer(modifier = Modifier.height(16.dp))
    Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed), modifier = Modifier.fillMaxWidth()) {
        Text("Spin Wheel (1 Free Spin Left)")
    }
}

// ------------------------------------------
// GIVEAWAYS SCREEN
// ------------------------------------------
@Composable
fun DesktopGiveawaysScreenContent() {
    Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("👑 Golden Crown UGC Giveaway", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
            Text("Prize: Rare UGC Crown · 342 Participants · Ends in 02:45:00", fontSize = 12.sp, color = TextSecondary)
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed)) {
                Text("Enter Giveaway")
            }
        }
    }
}

// ------------------------------------------
// GROUPS SCREEN
// ------------------------------------------
@Composable
fun DesktopGroupsScreenContent() {
    Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed), modifier = Modifier.fillMaxWidth()) {
        Text("+ Create Group")
    }
    Spacer(modifier = Modifier.height(16.dp))
    Text("Joined Groups", fontWeight = FontWeight.Bold, color = TextPrimary)
    Spacer(modifier = Modifier.height(8.dp))
    Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(BloxenixRed), contentAlignment = Alignment.Center) {
                Text("B", fontWeight = FontWeight.Bold, color = TextPrimary)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text("Bloxenix Developers", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                Text("12,450 Members · Official Group", fontSize = 12.sp, color = TextSecondary)
            }
        }
    }
}

// ------------------------------------------
// ACTIVE SERVERS SCREEN
// ------------------------------------------
@Composable
fun DesktopActiveServersScreenContent() {
    val servers = listOf("EU-Main #1 (14/20 Players)", "US-East #3 (18/20 Players)", "Asia-VIP #1 (4/10 Players)")
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        items(servers) { srv ->
            Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(srv, modifier = Modifier.weight(1f), fontSize = 13.sp, color = TextPrimary)
                    Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed)) {
                        Text("Join", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

// ------------------------------------------
// ACHIEVEMENTS SCREEN
// ------------------------------------------
@Composable
fun DesktopAchievementsScreenContent() {
    val badges = listOf("First Login" to "Joined Bloxenix world", "World Builder" to "Published 1 studio game", "Rich Bloxer" to "Earned 1000 Bloxys")
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        items(badges) { (title, desc) ->
            Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🏆", fontSize = 24.sp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(title, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                        Text(desc, fontSize = 12.sp, color = TextSecondary)
                    }
                }
            }
        }
    }
}

// ------------------------------------------
// SUBSCRIPTION SCREEN
// ------------------------------------------
@Composable
fun DesktopSubscriptionScreenContent() {
    Text("Bloxenix Premium Benefits:", fontWeight = FontWeight.Bold, color = GoldBloxys, fontSize = 16.sp)
    Spacer(modifier = Modifier.height(8.dp))
    Text("• 1,000 Monthly Bonus Bloxys\n• Exclusive Gold Name Tag & VIP Badge\n• 10% Discount in Avatar Shop\n• Priority Server Access", fontSize = 13.sp, color = TextPrimary)
    Spacer(modifier = Modifier.height(20.dp))
    Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed), modifier = Modifier.fillMaxWidth()) {
        Text("Subscribe for $9.99 / month")
    }
}

// ------------------------------------------
// GAMEPASSES SCREEN
// ------------------------------------------
@Composable
fun DesktopGamepassesScreenContent() {
    val passes = listOf("VIP GamePass" to "500 Bl", "Double EXP Pass" to "300 Bl", "Speed Boost" to "150 Bl")
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        items(passes) { (name, price) ->
            Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                        Text(price, color = GoldBloxys, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed)) {
                        Text("Buy Pass", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

// ------------------------------------------
// PLUGINS SCREEN
// ------------------------------------------
@Composable
fun DesktopPluginsScreenContent() {
    val plugins = listOf("Terrain Sculptor Pro", "Script Auto-Formatter", "Lighting & Weather Presets")
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        items(plugins) { plugin ->
            Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(plugin, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 13.sp)
                    Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed)) {
                        Text("Install", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

// ------------------------------------------
// BxAI ASSISTANT SCREEN
// ------------------------------------------
@Composable
fun DesktopAiAssistantScreenContent() {
    var prompt by remember { mutableStateOf("") }
    var generatedCode by remember { mutableStateOf<String?>(null) }

    OutlinedTextField(
        value = prompt,
        onValueChange = { prompt = it },
        label = { Text("Ask BxAI to generate Lua code...") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    Spacer(modifier = Modifier.height(12.dp))
    Button(
        onClick = {
            generatedCode = "-- BxAI Generated Script\nfunction onTouch(hit)\n    local player = game.Players:GetPlayerFromCharacter(hit.Parent)\n    if player then player.leaderstats.Points.Value += 10 end\nend\nscript.Parent.Touched:Connect(onTouch)"
        },
        colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Generate Script")
    }

    if (generatedCode != null) {
        Spacer(modifier = Modifier.height(16.dp))
        Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Generated Lua Code:", fontWeight = FontWeight.Bold, color = GoldBloxys, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Text(generatedCode!!, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = TextPrimary)
            }
        }
    }
}

// ------------------------------------------
// SETTINGS SCREEN
// ------------------------------------------
@Composable
fun DesktopSettingsScreenContent(
    primaryHex: String,
    onPrimaryHexChange: (String) -> Unit
) {
    Text("App Theme Customization", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 16.sp)
    Spacer(modifier = Modifier.height(12.dp))
    DesktopThemeCustomizationContent(primaryHex = primaryHex, onPrimaryHexChange = onPrimaryHexChange)
}

// ------------------------------------------
// INFO SCREEN
// ------------------------------------------
@Composable
fun DesktopInfoScreenContent() {
    Text("Bloxenix Desktop Edition", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = BloxenixRed)
    Text("Version 1.4.2 · Build 2025", fontSize = 13.sp, color = TextSecondary)
    Spacer(modifier = Modifier.height(16.dp))
    Text("Bloxenix is an all-in-one gaming and world creation platform. Build 3D environments, publish games, connect with friends, and customize your avatar.", fontSize = 13.sp, color = TextPrimary)
}

// ------------------------------------------
// REPORTS SCREEN
// ------------------------------------------
@Composable
fun DesktopReportsScreenContent() {
    val reports = listOf("Report #102: Inappropriate chat message", "Report #105: Map glitch abuse")
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        items(reports) { rep ->
            Card(colors = CardDefaults.cardColors(containerColor = BackgroundSecondary), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(rep, modifier = Modifier.weight(1f), fontSize = 13.sp, color = TextPrimary)
                    Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = BackgroundCard)) {
                        Text("Dismiss", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

// ==========================================
// THEME CUSTOMIZATION CONTENT
// ==========================================

@Composable
fun DesktopThemeCustomizationContent(
    primaryHex: String = "#FF4B4B",
    onPrimaryHexChange: (String) -> Unit = {}
) {
    var secondaryHex by remember { mutableStateOf("#FB8C00") }
    var isGradient by remember { mutableStateOf(false) }
    var opacityPercent by remember { mutableStateOf(85f) }

    val c1 = remember(primaryHex) { parseHexColor(primaryHex, BloxenixRed) }
    val c2 = remember(secondaryHex) { parseHexColor(secondaryHex, Color(0xFFFB8C00)) }

    val previewBrush = remember(c1, c2, isGradient) {
        if (isGradient) {
            Brush.linearGradient(listOf(c1, c2))
        } else {
            Brush.linearGradient(listOf(c1, c1))
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(90.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(previewBrush),
                contentAlignment = Alignment.Center
            ) {
                Text("Live Theme Gradient Preview", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text("Accent Color Presets:", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(8.dp))
        val presets = listOf("Red" to "#FF4B4B", "Orange" to "#FB8C00", "Yellow" to "#FDD835", "Green" to "#43A047", "Cyan" to "#00ACC1", "Blue" to "#1E88E5", "Purple" to "#8E24AA")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(presets) { (name, hex) ->
                Button(
                    onClick = { onPrimaryHexChange(hex) },
                    colors = ButtonDefaults.buttonColors(containerColor = parseHexColor(hex, Color.Gray))
                ) {
                    Text(name, color = Color.White, fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = primaryHex,
            onValueChange = { onPrimaryHexChange(it) },
            label = { Text("Primary Accent Color Hex") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Enable Gradient Mode", color = TextPrimary, fontWeight = FontWeight.Bold)
            Switch(
                checked = isGradient,
                onCheckedChange = { isGradient = it },
                colors = SwitchDefaults.colors(checkedThumbColor = BloxenixRed)
            )
        }

        if (isGradient) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = secondaryHex,
                onValueChange = { secondaryHex = it },
                label = { Text("Secondary Gradient Color Hex") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("Menu Opacity: ${opacityPercent.toInt()}%", color = TextSecondary, fontSize = 13.sp)
        Slider(
            value = opacityPercent,
            onValueChange = { opacityPercent = it },
            valueRange = 50f..100f
        )
    }
}

// ==========================================
// STUDIO IDE & ANIMATION
// ==========================================

@Composable
fun DesktopBloxenixStudioIDE(onBackToMain: () -> Unit) {
    var activeTab by remember { mutableStateOf("3D_VIEWPORT") }
    var luaScriptCode by remember { mutableStateOf("-- Bloxenix Studio Lua Script\nfunction onTouch(otherPart)\n    print('Object touched by ' .. otherPart.Name)\nend") }
    var consoleOutput by remember { mutableStateOf("Studio Output initialized...\nReady.") }
    var selectedTool by remember { mutableStateOf("Select") }
    var selectedObject by remember { mutableStateOf("Part_1") }

    Column(modifier = Modifier.fillMaxSize().background(BackgroundPrimary)) {
        Card(
            shape = RoundedCornerShape(0.dp),
            colors = CardDefaults.cardColors(containerColor = BackgroundSecondary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onBackToMain, colors = ButtonDefaults.buttonColors(containerColor = BackgroundCard)) {
                        Text("← Main", color = TextPrimary)
                    }
                    Text("Bloxenix Studio IDE", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = BloxenixRed)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Select", "Move", "Scale", "Rotate", "Anchor").forEach { tool ->
                        Button(
                            onClick = { selectedTool = tool },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedTool == tool) BloxenixRed else BackgroundCard
                            )
                        ) {
                            Text(tool, color = TextPrimary, fontSize = 12.sp)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { consoleOutput += "\n[Test] Running Play Solo simulation..." }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))) {
                        Text("▶ Play Test", color = Color.White)
                    }
                    Button(onClick = { consoleOutput += "\n[BxAI] Generating script snippet..." }, colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed)) {
                        Text("BxAI Generate", color = Color.White)
                    }
                }
            }
        }

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Card(
                shape = RoundedCornerShape(0.dp),
                colors = CardDefaults.cardColors(containerColor = BackgroundCard),
                modifier = Modifier.width(220.dp).fillMaxHeight()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Toolbox & Assets", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Standard Block", "Sphere", "Cylinder", "Spawn Location", "Script Container", "Point Light", "Sound Emitter")) { asset ->
                            Button(
                                onClick = { consoleOutput += "\nInserted: $asset" },
                                colors = ButtonDefaults.buttonColors(containerColor = BackgroundSecondary),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(asset, fontSize = 12.sp, color = TextPrimary)
                            }
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Row(modifier = Modifier.fillMaxWidth().background(BackgroundSecondary)) {
                    Button(
                        onClick = { activeTab = "3D_VIEWPORT" },
                        colors = ButtonDefaults.buttonColors(containerColor = if (activeTab == "3D_VIEWPORT") BackgroundCard else Color.Transparent)
                    ) {
                        Text("3D World Viewport", color = TextPrimary)
                    }
                    Button(
                        onClick = { activeTab = "SCRIPT_EDITOR" },
                        colors = ButtonDefaults.buttonColors(containerColor = if (activeTab == "SCRIPT_EDITOR") BackgroundCard else Color.Transparent)
                    ) {
                        Text("Lua Script Editor", color = TextPrimary)
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth().background(Color(0xFF0F0F14))) {
                    if (activeTab == "3D_VIEWPORT") {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Interactive 3D OpenGL Viewport Engine", fontWeight = FontWeight.Bold, color = TextPrimary)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Selected Tool: $selectedTool  |  Selected Object: $selectedObject", fontSize = 12.sp, color = TextSecondary)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = luaScriptCode,
                            onValueChange = { luaScriptCode = it },
                            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, color = TextPrimary),
                            modifier = Modifier.fillMaxSize().padding(8.dp)
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(0.dp),
                    colors = CardDefaults.cardColors(containerColor = BackgroundSecondary),
                    modifier = Modifier.fillMaxWidth().height(130.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text("Output Console & Logs:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = GoldBloxys)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = consoleOutput, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = TextSecondary)
                    }
                }
            }

            Column(modifier = Modifier.width(260.dp).fillMaxHeight()) {
                Card(
                    shape = RoundedCornerShape(0.dp),
                    colors = CardDefaults.cardColors(containerColor = BackgroundCard),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("World Explorer", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(listOf("Workspace", "  ├── Part_1", "  ├── Baseplate", "  └── SpawnPoint", "Lighting", "ServerScriptService", "ReplicatedStorage", "StarterGui")) { item ->
                                Text(
                                    text = item,
                                    fontSize = 12.sp,
                                    color = if (item.contains("Part_1")) BloxenixRed else TextPrimary,
                                    modifier = Modifier.clickable { if (item.contains("Part_1")) selectedObject = "Part_1" }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Card(
                    shape = RoundedCornerShape(0.dp),
                    colors = CardDefaults.cardColors(containerColor = BackgroundCard),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Properties - $selectedObject", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Name: $selectedObject", fontSize = 12.sp, color = TextSecondary)
                            Text("Position: 0, 5, 0", fontSize = 12.sp, color = TextSecondary)
                            Text("Size: 4, 1, 2", fontSize = 12.sp, color = TextSecondary)
                            Text("Color: #FF4B4B", fontSize = 12.sp, color = TextSecondary)
                            Text("Anchored: true", fontSize = 12.sp, color = TextSecondary)
                            Text("CanCollide: true", fontSize = 12.sp, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

private class DesktopParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val size: Float,
    val type: Int,
    val phase: Float,
    val appearanceTime: Float
)

@Composable
fun DesktopBackgroundAnimation(
    primaryColor: Color = BloxenixRed,
    onCollectExp: (() -> Unit)? = null
) {
    var elapsedTime by remember { mutableStateOf(0f) }
    var isCollected by remember { mutableStateOf(false) }
    var popupAlpha by remember { mutableStateOf(0f) }
    var popupOffset by remember { mutableStateOf(0f) }
    var popupPos by remember { mutableStateOf(Offset.Zero) }

    val redXPainter = painterResource("drawable/ic_launcher_red.png")
    val density = LocalDensity.current.density

    LaunchedEffect(Unit) {
        var lastTime = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameTime ->
                val dt = ((frameTime - lastTime) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastTime = frameTime
                elapsedTime += dt

                if (popupAlpha > 0f) {
                    popupOffset += dt * 50f
                    popupAlpha -= dt * 0.8f
                }
            }
        }
    }

    val intensity = (0.02f + (elapsedTime / 20f) * 0.98f).coerceAtMost(1f)

    val particles = remember {
        val random = java.util.Random(42L)
        List(120) { index ->
            DesktopParticle(
                x = random.nextFloat(),
                y = random.nextFloat(),
                vx = (random.nextFloat() * 2f - 1f) * 0.03f,
                vy = (random.nextFloat() * 2f - 1f) * 0.03f,
                size = 4f + random.nextFloat() * 12f,
                type = index % 4,
                phase = random.nextFloat() * 6.28f,
                appearanceTime = (index.toFloat() / 120f)
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isCollected, elapsedTime) {
                    if (!isCollected && intensity > 0.08f) {
                        detectTapGestures { tapOffset ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val itemX = (0.5f + kotlin.math.sin(elapsedTime * 0.8f) * 0.25f) * w
                            val itemY = (0.4f + kotlin.math.cos(elapsedTime * 0.6f) * 0.2f) * h
                            val dx = tapOffset.x - itemX
                            val dy = tapOffset.y - itemY
                            if (kotlin.math.sqrt(dx * dx + dy * dy) < 80.dp.toPx()) {
                                isCollected = true
                                popupPos = tapOffset
                                popupAlpha = 1f
                                popupOffset = 0f
                                onCollectExp?.invoke()
                            }
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height

            val speedFactor = (0.2f + (elapsedTime / 18f) * 0.8f).coerceAtMost(1f)

            for (p in particles) {
                val elementLife = (intensity - p.appearanceTime * 0.8f) / 0.2f
                if (elementLife <= 0f) continue
                val globalAlpha = elementLife.coerceIn(0f, 1f)

                val curX = (p.x + (p.vx * speedFactor * elapsedTime * 0.012f) + kotlin.math.sin(elapsedTime * 0.4f + p.phase) * 0.04f) % 1f
                val curY = (p.y + (p.vy * speedFactor * elapsedTime * 0.012f) + kotlin.math.cos(elapsedTime * 0.4f + p.phase) * 0.04f) % 1f

                val px = (if (curX < 0) curX + 1f else curX) * w
                val py = (if (curY < 0) curY + 1f else curY) * h
                val pSize = p.size.dp.toPx() * (0.8f + kotlin.math.sin(elapsedTime * 1.2f + p.phase) * 0.2f)

                when (p.type) {
                    0 -> {
                        val alpha = 0.22f * globalAlpha
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(primaryColor.copy(alpha = alpha), Color.Transparent),
                                center = Offset(px, py),
                                radius = pSize * 4.5f
                            ),
                            radius = pSize * 4.5f,
                            center = Offset(px, py)
                        )
                    }
                    1 -> {
                        val alpha = 0.45f * globalAlpha
                        val color = if (p.size > 10f) Color.White.copy(alpha = alpha * 0.5f) else primaryColor.copy(alpha = alpha)
                        drawCircle(color = color, radius = pSize, center = Offset(px, py))
                    }
                    2 -> {
                        val alpha = 0.3f * globalAlpha
                        drawCircle(color = primaryColor.copy(alpha = alpha), radius = pSize * 1.4f, center = Offset(px, py), style = Stroke(width = 1.5.dp.toPx()))
                    }
                    3 -> {
                        val alpha = 0.4f * globalAlpha
                        val s = pSize * 0.75f
                        drawLine(color = Color.White.copy(alpha = alpha), start = Offset(px - s, py), end = Offset(px + s, py), strokeWidth = 1.5.dp.toPx())
                        drawLine(color = Color.White.copy(alpha = alpha), start = Offset(px, py - s), end = Offset(px, py + s), strokeWidth = 1.5.dp.toPx())
                    }
                }
            }

            if (!isCollected && intensity > 0.08f) {
                val itemX = (0.5f + kotlin.math.sin(elapsedTime * 0.8f) * 0.25f) * w
                val itemY = (0.4f + kotlin.math.cos(elapsedTime * 0.6f) * 0.2f) * h
                val itemSize = 64.dp.toPx()
                translate(left = itemX - itemSize / 2, top = itemY - itemSize / 2) {
                    with(redXPainter) {
                        draw(size = Size(itemSize, itemSize))
                    }
                }
            }
        }

        if (popupAlpha > 0f) {
            Box(
                modifier = Modifier
                    .offset(
                        x = (popupPos.x / density).dp - 30.dp,
                        y = ((popupPos.y - popupOffset) / density).dp
                    )
            ) {
                Text(
                    text = "+20 EXP!",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = GoldBloxys.copy(alpha = popupAlpha.coerceIn(0f, 1f))
                )
            }
        }
    }
}

@Composable
fun DesktopSplashScreen(iconPath: String = "drawable/ic_launcher.png") {
    val infiniteTransition = rememberInfiniteTransition(label = "splashRotation")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(iconPath),
                contentDescription = "App Icon",
                modifier = Modifier
                    .size(110.dp)
                    .rotate(angle)
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(text = "Bloxenix", fontSize = 32.sp, fontWeight = FontWeight.Black, color = TextPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "Loading desktop app...", fontSize = 14.sp, color = TextSecondary)
        }
    }
}

@Composable
fun DesktopAuthScreen(
    onLoginSuccess: (DesktopUserData) -> Unit,
    hideAnimation: Boolean,
    onHideAnimationChange: (Boolean) -> Unit,
    onOpenThemeManager: () -> Unit,
    iconPath: String = "drawable/ic_launcher.png",
    primaryColor: Color = BloxenixRed
) {
    var isSignUp by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf("Set Date of Birth") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(460.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(iconPath),
                    contentDescription = "Logo",
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(text = "Bloxenix", fontSize = 36.sp, fontWeight = FontWeight.Black, color = TextPrimary)
            }
            Spacer(modifier = Modifier.height(20.dp))

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = BackgroundCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BackgroundSecondary, RoundedCornerShape(12.dp))
                            .padding(4.dp)
                    ) {
                        Button(
                            onClick = { isSignUp = false; errorMessage = null },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!isSignUp) BloxenixRed else Color.Transparent
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Log In", color = TextPrimary, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { isSignUp = true; errorMessage = null },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSignUp) BloxenixRed else Color.Transparent
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sign Up", color = TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    if (!isSignUp) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Username, Email or UID") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = {
                                if (username.isNotBlank() && password.isNotBlank()) {
                                    onLoginSuccess(DesktopUserData(username, username, 5, 45, 1000L))
                                } else {
                                    errorMessage = "Please enter username and password"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Log In", color = TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("Username") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { birthDate = "15/05/2000" },
                            colors = ButtonDefaults.buttonColors(containerColor = BackgroundSecondary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                DesktopVectorIcon("SETTINGS", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(birthDate, color = TextPrimary)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email (optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it },
                            label = { Text("Confirm Password") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = {
                                if (username.isNotBlank() && password.isNotBlank() && password == confirmPassword) {
                                    onLoginSuccess(DesktopUserData(username, username, 1, 0, 500L))
                                } else {
                                    errorMessage = "Check inputs and password match"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BloxenixRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Sign Up", color = TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { onLoginSuccess(DesktopUserData("Guest", "guest", 1, 0, 0L)) },
                        colors = ButtonDefaults.buttonColors(containerColor = BackgroundSecondary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Log in as Guest", color = TextPrimary)
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Hide animation", color = TextPrimary, fontSize = 14.sp)
                        Switch(
                            checked = hideAnimation,
                            onCheckedChange = onHideAnimationChange,
                            colors = SwitchDefaults.colors(checkedThumbColor = BloxenixRed)
                        )
                    }

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = errorMessage!!, color = Color(0xFFFF5252), fontSize = 13.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onOpenThemeManager,
                    colors = ButtonDefaults.buttonColors(containerColor = BackgroundCard),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(48.dp)
                ) {
                    Text("X", color = primaryColor, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }
    }
}
