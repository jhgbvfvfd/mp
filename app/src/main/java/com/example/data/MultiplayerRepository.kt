package com.example.data

import android.content.Context
import com.example.config.VpsConfig
import com.example.data.local.AppDatabase
import com.example.data.local.FavoriteRoomEntity
import com.example.data.local.HostedRoomEntity
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.ApiErrorDto
import com.example.data.remote.CreateRoomRequestDto
import com.example.data.remote.DeleteRoomRequestDto
import com.example.data.remote.JoinRoomRequestDto
import com.example.data.remote.KickPlayerRequestDto
import com.example.data.remote.RoomDto
import com.example.data.remote.RoomPlayerDto
import com.example.data.remote.RoomsListResponseDto
import com.example.data.remote.UpdateRoomRequestDto
import com.example.data.remote.VpsClientProvider
import com.example.model.BackendConnectionState
import com.example.model.FavoriteServerEntry
import com.example.model.GameMode
import com.example.model.MultiplayerRoom
import com.example.model.MyHostedRoom
import com.example.model.PlayHistoryItem
import com.example.model.RoomPlayer
import com.example.model.RoomSource
import com.example.model.RoomVisibility
import com.example.model.UserProfile
import com.example.network.MinecraftLauncherHelper
import com.example.network.RakNetBridgeService
import com.example.network.RakNetLanScanner
import com.example.network.RakNetProtocol
import com.example.network.VoiceChatService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

class RoomPasswordException(
    val code: String,
    message: String
) : Exception(message)

class MultiplayerRepository(private val context: Context) {
    private val db = AppDatabase.getInstance(context)
    private val dao = db.multiplayerDao()
    private val prefs = UserPreferencesRepository(context)
    private val apiService by lazy { VpsClientProvider.createApiService() }

    val userProfile: Flow<UserProfile> = prefs.userProfile

    val favoriteRoomIds: Flow<Set<String>> = dao.observeFavoriteIds().map { it.toSet() }

    val favoriteServers: Flow<List<FavoriteServerEntry>> = dao.observeFavorites().map { list ->
        list.map {
            FavoriteServerEntry(
                roomId = it.roomId,
                roomName = it.roomName.ifBlank { it.roomId },
                ownerName = it.ownerName.ifBlank { "ไม่ระบุ" },
                gameMode = GameMode.fromApi(it.gameMode),
                version = it.version,
                maxPlayers = it.maxPlayers,
                addedAt = it.addedAt
            )
        }
    }

    val playHistory: Flow<List<PlayHistoryItem>> = dao.observePlayHistory().map { list ->
        list.map {
            PlayHistoryItem(
                id = it.id,
                roomId = it.roomId,
                roomName = it.roomName,
                ownerName = it.ownerName,
                gameMode = GameMode.fromApi(it.gameMode),
                version = it.version,
                joinedAt = it.joinedAt
            )
        }
    }

    val hostedCredentials: Flow<List<HostedRoomEntity>> = dao.observeHostedRooms()

    suspend fun ensureUserProfile(): UserProfile = prefs.ensurePlayerId()

    suspend fun updatePlayerName(name: String) = prefs.updatePlayerName(name)

