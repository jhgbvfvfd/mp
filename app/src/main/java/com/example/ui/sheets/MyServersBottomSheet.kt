package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.MyHostedRoom
import com.example.model.RoomVisibility
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.BrandPurpleDeep
import com.example.ui.theme.BrandPurpleSoft
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.PingPoor
import com.example.ui.theme.StatusOnlineBg
import com.example.ui.theme.StatusOnlineText
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.StatusWarningText
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyServersBottomSheet(
    hostedRooms: List<MyHostedRoom>,
    onCopyCode: (String) -> Unit,
    onShareCode: (MyHostedRoom) -> Unit,
    onRenameRoom: (MyHostedRoom, String) -> Unit,
    onUpdateMaxPlayers: (MyHostedRoom, Int) -> Unit,
    onUpdateRoomPassword: (MyHostedRoom, String?, Boolean) -> Unit,
    onToggleVisibility: (MyHostedRoom) -> Unit,
    onToggleOpen: (MyHostedRoom, Boolean) -> Unit,
    onKickPlayer: (MyHostedRoom, String) -> Unit,
    onDeleteRoom: (MyHostedRoom) -> Unit,
    onCreateNewRoom: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var renameTarget by remember { mutableStateOf<MyHostedRoom?>(null) }
    var renameText by remember { mutableStateOf("") }
    var passwordTarget by remember { mutableStateOf<MyHostedRoom?>(null) }
    var passwordInput by remember { mutableStateOf("") }
    var showPasswordInput by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = Dp.Unspecified,
        containerColor = CardSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Dns, contentDescription = null, tint = BrandPurple)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "เซิร์ฟเวอร์ของฉัน",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "จัดการห้องที่สร้าง รายชื่อผู้เล่น และสถานะโฮสต์",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "ปิด")
                }
            }

            Spacer(Modifier.height(12.dp))

            if (hostedRooms.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFFF6F5FB),
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "คุณยังไม่ได้สร้างห้อง",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "สร้างห้องของคุณเองเพื่อรับ Room ID และชวนเพื่อนมาเล่นด้วยกัน",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Button(
                            onClick = {
                                onDismiss()
                                onCreateNewRoom()
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPurple)
                        ) {
                            Text("สร้างห้องใหม่")
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(hostedRooms, key = { it.roomId }) { room ->
                        HostedRoomManagementCard(
                            room = room,
                            onCopyCode = { onCopyCode(room.roomId) },
                            onShareCode = { onShareCode(room) },
                            onRenameClick = {
                                renameTarget = room
                                renameText = room.name
                            },
                            onUpdateMaxPlayers = { maxPlayers ->
                                onUpdateMaxPlayers(room, maxPlayers)
                            },
                            onPasswordClick = {
                                passwordTarget = room
                                passwordInput = ""
                                showPasswordInput = false
                            },
                            onToggleVisibility = { onToggleVisibility(room) },
                            onToggleOpen = { open -> onToggleOpen(room, open) },
                            onKickPlayer = { playerId -> onKickPlayer(room, playerId) },
                            onDeleteRoom = { onDeleteRoom(room) }
                        )
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("เปลี่ยนชื่อห้อง") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { if (it.length <= 40) renameText = it },
                    singleLine = true,
                    label = { Text("ชื่อห้องใหม่") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameRoom(target, renameText)
                        renameTarget = null
                    }
                ) {
                    Text("บันทึก", color = BrandPurple, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("ยกเลิก")
                }
            }
        )
    }

    passwordTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { passwordTarget = null },
            containerColor = CardSurface,
            title = {
                Text(
                    text = if (target.hasPassword) "จัดการรหัสผ่านห้อง" else "ตั้งรหัสผ่านห้อง",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (target.hasPassword) {
                            "ตั้งรหัสผ่านใหม่สำหรับห้อง \"${target.name}\" หรือลบรหัสผ่านออก"
                        } else {
                            "ตั้งรหัสผ่านสำหรับห้อง \"${target.name}\" เพื่อให้ผู้เล่นกรอกก่อนเข้าร่วม"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { if (it.length <= 64) passwordInput = it },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_host_room_password"),
                        label = { Text("รหัสผ่านใหม่") },
                        visualTransformation = if (showPasswordInput) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showPasswordInput = !showPasswordInput }) {
                                Icon(
                                    imageVector = if (showPasswordInput) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPasswordInput) "ซ่อนรหัสผ่าน" else "แสดงรหัสผ่าน"
                                )
                            }
                        }
                    )
                    if (target.hasPassword) {
                        OutlinedButton(
                            onClick = {
                                onUpdateRoomPassword(target, null, true)
                                passwordTarget = null
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_clear_host_password")
                        ) {
                            Text("ลบรหัสผ่านออก", color = PingPoor, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = passwordInput.trim().isNotEmpty(),
                    onClick = {
                        onUpdateRoomPassword(target, passwordInput.trim(), false)
                        passwordTarget = null
                    },
                    modifier = Modifier.testTag("btn_save_host_password")
                ) {
                    Text("บันทึก", color = BrandPurple, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { passwordTarget = null }) {
                    Text("ยกเลิก")
                }
            }
        )
    }
}

