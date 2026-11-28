package com.bloxenix.player.engine.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.bloxenix.player.data.firebase.FirebaseClient
import kotlin.math.abs
import kotlin.concurrent.thread

class VoiceChatManager(private val serverId: String, private val userId: String) {

    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    @Volatile private var isRecording = false

    var onLocalVolumeChanged: ((Float) -> Unit)? = null

    private val sampleRate = 16000
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val minBufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)

    @SuppressLint("MissingPermission")
    fun start() {
        if (isRecording) return
        val bufferSize = if (minBufferSize > 0) minBufferSize else 2048

        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            channelConfig,
            audioFormat,
            bufferSize
        )

        if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
            audioRecord = null
            return
        }

        isRecording = true
        audioRecord?.startRecording()

        recordingThread = thread(start = true) {
            val buffer = ShortArray(bufferSize)
            while (isRecording) {
                val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                if (read > 0) {
                    val level = computeLevel(buffer, read)
                    onLocalVolumeChanged?.invoke(level)
                    publishLevel(level)
                }
            }
        }
    }

    fun stop() {
        isRecording = false
        recordingThread?.join(200)
        recordingThread = null
        try { audioRecord?.stop() } catch (_: Throwable) {}
        try { audioRecord?.release() } catch (_: Throwable) {}
        audioRecord = null
        publishLevel(0f)
    }

    private fun computeLevel(buffer: ShortArray, readCount: Int): Float {
        var sum = 0L
        for (i in 0 until readCount) {
            sum += abs(buffer[i].toInt())
        }
        val average = sum / readCount.toFloat()
        return (average / Short.MAX_VALUE).coerceIn(0f, 1f)
    }

    private fun publishLevel(level: Float) {
        if (serverId.isEmpty()) return
        FirebaseClient.updateRecord("voice_levels", "${serverId}_$userId", mapOf("level" to level), {}, {})
    }

    var onRemoteVoiceLevelChanged: ((String, Float) -> Unit)? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var isListeningProximity = false

    private val proximityRunnable = object : Runnable {
        override fun run() {
            if (!isListeningProximity || serverId.isEmpty()) return
            fetchProximityLevels()
            handler.postDelayed(this, 500L)
        }
    }

    fun startProximityListener() {
        isListeningProximity = true
        handler.post(proximityRunnable)
    }

    fun stopProximityListener() {
        isListeningProximity = false
        handler.removeCallbacks(proximityRunnable)
    }

    private fun fetchProximityLevels() {
        FirebaseClient.getRecordsList(
            collection = "voice_levels",
            perPage = 50,
            onSuccess = { items ->
                for (item in items) {
                    val id = item.get("id")?.asString ?: continue
                    if (!id.startsWith("${serverId}_")) continue
                    val otherId = id.removePrefix("${serverId}_")
                    if (otherId == userId) continue
                    val rawLevel = item.get("level")?.asFloat ?: 0f
                    onRemoteVoiceLevelChanged?.invoke(otherId, rawLevel)
                }
            },
            onError = {}
        )
    }

    fun listenToPlayerLevel(otherUserId: String, onLevel: (Float) -> Unit) {
        if (serverId.isEmpty()) return
        FirebaseClient.getRecord("voice_levels", "${serverId}_$otherUserId", { json ->
            val level = json.get("level")?.asFloat ?: 0f
            onLevel(level)
        }, { onLevel(0f) })
    }

    fun calculateProximityAttenuation(listenerPos: com.bloxenix.player.data.model.Vec3, speakerPos: com.bloxenix.player.data.model.Vec3, maxDistance: Float = 30f): Float {
        val dx = speakerPos.x - listenerPos.x
        val dy = speakerPos.y - listenerPos.y
        val dz = speakerPos.z - listenerPos.z
        val distance = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
        val attenuation = (1f - (distance / maxDistance)).coerceIn(0f, 1f)
        return attenuation * attenuation
    }
}
