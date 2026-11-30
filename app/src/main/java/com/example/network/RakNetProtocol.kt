package com.example.network

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

data class RakNetPongInfo(
    val serverGuid: Long,
    val serverName: String,
    val protocolVersion: Int,
    val gameVersion: String,
    val currentPlayers: Int,
    val maxPlayers: Int,
    val motdRaw: String
)

object RakNetProtocol {
    const val MCPE_DEFAULT_PORT = 19132
    const val ID_UNCONNECTED_PING: Byte = 0x01
    const val ID_UNCONNECTED_PONG: Byte = 0x1C

    // Relay framing header: 0xFE 0xFD
    const val RELAY_MAGIC_0: Byte = 0xFE.toByte()
    const val RELAY_MAGIC_1: Byte = 0xFD.toByte()
    const val RELAY_TYPE_HOST_REGISTER: Byte = 0x01
    const val RELAY_TYPE_CLIENT_REGISTER: Byte = 0x02
    const val RELAY_TYPE_PING: Byte = 0x03
    const val RELAY_TYPE_PONG: Byte = 0x04
    const val RELAY_TYPE_DATA: Byte = 0x05
    const val RELAY_TYPE_VOICE_REGISTER: Byte = 0x06
    const val RELAY_TYPE_VOICE_AUDIO: Byte = 0x07
    const val RELAY_TYPE_VOICE_STATE: Byte = 0x08
    const val RELAY_TYPE_VOICE_ACK: Byte = 0x16
    const val VOICE_LAN_PORT = 19133

    val RAKNET_OFFLINE_MESSAGE_ID = byteArrayOf(
        0x00, 0xFF.toByte(), 0xFF.toByte(), 0x00,
        0xFE.toByte(), 0xFE.toByte(), 0xFE.toByte(), 0xFE.toByte(),
        0xFD.toByte(), 0xFD.toByte(), 0xFD.toByte(), 0xFD.toByte(),
        0x12, 0x34, 0x56, 0x78
    )

    fun buildUnconnectedPing(timestampMillis: Long, clientGuid: Long): ByteArray {
        val buf = ByteBuffer.allocate(1 + 8 + 16 + 8).order(ByteOrder.BIG_ENDIAN)
        buf.put(ID_UNCONNECTED_PING)
        buf.putLong(timestampMillis)
        buf.put(RAKNET_OFFLINE_MESSAGE_ID)
        buf.putLong(clientGuid)
        return buf.array()
    }

    fun buildUnconnectedPong(
        pingTimestamp: Long,
        serverGuid: Long,
        motdString: String
    ): ByteArray {
        val motdBytes = motdString.toByteArray(StandardCharsets.UTF_8)
        val buf = ByteBuffer.allocate(1 + 8 + 8 + 16 + 2 + motdBytes.size)
            .order(ByteOrder.BIG_ENDIAN)
        buf.put(ID_UNCONNECTED_PONG)
        buf.putLong(pingTimestamp)
        buf.putLong(serverGuid)
        buf.put(RAKNET_OFFLINE_MESSAGE_ID)
        buf.putShort(motdBytes.size.toShort())
        buf.put(motdBytes)
        return buf.array()
    }

