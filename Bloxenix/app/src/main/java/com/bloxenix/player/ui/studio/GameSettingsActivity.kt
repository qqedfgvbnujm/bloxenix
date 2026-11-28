package com.bloxenix.player.ui.studio

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.model.Game
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.repository.StudioRepository
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.AppCustomDialog
import com.bloxenix.player.util.Constants

class GameSettingsActivity : BaseActivity() {

    private lateinit var gameId: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        gameId = intent.getStringExtra(Constants.EXTRA_GAME_ID) ?: run { finish(); return }

        setContent {
            com.bloxenix.player.util.BloxenixTheme {
                GameSettingsScreen(
                    gameId = gameId,
                    onClose = { finish() },
                    onGameDeleted = { finish() }
                )
            }
        }
    }
}

val ageCategories = listOf("Kids (6-9)", "Teens (10-18)", "Adults (18+)")

@Composable
fun GameSettingsScreen(
    gameId: String,
    onClose: () -> Unit,
    onGameDeleted: () -> Unit
) {
    val context = LocalContext.current
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    var gameName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("1.0") }
    var maxPlayersText by remember { mutableStateOf("100") }
    var privateServerPriceText by remember { mutableStateOf("0") }

    var tagsList by remember { mutableStateOf<List<String>>(emptyList()) }

    var selectedAgeCategory by remember { mutableStateOf("Teens (10-18)") }
    var isExclusiveCategory by remember { mutableStateOf(false) }

    var isPrivateGame by remember { mutableStateOf(false) }
    var isAllowDownload by remember { mutableStateOf(false) }
    var isAbleToJoin by remember { mutableStateOf(true) }

    var isPayToJoin by remember { mutableStateOf(false) }
    var payToJoinPriceText by remember { mutableStateOf("0") }

    var isAllowJoiningWithTickets by remember { mutableStateOf(false) }
    var isPayForTickets by remember { mutableStateOf(false) }
    var ticketPriceBloxysText by remember { mutableStateOf("0") }

    var isAutoGiveTicketsPaid by remember { mutableStateOf(false) }
    var autoGiveTicketsPaidFrequency by remember { mutableStateOf("Give hourly") }
    var autoGiveTicketsPaidAmountText by remember { mutableStateOf("1") }

    var isAutoGiveTicketsUsers by remember { mutableStateOf(false) }
    var autoGiveTicketsUsersFrequency by remember { mutableStateOf("Give hourly") }
    var autoGiveTicketsUsersAmountText by remember { mutableStateOf("1") }

    var showWatermarkEditor by remember { mutableStateOf(false) }

    // Lock exclusive category switch to ON if Adults (18+) is selected
    val isExclusiveSwitchEnabled = selectedAgeCategory != "Adults (18+)"
    val effectiveExclusiveState = if (selectedAgeCategory == "Adults (18+)") true else isExclusiveCategory

    LaunchedEffect(gameId) {
        isLoading = true
        FirebaseClient.getRecord(Constants.COLLECTION_WORLDS, gameId, { json ->
            val game = FirebaseClient.gson.fromJson(json, Game::class.java)
            if (game != null) {
                gameName = game.name
                description = game.description
                version = game.version.ifEmpty { "1.0" }
                maxPlayersText = game.maxPlayersPerServer.toString()
                privateServerPriceText = com.bloxenix.player.util.CurrencyUtils.formatBloxys(game.privateServerPrice)

                val cat = game.ageCategory.ifEmpty { "Teens (10-18)" }
                selectedAgeCategory = if (cat in ageCategories) cat else "Teens (10-18)"
                isExclusiveCategory = if (selectedAgeCategory == "Adults (18+)") true else game.isExclusiveCategory

                isPrivateGame = game.isPrivate
                isAllowDownload = game.allowDownload
                isAbleToJoin = game.ableToJoin

                isPayToJoin = game.payToJoin
                payToJoinPriceText = com.bloxenix.player.util.CurrencyUtils.formatBloxys(game.payToJoinPrice)

                isAllowJoiningWithTickets = game.allowJoiningWithTickets
                isPayForTickets = game.payForTickets
                ticketPriceBloxysText = com.bloxenix.player.util.CurrencyUtils.formatBloxys(game.ticketPriceBloxys)

                isAutoGiveTicketsPaid = game.autoGiveTicketsPaid
                autoGiveTicketsPaidFrequency = game.autoGiveTicketsPaidFrequency.ifEmpty { "Give hourly" }
                autoGiveTicketsPaidAmountText = game.autoGiveTicketsPaidAmount.toString()

                isAutoGiveTicketsUsers = game.autoGiveTicketsUsers
                autoGiveTicketsUsersFrequency = game.autoGiveTicketsUsersFrequency.ifEmpty { "Give hourly" }
                autoGiveTicketsUsersAmountText = game.autoGiveTicketsUsersAmount.toString()
            }
            isLoading = false
        }, {
            isLoading = false
        })
    }

    fun saveSettings() {
        isSaving = true
        val finalExclusive = if (selectedAgeCategory == "Adults (18+)") true else isExclusiveCategory

        val updates = mapOf<String, Any?>(
            "name" to gameName,
            "description" to description,
            "version" to version,
            "maxPlayersPerServer" to (maxPlayersText.toIntOrNull() ?: 100),
            "privateServerPrice" to com.bloxenix.player.util.CurrencyUtils.parseBloxys(privateServerPriceText),
            "ageCategory" to selectedAgeCategory,
            "isExclusiveCategory" to finalExclusive,
            "isPrivate" to isPrivateGame,
            "allowDownload" to isAllowDownload,
            "ableToJoin" to isAbleToJoin,
            "payToJoin" to isPayToJoin,
            "payToJoinPrice" to com.bloxenix.player.util.CurrencyUtils.parseBloxys(payToJoinPriceText),
            "allowJoiningWithTickets" to isAllowJoiningWithTickets,
            "payForTickets" to isPayForTickets,
            "ticketPriceBloxys" to com.bloxenix.player.util.CurrencyUtils.parseBloxys(ticketPriceBloxysText),
            "autoGiveTicketsPaid" to isAutoGiveTicketsPaid,
            "autoGiveTicketsPaidFrequency" to autoGiveTicketsPaidFrequency,
            "autoGiveTicketsPaidAmount" to (autoGiveTicketsPaidAmountText.toIntOrNull() ?: 1),
            "autoGiveTicketsUsers" to isAutoGiveTicketsUsers,
            "autoGiveTicketsUsersFrequency" to autoGiveTicketsUsersFrequency,
            "autoGiveTicketsUsersAmount" to (autoGiveTicketsUsersAmountText.toIntOrNull() ?: 1),
            "updatedAt" to System.currentTimeMillis()
        )

        FirebaseClient.updateRecord(Constants.COLLECTION_WORLDS, gameId, updates, {
            isSaving = false
            Toast.makeText(context, "Game settings saved!", Toast.LENGTH_SHORT).show()
            onClose()
        }, { err ->
            isSaving = false
            Toast.makeText(context, "Failed to save: $err", Toast.LENGTH_SHORT).show()
        })
    }

    fun confirmDeleteGame() {
        AppCustomDialog(
            context = context,
            title = "Delete Game? (Step 1/2)",
            message = "Are you sure you want to delete this game? All game data will be lost permanently.",
            positiveText = "Continue",
            negativeText = "Cancel",
            onPositive = {
                AppCustomDialog(
                    context = context,
                    title = "FINAL WARNING (Step 2/2)",
                    message = "Permanently delete this game? This action CANNOT be undone!",
                    positiveText = "Delete Game",
                    negativeText = "Cancel",
                    requireHoldToConfirm = true,
                    holdTimerSeconds = 5,
                    onPositive = {
                        StudioRepository.deleteGame(
                            gameId = gameId,
                            onSuccess = {
                                Toast.makeText(context, "Game deleted", Toast.LENGTH_SHORT).show()
                                onGameDeleted()
                            },
                            onError = { err ->
                                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                ).show()
            }
        ).show()
    }

    fun exportWorldBxwFile(name: String) {
        StudioRepository.exportGameBundle(gameId,
            onSuccess = { json ->
                try {
                    val sanitizeName = name.replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { "world" }
                    val fileName = "$sanitizeName.bxw"
                    val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                    val file = java.io.File(downloadsDir, fileName)
                    file.writeText(json)
                    Toast.makeText(context, "Exported to Downloads/$fileName", Toast.LENGTH_LONG).show()
                } catch (_: Throwable) {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    val clip = android.content.ClipData.newPlainText("World JSON", json)
                    clipboard.setPrimaryClip(clip)
                    Toast.makeText(context, "Exported to clipboard!", Toast.LENGTH_SHORT).show()
                }
            },
            onError = { err ->
                Toast.makeText(context, "Error exporting game: $err", Toast.LENGTH_SHORT).show()
            }
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colorResource(R.color.background_primary)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Game Settings",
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
                        tint = colorResource(R.color.text_primary)
                    )
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colorResource(R.color.gold_bloxys))
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Game Name
                    OutlinedTextField(
                        value = gameName,
                        onValueChange = { gameName = it },
                        label = { Text("Game Name") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colorResource(R.color.background_card),
                            unfocusedContainerColor = colorResource(R.color.background_card),
                            focusedBorderColor = colorResource(R.color.gold_bloxys),
                            unfocusedBorderColor = colorResource(R.color.divider),
                            focusedTextColor = colorResource(R.color.text_primary),
                            unfocusedTextColor = colorResource(R.color.text_primary)
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Description
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colorResource(R.color.background_card),
                            unfocusedContainerColor = colorResource(R.color.background_card),
                            focusedBorderColor = colorResource(R.color.gold_bloxys),
                            unfocusedBorderColor = colorResource(R.color.divider),
                            focusedTextColor = colorResource(R.color.text_primary),
                            unfocusedTextColor = colorResource(R.color.text_primary)
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // TAGS INPUT SECTION
                    TagsInputSection(
                        tags = tagsList,
                        onTagsChange = { tagsList = it }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Version & Max Players Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = version,
                            onValueChange = { version = it },
                            label = { Text("Version") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colorResource(R.color.background_card),
                                unfocusedContainerColor = colorResource(R.color.background_card),
                                focusedBorderColor = colorResource(R.color.gold_bloxys),
                                unfocusedBorderColor = colorResource(R.color.divider),
                                focusedTextColor = colorResource(R.color.text_primary),
                                unfocusedTextColor = colorResource(R.color.text_primary)
                            ),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = maxPlayersText,
                            onValueChange = { maxPlayersText = it },
                            label = { Text("Max Players") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colorResource(R.color.background_card),
                                unfocusedContainerColor = colorResource(R.color.background_card),
                                focusedBorderColor = colorResource(R.color.gold_bloxys),
                                unfocusedBorderColor = colorResource(R.color.divider),
                                focusedTextColor = colorResource(R.color.text_primary),
                                unfocusedTextColor = colorResource(R.color.text_primary)
                            ),
                            singleLine = true
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // AGE RATING & CATEGORY SECTION
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.background_card))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "Age Rating & Target Category",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = colorResource(R.color.text_primary)
                            )
                            Text(
                                text = "Select the target age category for your game:",
                                fontSize = 12.sp,
                                color = colorResource(R.color.text_secondary),
                                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
                            )

                            // Category Option Chips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ageCategories.forEach { cat ->
                                    val isSel = selectedAgeCategory == cat
                                    FilterChip(
                                        selected = isSel,
                                        onClick = {
                                            selectedAgeCategory = cat
                                            if (cat == "Adults (18+)") {
                                                isExclusiveCategory = true
                                            }
                                        },
                                        label = { Text(cat, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colorResource(R.color.gold_bloxys),
                                            selectedLabelColor = Color.Black,
                                            containerColor = colorResource(R.color.surface_elevated),
                                            labelColor = colorResource(R.color.text_primary)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Exclusive Category Switch
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = "Exclusive category",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colorResource(R.color.text_primary)
                                    )
                                    Text(
                                        text = if (selectedAgeCategory == "Adults (18+)") {
                                            "Adults (18+) games are strictly exclusive to adult players."
                                        } else {
                                            "When enabled, only players in the $selectedAgeCategory category can find and join the game."
                                        },
                                        fontSize = 11.sp,
                                        color = colorResource(R.color.text_secondary)
                                    )
                                }

                                Switch(
                                    checked = effectiveExclusiveState,
                                    enabled = isExclusiveSwitchEnabled,
                                    onCheckedChange = { isExclusiveCategory = it }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Private Server Price
                    OutlinedTextField(
                        value = privateServerPriceText,
                        onValueChange = { privateServerPriceText = it },
                        label = { Text("Private Server Price (Bloxys)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colorResource(R.color.background_card),
                            unfocusedContainerColor = colorResource(R.color.background_card),
                            focusedBorderColor = colorResource(R.color.gold_bloxys),
                            unfocusedBorderColor = colorResource(R.color.divider),
                            focusedTextColor = colorResource(R.color.text_primary),
                            unfocusedTextColor = colorResource(R.color.text_primary)
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Pay to Join Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.background_card))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "Pay to join",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colorResource(R.color.text_primary)
                                    )
                                    Text(
                                        text = "If enabled, players must pay Bloxys to unlock and join this game.",
                                        fontSize = 12.sp,
                                        color = colorResource(R.color.text_secondary)
                                    )
                                }
                                Switch(checked = isPayToJoin, onCheckedChange = { isPayToJoin = it })
                            }

                            if (isPayToJoin) {
                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = payToJoinPriceText,
                                    onValueChange = { payToJoinPriceText = it },
                                    label = { Text("Pay to Join Price (Bloxys)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = colorResource(R.color.surface_elevated),
                                        unfocusedContainerColor = colorResource(R.color.surface_elevated),
                                        focusedBorderColor = colorResource(R.color.gold_bloxys),
                                        unfocusedBorderColor = colorResource(R.color.divider),
                                        focusedTextColor = colorResource(R.color.text_primary),
                                        unfocusedTextColor = colorResource(R.color.text_primary)
                                    ),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = colorResource(R.color.divider))
                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "Allow joining with tickets",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colorResource(R.color.text_primary)
                                        )
                                        Text(
                                            text = "Adds special game entry passes for players.",
                                            fontSize = 11.sp,
                                            color = colorResource(R.color.text_secondary)
                                        )
                                    }
                                    Switch(checked = isAllowJoiningWithTickets, onCheckedChange = { isAllowJoiningWithTickets = it })
                                }

                                if (isAllowJoiningWithTickets) {
                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Pay for tickets", fontSize = 14.sp, color = colorResource(R.color.text_primary))
                                        Switch(checked = isPayForTickets, onCheckedChange = { isPayForTickets = it })
                                    }

                                    if (isPayForTickets) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedTextField(
                                            value = ticketPriceBloxysText,
                                            onValueChange = { ticketPriceBloxysText = it },
                                            label = { Text("Ticket Price (Bloxys)") },
                                            modifier = Modifier.fillMaxWidth(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedContainerColor = colorResource(R.color.surface_elevated),
                                                unfocusedContainerColor = colorResource(R.color.surface_elevated),
                                                focusedBorderColor = colorResource(R.color.gold_bloxys),
                                                unfocusedBorderColor = colorResource(R.color.divider),
                                                focusedTextColor = colorResource(R.color.text_primary),
                                                unfocusedTextColor = colorResource(R.color.text_primary)
                                            ),
                                            singleLine = true
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))
                                    HorizontalDivider(color = colorResource(R.color.divider))
                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Auto give tickets to paid users", fontSize = 14.sp, color = colorResource(R.color.text_primary))
                                        Switch(checked = isAutoGiveTicketsPaid, onCheckedChange = { isAutoGiveTicketsPaid = it })
                                    }

                                    if (isAutoGiveTicketsPaid) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("Frequency:", fontSize = 12.sp, color = colorResource(R.color.text_secondary))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            listOf("Give hourly", "Give daily", "Give monthly").forEach { freq ->
                                                FilterChip(
                                                    selected = autoGiveTicketsPaidFrequency == freq,
                                                    onClick = { autoGiveTicketsPaidFrequency = freq },
                                                    label = { Text(freq, fontSize = 10.sp) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = colorResource(R.color.gold_bloxys),
                                                        selectedLabelColor = Color.Black
                                                    ),
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedTextField(
                                            value = autoGiveTicketsPaidAmountText,
                                            onValueChange = { autoGiveTicketsPaidAmountText = it },
                                            label = { Text("Tickets Amount") },
                                            modifier = Modifier.fillMaxWidth(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedContainerColor = colorResource(R.color.surface_elevated),
                                                unfocusedContainerColor = colorResource(R.color.surface_elevated),
                                                focusedBorderColor = colorResource(R.color.gold_bloxys),
                                                unfocusedBorderColor = colorResource(R.color.divider),
                                                focusedTextColor = colorResource(R.color.text_primary),
                                                unfocusedTextColor = colorResource(R.color.text_primary)
                                            ),
                                            singleLine = true
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))
                                    HorizontalDivider(color = colorResource(R.color.divider))
                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Auto give tickets to users", fontSize = 14.sp, color = colorResource(R.color.text_primary))
                                        Switch(checked = isAutoGiveTicketsUsers, onCheckedChange = { isAutoGiveTicketsUsers = it })
                                    }

                                    if (isAutoGiveTicketsUsers) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("Frequency:", fontSize = 12.sp, color = colorResource(R.color.text_secondary))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            listOf("Give hourly", "Give daily", "Give monthly").forEach { freq ->
                                                FilterChip(
                                                    selected = autoGiveTicketsUsersFrequency == freq,
                                                    onClick = { autoGiveTicketsUsersFrequency = freq },
                                                    label = { Text(freq, fontSize = 10.sp) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = colorResource(R.color.gold_bloxys),
                                                        selectedLabelColor = Color.Black
                                                    ),
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedTextField(
                                            value = autoGiveTicketsUsersAmountText,
                                            onValueChange = { autoGiveTicketsUsersAmountText = it },
                                            label = { Text("Tickets Amount") },
                                            modifier = Modifier.fillMaxWidth(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedContainerColor = colorResource(R.color.surface_elevated),
                                                unfocusedContainerColor = colorResource(R.color.surface_elevated),
                                                focusedBorderColor = colorResource(R.color.gold_bloxys),
                                                unfocusedBorderColor = colorResource(R.color.divider),
                                                focusedTextColor = colorResource(R.color.text_primary),
                                                unfocusedTextColor = colorResource(R.color.text_primary)
                                            ),
                                            singleLine = true
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Options Toggles Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.background_card))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Private Game (Draft)", fontSize = 14.sp, color = colorResource(R.color.text_primary))
                                Switch(checked = isPrivateGame, onCheckedChange = { isPrivateGame = it })
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = colorResource(R.color.divider))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Allow Download", fontSize = 14.sp, color = colorResource(R.color.text_primary))
                                Switch(checked = isAllowDownload, onCheckedChange = { isAllowDownload = it })
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = colorResource(R.color.divider))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Able to Join", fontSize = 14.sp, color = colorResource(R.color.text_primary))
                                Switch(checked = isAbleToJoin, onCheckedChange = { isAbleToJoin = it })
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = { saveSettings() },
                        enabled = !isSaving,
                        colors = ButtonDefaults.buttonColors(containerColor = colorResource(R.color.gold_bloxys), contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Settings", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = { showWatermarkEditor = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colorResource(R.color.gold_bloxys))
                    ) {
                        Text("Custom Screenshot Watermark Editor", fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { exportWorldBxwFile(gameName) },
                        colors = ButtonDefaults.buttonColors(containerColor = colorResource(R.color.surface_elevated), contentColor = colorResource(R.color.text_primary)),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Export World (.bxw File)", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { confirmDeleteGame() },
                        colors = ButtonDefaults.buttonColors(containerColor = colorResource(R.color.bloxenix_red), contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Delete Game", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    if (showWatermarkEditor) {
        WatermarkEditorDialog(
            gameId = gameId,
            hasGameIcon = true,
            onDismiss = { showWatermarkEditor = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagsInputSection(
    tags: List<String>,
    onTagsChange: (List<String>) -> Unit
) {
    var tagInputText by remember { mutableStateOf("") }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    fun commitCurrentInput() {
        val trimmed = tagInputText.trim()
        if (trimmed.isNotEmpty()) {
            val newList = tags.toMutableList()
            val editIdx = editingIndex
            if (editIdx != null && editIdx in newList.indices) {
                newList[editIdx] = trimmed
            } else if (!newList.contains(trimmed)) {
                newList.add(trimmed)
            }
            onTagsChange(newList)
            tagInputText = ""
            editingIndex = null
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.background_card))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Game Tags",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.text_primary)
            )
            Text(
                text = "Type tags separated by space. Tap a tag tile to edit it in place.",
                fontSize = 12.sp,
                color = colorResource(R.color.text_secondary),
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )

            // Display Tag Chips / Tiles
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tags.forEachIndexed { index, tagText ->
                    if (editingIndex != index) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = colorResource(R.color.surface_elevated),
                            modifier = Modifier
                                .border(1.dp, colorResource(R.color.divider), RoundedCornerShape(20.dp))
                                .clickable {
                                    commitCurrentInput()
                                    tagInputText = tagText
                                    editingIndex = index
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = tagText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colorResource(R.color.text_primary)
                                )

                                Spacer(modifier = Modifier.width(6.dp))

                                Icon(
                                    painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                                    contentDescription = "Remove tag",
                                    tint = colorResource(R.color.text_secondary),
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable {
                                            val newList = tags.toMutableList()
                                            newList.removeAt(index)
                                            if (editingIndex == index) editingIndex = null
                                            onTagsChange(newList)
                                        }
                                )
                            }
                        }
                    }
                }
            }

            // Input Field
            OutlinedTextField(
                value = tagInputText,
                onValueChange = { input ->
                    if (input.endsWith(" ") || input.endsWith("\n")) {
                        tagInputText = input
                        commitCurrentInput()
                    } else {
                        tagInputText = input
                    }
                },
                placeholder = { Text("Add tag… (press space to create tile)") },
                modifier = Modifier.fillMaxWidth(),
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
        }
    }
}
