package com.example.network

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.config.VpsConfig
import com.example.model.VoiceChatState
import com.example.model.VoiceParticipant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class VoiceChatService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var audioTxJob: Job? = null
    private var audioRxJob: Job? = null
    private var audioMixJob: Job? = null
    private var voiceSocket: DatagramSocket? = null

    private var roomId: String = ""
    private var roomName: String = ""
    private var playerId: String = ""
    private var playerName: String = ""

    private val micMuted = AtomicBoolean(false)
    private val speakerOn = AtomicBoolean(true)
    private val selfSpeaking = AtomicBoolean(false)
    private val sequenceGen = AtomicInteger(0)

    private val remotePeers = ConcurrentHashMap<String, PeerStatus>()
    private val incomingAudioBuffers = ConcurrentHashMap<String, ArrayDeque<ShortArray>>()
    private val remoteSpeakingUntil = ConcurrentHashMap<String, Long>()

    private data class PeerStatus(
        val playerId: String,
        val playerName: String,
        val isMuted: Boolean,
        val isSpeaking: Boolean
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_VOICE -> {
                stopVoiceInternal()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_MIC -> {
                val nextMuted = !micMuted.get()
                micMuted.set(nextMuted)
                if (nextMuted) selfSpeaking.set(false)
                updateNotificationAndState()
                sendVoiceStateControl(leave = false)
            }
            ACTION_TOGGLE_SPEAKER -> {
                val nextSpeaker = !speakerOn.get()
                speakerOn.set(nextSpeaker)
                applySpeakerRouting(nextSpeaker)
                updateNotificationAndState()
            }
            ACTION_START_VOICE -> {
                val granted = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    _voiceState.value = VoiceChatState(
                        isActive = false,
                        errorMessage = "กรุณาอนุญาตการใช้ไมโครโฟนเพื่อเปิดไมค์แชท"
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }
                val rId = intent.getStringExtra(EXTRA_ROOM_ID).orEmpty()
                val rName = intent.getStringExtra(EXTRA_ROOM_NAME).orEmpty()
                val pId = intent.getStringExtra(EXTRA_PLAYER_ID).orEmpty()
                val pName = intent.getStringExtra(EXTRA_PLAYER_NAME).orEmpty().ifBlank { "Player" }
                if (rId.isNotEmpty() && pId.isNotEmpty()) {
                    roomId = rId
                    roomName = rName.ifBlank { rId }
                    playerId = pId
                    playerName = pName
                    micMuted.set(false)
                    speakerOn.set(true)
                    startVoiceForegroundNotification()
                    startVoicePipeline()
                }
            }
        }
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startVoicePipeline() {
        audioTxJob?.cancel()
        audioRxJob?.cancel()
        audioMixJob?.cancel()
        voiceSocket?.close()
        remotePeers.clear()
        incomingAudioBuffers.clear()
        remoteSpeakingUntil.clear()

        applyAudioCommunicationMode(enabled = true)
        applySpeakerRouting(speakerOn.get())
        updateNotificationAndState(isActive = true)

        val relayHost = VpsConfig.relayHost
        val relayPort = VpsConfig.relayUdpPort
        val useRelay = relayHost.isNotBlank()

        val socket = runCatching {
            if (useRelay) {
                DatagramSocket().apply { soTimeout = 100 }
            } else {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    runCatching { bind(InetSocketAddress(RakNetProtocol.VOICE_LAN_PORT)) }
                        .onFailure { bind(InetSocketAddress(0)) }
                    soTimeout = 100
                }
            }
        }.getOrNull()

        if (socket == null) {
            _voiceState.value = VoiceChatState(
                isActive = false,
                errorMessage = "ไม่สามารถเปิดช่องเสียงได้"
            )
            stopSelf()
            return
        }
        voiceSocket = socket

        val targetAddr = if (useRelay) {
            runCatching { InetAddress.getByName(relayHost) }.getOrNull()
        } else {
            runCatching { InetAddress.getByName("255.255.255.255") }.getOrNull()
        }
        val targetPort = if (useRelay) relayPort else RakNetProtocol.VOICE_LAN_PORT

        // 1) Microphone capture + VAD + IMA-ADPCM UDP TX
        audioTxJob = serviceScope.launch {
            val minRecBuf = AudioRecord.getMinBufferSize(
                VoiceCodec.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(VoiceCodec.FRAME_SAMPLES * 4)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    VoiceCodec.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minRecBuf
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder?.release()
                _voiceState.value = _voiceState.value.copy(
                    isActive = false,
                    errorMessage = "ไม่สามารถเปิดใช้งานไมโครโฟนบนอุปกรณ์นี้ได้"
                )
                stopVoiceInternal()
                stopSelf()
                return@launch
            }

            val aec = if (AcousticEchoCanceler.isAvailable()) {
                runCatching {
                    AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true }
                }.getOrNull()
            } else null
            val ns = if (NoiseSuppressor.isAvailable()) {
                runCatching {
                    NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true }
                }.getOrNull()
            } else null

            val frameBuf = ShortArray(VoiceCodec.FRAME_SAMPLES)
            var lastRegAt = 0L
            var lastSpeakingState = false
            var lastSilenceHangoverAt = 0L

            try {
                recorder.startRecording()
                while (isActive) {
                    val now = System.currentTimeMillis()
                    if (targetAddr != null && now - lastRegAt >= 4000L) {
                        lastRegAt = now
                        val payload = JSONObject()
                            .put("roomId", roomId)
                            .put("playerId", playerId)
                            .put("playerName", playerName)
                            .put("muted", micMuted.get())
                            .toString()
                        val regPkt = RakNetProtocol.buildRelayControlPacket(
                            RakNetProtocol.RELAY_TYPE_VOICE_REGISTER,
                            payload
                        )
                        runCatching {
                            socket.send(DatagramPacket(regPkt, regPkt.size, targetAddr, targetPort))
                        }
                    }

                    val read = recorder.read(frameBuf, 0, frameBuf.size)
                    if (read <= 0) {
                        delay(10L)
                        continue
                    }

                    val muted = micMuted.get()
                    val rms = if (muted) 0f else VoiceCodec.computeNormalizedRms(frameBuf, read)
                    val detectedVoice = !muted && rms >= VoiceCodec.VAD_SPEAKING_THRESHOLD
                    if (detectedVoice) {
                        lastSilenceHangoverAt = now
                    }
                    val speakingNow = !muted && (detectedVoice || now - lastSilenceHangoverAt < 250L)

                    if (speakingNow != lastSpeakingState) {
                        lastSpeakingState = speakingNow
                        selfSpeaking.set(speakingNow)
                        sendVoiceStateControl(leave = false)
                    } else {
                        selfSpeaking.set(speakingNow)
                    }

                    _voiceState.value = _voiceState.value.copy(
                        isActive = true,
                        roomId = roomId,
                        isMicMuted = muted,
                        isSpeakerOn = speakerOn.get(),
                        isSelfSpeaking = speakingNow,
                        micLevel = rms,
                        participants = buildParticipantsList()
                    )

                    if (speakingNow && targetAddr != null) {
                        val encoded = VoiceCodec.encodeImaAdpcm(frameBuf, read)
                        val packet = RakNetProtocol.wrapVoiceAudioPacket(
                            roomId = roomId,
                            senderId = playerId,
                            sequence = sequenceGen.incrementAndGet(),
                            encodedAudio = encoded
                        )
                        runCatching {
                            socket.send(DatagramPacket(packet, packet.size, targetAddr, targetPort))
                        }
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { aec?.release() }
                runCatching { ns?.release() }
                runCatching { recorder.release() }
            }
        }

        // 2) UDP RX listener for peer voice audio + peer states
        audioRxJob = serviceScope.launch {
            val rxBuf = ByteArray(2048)
            while (isActive) {
                try {
                    val pkt = DatagramPacket(rxBuf, rxBuf.size)
                    socket.receive(pkt)
                    if (pkt.length < 3 ||
                        pkt.data[0] != RakNetProtocol.RELAY_MAGIC_0 ||
                        pkt.data[1] != RakNetProtocol.RELAY_MAGIC_1
                    ) {
                        continue
                    }

                    when (pkt.data[2]) {
                        RakNetProtocol.RELAY_TYPE_VOICE_ACK -> {
                            val jsonStr = String(pkt.data, 3, pkt.length - 3, StandardCharsets.UTF_8)
                            val obj = runCatching { JSONObject(jsonStr) }.getOrNull() ?: continue
                            val arr = obj.optJSONArray("peers") ?: continue
                            val activeIds = HashSet<String>()
                            for (i in 0 until arr.length()) {
                                val pObj = arr.optJSONObject(i) ?: continue
                                val pId = pObj.optString("playerId")
                                if (pId.isBlank() || pId == playerId) continue
                                activeIds.add(pId)
                                remotePeers[pId] = PeerStatus(
                                    playerId = pId,
                                    playerName = pObj.optString("playerName").ifBlank { "Player" },
                                    isMuted = pObj.optBoolean("muted", false),
                                    isSpeaking = pObj.optBoolean("speaking", false)
                                )
                            }
                            remotePeers.keys.retainAll(activeIds)
                            updateNotificationAndState()
                        }
                        RakNetProtocol.RELAY_TYPE_VOICE_REGISTER,
                        RakNetProtocol.RELAY_TYPE_VOICE_STATE -> {
                            // Direct LAN peer control message
                            val jsonStr = String(pkt.data, 3, pkt.length - 3, StandardCharsets.UTF_8)
                            val obj = runCatching { JSONObject(jsonStr) }.getOrNull() ?: continue
                            if (!obj.optString("roomId").equals(roomId, ignoreCase = true)) continue
                            val pId = obj.optString("playerId")
                            if (pId.isBlank() || pId == playerId) continue
                            if (obj.optBoolean("leave", false)) {
                                remotePeers.remove(pId)
                            } else {
                                remotePeers[pId] = PeerStatus(
                                    playerId = pId,
                                    playerName = obj.optString("playerName").ifBlank { "Player" },
                                    isMuted = obj.optBoolean("muted", false),
                                    isSpeaking = obj.optBoolean("speaking", false)
                                )
                            }
                            updateNotificationAndState()
                        }
                        RakNetProtocol.RELAY_TYPE_VOICE_AUDIO -> {
                            val audio = RakNetProtocol.unwrapVoiceAudioPacket(pkt.data, pkt.length) ?: continue
                            if (!audio.roomId.equals(roomId, ignoreCase = true)) continue
                            if (audio.senderId == playerId || audio.senderId.isBlank()) continue
                            val decoded = VoiceCodec.decodeImaAdpcm(audio.encodedAudio)
                            if (decoded.isEmpty()) continue
                            remoteSpeakingUntil[audio.senderId] = System.currentTimeMillis() + 350L
                            val queue = incomingAudioBuffers.getOrPut(audio.senderId) { ArrayDeque() }
                            synchronized(queue) {
                                if (queue.size >= 8) queue.removeFirst()
                                queue.addLast(decoded)
                            }
                            if (!remotePeers.containsKey(audio.senderId)) {
                                remotePeers[audio.senderId] = PeerStatus(
                                    playerId = audio.senderId,
                                    playerName = audio.senderId.take(12),
                                    isMuted = false,
                                    isSpeaking = true
                                )
                            }
                        }
                    }
                } catch (_: SocketTimeoutException) {
                } catch (_: Exception) {
                    if (!isActive) break
                }
            }
        }

        // 3) AudioTrack playback mixer (20ms loop)
        audioMixJob = serviceScope.launch {
            val minPlayBuf = AudioTrack.getMinBufferSize(
                VoiceCodec.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(VoiceCodec.FRAME_SAMPLES * 4)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(VoiceCodec.SAMPLE_RATE_HZ)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minPlayBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.play()
                val framesToMix = ArrayList<ShortArray>(4)
                while (isActive) {
                    framesToMix.clear()
                    for ((_, queue) in incomingAudioBuffers) {
                        synchronized(queue) {
                            if (queue.isNotEmpty()) {
                                framesToMix.add(queue.removeFirst())
                            }
                        }
                    }
                    if (framesToMix.isNotEmpty()) {
                        val mixed = if (framesToMix.size == 1) {
                            framesToMix[0]
                        } else {
                            VoiceCodec.mixFrames(framesToMix, VoiceCodec.FRAME_SAMPLES)
                        }
                        track.write(mixed, 0, mixed.size)
                    } else {
                        delay(15L)
                    }
                }
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    private fun sendVoiceStateControl(leave: Boolean) {
        val socket = voiceSocket ?: return
        val relayHost = VpsConfig.relayHost
        val targetAddr = if (relayHost.isNotBlank()) {
            runCatching { InetAddress.getByName(relayHost) }.getOrNull()
        } else {
            runCatching { InetAddress.getByName("255.255.255.255") }.getOrNull()
        } ?: return
        val targetPort = if (relayHost.isNotBlank()) VpsConfig.relayUdpPort else RakNetProtocol.VOICE_LAN_PORT

        serviceScope.launch {
            val payload = JSONObject()
                .put("roomId", roomId)
                .put("playerId", playerId)
                .put("playerName", playerName)
                .put("muted", micMuted.get())
                .put("speaking", selfSpeaking.get())
                .put("leave", leave)
                .toString()
            val pkt = RakNetProtocol.buildRelayControlPacket(
                RakNetProtocol.RELAY_TYPE_VOICE_STATE,
                payload
            )
            runCatching {
                socket.send(DatagramPacket(pkt, pkt.size, targetAddr, targetPort))
            }
        }
    }

    private fun buildParticipantsList(): List<VoiceParticipant> {
        val now = System.currentTimeMillis()
        val selfEntry = VoiceParticipant(
            playerId = playerId,
            playerName = playerName,
            isMuted = micMuted.get(),
            isSpeaking = selfSpeaking.get() && !micMuted.get(),
            isSelf = true
        )
        val others = remotePeers.values
            .sortedBy { it.playerName.lowercase() }
            .map { peer ->
                val activeAudio = (remoteSpeakingUntil[peer.playerId] ?: 0L) > now
                VoiceParticipant(
                    playerId = peer.playerId,
                    playerName = peer.playerName,
                    isMuted = peer.isMuted,
                    isSpeaking = !peer.isMuted && (peer.isSpeaking || activeAudio),
                    isSelf = false
                )
            }
        return listOf(selfEntry) + others
    }

    private fun updateNotificationAndState(isActive: Boolean = true) {
        _voiceState.value = _voiceState.value.copy(
            isActive = isActive,
            roomId = roomId,
            isMicMuted = micMuted.get(),
            isSpeakerOn = speakerOn.get(),
            isSelfSpeaking = selfSpeaking.get() && !micMuted.get(),
            participants = if (isActive) buildParticipantsList() else emptyList(),
            errorMessage = null
        )
        if (isActive) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(VOICE_NOTIFICATION_ID, buildVoiceNotification())
        }
    }

    private fun applyAudioCommunicationMode(enabled: Boolean) {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            audioManager.mode = if (enabled) AudioManager.MODE_IN_COMMUNICATION else AudioManager.MODE_NORMAL
            if (!enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else if (!enabled) {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = false
            }
        }
    }

    private fun applySpeakerRouting(speaker: Boolean) {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (speaker) {
                    val speakerDev = audioManager.availableCommunicationDevices
                        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    if (speakerDev != null) {
                        audioManager.setCommunicationDevice(speakerDev)
                    }
                } else {
                    audioManager.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = speaker
            }
        }
    }

    private fun startVoiceForegroundNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                VOICE_CHANNEL_ID,
                getString(R.string.notif_voice_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_voice_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }

        val notification = buildVoiceNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                VOICE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(VOICE_NOTIFICATION_ID, notification)
        }
    }

    private fun buildVoiceNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleMicIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, VoiceChatService::class.java).apply { action = ACTION_TOGGLE_MIC },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopVoiceIntent = PendingIntent.getService(
            this,
            12,
            Intent(this, VoiceChatService::class.java).apply { action = ACTION_STOP_VOICE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val muted = micMuted.get()
        return NotificationCompat.Builder(this, VOICE_CHANNEL_ID)
            .setContentTitle(getString(R.string.notif_voice_title, roomName.ifBlank { roomId }))
            .setContentText(
                if (muted) getString(R.string.notif_voice_mic_off)
                else getString(R.string.notif_voice_mic_on)
            )
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, if (muted) "เปิดไมค์" else "ปิดไมค์", toggleMicIntent)
            .addAction(0, "ออกจากแชทเสียง", stopVoiceIntent)
            .build()
    }

    private fun stopVoiceInternal() {
        sendVoiceStateControl(leave = true)
        audioTxJob?.cancel()
        audioRxJob?.cancel()
        audioMixJob?.cancel()
        voiceSocket?.close()
        voiceSocket = null
        remotePeers.clear()
        incomingAudioBuffers.clear()
        remoteSpeakingUntil.clear()
        applyAudioCommunicationMode(enabled = false)
        _voiceState.value = VoiceChatState(isActive = false)
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        audioTxJob?.cancel()
        audioRxJob?.cancel()
        audioMixJob?.cancel()
        voiceSocket?.close()
        applyAudioCommunicationMode(enabled = false)
        _voiceState.value = VoiceChatState(isActive = false)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val VOICE_CHANNEL_ID = "kpzi_voice_chat"
        private const val VOICE_NOTIFICATION_ID = 1404

        const val ACTION_START_VOICE = "com.example.action.START_VOICE"
        const val ACTION_TOGGLE_MIC = "com.example.action.TOGGLE_MIC"
        const val ACTION_TOGGLE_SPEAKER = "com.example.action.TOGGLE_SPEAKER"
        const val ACTION_STOP_VOICE = "com.example.action.STOP_VOICE"

        const val EXTRA_ROOM_ID = "extra_voice_room_id"
        const val EXTRA_ROOM_NAME = "extra_voice_room_name"
        const val EXTRA_PLAYER_ID = "extra_voice_player_id"
        const val EXTRA_PLAYER_NAME = "extra_voice_player_name"

        private val _voiceState = MutableStateFlow(VoiceChatState())
        val voiceState: StateFlow<VoiceChatState> = _voiceState.asStateFlow()

        fun start(
            context: Context,
            roomId: String,
            roomName: String,
            playerId: String,
            playerName: String
        ) {
            val intent = Intent(context, VoiceChatService::class.java).apply {
                action = ACTION_START_VOICE
                putExtra(EXTRA_ROOM_ID, roomId)
                putExtra(EXTRA_ROOM_NAME, roomName)
                putExtra(EXTRA_PLAYER_ID, playerId)
                putExtra(EXTRA_PLAYER_NAME, playerName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun toggleMic(context: Context) {
            if (!_voiceState.value.isActive) return
            val intent = Intent(context, VoiceChatService::class.java).apply {
                action = ACTION_TOGGLE_MIC
            }
            context.startService(intent)
        }

        fun toggleSpeaker(context: Context) {
            if (!_voiceState.value.isActive) return
            val intent = Intent(context, VoiceChatService::class.java).apply {
                action = ACTION_TOGGLE_SPEAKER
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, VoiceChatService::class.java).apply {
                action = ACTION_STOP_VOICE
            }
            runCatching { context.startService(intent) }
        }
    }
}
