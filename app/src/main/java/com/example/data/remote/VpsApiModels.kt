package com.example.data.remote

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HealthResponseDto(
    val ok: Boolean = false,
    val activeRooms: Int = 0,
    val udpPort: Int = 19132
)

@JsonClass(generateAdapter = true)
data class RoomPlayerDto(
    val playerId: String = "",
    val playerName: String = "",
    val joinedAt: Long = 0L,
    val isHost: Boolean = false
)

@JsonClass(generateAdapter = true)
data class RoomDto(
    val roomId: String = "",
    val name: String = "",
    val ownerName: String = "",
    val ownerId: String = "",
    val currentPlayers: Int = 1,
    val maxPlayers: Int = 8,
    val version: String = "0.14.3",
    val gameMode: String = "SURVIVAL",
    val visibility: String = "PUBLIC",
    val isOpen: Boolean = true,
    val isFull: Boolean = false,
    val hasPassword: Boolean = false,
    val lastHeartbeat: Long = 0L,
    val players: List<RoomPlayerDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class RoomsListResponseDto(
    val rooms: List<RoomDto> = emptyList(),
    val timestamp: Long = 0L
)

@JsonClass(generateAdapter = true)
data class SingleRoomResponseDto(
    val room: RoomDto
)

@JsonClass(generateAdapter = true)
data class CreateRoomRequestDto(
    val name: String,
    val ownerName: String,
    val ownerId: String,
    val maxPlayers: Int,
    val gameMode: String,
    val visibility: String,
    val version: String = "0.14.3",
    val password: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateRoomResponseDto(
    val room: RoomDto,
    val hostSecret: String,
    val relayPort: Int = 19132
)

@JsonClass(generateAdapter = true)
data class UpdateRoomRequestDto(
    val hostSecret: String,
    val name: String? = null,
    val visibility: String? = null,
    val isOpen: Boolean? = null,
    val maxPlayers: Int? = null,
    val password: String? = null,
    val clearPassword: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class DeleteRoomRequestDto(
    val hostSecret: String
)

@JsonClass(generateAdapter = true)
data class HeartbeatRequestDto(
    val hostSecret: String,
    val currentPlayers: Int? = null
)

@JsonClass(generateAdapter = true)
data class JoinRoomRequestDto(
    val playerId: String,
    val playerName: String,
    val version: String = "0.14.3",
    val password: String? = null
)

@JsonClass(generateAdapter = true)
data class P2pCandidateDto(
    val ip: String = "",
    val port: Int = 19132
)

@JsonClass(generateAdapter = true)
data class JoinRoomResponseDto(
    val room: RoomDto,
    val relayPort: Int = 19132,
    val p2pCandidate: P2pCandidateDto? = null
)

@JsonClass(generateAdapter = true)
data class LeaveRoomRequestDto(
    val playerId: String
)

@JsonClass(generateAdapter = true)
data class KickPlayerRequestDto(
    val hostSecret: String,
    val targetPlayerId: String
)

@JsonClass(generateAdapter = true)
data class ApiErrorDto(
    val error: String = "",
    val code: String = ""
)
