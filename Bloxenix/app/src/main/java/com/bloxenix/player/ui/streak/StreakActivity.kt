package com.bloxenix.player.ui.streak

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.custom.CustomMenuDialog
import com.bloxenix.player.ui.subscription.SubscriptionActivity

class StreakActivity : BaseActivity() {

    private var streakState = mutableStateOf(0)
    private var isSubscribedState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            com.bloxenix.player.util.BloxenixTheme {
                StreakScreen(
                    streakCount = streakState.value,
                    isSubscribed = isSubscribedState.value,
                    onClose = { finish() },
                    onDayClick = { showDailyQuests() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        SessionManager.getCurrentUserProfile { user ->
            streakState.value = user?.streakCount ?: 0
            isSubscribedState.value = user?.isSubscribed == true
        }
    }

    private fun showDailyQuests() {
        val uid = SessionManager.currentUserId() ?: return
        val quests = com.bloxenix.player.util.QuestManager.getDailyQuests()
        val options = quests.map { quest ->
            "${quest.title} (+${quest.bloxysReward} Bl, +${quest.xpReward} XP)" to {
                com.bloxenix.player.util.QuestManager.completeQuest(uid, quest.id) { _, _ -> }
            }
        }
        CustomMenuDialog(this, "Daily Quests", options).show()
    }
}

@Composable
fun StreakScreen(
    streakCount: Int,
    isSubscribed: Boolean,
    onClose: () -> Unit,
    onDayClick: () -> Unit
) {
    val context = LocalContext.current
    val days = remember { (1..30).toList() }
    val sharedScrollState = rememberScrollState()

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
                Image(
                    painter = painterResource(R.drawable.ic_streak),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.size(26.dp)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = "Streak",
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

            // Main Content Area - Centered
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Top: Streak Count Header
                    Text(
                        text = "$streakCount Days Streak",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorResource(R.color.text_primary),
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Log in daily to claim your streak rewards!",
                        fontSize = 13.sp,
                        color = colorResource(R.color.text_secondary),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
                    )

                    // Synchronized Grids Container
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(sharedScrollState)
                        ) {
                            Column(
                                modifier = Modifier.wrapContentWidth()
                            ) {
                            // 1. Subscriber X+ Rewards Grid/Row (Top)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colorResource(R.color.background_card))
                                    .padding(vertical = 10.dp, horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    days.forEach { day ->
                                        val isReached = day <= streakCount
                                        SubscriberRewardTile(day = day, isReached = isReached)
                                    }
                                }

                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // 2. Middle Section: Day Indicators Row
                            StreakProgressLines(
                                streakCount = streakCount,
                                dayCount = days.size,
                                isSubscribed = isSubscribed,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    days.forEach { day ->
                                        val isReached = day <= streakCount
                                        DayPillLabel(day = day, isReached = isReached, onClick = onDayClick)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // 3. Regular Rewards Grid/Row (Bottom)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colorResource(R.color.background_card))
                                    .padding(vertical = 10.dp, horizontal = 12.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    days.forEach { day ->
                                        val isReached = day <= streakCount
                                        RegularRewardTile(day = day, isReached = isReached, onClick = onDayClick)
                                    }
                                }
                            }
                            }
                        }

                        if (!isSubscribed) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(95.dp)
                                    .align(Alignment.TopCenter)
                                    .background(Color.Black.copy(alpha = 0.72f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_subscription_x),
                                        contentDescription = "Subscription",
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Button(
                                        onClick = {
                                            context.startActivity(Intent(context, SubscriptionActivity::class.java))
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colorResource(R.color.gold_bloxys),
                                            contentColor = Color.Black
                                        ),
                                        shape = RoundedCornerShape(20.dp),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = "Subscribe to claim X+ rewards",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakProgressLines(
    streakCount: Int,
    dayCount: Int,
    isSubscribed: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val pulse = rememberInfiniteTransition(label = "streak-line-pulse")
    val lightAccent = Color(
        red = (accent.red + 0.22f).coerceAtMost(1f),
        green = (accent.green + 0.22f).coerceAtMost(1f),
        blue = (accent.blue + 0.22f).coerceAtMost(1f),
        alpha = accent.alpha
    )
    val pulseAmount by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 5300
                0f at 0
                0f at 5000
                1f at 5150
                0f at 5300
            }
        ),
        label = "streak-line-pulse"
    )
    val activeColor = androidx.compose.ui.graphics.lerp(accent, lightAccent, pulseAmount)
    val subdued = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
    val topColor = if (isSubscribed) activeColor else subdued
    val reached = streakCount.coerceIn(0, dayCount)
    val cell = 90.dp
    val gap = 12.dp
    val totalWidth = cell * dayCount + gap * (dayCount - 1)
    Box(modifier = modifier.width(totalWidth).height(56.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerStart = cell.toPx() / 2f
            val step = cell.toPx() + gap.toPx()
            val end = centerStart + (reached.coerceAtLeast(1) - 1) * step
            val topY = 2.dp.toPx()
            val upperJoin = 14.dp.toPx()
            val lowerJoin = 42.dp.toPx()
            val bottomY = 54.dp.toPx()
            if (reached > 0) {
                drawLine(topColor, androidx.compose.ui.geometry.Offset(centerStart, topY), androidx.compose.ui.geometry.Offset(end, topY), 2.dp.toPx(), StrokeCap.Round)
                drawLine(activeColor, androidx.compose.ui.geometry.Offset(centerStart, bottomY), androidx.compose.ui.geometry.Offset(end, bottomY), 2.dp.toPx(), StrokeCap.Round)
                for (index in 0 until reached) {
                    val x = centerStart + index * step
                    drawLine(topColor, androidx.compose.ui.geometry.Offset(x, topY), androidx.compose.ui.geometry.Offset(x, upperJoin), 2.dp.toPx(), StrokeCap.Round)
                    drawLine(activeColor, androidx.compose.ui.geometry.Offset(x, lowerJoin), androidx.compose.ui.geometry.Offset(x, bottomY), 2.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        Box(
            modifier = Modifier.fillMaxWidth().height(28.dp).align(Alignment.CenterStart),
            contentAlignment = Alignment.CenterStart
        ) { content() }
    }
}

@Composable
fun SubscriberRewardTile(day: Int, isReached: Boolean) {
    Card(
        modifier = Modifier
            .width(90.dp)
            .height(75.dp)
            .border(1.dp, colorResource(R.color.gold_bloxys), RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.surface_elevated))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = colorResource(R.color.gold_bloxys),
                modifier = Modifier.size(18.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("X+", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = getSubscriberRewardText(day),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.gold_bloxys),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DayPillLabel(day: Int, isReached: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .width(90.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (isReached) colorResource(R.color.gold_bloxys) else colorResource(R.color.background_secondary)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Text(
                text = "Day $day",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isReached) Color.Black else colorResource(R.color.text_secondary)
            )
        }
    }
}

@Composable
fun RegularRewardTile(day: Int, isReached: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(90.dp)
            .height(75.dp)
            .border(
                1.dp,
                if (isReached) colorResource(R.color.bloxenix_green) else colorResource(R.color.divider),
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.surface_elevated))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = getRegularRewardText(day),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.text_primary),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (isReached) "Claimed ✓" else "Reward",
                fontSize = 9.sp,
                color = if (isReached) colorResource(R.color.online_green) else colorResource(R.color.text_secondary)
            )
        }
    }
}

private fun getRegularRewardText(day: Int): String {
    return when (day) {
        1 -> "25 Exp"
        2 -> "50 Exp"
        3 -> "75 Exp\n100 Bl"
        4 -> "100 Exp"
        5 -> "150 Exp\n250 Bl"
        6 -> "200 Exp"
        7 -> "500 Exp\n500 Bl"
        else -> "${25 + (day % 7) * 25} Exp"
    }
}

private fun getSubscriberRewardText(day: Int): String {
    return when (day) {
        1 -> "+50 Exp"
        2 -> "+100 Exp"
        3 -> "+150 Exp\n+200 Bl"
        4 -> "+200 Exp"
        5 -> "+300 Exp\n+500 Bl"
        6 -> "+400 Exp"
        7 -> "+1000 Exp\n+1000 Bl"
        else -> "+${50 + (day % 7) * 50} Exp"
    }
}