@Composable
private fun HostedRoomManagementCard(
    room: MyHostedRoom,
    onCopyCode: () -> Unit,
    onShareCode: () -> Unit,
    onRenameClick: () -> Unit,
    onUpdateMaxPlayers: (Int) -> Unit,
    onPasswordClick: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleOpen: (Boolean) -> Unit,
    onKickPlayer: (String) -> Unit,
    onDeleteRoom: () -> Unit
) {
    var draftMaxPlayers by remember(room.roomId, room.maxPlayers) { mutableIntStateOf(room.maxPlayers) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFFAF9FE),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = room.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = onRenameClick,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "เปลี่ยนชื่อห้อง",
                                tint = BrandPurple,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append("Room ID: ${room.roomId} • ${room.currentPlayers}/${room.maxPlayers} คน")
                            if (room.hasPassword) append(" • มีรหัสผ่าน")
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = BrandPurpleDeep
                    )
                }

                Switch(
                    checked = room.isOpen,
                    onCheckedChange = onToggleOpen,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = BrandPurple
                    ),
                    modifier = Modifier.testTag("switch_room_open_${room.roomId}")
                )
            }

            // Host Status Badge
            val (badgeBg, badgeTextColor, hostStatusText) = when {
                !room.isOpen -> Triple(Color(0xFFF3F4F6), TextSecondary, "สถานะโฮสต์: ปิดห้องชั่วคราว")
                room.isLocalWorldLive && room.isOnlineOnBackend ->
                    Triple(StatusOnlineBg, StatusOnlineText, "สถานะโฮสต์: โลก Minecraft PE 0.14 ออนไลน์พร้อมเล่น")
                room.isOnlineOnBackend ->
                    Triple(StatusWarningBg, StatusWarningText, "สถานะโฮสต์: ห้องเปิดอยู่ • กรุณาเข้าโลกใน Minecraft PE 0.14")
                else ->
                    Triple(StatusWarningBg, StatusWarningText, "สถานะโฮสต์: กำลังซิงค์กับเซิร์ฟเวอร์")
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = badgeBg
            ) {
                Text(
                    text = hostStatusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = badgeTextColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            // Quick Actions: Copy, Share, Toggle Public/Private, Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyCode,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("คัดลอก", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onShareCode,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("แชร์", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onToggleVisibility,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (room.visibility == RoomVisibility.PUBLIC) Icons.Rounded.Public else Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(room.visibility.labelTh, style = MaterialTheme.typography.labelMedium)
                }
            }

            // Max Players Slider Configuration
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "จำนวนผู้เล่นสูงสุด",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = BrandPurpleSoft
                            ) {
                                Text(
                                    text = "$draftMaxPlayers คน",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BrandPurpleDeep,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 3.dp)
                                        .testTag("text_host_max_players_${room.roomId}")
                                )
                            }
                            if (draftMaxPlayers != room.maxPlayers) {
                                TextButton(
                                    onClick = { onUpdateMaxPlayers(draftMaxPlayers) },
                                    modifier = Modifier.testTag("btn_save_host_max_players_${room.roomId}")
                                ) {
                                    Text(
                                        text = "บันทึก",
                                        color = BrandPurple,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    Slider(
                        value = draftMaxPlayers.toFloat(),
                        onValueChange = { draftMaxPlayers = it.roundToInt().coerceIn(2, 16) },
                        onValueChangeFinished = {
                            if (draftMaxPlayers != room.maxPlayers) {
                                onUpdateMaxPlayers(draftMaxPlayers)
                            }
                        },
                        valueRange = 2f..16f,
                        steps = 13,
                        colors = SliderDefaults.colors(
                            thumbColor = BrandPurple,
                            activeTrackColor = BrandPurple
                        ),
                        modifier = Modifier.testTag("slider_host_max_players_${room.roomId}")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "2 คน",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "ออนไลน์อยู่ ${room.currentPlayers}/${draftMaxPlayers} คน",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "16 คน",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Players list with Kick support
            HorizontalDivider(color = CardBorder)
            Text(
                text = "ผู้เล่นในห้อง (${room.players.size})",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )

            if (room.players.isEmpty()) {
                Text(
                    text = "ยังไม่มีผู้เล่นเชื่อมต่อในขณะนี้",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                room.players.forEach { player ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (player.isHost) "${player.playerName} (โฮสต์)" else player.playerName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (!player.isHost) {
                            TextButton(
                                onClick = { onKickPlayer(player.playerId) },
                                modifier = Modifier.testTag("btn_kick_${player.playerId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonRemove,
                                    contentDescription = "เตะผู้เล่น",
                                    tint = PingPoor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("เตะ", color = PingPoor, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onPasswordClick,
                    modifier = Modifier.testTag("btn_manage_password_${room.roomId}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = BrandPurple,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (room.hasPassword) "เปลี่ยน/ลบรหัสผ่าน" else "ตั้งรหัสผ่าน",
                        color = BrandPurple,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                TextButton(onClick = onDeleteRoom) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = PingPoor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("ปิดและลบห้อง", color = PingPoor, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
