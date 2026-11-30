package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MultiplayerRepository
import com.example.data.RoomPasswordException
import com.example.model.ActiveSession
import com.example.model.BackendConnectionState
import com.example.model.FavoriteServerEntry
import com.example.model.GameMode
import com.example.model.MultiplayerRoom
import com.example.model.MyHostedRoom
import com.example.model.PlayHistoryItem
import com.example.model.RoomFilterTab
import com.example.model.RoomVisibility
import com.example.model.SortOption
import com.example.model.UserProfile
import com.example.model.VoiceChatState
import com.example.network.RakNetBridgeService
import com.example.network.VoiceChatService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PasswordPromptState(
    val room: MultiplayerRoom,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
)

data class PlayTogetherUiState(
    val userProfile: UserProfile = UserProfile("", "Kpzi"),
    val rooms: List<MultiplayerRoom> = emptyList(),
    val filteredRooms: List<MultiplayerRoom> = emptyList(),
    val totalOpenCount: Int = 0,
    val selectedTab: RoomFilterTab = RoomFilterTab.ALL,
    val searchQuery: String = "",
    val isSearchVisible: Boolean = false,
    val favoritesOnly: Boolean = false,
    val hideFullRooms: Boolean = false,
    val sortOption: SortOption = SortOption.PING_ASC,
    val favoriteRoomIds: Set<String> = emptySet(),
    val favoriteServers: List<FavoriteServerEntry> = emptyList(),
    val playHistory: List<PlayHistoryItem> = emptyList(),
    val myHostedRooms: List<MyHostedRoom> = emptyList(),
    val activeSession: ActiveSession? = null,
    val voiceChat: VoiceChatState = VoiceChatState(),
    val backendState: BackendConnectionState = BackendConnectionState.CONNECTING,
    val isRelayDisconnected: Boolean = false,
    val isRefreshing: Boolean = false,
    val isMinecraftInstalled: Boolean = false,
    val createRoomLoading: Boolean = false,
    val createdRoomResult: MyHostedRoom? = null,
    val createRoomError: String? = null,
    val joinCodeLoading: Boolean = false,
    val joinCodeError: String? = null,
    val passwordPrompt: PasswordPromptState? = null,
    val toastMessage: String? = null
)

class PlayTogetherViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MultiplayerRepository(application)

    private val _selectedTab = MutableStateFlow(RoomFilterTab.ALL)
    private val _searchQuery = MutableStateFlow("")
    private val _isSearchVisible = MutableStateFlow(false)
    private val _favoritesOnly = MutableStateFlow(false)
    private val _hideFullRooms = MutableStateFlow(false)
    private val _sortOption = MutableStateFlow(SortOption.PING_ASC)

    private val _vpsRooms = MutableStateFlow<List<MultiplayerRoom>>(emptyList())
    private val _lanRooms = MutableStateFlow<List<MultiplayerRoom>>(emptyList())
    private val _backendState = MutableStateFlow(BackendConnectionState.CONNECTING)
    private val _isRefreshing = MutableStateFlow(false)
    private val _myHostedRooms = MutableStateFlow<List<MyHostedRoom>>(emptyList())

    private val _createRoomLoading = MutableStateFlow(false)
    private val _createdRoomResult = MutableStateFlow<MyHostedRoom?>(null)
    private val _createRoomError = MutableStateFlow<String?>(null)

    private val _joinCodeLoading = MutableStateFlow(false)
    private val _joinCodeError = MutableStateFlow<String?>(null)
    private val _passwordPrompt = MutableStateFlow<PasswordPromptState?>(null)
    private val _toastMessage = MutableStateFlow<String?>(null)
    private var vpsStreamJob: Job? = null

    private val combinedRooms = combine(_vpsRooms, _lanRooms) { vps, lan ->
        (vps + lan).distinctBy { it.roomId }
    }

    private val filterParams = combine(
        combine(_selectedTab, _searchQuery, _isSearchVisible) { tab, query, searchVisible ->
            Triple(tab, query, searchVisible)
        },
        combine(_favoritesOnly, _hideFullRooms, _sortOption) { favOnly, hideFull, sort ->
            Triple(favOnly, hideFull, sort)
        }
    ) { left, right ->
        FilterParams(
            tab = left.first,
            query = left.second,
            searchVisible = left.third,
            favoritesOnly = right.first,
            hideFull = right.second,
            sort = right.third
        )
    }

    private val favoritesAndHistoryFlow = combine(
        repository.favoriteServers,
        repository.playHistory
    ) { favServers, history ->
        favServers to history
    }

    private val listMetaFlow = combine(
        repository.userProfile,
        combinedRooms,
        filterParams,
        favoritesAndHistoryFlow
    ) { profile, allRooms, filters, favAndHistory ->
        val (favServers, history) = favAndHistory
        val favIds = favServers.map { it.roomId }.toSet()
        ListMetaBundle(profile, allRooms, filters, favIds, favServers, history)
    }

    private val sessionMetaFlow = combine(
        _myHostedRooms,
        RakNetBridgeService.activeSession,
        VoiceChatService.voiceState,
        _backendState,
        _isRefreshing
    ) { hosted, session, voice, backend, refreshing ->
        SessionMetaBundle(hosted, session, voice, backend, refreshing)
    }

    private val actionFeedbackFlow = combine(
        _createRoomLoading,
        _createdRoomResult,
        _createRoomError,
        _joinCodeLoading,
        _joinCodeError
    ) { createLoading, createdResult, createErr, joinLoading, joinErr ->
        ActionFeedbackBundle(createLoading, createdResult, createErr, joinLoading, joinErr)
    }

    private val overlayFeedbackFlow = combine(_passwordPrompt, _toastMessage) { prompt, toast ->
        prompt to toast
    }

    val uiState: StateFlow<PlayTogetherUiState> = combine(
        listMetaFlow,
        sessionMetaFlow,
        actionFeedbackFlow,
        overlayFeedbackFlow
    ) { listMeta, sessionMeta, actionMeta, overlay ->
        val (passwordPrompt, toast) = overlay
        val filtered = applyFilters(listMeta.rooms, listMeta.filters, listMeta.favIds)
        val liveRoomsById = listMeta.rooms.associateBy { it.roomId }
        val mergedFavorites = listMeta.favServers.map { fav ->
            val live = liveRoomsById[fav.roomId]
            if (live != null) {
                fav.copy(
                    roomName = live.name,
                    ownerName = live.ownerName,
                    gameMode = live.gameMode,
                    version = live.version,
                    maxPlayers = live.maxPlayers,
                    liveRoom = live
                )
            } else {
                fav
            }
        }

        PlayTogetherUiState(
            userProfile = listMeta.profile,
            rooms = listMeta.rooms,
            filteredRooms = filtered,
            totalOpenCount = listMeta.rooms.size,
            selectedTab = listMeta.filters.tab,
            searchQuery = listMeta.filters.query,
            isSearchVisible = listMeta.filters.searchVisible,
            favoritesOnly = listMeta.filters.favoritesOnly,
            hideFullRooms = listMeta.filters.hideFull,
            sortOption = listMeta.filters.sort,
            favoriteRoomIds = listMeta.favIds,
            favoriteServers = mergedFavorites,
            playHistory = listMeta.history,
            myHostedRooms = sessionMeta.hosted,
            activeSession = sessionMeta.session,
            voiceChat = sessionMeta.voice,
            backendState = sessionMeta.backend,
            isRelayDisconnected = sessionMeta.backend == BackendConnectionState.OFFLINE ||
                sessionMeta.session?.isReconnecting == true,
            isRefreshing = sessionMeta.refreshing,
            isMinecraftInstalled = repository.isMinecraftInstalled(),
            createRoomLoading = actionMeta.createLoading,
            createdRoomResult = actionMeta.createdResult,
            createRoomError = actionMeta.createErr,
            joinCodeLoading = actionMeta.joinLoading,
            joinCodeError = actionMeta.joinErr,
            passwordPrompt = passwordPrompt,
            toastMessage = toast
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PlayTogetherUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
        }
        startRealTimeStream()
        viewModelScope.launch {
            while (isActive) {
                val lan = com.example.network.RakNetLanScanner.scanLocalLanRooms()
                _lanRooms.value = lan
                delay(5000L)
            }
        }
        viewModelScope.launch {
            repository.hostedCredentials.collect {
                refreshMyHostedRooms()
            }
        }
    }

    private fun startRealTimeStream() {
        vpsStreamJob?.cancel()
        vpsStreamJob = viewModelScope.launch {
            repository.observeRealTimeVpsRooms().collect { (state, rooms) ->
                _backendState.value = state
                _vpsRooms.value = rooms
            }
        }
    }

    fun retryRelayConnection() {
        startRealTimeStream()
        refreshRooms()
        if (RakNetBridgeService.activeSession.value?.isReconnecting == true) {
            repository.reconnectActiveBridge()
        }
    }

    fun refreshRooms() {
        viewModelScope.launch {
            _isRefreshing.value = true
            repository.fetchRoomsOnce().onSuccess { fetched ->
                _vpsRooms.value = fetched.filter { it.source == com.example.model.RoomSource.VPS_ONLINE }
                _lanRooms.value = fetched.filter { it.source == com.example.model.RoomSource.LOCAL_LAN }
            }
            refreshMyHostedRooms()
            _isRefreshing.value = false
        }
    }

    fun refreshMyHostedRooms() {
        viewModelScope.launch {
            _myHostedRooms.value = repository.loadMyHostedRooms()
        }
    }

    fun selectTab(tab: RoomFilterTab) {
        _selectedTab.value = tab
    }

    fun toggleSearchVisibility() {
        val next = !_isSearchVisible.value
        _isSearchVisible.value = next
        if (!next) _searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateFilterOptions(favoritesOnly: Boolean, hideFull: Boolean, sortOption: SortOption) {
        _favoritesOnly.value = favoritesOnly
        _hideFullRooms.value = hideFull
        _sortOption.value = sortOption
    }

    fun toggleFavorite(room: MultiplayerRoom) {
        val isFav = uiState.value.favoriteRoomIds.contains(room.roomId)
        viewModelScope.launch {
            repository.toggleFavorite(room, isFav)
            _toastMessage.value = if (isFav) {
                "นำออกจากรายการโปรดแล้ว"
            } else {
                "บันทึก ${room.name} ลงรายการโปรดแล้ว"
            }
        }
    }

    fun removeFavorite(roomId: String) {
        viewModelScope.launch {
            repository.removeFavoriteById(roomId)
            _toastMessage.value = "นำออกจากรายการโปรดแล้ว"
        }
    }

    fun updateProfileName(name: String) {
        viewModelScope.launch {
            repository.updatePlayerName(name)
            _toastMessage.value = "อัปเดตชื่อผู้เล่นเรียบร้อย"
        }
    }

    fun resetCreateRoomState() {
        _createdRoomResult.value = null
        _createRoomError.value = null
        _createRoomLoading.value = false
    }

    fun createRoom(
        name: String,
        maxPlayers: Int,
        gameMode: GameMode,
        visibility: RoomVisibility,
        password: String? = null
    ) {
        if (name.isBlank()) {
            _createRoomError.value = "กรุณาตั้งชื่อห้อง"
            return
        }
        viewModelScope.launch {
            _createRoomLoading.value = true
            _createRoomError.value = null
            repository.createRoom(name, maxPlayers, gameMode, visibility, password)
                .onSuccess { hosted ->
                    _createdRoomResult.value = hosted
                    refreshMyHostedRooms()
                    refreshRooms()
                }
                .onFailure { err ->
                    _createRoomError.value = err.message ?: "ไม่สามารถสร้างห้องได้"
                }
            _createRoomLoading.value = false
        }
    }

    fun resetJoinCodeState() {
        _joinCodeError.value = null
        _joinCodeLoading.value = false
    }

    fun joinByRoomCode(code: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _joinCodeLoading.value = true
            _joinCodeError.value = null
            repository.lookupRoomByCode(code)
                .onSuccess { room ->
                    if (room.isFull) {
                        _joinCodeError.value = "ห้องนี้เต็มแล้ว (${room.currentPlayers}/${room.maxPlayers})"
                    } else if (room.hasPassword) {
                        onSuccess()
                        _passwordPrompt.value = PasswordPromptState(room = room)
                    } else {
                        repository.joinRoom(room)
                            .onSuccess { joined ->
                                _toastMessage.value = connectedToastMessage(joined.name)
                                onSuccess()
                            }
                            .onFailure { err ->
                                if (err is RoomPasswordException) {
                                    onSuccess()
                                    _passwordPrompt.value = PasswordPromptState(room = room)
                                } else {
                                    _joinCodeError.value = err.message ?: "ไม่สามารถเข้าร่วมห้องได้"
                                }
                            }
                    }
                }
                .onFailure { err ->
                    _joinCodeError.value = err.message ?: "ไม่พบห้องนี้"
                }
            _joinCodeLoading.value = false
        }
    }

    fun joinRoom(room: MultiplayerRoom) {
        if (room.isFull) {
            _toastMessage.value = "ห้องนี้เต็มแล้ว (${room.currentPlayers}/${room.maxPlayers})"
            return
        }
        if (room.hasPassword) {
            _passwordPrompt.value = PasswordPromptState(room = room)
            return
        }
        viewModelScope.launch {
            repository.joinRoom(room)
                .onSuccess { joined ->
                    _toastMessage.value = connectedToastMessage(joined.name)
                }
                .onFailure { err ->
                    if (err is RoomPasswordException) {
                        _passwordPrompt.value = PasswordPromptState(room = room)
                    } else {
                        _toastMessage.value = err.message ?: "ไม่สามารถเข้าร่วมห้องได้"
                    }
                }
        }
    }

    fun submitRoomPassword(password: String) {
        val current = _passwordPrompt.value ?: return
        val clean = password.trim()
        if (clean.isEmpty()) {
            _passwordPrompt.value = current.copy(errorMessage = "กรุณากรอกรหัสผ่านห้อง")
            return
        }
        viewModelScope.launch {
            _passwordPrompt.value = current.copy(isSubmitting = true, errorMessage = null)
            repository.joinRoom(current.room, password = clean)
                .onSuccess { joined ->
                    _passwordPrompt.value = null
                    _toastMessage.value = connectedToastMessage(joined.name)
                }
                .onFailure { err ->
                    _passwordPrompt.value = current.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "ไม่สามารถเข้าร่วมห้องได้"
                    )
                }
        }
    }

    fun dismissPasswordPrompt() {
        _passwordPrompt.value = null
    }

    private fun connectedToastMessage(roomName: String): String =
        if (repository.isMinecraftInstalled()) {
            "กำลังเชื่อมต่อห้อง $roomName และเปิด Minecraft PE 0.14"
        } else {
            "เชื่อมต่อห้อง $roomName แล้ว (ไม่พบแอป Minecraft PE 0.14 บนอุปกรณ์)"
        }

    fun renameHostedRoom(room: MyHostedRoom, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repository.updateHostedRoom(room, newName = newName)
                .onSuccess {
                    refreshMyHostedRooms()
                    _toastMessage.value = "เปลี่ยนชื่อห้องแล้ว"
                }
                .onFailure { _toastMessage.value = it.message }
        }
    }

    fun updateHostedRoomMaxPlayers(room: MyHostedRoom, newMaxPlayers: Int) {
        val clamped = newMaxPlayers.coerceIn(2, 16)
        if (clamped == room.maxPlayers) return
        viewModelScope.launch {
            repository.updateHostedRoom(room, newMaxPlayers = clamped)
                .onSuccess {
                    refreshMyHostedRooms()
                    refreshRooms()
                    _toastMessage.value = "อัปเดตจำนวนผู้เล่นสูงสุดเป็น $clamped คนแล้ว"
                }
                .onFailure { _toastMessage.value = it.message }
        }
    }

    fun updateHostedRoomPassword(room: MyHostedRoom, newPassword: String?, clearPassword: Boolean) {
        viewModelScope.launch {
            repository.updateHostedRoom(
                room = room,
                newPassword = newPassword,
                clearPassword = if (clearPassword) true else null
            )
                .onSuccess {
                    refreshMyHostedRooms()
                    refreshRooms()
                    _toastMessage.value = if (clearPassword) {
                        "ลบรหัสผ่านห้องแล้ว"
                    } else {
                        "บันทึกรหัสผ่านห้องเรียบร้อย"
                    }
                }
                .onFailure { _toastMessage.value = it.message }
        }
    }

    fun toggleHostedRoomVisibility(room: MyHostedRoom) {
        val next = if (room.visibility == RoomVisibility.PUBLIC) {
            RoomVisibility.PRIVATE
        } else {
            RoomVisibility.PUBLIC
        }
        viewModelScope.launch {
            repository.updateHostedRoom(room, newVisibility = next)
                .onSuccess {
                    refreshMyHostedRooms()
                    _toastMessage.value = "เปลี่ยนประเภทห้องเป็น${next.labelTh}แล้ว"
                }
                .onFailure { _toastMessage.value = it.message }
        }
    }

    fun toggleHostedRoomOpen(room: MyHostedRoom, open: Boolean) {
        viewModelScope.launch {
            repository.updateHostedRoom(room, newIsOpen = open)
                .onSuccess {
                    refreshMyHostedRooms()
                    _toastMessage.value = if (open) "เปิดห้องออนไลน์แล้ว" else "ปิดห้องชั่วคราวแล้ว"
                }
                .onFailure { _toastMessage.value = it.message }
        }
    }

    fun kickPlayerFromRoom(room: MyHostedRoom, playerId: String) {
        viewModelScope.launch {
            repository.kickPlayer(room, playerId)
                .onSuccess {
                    refreshMyHostedRooms()
                    _toastMessage.value = "เชิญผู้เล่นออกจากห้องแล้ว"
                }
                .onFailure { _toastMessage.value = it.message }
        }
    }

    fun deleteHostedRoom(room: MyHostedRoom) {
        viewModelScope.launch {
            repository.deleteHostedRoom(room)
            refreshMyHostedRooms()
            refreshRooms()
            _toastMessage.value = "ลบห้องเรียบร้อยแล้ว"
        }
    }

    fun clearPlayHistory() {
        viewModelScope.launch {
            repository.clearPlayHistory()
            _toastMessage.value = "ล้างประวัติการเล่นแล้ว"
        }
    }

    fun launchMinecraft() {
        val launched = repository.launchMinecraftIfInstalled()
        if (!launched) {
            _toastMessage.value = "ไม่พบแอป Minecraft PE 0.14 บนอุปกรณ์นี้"
        }
    }

    fun stopActiveSession() {
        repository.stopActiveSession()
        _toastMessage.value = "หยุดการเชื่อมต่อห้องแล้ว"
    }

    fun startVoiceChat() {
        val session = RakNetBridgeService.activeSession.value
        if (session == null) {
            _toastMessage.value = "กรุณาสร้างหรือเข้าร่วมห้องก่อนเปิดไมค์แชท"
            return
        }
        viewModelScope.launch {
            repository.startVoiceChat(session.roomId, session.roomName)
            _toastMessage.value = "เปิดไมค์แชทในห้อง ${session.roomName} แล้ว"
        }
    }

    fun toggleVoiceMic() {
        repository.toggleVoiceMic()
    }

    fun toggleVoiceSpeaker() {
        repository.toggleVoiceSpeaker()
    }

    fun stopVoiceChat() {
        repository.stopVoiceChat()
        _toastMessage.value = "ปิดไมค์แชทในห้องแล้ว"
    }

    fun onMicPermissionDenied() {
        _toastMessage.value = "กรุณาอนุญาตการใช้ไมโครโฟนเพื่อเปิดไมค์แชทกับเพื่อน"
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    private fun applyFilters(
        rooms: List<MultiplayerRoom>,
        filters: FilterParams,
        favIds: Set<String>
    ): List<MultiplayerRoom> = filterRooms(
        rooms = rooms,
        tab = filters.tab,
        query = filters.query,
        favoritesOnly = filters.favoritesOnly,
        hideFullRooms = filters.hideFull,
        sortOption = filters.sort,
        favoriteIds = favIds
    )

    companion object {
        fun filterRooms(
            rooms: List<MultiplayerRoom>,
            tab: RoomFilterTab = RoomFilterTab.ALL,
            query: String = "",
            favoritesOnly: Boolean = false,
            hideFullRooms: Boolean = false,
            sortOption: SortOption = SortOption.PING_ASC,
            favoriteIds: Set<String> = emptySet()
        ): List<MultiplayerRoom> {
            val q = query.trim().lowercase()
            return rooms
                .asSequence()
                .filter { room ->
                    when (tab) {
                        RoomFilterTab.ALL -> true
                        RoomFilterTab.SURVIVAL -> room.gameMode == GameMode.SURVIVAL
                        RoomFilterTab.CREATIVE -> room.gameMode == GameMode.CREATIVE
                    }
                }
                .filter { room ->
                    if (q.isEmpty()) true
                    else room.name.lowercase().contains(q) ||
                        room.ownerName.lowercase().contains(q) ||
                        room.roomId.lowercase().contains(q)
                }
                .filter { !favoritesOnly || favoriteIds.contains(it.roomId) }
                .filter { !hideFullRooms || !it.isFull }
                .sortedWith { a, b ->
                    when (sortOption) {
                        SortOption.PING_ASC -> (a.pingMs ?: 9999).compareTo(b.pingMs ?: 9999)
                        SortOption.PLAYERS_DESC -> b.currentPlayers.compareTo(a.currentPlayers)
                        SortOption.NEWEST -> b.lastHeartbeat.compareTo(a.lastHeartbeat)
                    }
                }
                .toList()
        }
    }

    private data class FilterParams(
        val tab: RoomFilterTab,
        val query: String,
        val searchVisible: Boolean,
        val favoritesOnly: Boolean,
        val hideFull: Boolean,
        val sort: SortOption
    )

    private data class ListMetaBundle(
        val profile: UserProfile,
        val rooms: List<MultiplayerRoom>,
        val filters: FilterParams,
        val favIds: Set<String>,
        val favServers: List<FavoriteServerEntry>,
        val history: List<PlayHistoryItem>
    )

    private data class SessionMetaBundle(
        val hosted: List<MyHostedRoom>,
        val session: ActiveSession?,
        val voice: VoiceChatState,
        val backend: BackendConnectionState,
        val refreshing: Boolean
    )

    private data class ActionFeedbackBundle(
        val createLoading: Boolean,
        val createdResult: MyHostedRoom?,
        val createErr: String?,
        val joinLoading: Boolean,
        val joinErr: String?
    )
}
