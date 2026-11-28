package com.bloxenix.player.ui.exp

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.ui.base.BaseActivity

class ExpActivity : BaseActivity() {

    private var levelState = mutableStateOf(0)
    private var expIntoLevelState = mutableStateOf(0L)
    private var totalExpState = mutableStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            com.bloxenix.player.util.BloxenixTheme {
                ExpScreen(
                    level = levelState.value,
                    expIntoLevel = expIntoLevelState.value,
                    totalExp = totalExpState.value,
                    onClose = { finish() }
                )
            }
        }

        loadExpData()
    }

    private fun loadExpData() {
        SessionManager.getCurrentUserProfile(forceRefresh = true) { user ->
            val level = user?.level() ?: 0
            val expIntoLevel = user?.expIntoLevel() ?: 0
            val totalExp = user?.experience ?: 0L

            levelState.value = level
            expIntoLevelState.value = expIntoLevel
            totalExpState.value = totalExp
        }
    }
}

@Composable
fun ExpScreen(
    level: Int,
    expIntoLevel: Long,
    totalExp: Long,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.background_primary))
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .padding(top = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Exp",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.exp_level_format, level),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.bloxenix_red)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.exp_progress_format, expIntoLevel),
                    fontSize = 14.sp,
                    color = colorResource(R.color.text_secondary)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { (expIntoLevel.toFloat() / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .width(240.dp)
                        .height(8.dp),
                    color = colorResource(R.color.bloxenix_red),
                    trackColor = colorResource(R.color.background_secondary)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.total_experience_prefix) + totalExp,
                    fontSize = 12.sp,
                    color = colorResource(R.color.text_secondary)
                )
            }
        }
    }
}
