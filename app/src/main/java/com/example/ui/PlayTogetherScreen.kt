package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.MyHostedRoom
import com.example.ui.components.ActiveSessionBanner
import com.example.ui.components.EmptyRoomsStateCard
import com.example.ui.components.FavoritesSection
import com.example.ui.components.HeroBannerCard
import com.example.ui.components.QuickActionsRow
import com.example.ui.components.ServerRoomCard
import com.example.ui.components.ServerSectionHeader
import com.example.ui.components.TopHeaderBar
import com.example.ui.sheets.CreateRoomBottomSheet
import com.example.ui.sheets.FilterOptionsBottomSheet
import com.example.ui.sheets.JoinByCodeBottomSheet
import com.example.ui.sheets.MyServersBottomSheet
import com.example.ui.sheets.PlayHistoryBottomSheet
import com.example.ui.sheets.ProfileEditDialog
import com.example.ui.sheets.RoomPasswordDialog
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BrandPurplePill
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.launch

@Composable
fun PlayTogetherScreen(
    viewModel: PlayTogetherViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val searchFocusRequester = remember { FocusRequester() }
    val coroutineScope = rememberCoroutineScope()

    var showCreateSheet by remember { mutableStateOf(false) }
    var showJoinCodeSheet by remember { mutableStateOf(false) }
    var showMyServersSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var favoritesExpanded by remember { mutableStateOf(true) }

    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        pendingNotificationAction?.invoke()
        pendingNotificationAction = null
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceChat()
        } else {
            viewModel.onMicPermissionDenied()
        }
    }

    fun runWithMicrophonePermission() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.startVoiceChat()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                action()
            } else {
                pendingNotificationAction = action
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            action()
        }
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToast()
        }
    }

    LaunchedEffect(state.isRelayDisconnected) {
        if (state.isRelayDisconnected) {
            val result = snackbarHostState.showSnackbar(
                message = "การเชื่อมต่อเซิร์ฟเวอร์เล่นด้วยกันขาดหาย",
                actionLabel = "ลองใหม่",
                withDismissAction = true,
                duration = SnackbarDuration.Indefinite
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.retryRelayConnection()
            }
        } else {
            snackbarHostState.currentSnackbarData?.let { current ->
                if (current.visuals.actionLabel == "ลองใหม่") {
                    current.dismiss()
                }
            }
        }
    }

    Scaffold(
        containerColor = AppBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
                snackbar = { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = TextPrimary,
                        contentColor = Color.White,
                        actionColor = BrandPurplePill,
                        dismissActionContentColor = Color.White.copy(alpha = 0.7f)
                    )
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWideScreen = maxWidth >= 640.dp

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1040.dp)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "header") {
                    TopHeaderBar(
                        profile = state.userProfile,
                        onJoinCodeClick = {
                            viewModel.resetJoinCodeState()
                            showJoinCodeSheet = true
                        },
                        onSearchClick = {
                            coroutineScope.launch {
                                listState.animateScrollToItem(5)
                                runCatching { searchFocusRequester.requestFocus() }
                            }
                        },
                        onFilterClick = { showFilterSheet = true },
                        onProfileClick = { showProfileDialog = true }
                    )
                }

                item(key = "active_session") {
                    ActiveSessionBanner(
                        session = state.activeSession,
                        voiceState = state.voiceChat,
                        onLaunchMinecraft = viewModel::launchMinecraft,
                        onStopSession = viewModel::stopActiveSession,
                        onStartVoiceChat = { runWithMicrophonePermission() },
                        onToggleMic = viewModel::toggleVoiceMic,
                        onToggleSpeaker = viewModel::toggleVoiceSpeaker,
                        onStopVoiceChat = viewModel::stopVoiceChat
                    )
                }

                item(key = "hero_banner") {
                    HeroBannerCard()
                }

                item(key = "quick_actions") {
                    QuickActionsRow(
                        onCreateRoomClick = {
                            viewModel.resetCreateRoomState()
                            showCreateSheet = true
                        },
                        onMyServersClick = {
                            viewModel.refreshMyHostedRooms()
                            showMyServersSheet = true
                        },
                        onJoinByCodeClick = {
                            viewModel.resetJoinCodeState()
                            showJoinCodeSheet = true
                        },
                        onHistoryClick = { showHistorySheet = true }
                    )
                }

                item(key = "favorites_section") {
                    FavoritesSection(
                        favorites = state.favoriteServers,
                        expanded = favoritesExpanded,
                        onToggleExpanded = { favoritesExpanded = !favoritesExpanded },
                        onJoinLiveRoom = { room ->
                            runWithNotificationPermission {
                                viewModel.joinRoom(room)
                            }
                        },
                        onJoinOfflineByCode = { roomId ->
                            runWithNotificationPermission {
                                viewModel.joinByRoomCode(roomId) {}
                            }
                        },
                        onToggleFavoriteLive = { room -> viewModel.toggleFavorite(room) },
                        onRemoveFavoriteById = { roomId -> viewModel.removeFavorite(roomId) }
                    )
                }

                item(key = "server_section_header") {
                    Spacer(Modifier.height(2.dp))
                    ServerSectionHeader(
                        openCount = state.totalOpenCount,
                        searchQuery = state.searchQuery,
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onClearSearch = { viewModel.updateSearchQuery("") },
                        searchBarModifier = Modifier.focusRequester(searchFocusRequester),
                        selectedTab = state.selectedTab,
                        onTabSelected = viewModel::selectTab,
                        isRefreshing = state.isRefreshing,
                        onRefreshClick = viewModel::refreshRooms
                    )
                }

                if (state.filteredRooms.isEmpty()) {
                    item(key = "empty_state") {
                        EmptyRoomsStateCard(
                            backendState = state.backendState,
                            searchQuery = state.searchQuery,
                            onClearSearchClick = { viewModel.updateSearchQuery("") },
                            onCreateRoomClick = {
                                viewModel.resetCreateRoomState()
                                showCreateSheet = true
                            },
                            onJoinByCodeClick = {
                                viewModel.resetJoinCodeState()
                                showJoinCodeSheet = true
                            },
                            onRefreshClick = viewModel::refreshRooms
                        )
                    }
                } else if (isWideScreen) {
                    val chunked = state.filteredRooms.chunked(2)
                    items(chunked, key = { pair -> pair.joinToString("_") { it.roomId } }) { rowRooms ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowRooms.forEach { room ->
                                Box(modifier = Modifier.weight(1f)) {
                                    ServerRoomCard(
                                        room = room,
                                        isFavorite = state.favoriteRoomIds.contains(room.roomId),
                                        onToggleFavorite = { viewModel.toggleFavorite(room) },
                                        onJoinClick = {
                                            runWithNotificationPermission {
                                                viewModel.joinRoom(room)
                                            }
                                        }
                                    )
                                }
                            }
                            if (rowRooms.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(state.filteredRooms, key = { it.roomId }) { room ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            ServerRoomCard(
                                room = room,
                                isFavorite = state.favoriteRoomIds.contains(room.roomId),
                                onToggleFavorite = { viewModel.toggleFavorite(room) },
                                onJoinClick = {
                                    runWithNotificationPermission {
                                        viewModel.joinRoom(room)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateRoomBottomSheet(
            isLoading = state.createRoomLoading,
            createdRoom = state.createdRoomResult,
            errorMessage = state.createRoomError,
            isVoiceActive = state.voiceChat.isActive,
            onCreateSubmit = { name, maxPlayers, mode, visibility, password ->
                runWithNotificationPermission {
                    viewModel.createRoom(name, maxPlayers, mode, visibility, password)
                }
            },
            onCopyCode = { code ->
                copyRoomCode(context, code)
                viewModel.consumeToast()
            },
            onShareCode = { room -> shareRoomCode(context, room) },
            onEnableVoiceChat = { runWithMicrophonePermission() },
            onLaunchMinecraft = viewModel::launchMinecraft,
            onDismiss = {
                showCreateSheet = false
                viewModel.resetCreateRoomState()
            }
        )
    }

    if (showJoinCodeSheet) {
        JoinByCodeBottomSheet(
            isLoading = state.joinCodeLoading,
            errorMessage = state.joinCodeError,
            onJoinSubmit = { code ->
                runWithNotificationPermission {
                    viewModel.joinByRoomCode(code) {
                        showJoinCodeSheet = false
                    }
                }
            },
            onDismiss = {
                showJoinCodeSheet = false
                viewModel.resetJoinCodeState()
            }
        )
    }

    if (showMyServersSheet) {
        MyServersBottomSheet(
            hostedRooms = state.myHostedRooms,
            onCopyCode = { code -> copyRoomCode(context, code) },
            onShareCode = { room -> shareRoomCode(context, room) },
            onRenameRoom = viewModel::renameHostedRoom,
            onUpdateMaxPlayers = viewModel::updateHostedRoomMaxPlayers,
            onUpdateRoomPassword = viewModel::updateHostedRoomPassword,
            onToggleVisibility = viewModel::toggleHostedRoomVisibility,
            onToggleOpen = { room, open ->
                runWithNotificationPermission {
                    viewModel.toggleHostedRoomOpen(room, open)
                }
            },
            onKickPlayer = viewModel::kickPlayerFromRoom,
            onDeleteRoom = viewModel::deleteHostedRoom,
            onCreateNewRoom = {
                viewModel.resetCreateRoomState()
                showCreateSheet = true
            },
            onDismiss = { showMyServersSheet = false }
        )
    }

    if (showHistorySheet) {
        PlayHistoryBottomSheet(
            history = state.playHistory,
            onRejoinByCode = { code ->
                runWithNotificationPermission {
                    viewModel.joinByRoomCode(code) {
                        showHistorySheet = false
                    }
                }
            },
            onClearHistory = viewModel::clearPlayHistory,
            onDismiss = { showHistorySheet = false }
        )
    }

    if (showFilterSheet) {
        FilterOptionsBottomSheet(
            favoritesOnly = state.favoritesOnly,
            hideFullRooms = state.hideFullRooms,
            sortOption = state.sortOption,
            onApply = viewModel::updateFilterOptions,
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showProfileDialog) {
        ProfileEditDialog(
            currentName = state.userProfile.playerName,
            onSaveName = viewModel::updateProfileName,
            onDismiss = { showProfileDialog = false }
        )
    }

    state.passwordPrompt?.let { prompt ->
        RoomPasswordDialog(
            prompt = prompt,
            onSubmitPassword = viewModel::submitRoomPassword,
            onDismiss = viewModel::dismissPasswordPrompt
        )
    }
}

private fun copyRoomCode(context: Context, roomId: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Room ID", roomId))
}

private fun shareRoomCode(context: Context, room: MyHostedRoom) {
    val shareText = "มาเล่น Minecraft PE 0.14 ด้วยกัน!\nห้อง: ${room.name}\nรหัสห้อง (Room ID): ${room.roomId}"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "แชร์รหัสห้อง"))
}
