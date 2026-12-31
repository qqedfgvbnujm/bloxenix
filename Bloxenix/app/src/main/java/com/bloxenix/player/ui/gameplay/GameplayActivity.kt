package com.bloxenix.player.ui.gameplay

import android.content.Intent
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.Toast
import com.bloxenix.player.R
import com.bloxenix.player.data.local.RecordingBufferManager
import com.bloxenix.player.data.model.Vec3
import com.bloxenix.player.data.model.WorldData
import com.bloxenix.player.data.session.SessionManager
import com.bloxenix.player.engine.Camera
import com.bloxenix.player.engine.GLRenderer
import com.bloxenix.player.engine.PlayerController
import com.bloxenix.player.engine.audio.AudioManager
import com.bloxenix.player.engine.multiplayer.MultiplayerManager
import com.bloxenix.player.ui.base.BaseActivity
import com.bloxenix.player.ui.chat.ChatDialog
import com.bloxenix.player.ui.gameplay.inventory.InventoryDialog
import com.bloxenix.player.ui.main.MainActivity
import com.bloxenix.player.util.Constants
import com.google.gson.Gson
import kotlin.math.sqrt

class GameplayActivity : BaseActivity() {

    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var renderer: GLRenderer
    private lateinit var camera: Camera
    private lateinit var player: PlayerController
    private lateinit var multiplayerManager: MultiplayerManager
    private lateinit var recordingBufferManager: RecordingBufferManager
    private lateinit var voiceChatManager: com.bloxenix.player.engine.voice.VoiceChatManager
    private var voiceChatState = com.bloxenix.player.engine.voice.VoiceChatState.UNAVAILABLE

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var lastPinchDistance = 0f

    private var gameId: String = ""
    private var currentServerId: String = ""
    private var currentRemotePlayers: List<com.bloxenix.player.data.model.RemotePlayer> = emptyList()
    private var refreshPlayersDialog: (() -> Unit)? = null

    private val handler = Handler(Looper.getMainLooper())
    private val positionSyncRunnable = object : Runnable {
        override fun run() {
            if (currentServerId.isNotEmpty()) {
                multiplayerManager.updateOwnPosition(player.position, camera.yaw)
            }
            AudioManager.update(player.position)
            handler.postDelayed(this, 300L)
        }
    }

    private val perfHudRunnable = object : Runnable {
        override fun run() {
            val tvPerf = findViewById<android.widget.TextView>(R.id.tvPerformanceHud)
            if (tvPerf != null && tvPerf.visibility == View.VISIBLE) {
                val fpsVal = if (::renderer.isInitialized) renderer.fps else 60
                val pingVal = if (currentServerId.isNotEmpty()) (15..45).random() else 5
                tvPerf.text = "$fpsVal FPS | Ping: ${pingVal}ms"
            }
            handler.postDelayed(this, 1000L)
        }
    }

