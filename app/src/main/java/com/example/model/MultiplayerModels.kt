package com.example.model

enum class GameMode(val apiValue: String, val labelTh: String) {
    SURVIVAL("SURVIVAL", "เอาชีวิตรอด"),
    CREATIVE("CREATIVE", "สร้างสรรค์"),
    PVP("PVP", "PvP");

    companion object {
        fun fromApi(value: String?): GameMode =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: SURVIVAL
    }
}

enum class RoomVisibility(val apiValue: String, val labelTh: String) {
    PUBLIC("PUBLIC", "สาธารณะ"),
    PRIVATE("PRIVATE", "ส่วนตัว");

    companion object {
        fun fromApi(value: String?): RoomVisibility =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: PUBLIC
    }
}

enum class RoomSource {
    VPS_ONLINE,
    LOCAL_LAN
}

enum class RoomFilterTab(val labelTh: String) {
    ALL("ทั้งหมด"),
    SURVIVAL("เอาชีวิตรอด"),
    CREATIVE("สร้างสรรค์")
}

enum class SortOption(val labelTh: String) {
    PING_ASC("ปิงต่ำสุด"),
    PLAYERS_DESC("ผู้เล่นมากสุด"),
    NEWEST("เปิดล่าสุด")
}

enum class BackendConnectionState {
    CONNECTED,
    CONNECTING,
    NOT_CONFIGURED,
    OFFLINE
}

enum class PingQuality(val labelTh: String) {
    GOOD("ดี"),
    MODERATE("ปานกลาง"),
    POOR("ช้า"),
    UNKNOWN("ไม่ทราบ");

    companion object {
        fun fromLatency(pingMs: Int?): PingQuality = when {
            pingMs == null || pingMs < 0 -> UNKNOWN
            pingMs <= 70 -> GOOD
            pingMs <= 150 -> MODERATE
            else -> POOR
        }
    }
}

data class RoomPlayer(
    val playerId: String,
    val playerName: String,
    val joinedAt: Long,
    val isHost: Boolean
)

data class MultiplayerRoom(
    val roomId: String,
    val name: String,
    val ownerName: String,
    val ownerId: String,
    val currentPlayers: Int,
    val maxPlayers: Int,
    val pingMs: Int?,
    val version: String,
    val gameMode: GameMode,
    val visibility: RoomVisibility,
    val isOpen: Boolean,
    val hasPassword: Boolean = false,
    val lastHeartbeat: Long,
    val players: List<RoomPlayer> = emptyList(),
    val source: RoomSource = RoomSource.VPS_ONLINE,
    val lanHostAddress: String? = null,
    val lanHostPort: Int = 19132
) {
    val isFull: Boolean get() = currentPlayers >= maxPlayers
}

data class MyHostedRoom(
    val roomId: String,
    val hostSecret: String,
    val name: String,
    val visibility: RoomVisibility,
    val gameMode: GameMode,
    val currentPlayers: Int,
    val maxPlayers: Int,
    val isOpen: Boolean,
    val hasPassword: Boolean = false,
    val isOnlineOnBackend: Boolean,
    val isLocalWorldLive: Boolean,
    val players: List<RoomPlayer> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class PlayHistoryItem(
    val id: Long = 0,
    val roomId: String,
    val roomName: String,
    val ownerName: String,
    val gameMode: GameMode,
    val version: String,
    val joinedAt: Long
)

data class ActiveSession(
    val roomId: String,
    val roomName: String,
    val isHosting: Boolean,
    val isConnected: Boolean,
    val isReconnecting: Boolean = false,
    val isMinecraftInstalled: Boolean = false,
    val isLocalWorldDetected: Boolean = false,
    val statusMessage: String = ""
)

data class UserProfile(
    val playerId: String,
    val playerName: String
)

data class FavoriteServerEntry(
    val roomId: String,
    val roomName: String,
    val ownerName: String,
    val gameMode: GameMode,
    val version: String,
    val maxPlayers: Int,
    val addedAt: Long,
    val liveRoom: MultiplayerRoom? = null
) {
    val isOnline: Boolean get() = liveRoom != null
}

data class VoiceParticipant(
    val playerId: String,
    val playerName: String,
    val isMuted: Boolean = false,
    val isSpeaking: Boolean = false,
    val isSelf: Boolean = false
)

data class VoiceChatState(
    val isActive: Boolean = false,
    val roomId: String = "",
    val isMicMuted: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val isSelfSpeaking: Boolean = false,
    val micLevel: Float = 0f,
    val participants: List<VoiceParticipant> = emptyList(),
    val errorMessage: String? = null
)