    suspend fun toggleFavorite(room: MultiplayerRoom, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.removeFavorite(room.roomId)
        } else {
            dao.addFavorite(
                FavoriteRoomEntity(
                    roomId = room.roomId,
                    roomName = room.name,
                    ownerName = room.ownerName,
                    gameMode = room.gameMode.apiValue,
                    version = room.version,
                    maxPlayers = room.maxPlayers
                )
            )
        }
    }

    suspend fun removeFavoriteById(roomId: String) {
        dao.removeFavorite(roomId)
    }

    suspend fun clearPlayHistory() = dao.clearHistory()

    fun observeRealTimeVpsRooms(): Flow<Pair<BackendConnectionState, List<MultiplayerRoom>>> = flow {
        val request = VpsClientProvider.buildStreamRequest()
        if (request == null || !VpsConfig.isBackendConfigured) {
            emit(BackendConnectionState.NOT_CONFIGURED to emptyList())
            return@flow
        }

        val adapter = VpsClientProvider.moshi.adapter(RoomsListResponseDto::class.java)
        var measuredRelayPing: Int? = null

        while (currentCoroutineContext().isActive) {
            emit(BackendConnectionState.CONNECTING to emptyList())
            try {
                // Measure real UDP RTT ping to relay endpoint
                val relayHost = VpsConfig.relayHost
                if (relayHost.isNotBlank()) {
                    measuredRelayPing = RakNetLanScanner.measureUdpPing(relayHost, VpsConfig.relayUdpPort)
                }

                VpsClientProvider.streamClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        emit(BackendConnectionState.OFFLINE to emptyList())
                        delay(4000L)
                        return@use
                    }
                    val body = response.body ?: run {
                        emit(BackendConnectionState.OFFLINE to emptyList())
                        delay(4000L)
                        return@use
                    }
                    val reader = BufferedReader(InputStreamReader(body.byteStream()))
                    var line: String? = null
                    while (currentCoroutineContext().isActive && reader.readLine().also { line = it } != null) {
                        val current = line ?: continue
                        if (current.startsWith("data:")) {
                            val json = current.removePrefix("data:").trim()
                            val parsed = runCatching { adapter.fromJson(json) }.getOrNull()
                            if (parsed != null) {
                                val pingNow = if (relayHost.isNotBlank()) {
                                    RakNetLanScanner.measureUdpPing(relayHost, VpsConfig.relayUdpPort) ?: measuredRelayPing
                                } else {
                                    measuredRelayPing
                                }
                                measuredRelayPing = pingNow
                                val mapped = parsed.rooms.map { it.toDomain(pingNow) }
                                emit(BackendConnectionState.CONNECTED to mapped)
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emit(BackendConnectionState.OFFLINE to emptyList())
            }
            delay(4000L)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun fetchRoomsOnce(): Result<List<MultiplayerRoom>> = withContext(Dispatchers.IO) {
        val lanRooms = RakNetLanScanner.scanLocalLanRooms()
        val api = apiService ?: return@withContext Result.success(lanRooms)
        try {
            val relayHost = VpsConfig.relayHost
            val relayPing = if (relayHost.isNotBlank()) {
                RakNetLanScanner.measureUdpPing(relayHost, VpsConfig.relayUdpPort)
            } else {
                null
            }
            val resp = api.getRooms()
            if (resp.isSuccessful) {
                val remote = resp.body()?.rooms.orEmpty().map { it.toDomain(relayPing) }
                Result.success(remote + lanRooms)
            } else {
                Result.success(lanRooms)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (lanRooms.isNotEmpty()) Result.success(lanRooms) else Result.failure(e)
        }
    }

    suspend fun createRoom(
        name: String,
        maxPlayers: Int,
        gameMode: GameMode,
        visibility: RoomVisibility,
        password: String? = null
    ): Result<MyHostedRoom> = withContext(Dispatchers.IO) {
        val api = apiService
            ?: return@withContext Result.failure(IllegalStateException("ระบบเซิร์ฟเวอร์กลางยังไม่ได้ตั้งค่า"))
        val profile = ensureUserProfile()
        val normalizedPassword = password?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
        try {
            val resp = api.createRoom(
                CreateRoomRequestDto(
                    name = name.trim(),
                    ownerName = profile.playerName,
                    ownerId = profile.playerId,
                    maxPlayers = maxPlayers.coerceIn(2, 16),
                    gameMode = gameMode.apiValue,
                    visibility = visibility.apiValue,
                    version = "0.14.3",
                    password = normalizedPassword
                )
            )
            if (!resp.isSuccessful || resp.body() == null) {
                return@withContext Result.failure(Exception(parseApiError(resp.errorBody()?.string(), "ไม่สามารถสร้างห้องได้")))
            }
            val body = resp.body()!!
            val room = body.room
            dao.upsertHostedRoom(
                HostedRoomEntity(
                    roomId = room.roomId,
                    hostSecret = body.hostSecret,
                    name = room.name,
                    visibility = room.visibility,
                    gameMode = room.gameMode,
                    maxPlayers = room.maxPlayers,
                    isOpen = room.isOpen,
                    hasPassword = room.hasPassword
                )
            )

            // Start Host RakNet bridge & heartbeat service
            RakNetBridgeService.startHosting(
                context = context,
                roomId = room.roomId,
                roomName = room.name,
                hostSecret = body.hostSecret,
                maxPlayers = room.maxPlayers
            )

            val hosted = MyHostedRoom(
                roomId = room.roomId,
                hostSecret = body.hostSecret,
                name = room.name,
                visibility = RoomVisibility.fromApi(room.visibility),
                gameMode = GameMode.fromApi(room.gameMode),
                currentPlayers = room.currentPlayers,
                maxPlayers = room.maxPlayers,
                isOpen = room.isOpen,
                hasPassword = room.hasPassword,
                isOnlineOnBackend = true,
                isLocalWorldLive = RakNetLanScanner.probeLocalHostWorld() != null,
                players = room.players.map { it.toDomain() }
            )
            Result.success(hosted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception("เชื่อมต่อระบบสร้างห้องไม่สำเร็จ กรุณาลองใหม่"))
        }
    }

    suspend fun lookupRoomByCode(rawCode: String): Result<MultiplayerRoom> = withContext(Dispatchers.IO) {
        val cleanCode = rawCode.trim().uppercase()
        if (cleanCode.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("กรุณากรอกรหัสห้องให้ถูกต้อง"))
        }
        val api = apiService
            ?: return@withContext Result.failure(IllegalStateException("ระบบเซิร์ฟเวอร์กลางยังไม่ได้ตั้งค่า"))

        try {
            val lookupResp = api.lookupRoom(cleanCode)
            if (!lookupResp.isSuccessful || lookupResp.body() == null) {
                val msg = when (lookupResp.code()) {
                    429 -> "ค้นหาบ่อยเกินไป กรุณารอสักครู่"
                    404 -> "ไม่พบห้อง $cleanCode หรือห้องปิดไปแล้ว"
                    else -> parseApiError(lookupResp.errorBody()?.string(), "ไม่พบห้องนี้")
                }
                return@withContext Result.failure(Exception(msg))
            }
            val roomDto = lookupResp.body()!!.room
            val ping = if (VpsConfig.relayHost.isNotBlank()) {
                RakNetLanScanner.measureUdpPing(VpsConfig.relayHost, VpsConfig.relayUdpPort)
            } else {
                null
            }
            Result.success(roomDto.toDomain(ping))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(Exception("ไม่สามารถเชื่อมต่อเพื่อค้นหาห้องได้"))
        }
    }

    suspend fun joinByRoomCode(rawCode: String, password: String? = null): Result<MultiplayerRoom> =
        lookupRoomByCode(rawCode).fold(
            onSuccess = { room -> joinRoom(room, password = password) },
            onFailure = { Result.failure(it) }
        )

    suspend fun joinRoom(
        room: MultiplayerRoom,
        password: String? = null
    ): Result<MultiplayerRoom> = withContext(Dispatchers.IO) {
        if (room.isFull) {
            return@withContext Result.failure(Exception("ห้องนี้เต็มแล้ว (${room.currentPlayers}/${room.maxPlayers})"))
        }
        val profile = ensureUserProfile()

        if (room.source == RoomSource.LOCAL_LAN && !room.lanHostAddress.isNullOrBlank()) {
            RakNetBridgeService.startClient(
                context = context,
                roomId = room.roomId,
                roomName = room.name,
                playerId = profile.playerId,
                p2pIp = room.lanHostAddress,
                p2pPort = room.lanHostPort,
                maxPlayers = room.maxPlayers
            )
            savePlayHistory(room)
            launchMinecraftIfInstalled()
            return@withContext Result.success(room)
        }

        val api = apiService
            ?: return@withContext Result.failure(IllegalStateException("ระบบเซิร์ฟเวอร์กลางยังไม่ได้ตั้งค่า"))

        val cleanPassword = password?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
        try {
            val resp = api.joinRoom(
                room.roomId,
                JoinRoomRequestDto(
                    playerId = profile.playerId,
                    playerName = profile.playerName,
                    version = "0.14.3",
                    password = cleanPassword
                )
            )
            if (!resp.isSuccessful || resp.body() == null) {
                val rawErr = resp.errorBody()?.string()
                val parsedErr = parseApiErrorDto(rawErr)
                if (parsedErr?.code == "PASSWORD_REQUIRED" || resp.code() == 401) {
                    return@withContext Result.failure(
                        RoomPasswordException("PASSWORD_REQUIRED", "ห้องนี้ต้องใช้รหัสผ่านในการเข้าร่วม")
                    )
                }
                if (parsedErr?.code == "INVALID_PASSWORD") {
                    return@withContext Result.failure(
                        RoomPasswordException("INVALID_PASSWORD", "รหัสผ่านไม่ถูกต้อง กรุณาลองใหม่")
                    )
                }
                val msg = when (resp.code()) {
                    409 -> "ห้องเต็มแล้ว หรือเวอร์ชันเกมไม่ตรงกัน (รองรับ 0.14)"
                    403 -> "คุณถูกโฮสต์เชิญออกจากห้องนี้"
                    410 -> "ห้องนี้ปิดไปแล้ว"
                    else -> parsedErr?.error?.takeIf { it.isNotBlank() } ?: "ไม่สามารถเข้าร่วมห้องได้"
                }
                return@withContext Result.failure(Exception(msg))
            }

            val joinBody = resp.body()!!
            val updatedRoom = joinBody.room.toDomain(room.pingMs)

            RakNetBridgeService.startClient(
                context = context,
                roomId = updatedRoom.roomId,
                roomName = updatedRoom.name,
                playerId = profile.playerId,
                p2pIp = joinBody.p2pCandidate?.ip.orEmpty(),
                p2pPort = joinBody.p2pCandidate?.port ?: RakNetProtocol.MCPE_DEFAULT_PORT,
                maxPlayers = updatedRoom.maxPlayers
            )

            savePlayHistory(updatedRoom)
            launchMinecraftIfInstalled()
            Result.success(updatedRoom)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(Exception("ไม่สามารถเชื่อมต่อห้องได้ กรุณาลองใหม่"))
        }
    }

    suspend fun loadMyHostedRooms(): List<MyHostedRoom> = withContext(Dispatchers.IO) {
        val localList = dao.getHostedRoomsOnce()
        val localWorldLive = RakNetLanScanner.probeLocalHostWorld() != null
        val api = apiService
        localList.map { entity ->
            val remote = if (api != null) {
                runCatching { api.lookupRoom(entity.roomId) }.getOrNull()?.body()?.room
            } else {
                null
            }
            MyHostedRoom(
                roomId = entity.roomId,
                hostSecret = entity.hostSecret,
                name = remote?.name ?: entity.name,
                visibility = RoomVisibility.fromApi(remote?.visibility ?: entity.visibility),
                gameMode = GameMode.fromApi(remote?.gameMode ?: entity.gameMode),
                currentPlayers = remote?.currentPlayers ?: 1,
                maxPlayers = remote?.maxPlayers ?: entity.maxPlayers,
                isOpen = remote?.isOpen ?: entity.isOpen,
                hasPassword = remote?.hasPassword ?: entity.hasPassword,
                isOnlineOnBackend = remote != null,
                isLocalWorldLive = localWorldLive,
                players = remote?.players.orEmpty().map { it.toDomain() },
                createdAt = entity.createdAt
            )
        }
    }

    suspend fun updateHostedRoom(
        room: MyHostedRoom,
        newName: String? = null,
        newVisibility: RoomVisibility? = null,
        newIsOpen: Boolean? = null,
        newMaxPlayers: Int? = null,
        newPassword: String? = null,
        clearPassword: Boolean? = null
    ): Result<MyHostedRoom> = withContext(Dispatchers.IO) {
        val api = apiService
            ?: return@withContext Result.failure(IllegalStateException("ระบบเซิร์ฟเวอร์กลางยังไม่ได้ตั้งค่า"))
        val normalizedPassword = newPassword?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
        val clampedMaxPlayers = newMaxPlayers?.coerceIn(2, 16)
        try {
            val resp = api.updateRoom(
                room.roomId,
                UpdateRoomRequestDto(
                    hostSecret = room.hostSecret,
                    name = newName?.trim(),
                    visibility = newVisibility?.apiValue,
                    isOpen = newIsOpen,
                    maxPlayers = clampedMaxPlayers,
                    password = normalizedPassword,
                    clearPassword = clearPassword
                )
            )
            if (!resp.isSuccessful || resp.body() == null) {
                return@withContext Result.failure(Exception(parseApiError(resp.errorBody()?.string(), "อัปเดตห้องไม่สำเร็จ")))
            }
            val updated = resp.body()!!.room
            dao.upsertHostedRoom(
                HostedRoomEntity(
                    roomId = updated.roomId,
                    hostSecret = room.hostSecret,
                    name = updated.name,
                    visibility = updated.visibility,
                    gameMode = updated.gameMode,
                    maxPlayers = updated.maxPlayers,
                    isOpen = updated.isOpen,
                    hasPassword = updated.hasPassword,
                    createdAt = room.createdAt
                )
            )
            if (newIsOpen == true) {
                RakNetBridgeService.startHosting(
                    context = context,
                    roomId = updated.roomId,
                    roomName = updated.name,
                    hostSecret = room.hostSecret,
                    maxPlayers = updated.maxPlayers
                )
            } else if (newIsOpen == false) {
                RakNetBridgeService.stop(context)
            }
            Result.success(
                room.copy(
                    name = updated.name,
                    visibility = RoomVisibility.fromApi(updated.visibility),
                    maxPlayers = updated.maxPlayers,
                    currentPlayers = updated.currentPlayers,
                    isOpen = updated.isOpen,
                    hasPassword = updated.hasPassword,
                    isOnlineOnBackend = true,
                    players = updated.players.map { it.toDomain() }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(Exception("อัปเดตห้องไม่สำเร็จ"))
        }
    }

    suspend fun kickPlayer(room: MyHostedRoom, targetPlayerId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val api = apiService
            ?: return@withContext Result.failure(IllegalStateException("ระบบเซิร์ฟเวอร์กลางยังไม่ได้ตั้งค่า"))
        try {
            val resp = api.kickPlayer(
                room.roomId,
                KickPlayerRequestDto(
                    hostSecret = room.hostSecret,
                    targetPlayerId = targetPlayerId
                )
            )
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(Exception(parseApiError(resp.errorBody()?.string(), "ไม่สามารถเตะผู้เล่นได้")))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(Exception("ไม่สามารถเตะผู้เล่นได้"))
        }
    }

    suspend fun deleteHostedRoom(room: MyHostedRoom): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            apiService?.deleteRoom(room.roomId, DeleteRoomRequestDto(room.hostSecret))
        }
        dao.deleteHostedRoom(room.roomId)
        if (RakNetBridgeService.activeSession.value?.roomId == room.roomId) {
            RakNetBridgeService.stop(context)
        }
        Result.success(Unit)
    }

    fun launchMinecraftIfInstalled(): Boolean = MinecraftLauncherHelper.launchMinecraftPe(context)

    fun isMinecraftInstalled(): Boolean = MinecraftLauncherHelper.isMinecraftInstalled(context)

    fun reconnectActiveBridge() = RakNetBridgeService.reconnect(context)

    fun stopActiveSession() {
        VoiceChatService.stop(context)
        RakNetBridgeService.stop(context)
    }

    suspend fun startVoiceChat(roomId: String, roomName: String) {
        val profile = ensureUserProfile()
        VoiceChatService.start(
            context = context,
            roomId = roomId,
            roomName = roomName,
            playerId = profile.playerId,
            playerName = profile.playerName
        )
    }

    fun toggleVoiceMic() = VoiceChatService.toggleMic(context)

    fun toggleVoiceSpeaker() = VoiceChatService.toggleSpeaker(context)

    fun stopVoiceChat() = VoiceChatService.stop(context)

    private suspend fun savePlayHistory(room: MultiplayerRoom) {
        dao.insertHistory(
            PlayHistoryEntity(
                roomId = room.roomId,
                roomName = room.name,
                ownerName = room.ownerName,
                gameMode = room.gameMode.apiValue,
                version = room.version
            )
        )
    }

    private fun parseApiErrorDto(rawBody: String?): ApiErrorDto? {
        if (rawBody.isNullOrBlank()) return null
        return runCatching {
            VpsClientProvider.moshi.adapter(ApiErrorDto::class.java).fromJson(rawBody)
        }.getOrNull()
    }

    private fun parseApiError(rawBody: String?, fallback: String): String {
        val parsed = parseApiErrorDto(rawBody)
        return parsed?.error?.takeIf { it.isNotBlank() } ?: fallback
    }

    private fun RoomDto.toDomain(pingMs: Int?): MultiplayerRoom = MultiplayerRoom(
        roomId = roomId,
        name = name,
        ownerName = ownerName,
        ownerId = ownerId,
        currentPlayers = currentPlayers,
        maxPlayers = maxPlayers,
        pingMs = pingMs,
        version = if (version.startsWith("v")) version else "v$version",
        gameMode = GameMode.fromApi(gameMode),
        visibility = RoomVisibility.fromApi(visibility),
        isOpen = isOpen,
        hasPassword = hasPassword,
        lastHeartbeat = lastHeartbeat,
        players = players.map { it.toDomain() },
        source = RoomSource.VPS_ONLINE
    )

    private fun RoomPlayerDto.toDomain(): RoomPlayer = RoomPlayer(
        playerId = playerId,
        playerName = playerName,
        joinedAt = joinedAt,
        isHost = isHost
    )
}