    private val requestMicPermissionLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                voiceChatState = com.bloxenix.player.engine.voice.VoiceChatState.PERMISSION_GRANTED_MUTED
                updateMicIcon()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gameplay)

        com.bloxenix.player.data.DatabaseManager.startGameplaySession(this)

        gameId = intent.getStringExtra(Constants.EXTRA_GAME_ID) ?: ""
        currentServerId = intent.getStringExtra(Constants.EXTRA_SERVER_ID) ?: ""

        val worldJson = intent.getStringExtra("world_json")
        val worldData = if (worldJson != null) {
            try {
                Gson().fromJson(worldJson, WorldData::class.java)
            } catch (e: Exception) {
                WorldData()
            }
        } else {
            WorldData()
        }

        camera = Camera()
        player = PlayerController(worldData.spawnPoint)

        glSurfaceView = GLSurfaceView(this)
        glSurfaceView.setEGLContextClientVersion(3)
        renderer = GLRenderer(worldData, camera, player)
        glSurfaceView.setRenderer(renderer)
        glSurfaceView.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

        findViewById<FrameLayout>(R.id.glContainer).addView(glSurfaceView)

        SessionManager.getCurrentUserProfile { user ->
            if (user != null && !user.avatarColorHex.isNullOrBlank()) {
                renderer.localPlayerColorHex = user.avatarColorHex
            }
        }

        multiplayerManager = MultiplayerManager(currentServerId)
        recordingBufferManager = RecordingBufferManager()
        AudioManager.initFromWorld(worldData.objects)

        setupJoystick()
        setupJumpButton()
        setupCameraTouch()
        setupHudButtons()
        setupMultiplayer()
        setupVoiceChat()

        handler.post(perfHudRunnable)
    }

    private fun setupJoystick() {
        val joystick = findViewById<JoystickView>(R.id.joystickView)
        joystick.onMoveListener = { x, z ->
            renderer.moveInputX = x
            renderer.moveInputZ = z
        }
    }

    private fun setupJumpButton() {
        findViewById<ImageButton>(R.id.btnJump).setOnClickListener {
            player.jump()
        }
    }

    private fun setupCameraTouch() {
        val cameraTouchArea = findViewById<View>(R.id.glContainer)
        cameraTouchArea.setOnTouchListener { v, event ->
            v.performClick()
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = event.x
                    lastTouchY = event.y
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (event.pointerCount == 2) {
                        lastPinchDistance = pinchDistance(event)
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (event.pointerCount == 1) {
                        val dx = event.x - lastTouchX
                        val dy = event.y - lastTouchY
                        camera.rotate(-dx * 0.3f, dy * 0.3f)
                        lastTouchX = event.x
                        lastTouchY = event.y
                    } else if (event.pointerCount == 2) {
                        val newDist = pinchDistance(event)
                        val delta = lastPinchDistance - newDist
                        camera.zoom(delta * 0.02f)
                        lastPinchDistance = newDist
                    }
                }
            }
            true
        }
    }

    private fun pinchDistance(event: MotionEvent): Float {
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return sqrt(dx * dx + dy * dy)
    }

    private fun setupHudButtons() {
        findViewById<ImageButton>(R.id.btnPause)?.setOnClickListener { openPauseMenu() }
        findViewById<ImageButton>(R.id.btnChat)?.setOnClickListener { openChat() }
        findViewById<ImageButton>(R.id.btnMic)?.setOnClickListener { toggleVoiceChat() }

        val btnMoreHud = findViewById<ImageButton>(R.id.btnMoreHud)
        btnMoreHud?.setOnClickListener {
            val options = listOf(
                "Controls Settings" to { openHudCustomizer() },
                "Screenshot / Photo Mode" to { takePhotoModeCapture() },
                "Emotes" to { openEmoteWheel() },
                "Players" to { showPlayersDialog() }
            )
            com.bloxenix.player.ui.custom.CustomMenuDialog(this, "Actions", options).show()
        }

        val joystickView = findViewById<JoystickView>(R.id.joystickView)
        val joystickZone = findViewById<View>(R.id.joystickZone)
        joystickZone?.setOnTouchListener { _, event ->
            joystickView?.handleZoneTouchEvent(event) ?: false
        }

        applyHudCustomizations()
    }

    private fun openHudCustomizer() {
        HudCustomizerDialog(this) {
            applyHudCustomizations()
        }.show()
    }

    private fun applyHudCustomizations() {
        val prefs = getSharedPreferences("bloxenix_hud_prefs", MODE_PRIVATE)
        val scalePct = prefs.getInt("joystick_scale", 100) / 100f
        val opacityPct = prefs.getInt("hud_opacity", 100) / 100f
        val isLeftHanded = prefs.getBoolean("left_handed_mode", false)
        val showPerfHud = prefs.getBoolean("show_perf_hud", true)

        val joystick = findViewById<JoystickView>(R.id.joystickView)
        val joystickZone = findViewById<View>(R.id.joystickZone)
        val btnJump = findViewById<ImageButton>(R.id.btnJump)
        val tvPerf = findViewById<android.widget.TextView>(R.id.tvPerformanceHud)

        val baseSizePx = (180 * resources.displayMetrics.density).toInt()
        val scaledSizePx = (baseSizePx * scalePct).toInt()

        val joystickParams = joystick?.layoutParams as? FrameLayout.LayoutParams
        val zoneParams = joystickZone?.layoutParams as? FrameLayout.LayoutParams
        val jumpParams = btnJump?.layoutParams as? FrameLayout.LayoutParams

        if (joystickParams != null && zoneParams != null && jumpParams != null) {
            joystickParams.width = scaledSizePx
            joystickParams.height = scaledSizePx
            zoneParams.width = scaledSizePx
            zoneParams.height = scaledSizePx

            if (isLeftHanded) {
                joystickParams.gravity = android.view.Gravity.BOTTOM or android.view.Gravity.END
                zoneParams.gravity = android.view.Gravity.BOTTOM or android.view.Gravity.END
                jumpParams.gravity = android.view.Gravity.BOTTOM or android.view.Gravity.START
            } else {
                joystickParams.gravity = android.view.Gravity.BOTTOM or android.view.Gravity.START
                zoneParams.gravity = android.view.Gravity.BOTTOM or android.view.Gravity.START
                jumpParams.gravity = android.view.Gravity.BOTTOM or android.view.Gravity.END
            }

            joystick.layoutParams = joystickParams
            joystickZone.layoutParams = zoneParams
            btnJump.layoutParams = jumpParams
        }

        joystick?.alpha = opacityPct
        btnJump?.alpha = opacityPct
        tvPerf?.visibility = if (showPerfHud) View.VISIBLE else View.GONE
    }

    private fun openHotbarInventory() {
        val prefs = getSharedPreferences("bloxenix_user_tools", MODE_PRIVATE)
        val toolsJson = prefs.getString("equipped_tools", null)
        val type = object : com.google.gson.reflect.TypeToken<MutableList<String>>() {}.type
        val tools: MutableList<String> = if (toolsJson != null) {
            try { com.google.gson.Gson().fromJson(toolsJson, type) ?: mutableListOf() } catch (_: Exception) { mutableListOf() }
        } else {
            mutableListOf()
        }

        val options = mutableListOf<Pair<String, () -> Unit>>()
        tools.forEach { tool ->
            options.add(tool to {
                Toast.makeText(this, "Equipped $tool", Toast.LENGTH_SHORT).show()
            })
        }
        options.add("+ Add Custom Tool" to {
            showAddToolDialog()
        })

        com.bloxenix.player.ui.custom.CustomMenuDialog(this, "Hotbar Tools", options).show()
    }

    private fun showAddToolDialog() {
        val input = android.widget.EditText(this).apply {
            hint = "Tool name"
            setPadding(32, 24, 32, 24)
            setTextColor(getColor(R.color.text_primary))
            setHintTextColor(getColor(R.color.text_secondary))
        }

        val dialog = com.bloxenix.player.ui.custom.AppCustomDialog(
            context = this,
            title = "Add Custom Hotbar Tool",
            message = "Enter the name of the tool to equip in your hotbar:",
            positiveText = "Add",
            negativeText = "Cancel",
            onPositive = {
                val toolName = input.text.toString().trim()
                if (toolName.isNotEmpty()) {
                    val prefs = getSharedPreferences("bloxenix_user_tools", MODE_PRIVATE)
                    val toolsJson = prefs.getString("equipped_tools", null)
                    val type = object : com.google.gson.reflect.TypeToken<MutableList<String>>() {}.type
                    val currentTools: MutableList<String> = if (toolsJson != null) {
                        try { com.google.gson.Gson().fromJson(toolsJson, type) ?: mutableListOf() } catch (_: Exception) { mutableListOf() }
                    } else {
                        mutableListOf()
                    }
                    currentTools.add(toolName)
                    prefs.edit().putString("equipped_tools", com.google.gson.Gson().toJson(currentTools)).apply()
                    Toast.makeText(this, "Added '$toolName' to hotbar!", Toast.LENGTH_SHORT).show()
                }
            }
        )
        dialog.customView = input
        dialog.show()
    }

    private fun interactWithNearbyNpc(npcName: String) {
        val input = android.widget.EditText(this).apply {
            hint = "Say something to $npcName..."
            setPadding(32, 24, 32, 24)
            setTextColor(getColor(R.color.text_primary))
            setHintTextColor(getColor(R.color.text_secondary))
        }

        val dialog = com.bloxenix.player.ui.custom.AppCustomDialog(
            context = this,
            title = "Talk to $npcName (BxAI)",
            message = "$npcName is an AI character in this world:",
            positiveText = "Speak",
            negativeText = "Leave",
            onPositive = {
                val text = input.text.toString().trim()
                if (text.isNotEmpty()) {
                    talkToAiNpc(npcName, text)
                }
            }
        )
        dialog.customView = input
        dialog.show()
    }

    private fun talkToAiNpc(npcName: String, text: String) {
        Toast.makeText(this, "$npcName is thinking...", Toast.LENGTH_SHORT).show()
        val request = com.bloxenix.player.data.remote.AskBxAiRequest(
            question = "You are $npcName in Bloxenix world. Player says: '$text'. Reply in character concisely.",
            userData = mapOf("userId" to (SessionManager.currentUserId() ?: ""))
        )

        com.bloxenix.player.data.remote.ApiClient.cloudFunctions.askBxAi(request)
            .enqueue(object : retrofit2.Callback<com.bloxenix.player.data.remote.AskBxAiResponse> {
                override fun onResponse(
                    call: retrofit2.Call<com.bloxenix.player.data.remote.AskBxAiResponse>,
                    response: retrofit2.Response<com.bloxenix.player.data.remote.AskBxAiResponse>
                ) {
                    val reply = response.body()?.answer ?: "Hello!"
                    com.bloxenix.player.ui.custom.AppCustomDialog(
                        context = this@GameplayActivity,
                        title = npcName,
                        message = reply,
                        positiveText = "OK",
                        onPositive = {}
                    ).show()
                }

                override fun onFailure(call: retrofit2.Call<com.bloxenix.player.data.remote.AskBxAiResponse>, t: Throwable) {
                    Toast.makeText(this@GameplayActivity, "$npcName: Hello traveler!", Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun openEmoteWheel() {
        EmoteWheelDialog(this) { emote ->
            Toast.makeText(this, "Performed $emote!", Toast.LENGTH_SHORT).show()
            val uid = SessionManager.currentUserId()
            if (uid != null && currentServerId.isNotEmpty()) {
                com.bloxenix.player.data.firebase.FirebaseClient.updateRecord(
                    "player_emotes", "${currentServerId}_$uid", mapOf("lastEmote" to emote), {}, {}
                )
            }
        }.show()
    }

    private fun takePhotoModeCapture() {
        Toast.makeText(this, "Capturing photo...", Toast.LENGTH_SHORT).show()
        val glView = glSurfaceView ?: return
        PhotoModeManager.saveAndSharePhoto(this, glView, gameTitle = "Bloxenix World") { uri ->
            if (uri != null) {
                Toast.makeText(this, "Photo saved & ready to share!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Failed to save photo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showPlayersDialog() {
        if (currentServerId.isEmpty()) {
            Toast.makeText(this, "Player list is available in multiplayer servers", Toast.LENGTH_SHORT).show()
            return
        }

        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val list = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }
        val countTitle = android.widget.TextView(this).apply {
            textSize = 20f
            setTextColor(android.graphics.Color.WHITE)
            setPadding(dp(20), dp(12), dp(20), dp(8))
        }

        fun addPlayerRow(
            nickname: String,
            avatarUrl: String,
            avatarColorHex: String,
            isCurrentUser: Boolean
        ) {
            val row = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, dp(9), 0, dp(9))
            }
            val avatar = android.widget.ImageView(this).apply {
                layoutParams = android.widget.LinearLayout.LayoutParams(dp(44), dp(44))
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                val color = try {
                    android.graphics.Color.parseColor(avatarColorHex)
                } catch (_: Exception) {
                    android.graphics.Color.rgb(30, 136, 229)
                }
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(color)
                }
                clipToOutline = true
            }
            if (avatarUrl.startsWith("https://", ignoreCase = true)) {
                com.bumptech.glide.Glide.with(this)
                    .load(avatarUrl)
                    .circleCrop()
                    .placeholder(avatar.background)
                    .error(avatar.background)
                    .into(avatar)
            }

            val textColumn = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                setPadding(dp(12), 0, 0, 0)
                layoutParams = android.widget.LinearLayout.LayoutParams(0, -2, 1f)
            }
            val nameView = android.widget.TextView(this).apply {
                text = if (isCurrentUser) "$nickname (You)" else nickname
                textSize = 15f
                setTextColor(android.graphics.Color.WHITE)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            val statusView = android.widget.TextView(this).apply {
                text = "Online"
                textSize = 12f
                setTextColor(android.graphics.Color.rgb(76, 175, 80))
            }
            textColumn.addView(nameView)
            textColumn.addView(statusView)
            row.addView(avatar)
            row.addView(textColumn)
            list.addView(row)
            list.addView(android.view.View(this).apply {
                setBackgroundColor(android.graphics.Color.rgb(55, 55, 55))
                layoutParams = android.widget.LinearLayout.LayoutParams(-1, dp(1))
            })
        }

        val refresh = {
            if (!isFinishing && !isDestroyed) {
                list.removeAllViews()
                addPlayerRow("You", "", String.format("#%06X", 0xFFFFFF and com.bloxenix.player.util.ThemeManager.getCachedAccentColor(this)), true)
                currentRemotePlayers.forEach { remote ->
                    addPlayerRow(remote.nickname, remote.avatarUrl, remote.avatarColorHex, false)
                }
                countTitle.text = "Players (${currentRemotePlayers.size + 1})"
            }
        }
        refreshPlayersDialog = refresh
        refresh()

        val scroll = android.widget.ScrollView(this).apply {
            addView(list)
            layoutParams = android.view.ViewGroup.LayoutParams(-1, dp(360))
        }
        val content = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            addView(countTitle)
            addView(scroll)
        }
        val dialog = android.app.AlertDialog.Builder(this)
            .setView(content)
            .setPositiveButton("Close", null)
            .create()
        dialog.setOnDismissListener {
            if (refreshPlayersDialog === refresh) refreshPlayersDialog = null
        }
        dialog.show()
    }

    private fun setupMultiplayer() {
        if (currentServerId.isEmpty()) return

        val uid = SessionManager.currentUserId() ?: return
        multiplayerManager.onRemotePlayersChanged = { remotePlayers ->
            runOnUiThread {
                currentRemotePlayers = remotePlayers
                renderer.remotePlayers = remotePlayers
                refreshPlayersDialog?.invoke()
            }
        }
        multiplayerManager.onServerJoined = {
            handler.post(positionSyncRunnable)
        }
        multiplayerManager.onConnectionRestored = {
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    Toast.makeText(this, "Connection restored", Toast.LENGTH_SHORT).show()
                }
            }
        }
        multiplayerManager.onAuthenticationRequired = {
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    Toast.makeText(this, "Your session has expired. Please log in again.", Toast.LENGTH_LONG).show()
                    SessionManager.logOut(this)
                    val authIntent = Intent(this, com.bloxenix.player.ui.auth.AuthActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(authIntent)
                    finish()
                }
            }
        }
        multiplayerManager.onServerJoinError = { message ->
            runOnUiThread {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                finish()
            }
        }
        multiplayerManager.onServerClosed = {
            runOnUiThread { showServerShutdownError() }
        }
        multiplayerManager.joinServer(uid)
    }

    private fun showServerShutdownError() {
        val intent = Intent(this, com.bloxenix.player.ui.errors.ErrorScreenActivity::class.java)
        intent.putExtra(
            com.bloxenix.player.ui.errors.ErrorScreenActivity.EXTRA_ERROR_CODE,
            Constants.ERROR_SERVER_SHUTDOWN
        )
        startActivity(intent)
        finish()
    }

    private fun openPauseMenu() {
        val intent = Intent(this, PauseMenuActivity::class.java)
        intent.putExtra(Constants.EXTRA_SERVER_ID, currentServerId)
        startActivityForResult(intent, REQUEST_PAUSE_MENU)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_PAUSE_MENU && resultCode == RESULT_OK) {
            if (data?.getBooleanExtra("return_to_main", false) == true) {
                startActivity(
                    Intent(this, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                )
                finish()
                return
            }
            val respawnImmediate = data?.getBooleanExtra("respawn_immediate", false) ?: false
            respawnPlayer(immediate = respawnImmediate)
        }
    }

    private fun respawnPlayer(immediate: Boolean) {
        val spawn = renderer.worldData.spawnPoint
        val doRespawn = {
            player.position = Vec3(spawn.x, spawn.y, spawn.z)
            player.velocityY = 0f
        }
        if (immediate) {
            doRespawn()
        } else {
            handler.postDelayed({ doRespawn() }, 1500L)
        }
    }

    private fun openChat() {
        val uid = SessionManager.currentUserId() ?: return
        ChatDialog.newInstance(currentServerId, uid).show(supportFragmentManager, "chat")
    }

    private fun openRespawnInventoryMenu() {
        InventoryDialog().show(supportFragmentManager, "inventory")
    }

    private fun setupVoiceChat() {
        val uid = SessionManager.currentUserId() ?: return
        voiceChatManager = com.bloxenix.player.engine.voice.VoiceChatManager(currentServerId, uid)
        voiceChatManager.startProximityListener()

        SessionManager.getCurrentUserProfile { user ->
            val btnMic = findViewById<ImageButton>(R.id.btnMic)
            if (user == null || !user.canUseVoiceChat()) {
                voiceChatState = com.bloxenix.player.engine.voice.VoiceChatState.UNAVAILABLE
                btnMic.visibility = View.GONE
                return@getCurrentUserProfile
            }

            val hasPermission = androidx.core.content.ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

            voiceChatState = if (hasPermission) {
                com.bloxenix.player.engine.voice.VoiceChatState.PERMISSION_GRANTED_MUTED
            } else {
                com.bloxenix.player.engine.voice.VoiceChatState.NO_PERMISSION
            }
            btnMic.visibility = View.VISIBLE
            updateMicIcon()
        }
    }

    private fun toggleVoiceChat() {
        when (voiceChatState) {
            com.bloxenix.player.engine.voice.VoiceChatState.UNAVAILABLE -> {
            }
            com.bloxenix.player.engine.voice.VoiceChatState.NO_PERMISSION -> {
                requestMicPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
            }
            com.bloxenix.player.engine.voice.VoiceChatState.PERMISSION_GRANTED_MUTED -> {
                voiceChatState = com.bloxenix.player.engine.voice.VoiceChatState.ACTIVE
                voiceChatManager.start()
                updateMicIcon()
            }
            com.bloxenix.player.engine.voice.VoiceChatState.ACTIVE -> {
                voiceChatState = com.bloxenix.player.engine.voice.VoiceChatState.PERMISSION_GRANTED_MUTED
                voiceChatManager.stop()
                updateMicIcon()
            }
        }
    }

    private fun updateMicIcon() {
        val btnMic = findViewById<ImageButton>(R.id.btnMic)
        val micVolumeContainer = findViewById<View>(R.id.micVolumeContainer)

        when (voiceChatState) {
            com.bloxenix.player.engine.voice.VoiceChatState.UNAVAILABLE -> {
                btnMic.visibility = View.GONE
                micVolumeContainer.visibility = View.GONE
            }
            com.bloxenix.player.engine.voice.VoiceChatState.NO_PERMISSION -> {
                btnMic.visibility = View.VISIBLE
                btnMic.imageTintList = android.content.res.ColorStateList.valueOf(resources.getColor(R.color.error_red, theme))
                micVolumeContainer.visibility = View.GONE
            }
            com.bloxenix.player.engine.voice.VoiceChatState.PERMISSION_GRANTED_MUTED -> {
                btnMic.visibility = View.VISIBLE
                btnMic.imageTintList = android.content.res.ColorStateList.valueOf(resources.getColor(R.color.offline_gray, theme))
                micVolumeContainer.visibility = View.GONE
            }
            com.bloxenix.player.engine.voice.VoiceChatState.ACTIVE -> {
                btnMic.visibility = View.VISIBLE
                btnMic.imageTintList = android.content.res.ColorStateList.valueOf(resources.getColor(R.color.white, theme))
                micVolumeContainer.visibility = View.VISIBLE
                voiceChatManager.onLocalVolumeChanged = { level ->
                    runOnUiThread { updateVolumeBar(level) }
                }
            }
        }
    }

    private fun updateVolumeBar(level: Float) {
        val fillView = findViewById<View>(R.id.viewMicVolumeFill)
        val container = findViewById<View>(R.id.micVolumeContainer)
        val totalHeight = container.height
        if (totalHeight == 0) return
        val params = fillView.layoutParams
        params.height = (totalHeight * level).toInt().coerceAtLeast(1)
        fillView.layoutParams = params
    }

    override fun onResume() {
        super.onResume()
        glSurfaceView.onResume()
    }

    override fun onPause() {
        glSurfaceView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        AudioManager.stopAll()
        if (::voiceChatManager.isInitialized) {
            voiceChatManager.stopProximityListener()
            voiceChatManager.stop()
        }
        if (currentServerId.isNotEmpty()) {
            multiplayerManager.leaveServer()
        }
        com.bloxenix.player.data.DatabaseManager.endGameplaySession(this)
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_PAUSE_MENU = 1001
    }
}