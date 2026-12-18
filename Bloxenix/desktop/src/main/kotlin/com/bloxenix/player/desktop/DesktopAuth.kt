package com.bloxenix.player.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.awt.Desktop
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.LocalDate
import java.util.concurrent.CompletableFuture
import javax.swing.SwingUtilities
import com.google.gson.JsonObject
import com.google.gson.JsonParser

private const val SUPABASE_AUTH_URL = "https://jnfggwdcicbayjttxuhd.supabase.co"
private const val DEFAULT_SUPABASE_PUBLISHABLE_KEY = "sb_publishable_ycuk9TScDpH7l6byjHA1iw_8rdSVaS3"

data class DesktopAuthSession(
    val userId: String,
    val email: String?,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long
)

object DesktopAuthClient {
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()
    private val apiKey: String
        get() = System.getenv("SUPABASE_PUBLISHABLE_KEY")?.takeIf { it.isNotBlank() }
            ?: DEFAULT_SUPABASE_PUBLISHABLE_KEY
    val turnstileSiteKey: String
        get() = System.getenv("TURNSTILE_SITE_KEY") ?: System.getProperty("TURNSTILE_SITE_KEY") ?: ""

    fun openCaptcha() {
        require(turnstileSiteKey.isNotBlank() && !turnstileSiteKey.startsWith("YOUR_")) {
            "TURNSTILE_SITE_KEY is not configured for the Desktop app."
        }
        val url = "https://bloxenix.netlify.app/captcha.html?sitekey=" +
            URLEncoder.encode(turnstileSiteKey, StandardCharsets.UTF_8) + "&manual=1"
        require(Desktop.isDesktopSupported()) { "Opening the system browser is not supported on this computer." }
        Desktop.getDesktop().browse(URI(url))
    }

