package com.bloxenix.player.ui.admin

import android.opengl.GLSurfaceView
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.appcompat.app.AppCompatActivity
import com.bloxenix.player.R
import com.bloxenix.player.data.firebase.FirebaseClient
import com.bloxenix.player.data.model.WorldData
import com.bloxenix.player.engine.Camera
import com.bloxenix.player.engine.GLRenderer
import com.bloxenix.player.engine.PlayerController
import com.bloxenix.player.util.Constants

class RecordingPlaybackActivity : AppCompatActivity() {

    private var isPlayingState = mutableStateOf(false)
    private lateinit var glSurfaceView: GLSurfaceView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val reportId = intent.getStringExtra("extra_report_id") ?: run { finish(); return }

        val camera = Camera()
        val player = PlayerController(com.bloxenix.player.data.model.Vec3(0f, 5f, 0f))
        val worldData = WorldData()

        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(3)
        }
        val renderer = GLRenderer(worldData, camera, player)
        glSurfaceView.setRenderer(renderer)
        glSurfaceView.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

        loadRecording(reportId, renderer)

        setContent {
            RecordingPlaybackScreen(
                isPlaying = isPlayingState.value,
                onClose = { finish() },
                onTogglePlay = { isPlayingState.value = !isPlayingState.value },
                glView = glSurfaceView
            )
        }
    }

    private fun loadRecording(reportId: String, renderer: GLRenderer) {
        FirebaseClient.getRecord(Constants.COLLECTION_REPORTS, reportId, { doc ->
            val recordingJson = doc.get("recordingJson")?.asString ?: return@getRecord
            val worldData = FirebaseClient.gson.fromJson(recordingJson, WorldData::class.java)
            worldData.objects.forEach { it.collidable = false }
            renderer.worldData = worldData
        }, {})
    }

    override fun onResume() {
        super.onResume()
        if (::glSurfaceView.isInitialized) glSurfaceView.onResume()
    }

    override fun onPause() {
        if (::glSurfaceView.isInitialized) glSurfaceView.onPause()
        super.onPause()
    }
}

@Composable
fun RecordingPlaybackScreen(
    isPlaying: Boolean,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    glView: GLSurfaceView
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Recording Playback",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.text_primary)
                )
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(android.R.drawable.ic_menu_close_clear_cancel),
                        contentDescription = "Close",
                        tint = colorResource(R.color.text_primary)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AndroidView(
                    factory = { glView },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Button(
                onClick = onTogglePlay,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(if (isPlaying) "Pause" else "Play")
            }
        }
    }
}
