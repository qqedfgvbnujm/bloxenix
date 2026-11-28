package com.bloxenix.player.ui.achievements

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.repository.*
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.util.Constants
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AchievementsActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val uid = SessionManager.currentUserId(this) ?: run { finish(); return }

        setContent {
            com.bloxenix.player.util.BloxenixTheme {
                AchievementsScreen(
                    userId = uid,
                    onBack = { finish() }
                )
            }
        }
    }
}

@Composable
fun AchievementsScreen(
    userId: String,
    onBack: () -> Unit
) {
    var isLoading by remember { mutableStateOf(true) }
    var achievementsList by remember { mutableStateOf<List<AchievementItem>>(emptyList()) }

    LaunchedEffect(userId) {
        AchievementRepository.getAllAchievementsWithStatus(
            userId = userId,
            onSuccess = { list ->
                achievementsList = list
                isLoading = false
            },
            onError = {
                isLoading = false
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
                Icon(
                    painter = painterResource(R.drawable.ic_achievement),
                    contentDescription = null,
                    tint = colorResource(R.color.gold_bloxys),
                    modifier = Modifier
                        .size(26.dp)
                        .padding(end = 4.dp)
                )

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = "All Achievements",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary),
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = onBack,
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
            } else if (achievementsList.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No achievements added by game authors yet.",
                        fontSize = 15.sp,
                        color = colorResource(R.color.text_secondary)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(achievementsList) { item ->
                        AuthorAchievementCard(item = item)
                    }
                }
            }
        }
    }
}

@Composable
fun AuthorAchievementCard(item: AchievementItem) {
    val title = item.achievement.title.ifEmpty { item.achievement.name.ifEmpty { "Achievement" } }
    val desc = item.achievement.description.ifEmpty { "No description provided." }
    val gameName = item.gameName.ifEmpty { "Bloxenix World" }
    val dateStr = if (item.isUnlocked && item.unlockedAt != null && item.unlockedAt > 0L) {
        SimpleDateFormat("dd.MM.yyyy", Locale.US).format(Date(item.unlockedAt))
    } else {
        "Locked 🔒"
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
            // Top-left: Title
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.text_primary)
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Below title: Description
            Text(
                text = desc,
                fontSize = 13.sp,
                color = colorResource(R.color.text_secondary)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Bottom part: Left = Game Name, Right = Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = gameName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.gold_bloxys)
                )

                Text(
                    text = dateStr,
                    fontSize = 12.sp,
                    color = if (item.isUnlocked) colorResource(R.color.online_green) else colorResource(R.color.text_secondary)
                )
            }
        }
    }
}