    fun authenticate(mode: String, email: String, password: String, username: String, birthDate: String, captchaToken: String): DesktopAuthSession {
        require(captchaToken.isNotBlank()) { "Complete the Cloudflare security check and paste its token." }
        require(captchaToken.length <= 2048) { "The security token is invalid. Please verify again." }
        val body = JsonObject()
        val path: String
        when (mode) {
            "Sign up" -> {
                require(username.matches(Regex("[a-zA-Z0-9_]{3,20}"))) {
                    "Username must be 3–20 characters: letters, numbers or underscores."
                }
                require(password.length >= 8) { "Password must contain at least 8 characters." }
                val date = runCatching { LocalDate.parse(birthDate) }.getOrNull()
                    ?: throw IllegalArgumentException("Enter your birth date in YYYY-MM-DD format.")
                body.addProperty("email", email.trim())
                body.addProperty("password", password)
                body.addProperty("captcha_token", captchaToken)
                body.add("data", JsonObject().apply {
                    addProperty("username", username.trim().lowercase())
                    addProperty("birth_date", date.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
                })
                path = "/auth/v1/signup?redirect_to=https%3A%2F%2Fbloxenix.netlify.app%2Fverify.html"
            }
            "Guest" -> {
                body.add("data", JsonObject().apply { addProperty("is_guest", true) })
                body.addProperty("captcha_token", captchaToken)
                path = "/auth/v1/signup"
            }
            else -> {
                require(email.contains("@")) { "Enter the email address associated with your account." }
                require(password.isNotEmpty()) { "Enter your password." }
                body.addProperty("email", email.trim())
                body.addProperty("password", password)
                body.addProperty("captcha_token", captchaToken)
                path = "/auth/v1/token?grant_type=password"
            }
        }
        val request = HttpRequest.newBuilder()
            .uri(URI("$SUPABASE_AUTH_URL$path"))
            .timeout(Duration.ofSeconds(30))
            .header("apikey", apiKey)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build()
        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        val root = runCatching { JsonParser.parseString(response.body()).asJsonObject }.getOrNull()
        if (response.statusCode() !in 200..299) {
            val message = root?.let { json ->
                listOf("msg", "message", "error_description", "error")
                    .firstNotNullOfOrNull { key -> json.get(key)?.takeIf { it.isJsonPrimitive }?.asString }
            }
            throw IllegalStateException(message ?: "Supabase authentication failed (${response.statusCode()}).")
        }
        val access = root?.get("access_token")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        val refresh = root?.get("refresh_token")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        val user = root?.getAsJsonObject("user")
        val userId = user?.get("id")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        if (access.isBlank() || refresh.isBlank() || userId.isBlank()) {
            throw IllegalStateException("Email confirmation is required. Check your email, then sign in.")
        }
        return DesktopAuthSession(
            userId = userId,
            email = user?.get("email")?.takeIf { it.isJsonPrimitive }?.asString,
            accessToken = access,
            refreshToken = refresh,
            expiresAtMillis = System.currentTimeMillis() +
                ((root?.get("expires_in")?.takeIf { it.isJsonPrimitive }?.asLong ?: 3600L) * 1000L)
        )
    }

    fun signOut(session: DesktopAuthSession) {
        runCatching {
            val request = HttpRequest.newBuilder()
                .uri(URI("$SUPABASE_AUTH_URL/auth/v1/logout"))
                .timeout(Duration.ofSeconds(15))
                .header("apikey", apiKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .build()
            http.send(request, HttpResponse.BodyHandlers.discarding())
        }
    }
}

@Composable
fun DesktopAuthScreen(onAuthenticated: (DesktopAuthSession) -> Unit) {
    var mode by remember { mutableStateOf("Log in") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf("") }
    var captcha by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val siteKeyConfigured = DesktopAuthClient.turnstileSiteKey.isNotBlank() &&
        !DesktopAuthClient.turnstileSiteKey.startsWith("YOUR_")

    fun launchAuth(selectedMode: String) {
        if (busy) return
        busy = true
        error = null
        CompletableFuture.supplyAsync {
            DesktopAuthClient.authenticate(selectedMode, email, password, username, birthDate, captcha)
        }.whenComplete { session, throwable ->
            SwingUtilities.invokeLater {
                busy = false
                if (throwable != null) {
                    error = (throwable.cause?.message ?: throwable.message ?: "Authentication failed").take(240)
                } else if (session != null) {
                    captcha = ""
                    onAuthenticated(session)
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF101116)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(440.dp).background(Color(0xFF1A1C24), RoundedCornerShape(22.dp)).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("BLOXENIX", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
            Text("Secure account access", color = Color(0xFF9BA0AE))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Log in", "Sign up").forEach { tab ->
                    if (mode == tab) Button(onClick = { mode = tab; error = null }) { Text(tab) }
                    else OutlinedButton(onClick = { mode = tab; error = null }) { Text(tab) }
                }
            }
            if (mode == "Sign up") {
                OutlinedTextField(username, { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            if (mode == "Sign up") {
                OutlinedTextField(birthDate, { birthDate = it }, label = { Text("Birth date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Security, contentDescription = null, tint = Color(0xFF9BA0AE))
                Text("Cloudflare Turnstile verification is required.", color = Color(0xFF9BA0AE), fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = {
                    error = null
                    runCatching { DesktopAuthClient.openCaptcha() }
                        .onFailure { error = it.message ?: "Could not open the security check." }
                },
                enabled = siteKeyConfigured && !busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Open security check in browser") }
            OutlinedTextField(captcha, { captcha = it }, label = { Text("Paste verification token") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            if (!siteKeyConfigured) {
                Text("Set TURNSTILE_SITE_KEY in the Desktop app environment to enable verification.",
                    color = Color(0xFFFFC078), fontSize = 12.sp)
            }
            error?.let { Text(it, color = Color(0xFFFF7773), fontSize = 12.sp) }
            Button(onClick = { launchAuth(mode) }, enabled = !busy && captcha.isNotBlank(),
                modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Please wait…" else mode) }
            HorizontalDivider(color = Color(0xFF343744))
            OutlinedButton(onClick = { launchAuth("Guest") }, enabled = !busy && captcha.isNotBlank(),
                modifier = Modifier.fillMaxWidth()) { Text("Continue as guest") }
            Text("Session tokens remain in memory and are cleared when the app closes.",
                color = Color(0xFF858B99), fontSize = 11.sp)
        }
    }
}
