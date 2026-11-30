package com.example.network

import com.example.model.GameMode
import com.example.model.MultiplayerRoom
import com.example.model.RoomSource
import com.example.model.RoomVisibility
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

object RakNetLanScanner {
    private val clientGuid = Random.nextLong()

    suspend fun probeLocalHostWorld(): RakNetPongInfo? = withContext(Dispatchers.IO) {
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            socket.soTimeout = 450
            val pingBytes = RakNetProtocol.buildUnconnectedPing(System.currentTimeMillis(), clientGuid)
            val loopAddr = InetAddress.getByName("127.0.0.1")
            socket.send(DatagramPacket(pingBytes, pingBytes.size, loopAddr, RakNetProtocol.MCPE_DEFAULT_PORT))

            val buffer = ByteArray(1536)
            val resp = DatagramPacket(buffer, buffer.size)
            socket.receive(resp)
            RakNetProtocol.parseUnconnectedPong(resp.data, resp.length)
        } catch (_: Exception) {
            null
        } finally {
            socket?.close()
        }
    }

    suspend fun measureUdpPing(host: String, port: Int): Int? = withContext(Dispatchers.IO) {
        if (host.isBlank()) return@withContext null
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            socket.soTimeout = 900
            val address = InetAddress.getByName(host)
            val startNanos = System.nanoTime()
            val pingBytes = RakNetProtocol.buildUnconnectedPing(System.currentTimeMillis(), clientGuid)
            socket.send(DatagramPacket(pingBytes, pingBytes.size, address, port))

            val buf = ByteArray(1536)
            val resp = DatagramPacket(buf, buf.size)
            socket.receive(resp)
            val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).toInt().coerceAtLeast(1)
            if (resp.length > 0 && resp.data[0] == RakNetProtocol.ID_UNCONNECTED_PONG) {
                elapsedMs
            } else {
                // Fallback to relay ping packet if endpoint speaks relay protocol
                val startRelay = System.nanoTime()
                val relayPing = RakNetProtocol.buildRelayPing(startRelay)
                socket.send(DatagramPacket(relayPing, relayPing.size, address, port))
                socket.receive(resp)
                ((System.nanoTime() - startRelay) / 1_000_000L).toInt().coerceAtLeast(1)
            }
        } catch (_: Exception) {
            null
        } finally {
            socket?.close()
        }
    }

    suspend fun scanLocalLanRooms(timeoutMs: Long = 700L): List<MultiplayerRoom> = withContext(Dispatchers.IO) {
        val discovered = linkedMapOf<String, MultiplayerRoom>()
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            socket.broadcast = true
            socket.soTimeout = 250

            val sentAtNanos = System.nanoTime()
            val pingBytes = RakNetProtocol.buildUnconnectedPing(System.currentTimeMillis(), clientGuid)

            val targets = collectBroadcastAddresses()
            for (target in targets) {
                runCatching {
                    socket.send(
                        DatagramPacket(
                            pingBytes,
                            pingBytes.size,
                            target,
                            RakNetProtocol.MCPE_DEFAULT_PORT
                        )
                    )
                }
            }

            val deadline = System.currentTimeMillis() + timeoutMs
            val buffer = ByteArray(2048)
            val keepReading = AtomicBoolean(true)
            while (keepReading.get() && System.currentTimeMillis() < deadline) {
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    val rttMs = ((System.nanoTime() - sentAtNanos) / 1_000_000L).toInt().coerceAtLeast(1)
                    val pong = RakNetProtocol.parseUnconnectedPong(packet.data, packet.length) ?: continue
                    val senderIp = packet.address?.hostAddress ?: continue
                    val roomKey = "LAN-${senderIp.replace('.', '-')}"
                    discovered[roomKey] = MultiplayerRoom(
                        roomId = roomKey,
                        name = pong.serverName,
                        ownerName = "LAN",
                        ownerId = senderIp,
                        currentPlayers = pong.currentPlayers,
                        maxPlayers = pong.maxPlayers,
                        pingMs = rttMs,
                        version = if (pong.gameVersion.startsWith("0.14")) "v${pong.gameVersion}" else "v0.14.3",
                        gameMode = GameMode.SURVIVAL,
                        visibility = RoomVisibility.PUBLIC,
                        isOpen = true,
                        lastHeartbeat = System.currentTimeMillis(),
                        source = RoomSource.LOCAL_LAN,
                        lanHostAddress = senderIp,
                        lanHostPort = packet.port
                    )
                } catch (_: SocketTimeoutException) {
                    if (System.currentTimeMillis() >= deadline) {
                        keepReading.set(false)
                    }
                }
            }
        } catch (_: Exception) {
            // Network interface unavailable
        } finally {
            socket?.close()
        }
        discovered.values.toList()
    }

    private fun collectBroadcastAddresses(): List<InetAddress> {
        val result = linkedSetOf<InetAddress>()
        runCatching { result.add(InetAddress.getByName("255.255.255.255")) }
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (iface.isLoopback || !iface.isUp) continue
                for (ifaceAddr in iface.interfaceAddresses) {
                    val bcast = ifaceAddr.broadcast
                    if (bcast is Inet4Address) {
                        result.add(bcast)
                    }
                }
            }
        }
        return result.toList()
    }
}