    fun parseUnconnectedPong(data: ByteArray, length: Int): RakNetPongInfo? {
        if (length < 35 || data[0] != ID_UNCONNECTED_PONG) return null
        val buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.BIG_ENDIAN)
        buf.get() // 0x1C
        buf.getLong() // ping timestamp
        val serverGuid = buf.getLong()
        buf.position(buf.position() + 16) // magic
        val strLen = buf.getShort().toInt() and 0xFFFF
        if (buf.remaining() < strLen) return null
        val strBytes = ByteArray(strLen)
        buf.get(strBytes)
        val motd = String(strBytes, StandardCharsets.UTF_8)
        val parts = motd.split(";")
        if (parts.size < 6 || !parts[0].equals("MCPE", ignoreCase = true)) {
            return RakNetPongInfo(
                serverGuid = serverGuid,
                serverName = motd.ifBlank { "MCPE World" },
                protocolVersion = 45,
                gameVersion = "0.14.3",
                currentPlayers = 1,
                maxPlayers = 8,
                motdRaw = motd
            )
        }
        return RakNetPongInfo(
            serverGuid = serverGuid,
            serverName = parts.getOrElse(1) { "MCPE World" }.ifBlank { "MCPE World" },
            protocolVersion = parts.getOrNull(2)?.toIntOrNull() ?: 45,
            gameVersion = parts.getOrNull(3)?.ifBlank { "0.14.3" } ?: "0.14.3",
            currentPlayers = parts.getOrNull(4)?.toIntOrNull() ?: 1,
            maxPlayers = parts.getOrNull(5)?.toIntOrNull() ?: 8,
            motdRaw = motd
        )
    }

    fun buildRelayControlPacket(type: Byte, jsonPayload: String): ByteArray {
        val payloadBytes = jsonPayload.toByteArray(StandardCharsets.UTF_8)
        return ByteArray(3 + payloadBytes.size).apply {
            this[0] = RELAY_MAGIC_0
            this[1] = RELAY_MAGIC_1
            this[2] = type
            System.arraycopy(payloadBytes, 0, this, 3, payloadBytes.size)
        }
    }

    fun buildRelayPing(timestampNanos: Long): ByteArray {
        val buf = ByteBuffer.allocate(3 + 8).order(ByteOrder.BIG_ENDIAN)
        buf.put(RELAY_MAGIC_0)
        buf.put(RELAY_MAGIC_1)
        buf.put(RELAY_TYPE_PING)
        buf.putLong(timestampNanos)
        return buf.array()
    }

    fun wrapRelayData(
        sessionId: Int,
        directionClientToHost: Boolean,
        roomId: String,
        rakNetPayload: ByteArray,
        payloadLen: Int
    ): ByteArray {
        val roomBytes = roomId.toByteArray(StandardCharsets.UTF_8)
        val buf = ByteBuffer.allocate(9 + roomBytes.size + payloadLen).order(ByteOrder.BIG_ENDIAN)
        buf.put(RELAY_MAGIC_0)
        buf.put(RELAY_MAGIC_1)
        buf.put(RELAY_TYPE_DATA)
        buf.putInt(sessionId)
        buf.put(if (directionClientToHost) 1.toByte() else 2.toByte())
        buf.put(roomBytes.size.toByte())
        buf.put(roomBytes)
        buf.put(rakNetPayload, 0, payloadLen)
        return buf.array()
    }

    fun unwrapRelayData(packet: ByteArray, length: Int): UnwrappedRelayData? {
        if (length < 10) return null
        if (packet[0] != RELAY_MAGIC_0 || packet[1] != RELAY_MAGIC_1 || packet[2] != RELAY_TYPE_DATA) {
            return null
        }
        val buf = ByteBuffer.wrap(packet, 0, length).order(ByteOrder.BIG_ENDIAN)
        buf.position(3)
        val sessionId = buf.getInt()
        val direction = buf.get().toInt()
        val roomLen = buf.get().toInt() and 0xFF
        if (buf.remaining() < roomLen) return null
        val roomBytes = ByteArray(roomLen)
        buf.get(roomBytes)
        val payload = ByteArray(buf.remaining())
        buf.get(payload)
        return UnwrappedRelayData(
            sessionId = sessionId,
            fromClient = direction == 1,
            roomId = String(roomBytes, StandardCharsets.UTF_8),
            payload = payload
        )
    }

    fun wrapVoiceAudioPacket(
        roomId: String,
        senderId: String,
        sequence: Int,
        encodedAudio: ByteArray
    ): ByteArray {
        val roomBytes = roomId.toByteArray(StandardCharsets.UTF_8).take(255).toByteArray()
        val senderBytes = senderId.toByteArray(StandardCharsets.UTF_8).take(255).toByteArray()
        val buf = ByteBuffer.allocate(3 + 1 + roomBytes.size + 1 + senderBytes.size + 4 + encodedAudio.size)
            .order(ByteOrder.BIG_ENDIAN)
        buf.put(RELAY_MAGIC_0)
        buf.put(RELAY_MAGIC_1)
        buf.put(RELAY_TYPE_VOICE_AUDIO)
        buf.put(roomBytes.size.toByte())
        buf.put(roomBytes)
        buf.put(senderBytes.size.toByte())
        buf.put(senderBytes)
        buf.putInt(sequence)
        buf.put(encodedAudio)
        return buf.array()
    }

    fun unwrapVoiceAudioPacket(packet: ByteArray, length: Int): UnwrappedVoiceAudio? {
        if (length < 11) return null
        if (packet[0] != RELAY_MAGIC_0 || packet[1] != RELAY_MAGIC_1 || packet[2] != RELAY_TYPE_VOICE_AUDIO) {
            return null
        }
        val buf = ByteBuffer.wrap(packet, 0, length).order(ByteOrder.BIG_ENDIAN)
        buf.position(3)
        val roomLen = buf.get().toInt() and 0xFF
        if (buf.remaining() < roomLen + 1) return null
        val roomBytes = ByteArray(roomLen)
        buf.get(roomBytes)
        val senderLen = buf.get().toInt() and 0xFF
        if (buf.remaining() < senderLen + 4) return null
        val senderBytes = ByteArray(senderLen)
        buf.get(senderBytes)
        val sequence = buf.getInt()
        val audio = ByteArray(buf.remaining())
        buf.get(audio)
        return UnwrappedVoiceAudio(
            roomId = String(roomBytes, StandardCharsets.UTF_8),
            senderId = String(senderBytes, StandardCharsets.UTF_8),
            sequence = sequence,
            encodedAudio = audio
        )
    }
}

data class UnwrappedRelayData(
    val sessionId: Int,
    val fromClient: Boolean,
    val roomId: String,
    val payload: ByteArray
)

data class UnwrappedVoiceAudio(
    val roomId: String,
    val senderId: String,
    val sequence: Int,
    val encodedAudio: ByteArray
)
