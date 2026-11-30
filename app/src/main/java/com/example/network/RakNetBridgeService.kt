package com.example.network

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.config.VpsConfig
import com.example.data.remote.HeartbeatRequestDto
import com.example.data.remote.LeaveRoomRequestDto
import com.example.data.remote.VpsClientProvider
import com.example.model.ActiveSession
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
import kotlin.random.Random

class RakNetBridgeService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var bridgeJob: Job? = null
    private var heartbeatJob: Job? = null

    private var currentRoomId: String = ""
    private var currentRoomName: String = ""
    private var currentPlayerId: String = ""
    private var currentHostSecret: String = ""
    private var currentMaxPlayers: Int = 8
    private var currentP2pIp: String = ""
    private var currentP2pPort: Int = RakNetProtocol.MCPE_DEFAULT_PORT
    private var isHostingMode: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSessionInternal()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_HOST -> {
                val roomId = intent.getStringExtra(EXTRA_ROOM_ID).orEmpty()
                val roomName = intent.getStringExtra(EXTRA_ROOM_NAME).orEmpty()
                val hostSecret = intent.getStringExtra(EXTRA_HOST_SECRET).orEmpty()
                val maxPlayers = intent.getIntExtra(EXTRA_MAX_PLAYERS, 8)
                if (roomId.isNotEmpty()) {
                    startForegroundCompat(
                        getString(R.string.notif_hosting_title),
                        getString(R.string.notif_active_text, roomName, roomId)
                    )
                    startHostBridge(roomId, roomName, hostSecret, maxPlayers)
                }
            }
            ACTION_START_CLIENT -> {
                val roomId = intent.getStringExtra(EXTRA_ROOM_ID).orEmpty()
                val roomName = intent.getStringExtra(EXTRA_ROOM_NAME).orEmpty()
                val playerId = intent.getStringExtra(EXTRA_PLAYER_ID).orEmpty()
                val p2pIp = intent.getStringExtra(EXTRA_P2P_IP).orEmpty()
                val p2pPort = intent.getIntExtra(EXTRA_P2P_PORT, RakNetProtocol.MCPE_DEFAULT_PORT)
                val maxPlayers = intent.getIntExtra(EXTRA_MAX_PLAYERS, 8)
                if (roomId.isNotEmpty()) {
                    startForegroundCompat(
                        getString(R.string.notif_client_title),
                        getString(R.string.notif_active_text, roomName, roomId)
                    )
                    startClientBridge(roomId, roomName, playerId, p2pIp, p2pPort, maxPlayers)
                }
            }
            ACTION_RECONNECT -> {
                if (currentRoomId.isNotEmpty()) {
                    if (isHostingMode) {
                        startHostBridge(
                            currentRoomId,
                            currentRoomName,
                            currentHostSecret,
                            currentMaxPlayers
                        )
                    } else {
                        startClientBridge(
                            currentRoomId,
                            currentRoomName,
                            currentPlayerId,
                            currentP2pIp,
                            currentP2pPort,
                            currentMaxPlayers
                        )
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun startHostBridge(
        roomId: String,
        roomName: String,
        hostSecret: String,
        maxPlayers: Int
    ) {
        bridgeJob?.cancel()
        heartbeatJob?.cancel()

        currentRoomId = roomId
        currentRoomName = roomName
        currentHostSecret = hostSecret
        currentMaxPlayers = maxPlayers
        isHostingMode = true

        val mcInstalled = MinecraftLauncherHelper.isMinecraftInstalled(this)
        _activeSession.value = ActiveSession(
            roomId = roomId,
            roomName = roomName,
            isHosting = true,
            isConnected = true,
            isMinecraftInstalled = mcInstalled,
            statusMessage = "กำลังเปิดห้อง • รอเปิดโลกใน Minecraft PE 0.14"
        )

        // Heartbeat + local MCPE 0.14 world monitor
        heartbeatJob = serviceScope.launch {
            val api = VpsClientProvider.createApiService()
            while (isActive) {
                val localWorld = RakNetLanScanner.probeLocalHostWorld()
                val detectedPlayers = localWorld?.currentPlayers ?: 1
                _activeSession.value = _activeSession.value?.copy(
                    isLocalWorldDetected = localWorld != null,
                    statusMessage = if (localWorld != null) {
                        "ตรวจพบโลก Minecraft PE 0.14 (${detectedPlayers}/$maxPlayers คน)"
                    } else {
                        "เปิดห้องอยู่ • กรุณาเข้าเล่นโลกใน Minecraft PE 0.14"
                    }
                )
                if (api != null && hostSecret.isNotEmpty()) {
                    val result = runCatching {
                        api.sendHeartbeat(
                            roomId,
                            HeartbeatRequestDto(
                                hostSecret = hostSecret,
                                currentPlayers = detectedPlayers
                            )
                        )
                    }
                    _activeSession.value = _activeSession.value?.copy(
                        isReconnecting = result.isFailure || result.getOrNull()?.isSuccessful == false
                    )
                }
                delay(4000L)
            }
        }

        // UDP Relay Host Tunnel
        bridgeJob = serviceScope.launch {
            val relayHost = VpsConfig.relayHost
            val relayPort = VpsConfig.relayUdpPort
            if (relayHost.isBlank()) return@launch

            var relaySocket: DatagramSocket? = null
            var localGameSocket: DatagramSocket? = null
            val clientProxyMap = mutableMapOf<Int, DatagramSocket>()

            try {
                relaySocket = DatagramSocket()
                relaySocket.soTimeout = 1000
                localGameSocket = DatagramSocket()
                localGameSocket.soTimeout = 50

                val relayAddr = InetAddress.getByName(relayHost)
                val localGameAddr = InetAddress.getByName("127.0.0.1")
                val regPayload = JSONObject()
                    .put("roomId", roomId)
                    .put("hostSecret", hostSecret)
                    .toString()

                var lastRegAt = 0L
                val buf = ByteArray(4096)

                while (isActive) {
                    val now = System.currentTimeMillis()
                    if (now - lastRegAt >= 5000L) {
                        lastRegAt = now
                        val pkt = RakNetProtocol.buildRelayControlPacket(
                            RakNetProtocol.RELAY_TYPE_HOST_REGISTER,
                            regPayload
                        )
                        runCatching {
                            relaySocket.send(DatagramPacket(pkt, pkt.size, relayAddr, relayPort))
                        }
                    }

                    // Receive packets from VPS Relay -> forward to local 127.0.0.1:19132
                    try {
                        val incoming = DatagramPacket(buf, buf.size)
                        relaySocket.receive(incoming)
                        val unwrapped = RakNetProtocol.unwrapRelayData(incoming.data, incoming.length)
                        if (unwrapped != null && unwrapped.fromClient) {
                            val sessionSocket = clientProxyMap.getOrPut(unwrapped.sessionId) {
                                DatagramSocket().apply { soTimeout = 10 }
                            }
                            sessionSocket.send(
                                DatagramPacket(
                                    unwrapped.payload,
                                    unwrapped.payload.size,
                                    localGameAddr,
                                    RakNetProtocol.MCPE_DEFAULT_PORT
                                )
                            )
                        }
                    } catch (_: SocketTimeoutException) {
                    }

                    // Poll responses from local MCPE 0.14 -> forward back to relay client session
                    val localBuf = ByteArray(4096)
                    for ((sid, sessionSocket) in clientProxyMap) {
                        try {
                            val resp = DatagramPacket(localBuf, localBuf.size)
                            sessionSocket.receive(resp)
                            val wrapped = RakNetProtocol.wrapRelayData(
                                sessionId = sid,
                                directionClientToHost = false,
                                roomId = roomId,
                                rakNetPayload = resp.data,
                                payloadLen = resp.length
                            )
                            relaySocket.send(DatagramPacket(wrapped, wrapped.size, relayAddr, relayPort))
                        } catch (_: SocketTimeoutException) {
                        }
                    }
                }
            } catch (_: Exception) {
                _activeSession.value = _activeSession.value?.copy(isReconnecting = true)
            } finally {
                relaySocket?.close()
                localGameSocket?.close()
                clientProxyMap.values.forEach { it.close() }
            }
        }
    }

    private fun startClientBridge(
        roomId: String,
        roomName: String,
        playerId: String,
        p2pIp: String,
        p2pPort: Int,
        maxPlayers: Int
    ) {
        bridgeJob?.cancel()
        heartbeatJob?.cancel()

        currentRoomId = roomId
        currentRoomName = roomName
        currentPlayerId = playerId
        currentP2pIp = p2pIp
        currentP2pPort = p2pPort
        currentMaxPlayers = maxPlayers
        isHostingMode = false

        val mcInstalled = MinecraftLauncherHelper.isMinecraftInstalled(this)
        _activeSession.value = ActiveSession(
            roomId = roomId,
            roomName = roomName,
            isHosting = false,
            isConnected = true,
            isMinecraftInstalled = mcInstalled,
            statusMessage = "กำลังเชื่อมต่อห้อง $roomName"
        )

        bridgeJob = serviceScope.launch {
            val sessionId = Random.nextInt(1, Int.MAX_VALUE)
            val serverGuid = Random.nextLong()
            val relayHost = VpsConfig.relayHost
            val relayPort = VpsConfig.relayUdpPort

            // Check Direct P2P first if candidate is provided; otherwise use VPS UDP Relay
            val p2pReachable = if (p2pIp.isNotBlank()) {
                RakNetLanScanner.measureUdpPing(p2pIp, p2pPort) != null
            } else {
                false
            }
            val directAddr = if (p2pReachable) runCatching { InetAddress.getByName(p2pIp) }.getOrNull() else null
            val relayAddr = if (!p2pReachable && relayHost.isNotBlank()) {
                runCatching { InetAddress.getByName(relayHost) }.getOrNull()
            } else null

            var localResponderSocket: DatagramSocket? = null
            var remoteSocket: DatagramSocket? = null

            try {
                remoteSocket = DatagramSocket()
                remoteSocket.soTimeout = 30

                // Bind local LAN port 19132 (reuseAddress) so MCPE 0.14 sees the room in Play -> Worlds
                localResponderSocket = DatagramSocket(null).apply {
                    reuseAddress = true
                    runCatching { bind(InetSocketAddress(RakNetProtocol.MCPE_DEFAULT_PORT)) }
                        .onFailure { bind(InetSocketAddress(0)) }
                    soTimeout = 30
                }

                val clientRegPayload = JSONObject()
                    .put("roomId", roomId)
                    .put("playerId", playerId)
                    .put("sessionId", sessionId)
                    .toString()

                var lastLocalClientAddr: InetAddress? = null
                var lastLocalClientPort = 0
                var lastRegAt = 0L

                val localBuf = ByteArray(4096)
                val remoteBuf = ByteArray(4096)

                while (isActive) {
                    val now = System.currentTimeMillis()
                    if (relayAddr != null && now - lastRegAt >= 5000L) {
                        lastRegAt = now
                        val regPkt = RakNetProtocol.buildRelayControlPacket(
                            RakNetProtocol.RELAY_TYPE_CLIENT_REGISTER,
                            clientRegPayload
                        )
                        runCatching {
                            remoteSocket.send(DatagramPacket(regPkt, regPkt.size, relayAddr, relayPort))
                        }
                    }

                    // 1) Read from local MCPE 0.14 game client
                    try {
                        val pkt = DatagramPacket(localBuf, localBuf.size)
                        localResponderSocket.receive(pkt)
                        val packetType = pkt.data[0]
                        if (packetType == RakNetProtocol.ID_UNCONNECTED_PING && pkt.length >= 9) {
                            // Immediately advertise the multiplayer room to local MCPE 0.14
                            val pingTime = java.nio.ByteBuffer.wrap(pkt.data, 1, 8).long
                            val motd = "MCPE;$roomName;45;0.14.3;1;$maxPlayers"
                            val pong = RakNetProtocol.buildUnconnectedPong(pingTime, serverGuid, motd)
                            localResponderSocket.send(DatagramPacket(pong, pong.size, pkt.address, pkt.port))
                        } else {
                            lastLocalClientAddr = pkt.address
                            lastLocalClientPort = pkt.port
                            if (directAddr != null) {
                                remoteSocket.send(DatagramPacket(pkt.data, pkt.length, directAddr, p2pPort))
                            } else if (relayAddr != null) {
                                val wrapped = RakNetProtocol.wrapRelayData(
                                    sessionId = sessionId,
                                    directionClientToHost = true,
                                    roomId = roomId,
                                    rakNetPayload = pkt.data,
                                    payloadLen = pkt.length
                                )
                                remoteSocket.send(DatagramPacket(wrapped, wrapped.size, relayAddr, relayPort))
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                    }

                    // 2) Read from remote P2P / Relay -> forward back to local MCPE 0.14
                    try {
                        val remotePkt = DatagramPacket(remoteBuf, remoteBuf.size)
                        remoteSocket.receive(remotePkt)
                        val targetAddr = lastLocalClientAddr ?: continue
                        if (directAddr != null) {
                            localResponderSocket.send(
                                DatagramPacket(remotePkt.data, remotePkt.length, targetAddr, lastLocalClientPort)
                            )
                        } else {
                            val unwrapped = RakNetProtocol.unwrapRelayData(remotePkt.data, remotePkt.length)
                            if (unwrapped != null && !unwrapped.fromClient) {
                                localResponderSocket.send(
                                    DatagramPacket(
                                        unwrapped.payload,
                                        unwrapped.payload.size,
                                        targetAddr,
                                        lastLocalClientPort
                                    )
                                )
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                    }
                }
            } catch (_: Exception) {
                _activeSession.value = _activeSession.value?.copy(isReconnecting = true)
            } finally {
                localResponderSocket?.close()
                remoteSocket?.close()
            }
        }
    }

    private fun stopSessionInternal() {
        bridgeJob?.cancel()
        heartbeatJob?.cancel()
        val roomId = currentRoomId
        val playerId = currentPlayerId
        val wasHosting = isHostingMode
        currentRoomId = ""
        currentHostSecret = ""
        _activeSession.value = null
        VoiceChatService.stop(this)

        if (roomId.isNotEmpty() && !wasHosting && playerId.isNotEmpty()) {
            serviceScope.launch {
                val api = VpsClientProvider.createApiService()
                runCatching { api?.leaveRoom(roomId, LeaveRoomRequestDto(playerId)) }
            }
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun startForegroundCompat(title: String, text: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, RakNetBridgeService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "หยุดเชื่อมต่อ", stopIntent)
            .build()

        startForeground(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        bridgeJob?.cancel()
        heartbeatJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "kpzi_raknet_bridge"
        private const val NOTIFICATION_ID = 1403

        const val ACTION_START_HOST = "com.example.action.START_HOST"
        const val ACTION_START_CLIENT = "com.example.action.START_CLIENT"
        const val ACTION_RECONNECT = "com.example.action.RECONNECT"
        const val ACTION_STOP = "com.example.action.STOP"

        const val EXTRA_ROOM_ID = "extra_room_id"
        const val EXTRA_ROOM_NAME = "extra_room_name"
        const val EXTRA_HOST_SECRET = "extra_host_secret"
        const val EXTRA_PLAYER_ID = "extra_player_id"
        const val EXTRA_P2P_IP = "extra_p2p_ip"
        const val EXTRA_P2P_PORT = "extra_p2p_port"
        const val EXTRA_MAX_PLAYERS = "extra_max_players"

        private val _activeSession = MutableStateFlow<ActiveSession?>(null)
        val activeSession: StateFlow<ActiveSession?> = _activeSession.asStateFlow()

        fun startHosting(
            context: Context,
            roomId: String,
            roomName: String,
            hostSecret: String,
            maxPlayers: Int
        ) {
            val intent = Intent(context, RakNetBridgeService::class.java).apply {
                action = ACTION_START_HOST
                putExtra(EXTRA_ROOM_ID, roomId)
                putExtra(EXTRA_ROOM_NAME, roomName)
                putExtra(EXTRA_HOST_SECRET, hostSecret)
                putExtra(EXTRA_MAX_PLAYERS, maxPlayers)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun startClient(
            context: Context,
            roomId: String,
            roomName: String,
            playerId: String,
            p2pIp: String,
            p2pPort: Int,
            maxPlayers: Int
        ) {
            val intent = Intent(context, RakNetBridgeService::class.java).apply {
                action = ACTION_START_CLIENT
                putExtra(EXTRA_ROOM_ID, roomId)
                putExtra(EXTRA_ROOM_NAME, roomName)
                putExtra(EXTRA_PLAYER_ID, playerId)
                putExtra(EXTRA_P2P_IP, p2pIp)
                putExtra(EXTRA_P2P_PORT, p2pPort)
                putExtra(EXTRA_MAX_PLAYERS, maxPlayers)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun reconnect(context: Context) {
            if (_activeSession.value == null) return
            val intent = Intent(context, RakNetBridgeService::class.java).apply {
                action = ACTION_RECONNECT
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, RakNetBridgeService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
