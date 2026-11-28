package com.bloxenix.player.ui.custom

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bloxenix.player.R
import com.bloxenix.player.util.HapticUtils
import kotlinx.coroutines.delay

@Composable
fun HoldToDeleteButton(
    modifier: Modifier = Modifier,
    initialTimerSeconds: Int = 5,
    holdDurationMs: Long = 5000L,
    drainDurationMs: Long = 1000L,
    buttonText: String = "Delete",
    holdText: String = "Hold to Delete (5s)",
    completedText: String = "Deleting...",
    backgroundColor: Color = colorResource(R.color.bloxenix_red).copy(alpha = 0.3f),
    progressColor: Color = colorResource(R.color.bloxenix_red),
    textColor: Color = Color.White,
    onConfirm: () -> Unit
) {
    var timerRemaining by remember { mutableIntStateOf(initialTimerSeconds) }
    var isPressed by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var isCompleted by remember { mutableStateOf(false) }
    val view = LocalView.current

    // Countdown timer before hold interaction is unlocked
    LaunchedEffect(initialTimerSeconds) {
        timerRemaining = initialTimerSeconds
        while (timerRemaining > 0) {
            delay(1000L)
            timerRemaining--
        }
    }

    // Frame-by-frame loop for filling progress (5s) and draining progress (1s for full button width)
    LaunchedEffect(timerRemaining, isPressed, isCompleted) {
        if (timerRemaining > 0 || isCompleted) return@LaunchedEffect

        var lastFrameTimeNanos = withFrameNanos { it }
        while (!isCompleted) {
            val currentFrameTimeNanos = withFrameNanos { it }
            val deltaMs = (currentFrameTimeNanos - lastFrameTimeNanos) / 1_000_000f
            lastFrameTimeNanos = currentFrameTimeNanos

            if (isPressed) {
                val newProgress = progress + (deltaMs / holdDurationMs.toFloat())
                if (newProgress >= 1f) {
                    progress = 1f
                    isCompleted = true
                    HapticUtils.vibrate(view)
                    onConfirm()
                } else {
                    progress = newProgress
                }
            } else if (progress > 0f) {
                val newProgress = progress - (deltaMs / drainDurationMs.toFloat())
                progress = newProgress.coerceAtLeast(0f)
            }
        }
    }

    val isTimerActive = timerRemaining > 0

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isTimerActive) backgroundColor.copy(alpha = 0.2f) else backgroundColor)
            .then(
                if (!isTimerActive && !isCompleted) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            isPressed = true
                            waitForUpOrCancellation()
                            isPressed = false
                        }
                    }
                } else Modifier
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        // Progress fill indicator (filling left to right)
        if (progress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress)
                    .background(progressColor)
            )
        }

        // Label display
        val label = when {
            isCompleted -> completedText
            isTimerActive -> "$buttonText (${timerRemaining}s)"
            else -> holdText
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (isTimerActive) textColor.copy(alpha = 0.5f) else textColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
