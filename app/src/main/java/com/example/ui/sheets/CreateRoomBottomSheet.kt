package com.example.ui.sheets

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GameMode
import com.example.model.MyHostedRoom
import com.example.model.RoomVisibility
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.BrandPurpleDeep
import com.example.ui.theme.BrandPurplePill
import com.example.ui.theme.BrandPurpleSoft
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.PingPoor
import com.example.ui.theme.StatusOnlineBg
import com.example.ui.theme.StatusOnlineText
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateRoomBottomSheet(
    isLoading: Boolean,
    createdRoom: MyHostedRoom?,
    errorMessage: String?,
    isVoiceActive: Boolean = false,
    onCreateSubmit: (name: String, maxPlayers: Int, gameMode: GameMode, visibility: RoomVisibility, password: String?) -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: (MyHostedRoom) -> Unit,
    onEnableVoiceChat: () -> Unit = {},
    onLaunchMinecraft: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var roomName by remember { mutableStateOf("") }
    var maxPlayers by remember { mutableIntStateOf(8) }
    var selectedMode by remember { mutableStateOf(GameMode.SURVIVAL) }
    var selectedVisibility by remember { mutableStateOf(RoomVisibility.PUBLIC) }
    var usePassword by remember { mutableStateOf(false) }
    var roomPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = Dp.Unspecified,
        containerColor = CardSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        AnimatedContent(
            targetState = createdRoom,
            label = "createRoomStep"
        ) { result ->
            if (result == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "สร้างห้องเล่นด้วยกัน",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Minecraft PE 0.14 • ตั้งค่าห้องและรหัสผ่าน (ไม่บังคับ)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "ปิด")
                        }
                    }

                    // Room Name
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "ชื่อห้อง",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        OutlinedTextField(
                            value = roomName,
                            onValueChange = { if (it.length <= 40) roomName = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_room_name"),
                            placeholder = { Text("เช่น โลกเอาชีวิตรอด 0.14") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BrandPurple,
                                unfocusedBorderColor = CardBorder
                            )
                        )
                    }

                    // Max Players
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "จำนวนผู้เล่นสูงสุด",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = BrandPurpleSoft
                            ) {
                                Text(
                                    text = "$maxPlayers คน",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = BrandPurpleDeep,
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                        .testTag("text_create_max_players")
                                )
                            }
                        }
                        Slider(
                            value = maxPlayers.toFloat(),
                            onValueChange = { maxPlayers = it.roundToInt().coerceIn(2, 16) },
                            valueRange = 2f..16f,
                            steps = 13,
                            colors = SliderDefaults.colors(
                                thumbColor = BrandPurple,
                                activeTrackColor = BrandPurple
                            ),
                            modifier = Modifier.testTag("slider_create_max_players")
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
                                text = "16 คน",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }

                    // Game Mode
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "โหมดการเล่น",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GameMode.entries.forEach { mode ->
                                val selected = mode == selectedMode
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { selectedMode = mode }
                                        .testTag("mode_chip_${mode.name.lowercase()}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) BrandPurplePill else Color(0xFFF6F5FB),
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (selected) BrandPurple else CardBorder
                                    )
                                ) {
                                    Text(
                                        text = mode.labelTh,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) BrandPurpleDeep else TextSecondary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Room Type: Public / Private
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "ประเภทห้อง",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            VisibilityOptionCard(
                                icon = Icons.Rounded.Public,
                                title = "สาธารณะ",
                                subtitle = "แสดงในรายการออนไลน์",
                                selected = selectedVisibility == RoomVisibility.PUBLIC,
                                onClick = { selectedVisibility = RoomVisibility.PUBLIC },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vis_public")
                            )
                            VisibilityOptionCard(
                                icon = Icons.Rounded.Lock,
                                title = "ส่วนตัว",
                                subtitle = "เข้าด้วย Room ID เท่านั้น",
                                selected = selectedVisibility == RoomVisibility.PRIVATE,
                                onClick = { selectedVisibility = RoomVisibility.PRIVATE },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vis_private")
                            )
                        }
                    }

                    // Optional Server Password
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFF6F5FB),
                        border = BorderStroke(1.dp, if (usePassword) BrandPurple.copy(alpha = 0.4f) else CardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = BrandPurple,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ตั้งรหัสผ่านห้อง (ไม่บังคับ)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "ผู้เล่นต้องกรอกรหัสผ่านนี้ก่อนเข้าร่วม",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                Switch(
                                    checked = usePassword,
                                    onCheckedChange = { enabled ->
                                        usePassword = enabled
                                        if (!enabled) roomPassword = ""
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = BrandPurple
                                    ),
                                    modifier = Modifier.testTag("switch_create_room_password")
                                )
                            }

                            AnimatedVisibility(
                                visible = usePassword,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                OutlinedTextField(
                                    value = roomPassword,
                                    onValueChange = { if (it.length <= 64) roomPassword = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("input_create_room_password"),
                                    label = { Text("รหัสผ่านห้อง") },
                                    placeholder = { Text("กรอกรหัสผ่านที่ต้องการ") },
                                    singleLine = true,
                                    visualTransformation = if (showPassword) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { showPassword = !showPassword },
                                            modifier = Modifier.testTag("btn_toggle_create_password_visibility")
                                        ) {
                                            Icon(
                                                imageVector = if (showPassword) {
                                                    Icons.Rounded.VisibilityOff
                                                } else {
                                                    Icons.Rounded.Visibility
                                                },
                                                contentDescription = if (showPassword) "ซ่อนรหัสผ่าน" else "แสดงรหัสผ่าน",
                                                tint = TextSecondary
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = CardSurface,
                                        unfocusedContainerColor = CardSurface,
                                        focusedBorderColor = BrandPurple,
                                        unfocusedBorderColor = CardBorder
                                    )
                                )
                            }
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFEE2E2)
                        ) {
                            Text(
                                text = errorMessage,
                                color = PingPoor,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }

                    val passwordReady = !usePassword || roomPassword.trim().isNotEmpty()
                    Button(
                        onClick = {
                            val optionalPassword = if (usePassword) roomPassword.trim().ifBlank { null } else null
                            onCreateSubmit(roomName, maxPlayers, selectedMode, selectedVisibility, optionalPassword)
                        },
                        enabled = !isLoading && passwordReady,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPurple),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("btn_submit_create_room")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Text(
                                text = "สร้างห้อง",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                // Created Room Success View with Room ID + Copy & Share
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(StatusOnlineBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = StatusOnlineText,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Text(
                        text = "สร้างห้องสำเร็จแล้ว!",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "เปิดโลกใน Minecraft PE 0.14 บนเครื่องของคุณแล้วส่งรหัสห้องให้เพื่อนเข้าร่วมได้เลย",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = BrandPurpleSoft,
                        border = BorderStroke(1.dp, BrandPurple.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 18.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Room ID",
                                style = MaterialTheme.typography.labelMedium,
                                color = BrandPurpleDeep
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = result.roomId,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandPurpleDeep,
                                letterSpacing = 1.5.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${result.name} • ${result.visibility.labelTh}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            if (result.hasPassword) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = CardSurface
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = BrandPurple,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "ป้องกันด้วยรหัสผ่าน",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrandPurpleDeep,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onCopyCode(result.roomId) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_copy_created_code")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("คัดลอกรหัส")
                        }
                        OutlinedButton(
                            onClick = { onShareCode(result) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_share_created_code")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("แชร์รหัสห้อง")
                        }
                    }

                    OutlinedButton(
                        onClick = onEnableVoiceChat,
                        enabled = !isVoiceActive,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_enable_voice_after_create")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = if (isVoiceActive) StatusOnlineText else BrandPurple
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isVoiceActive) "ไมค์แชทในเกมเปิดอยู่แล้ว" else "เปิดไมค์แชทในเกม",
                            fontWeight = FontWeight.SemiBold,
                            color = if (isVoiceActive) StatusOnlineText else BrandPurpleDeep
                        )
                    }

                    Button(
                        onClick = {
                            onLaunchMinecraft()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPurple),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("btn_open_mcpe_after_create")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("เปิด Minecraft PE 0.14", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun VisibilityOptionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) BrandPurpleSoft else Color(0xFFF6F5FB),
        border = BorderStroke(1.5.dp, if (selected) BrandPurple else CardBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) BrandPurple else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) BrandPurpleDeep else TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}
