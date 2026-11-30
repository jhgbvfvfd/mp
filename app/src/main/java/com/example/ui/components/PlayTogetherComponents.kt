package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ActiveSession
import com.example.model.BackendConnectionState
import com.example.model.FavoriteServerEntry
import com.example.model.MultiplayerRoom
import com.example.model.PingQuality
import com.example.model.RoomFilterTab
import com.example.model.UserProfile
import com.example.model.VoiceChatState
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.BrandPurpleDark
import com.example.ui.theme.BrandPurpleDeep
import com.example.ui.theme.BrandPurplePill
import com.example.ui.theme.BrandPurpleSoft
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CrownGold
import com.example.ui.theme.FullButtonBg
import com.example.ui.theme.FullButtonText
import com.example.ui.theme.PingGood
import com.example.ui.theme.PingGoodBg
import com.example.ui.theme.PingMedium
import com.example.ui.theme.PingMediumBg
import com.example.ui.theme.PingMediumDot
import com.example.ui.theme.PingPoor
import com.example.ui.theme.PingPoorBg
import com.example.ui.theme.StarYellow
import com.example.ui.theme.StatusOnlineBg
import com.example.ui.theme.StatusOnlineText
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TopHeaderBar(
    profile: UserProfile,
    onJoinCodeClick: () -> Unit,
    onSearchClick: () -> Unit,
    onFilterClick: () -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.subtitle_mcpe),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // [123] Room Code Quick Join Button
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onJoinCodeClick)
                    .padding(6.dp)
                    .testTag("btn_join_code_header"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .background(TextPrimary, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "123",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            IconButton(
                onClick = onSearchClick,
                modifier = Modifier.testTag("btn_search")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    tint = TextPrimary
                )
            }

            IconButton(
                onClick = onFilterClick,
                modifier = Modifier.testTag("btn_filter_sheet")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = stringResource(R.string.cd_filter),
                    tint = TextPrimary
                )
            }

            // Profile Avatar with purple ring + verified check badge
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onProfileClick)
                    .testTag("btn_profile"),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_avatar_default_1796054029138),
                    contentDescription = stringResource(R.string.cd_profile),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(2.dp, BrandPurple, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = BrandPurple,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
fun ServerBrowserSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag("input_search_rooms"),
        placeholder = {
            Text(
                text = "ค้นหาชื่อห้อง หรือชื่อเจ้าของห้อง...",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.cd_search),
                tint = BrandPurple
            )
        },
        trailingIcon = {
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                IconButton(
                    onClick = onClearClick,
                    modifier = Modifier.testTag("btn_clear_search")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "ล้างคำค้นหา",
                        tint = TextSecondary
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = CardSurface,
            unfocusedContainerColor = CardSurface,
            focusedBorderColor = BrandPurple,
            unfocusedBorderColor = CardBorder
        )
    )
}

@Composable
fun ActiveSessionBanner(
    session: ActiveSession?,
    voiceState: VoiceChatState = VoiceChatState(),
    onLaunchMinecraft: () -> Unit,
    onStopSession: () -> Unit,
    onStartVoiceChat: () -> Unit = {},
    onToggleMic: () -> Unit = {},
    onToggleSpeaker: () -> Unit = {},
    onStopVoiceChat: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = session != null,
        enter = expandVertically(spring()) + fadeIn(),
        exit = shrinkVertically(spring()) + fadeOut(),
        modifier = modifier
    ) {
        if (session != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, StatusOnlineText.copy(alpha = 0.28f)),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StatusOnlineBg)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (session.isHosting) {
                                    "กำลังเปิดห้อง • ${session.roomId}"
                                } else {
                                    "เชื่อมต่อห้อง • ${session.roomId}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = StatusOnlineText,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = session.statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = onLaunchMinecraft,
                            modifier = Modifier.testTag("btn_banner_open_mcpe")
                        ) {
                            Text("เปิดเกม", color = BrandPurpleDeep, fontWeight = FontWeight.Bold)
                        }
                        TextButton(
                            onClick = onStopSession,
                            modifier = Modifier.testTag("btn_banner_stop_session")
                        ) {
                            Text("หยุด", color = PingPoor, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    HorizontalDivider(color = CardBorder)

                    // In-game Voice Chat Controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("voice_chat_panel"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!voiceState.isActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(BrandPurpleSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = BrandPurple,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ไมค์แชทในเกม",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "เปิดไมค์คุยกับเพื่อนระหว่างเล่นได้ทันที",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Button(
                                    onClick = onStartVoiceChat,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandPurple),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("btn_start_voice_chat")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("เปิดไมค์", fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                voiceState.isMicMuted -> PingPoor
                                                voiceState.isSelfSpeaking -> StatusOnlineText
                                                else -> BrandPurple
                                            }
                                        )
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (voiceState.isMicMuted) {
                                        "ไมค์แชท • ปิดเสียงไมค์อยู่"
                                    } else {
                                        "ไมค์แชทออนไลน์"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = BrandPurpleSoft
                                ) {
                                    Text(
                                        text = "${voiceState.participants.size.coerceAtLeast(1)} คน",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandPurpleDeep,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onToggleMic,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (voiceState.isMicMuted) Color(0xFFF3F4F6) else BrandPurple,
                                        contentColor = if (voiceState.isMicMuted) TextPrimary else Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("btn_toggle_voice_mic")
                                ) {
                                    Icon(
                                        imageVector = if (voiceState.isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (voiceState.isMicMuted) "ปิดไมค์อยู่" else "ไมค์เปิด",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                OutlinedButton(
                                    onClick = onToggleSpeaker,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("btn_toggle_voice_speaker")
                                ) {
                                    Icon(
                                        imageVector = if (voiceState.isSpeakerOn) {
                                            Icons.AutoMirrored.Rounded.VolumeUp
                                        } else {
                                            Icons.Rounded.Hearing
                                        },
                                        contentDescription = null,
                                        tint = BrandPurple,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (voiceState.isSpeakerOn) "ลำโพง" else "หูฟัง",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BrandPurpleDeep,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                OutlinedButton(
                                    onClick = onStopVoiceChat,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, PingPoor.copy(alpha = 0.4f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("btn_stop_voice_chat")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CallEnd,
                                        contentDescription = "ออกจากแชทเสียง",
                                        tint = PingPoor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (voiceState.participants.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("voice_participants_row")
                                ) {
                                    items(voiceState.participants, key = { it.playerId }) { participant ->
                                        val pillBg = when {
                                            participant.isSpeaking -> StatusOnlineBg
                                            participant.isMuted -> Color(0xFFF3F4F6)
                                            else -> BrandPurpleSoft
                                        }
                                        val pillBorder = if (participant.isSpeaking) {
                                            BorderStroke(1.2.dp, StatusOnlineText)
                                        } else {
                                            null
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = pillBg,
                                            border = pillBorder
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = if (participant.isMuted) {
                                                        Icons.Rounded.MicOff
                                                    } else {
                                                        Icons.Rounded.Mic
                                                    },
                                                    contentDescription = null,
                                                    tint = when {
                                                        participant.isMuted -> TextSecondary
                                                        participant.isSpeaking -> StatusOnlineText
                                                        else -> BrandPurple
                                                    },
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = if (participant.isSelf) {
                                                        "${participant.playerName} (คุณ)"
                                                    } else {
                                                        participant.playerName
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextPrimary,
                                                    fontWeight = if (participant.isSpeaking) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!voiceState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = voiceState.errorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = PingPoor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HeroBannerCard(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(136.dp),
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 4.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_banner_1796054027888),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xD93B1D7A),
                                Color(0x994C1D95),
                                Color(0x1A2E1065)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0x668B5CF6)
                ) {
                    Text(
                        text = stringResource(R.string.banner_badge),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                Column {
                    Text(
                        text = stringResource(R.string.banner_title),
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.banner_subtitle),
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
fun QuickActionsRow(
    onCreateRoomClick: () -> Unit,
    onMyServersClick: () -> Unit,
    onJoinByCodeClick: () -> Unit,
    onHistoryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QuickActionTile(
            icon = Icons.Rounded.Add,
            label = stringResource(R.string.action_create_room),
            onClick = onCreateRoomClick,
            modifier = Modifier
                .weight(1f)
                .testTag("action_create_room")
        )
        QuickActionTile(
            icon = Icons.Rounded.Dns,
            label = stringResource(R.string.action_my_servers),
            onClick = onMyServersClick,
            modifier = Modifier
                .weight(1f)
                .testTag("action_my_servers")
        )
        QuickActionTile(
            icon = Icons.Rounded.Groups,
            label = stringResource(R.string.action_join_by_code),
            onClick = onJoinByCodeClick,
            modifier = Modifier
                .weight(1f)
                .testTag("action_join_by_code")
        )
        QuickActionTile(
            icon = Icons.Rounded.History,
            label = stringResource(R.string.action_play_history),
            onClick = onHistoryClick,
            modifier = Modifier
                .weight(1f)
                .testTag("action_play_history")
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(),
        label = "quickActionScale"
    )

    Surface(
        modifier = modifier
            .scale(scale)
            .height(84.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            ),
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = BrandPurple,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ServerSectionHeader(
    openCount: Int,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    searchBarModifier: Modifier = Modifier,
    selectedTab: RoomFilterTab,
    onTabSelected: (RoomFilterTab) -> Unit,
    isRefreshing: Boolean,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.SportsEsports,
                contentDescription = null,
                tint = BrandPurple,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.section_open_rooms),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = BrandPurplePill
            ) {
                Text(
                    text = openCount.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandPurpleDeep,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onRefreshClick,
                enabled = !isRefreshing,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("btn_refresh_rooms")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "รีเฟรชรายการห้อง",
                    tint = BrandPurple,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        ServerBrowserSearchBar(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            onClearClick = onClearSearch,
            modifier = searchBarModifier
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoomFilterTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) BrandPurplePill else Color.Transparent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable { onTabSelected(tab) }
                        .testTag("filter_tab_${tab.name.lowercase()}")
                ) {
                    Text(
                        text = tab.labelTh,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) BrandPurpleDeep else TextSecondary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FavoritesSection(
    favorites: List<FavoriteServerEntry>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onJoinLiveRoom: (MultiplayerRoom) -> Unit,
    onJoinOfflineByCode: (String) -> Unit,
    onToggleFavoriteLive: (MultiplayerRoom) -> Unit,
    onRemoveFavoriteById: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("favorites_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleExpanded)
                .padding(vertical = 4.dp)
                .testTag("btn_toggle_favorites_section"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = StarYellow,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "รายการโปรด",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFFFEF3C7)
            ) {
                Text(
                    text = favorites.size.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFB45309),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "ย่อรายการโปรด" else "ขยายรายการโปรด",
                tint = TextSecondary
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(spring()) + fadeIn(),
            exit = shrinkVertically(spring()) + fadeOut()
        ) {
            if (favorites.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StarOutline,
                            contentDescription = null,
                            tint = StarYellow,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "แตะไอคอนดาวที่การ์ดห้องเพื่อบันทึกเซิร์ฟเวอร์ไว้เข้าเล่นอย่างรวดเร็ว",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    favorites.forEach { fav ->
                        val live = fav.liveRoom
                        if (live != null) {
                            ServerRoomCard(
                                room = live,
                                isFavorite = true,
                                onToggleFavorite = { onToggleFavoriteLive(live) },
                                onJoinClick = { onJoinLiveRoom(live) }
                            )
                        } else {
                            OfflineFavoriteRoomCard(
                                entry = fav,
                                onRemoveFavorite = { onRemoveFavoriteById(fav.roomId) },
                                onRetryJoin = { onJoinOfflineByCode(fav.roomId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineFavoriteRoomCard(
    entry: FavoriteServerEntry,
    onRemoveFavorite: () -> Unit,
    onRetryJoin: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("favorite_offline_${entry.roomId}"),
        shape = RoundedCornerShape(18.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_grass_block_1796054028785),
                contentDescription = stringResource(R.string.cd_room_thumbnail),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF4F3FA))
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.roomName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onRemoveFavorite)
                            .testTag("btn_unfav_${entry.roomId}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = stringResource(R.string.cd_favorite),
                            tint = StarYellow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = "เจ้าของ: ${entry.ownerName} • ${entry.roomId}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFF1F0F6)
                        ) {
                            Text(
                                text = "ออฟไลน์",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "0/${entry.maxPlayers}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    TextButton(
                        onClick = onRetryJoin,
                        modifier = Modifier.testTag("btn_join_fav_${entry.roomId}")
                    ) {
                        Text(
                            text = "เชื่อมต่อ",
                            color = BrandPurple,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ServerRoomCard(
    room: MultiplayerRoom,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onJoinClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pingQuality = PingQuality.fromLatency(room.pingMs)
    val (pingTextColor, pingDotColor, pingPillBg) = when (pingQuality) {
        PingQuality.GOOD -> Triple(PingGood, PingGood, PingGoodBg)
        PingQuality.MODERATE -> Triple(PingMedium, PingMediumDot, PingMediumBg)
        PingQuality.POOR -> Triple(PingPoor, PingPoor, PingPoorBg)
        PingQuality.UNKNOWN -> Triple(TextSecondary, TextSecondary.copy(alpha = 0.6f), Color(0xFFF1F0F6))
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Room Thumbnail
            Image(
                painter = painterResource(id = R.drawable.img_grass_block_1796054028785),
                contentDescription = stringResource(R.string.cd_room_thumbnail),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF4F3FA))
            )

            Spacer(Modifier.width(12.dp))

            // Middle Metadata
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = room.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (room.hasPassword) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "ห้องมีรหัสผ่าน",
                            tint = BrandPurple,
                            modifier = Modifier
                                .size(15.dp)
                                .testTag("icon_locked_${room.roomId}")
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = room.version,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleFavorite)
                            .testTag("btn_fav_${room.roomId}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = stringResource(R.string.cd_favorite),
                            tint = if (isFavorite) StarYellow else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Owner row
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = CrownGold,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.owner_prefix, room.ownerName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Bottom metrics + Join button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .testTag("capacity_${room.roomId}")
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "ผู้เล่น ${room.currentPlayers} จากสูงสุด ${room.maxPlayers} คน"
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = if (room.isFull) PingPoor else TextPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "${room.currentPlayers}/${room.maxPlayers}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (room.isFull) PingPoor else TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        val latencyText = room.pingMs?.let { "${it} ms" } ?: "-- ms"
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = pingPillBg,
                            modifier = Modifier
                                .testTag("ping_indicator_${room.roomId}")
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "ความหน่วง $latencyText สัญญาณ${pingQuality.labelTh}"
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Wifi,
                                    contentDescription = null,
                                    tint = pingTextColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(pingDotColor)
                                        .testTag("ping_dot_${room.roomId}")
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = latencyText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = pingTextColor,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = BrandPurpleSoft
                        ) {
                            Text(
                                text = room.gameMode.labelTh,
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandPurpleDeep,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    // Join / Full button
                    Button(
                        onClick = onJoinClick,
                        enabled = !room.isFull,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandPurple,
                            contentColor = Color.White,
                            disabledContainerColor = FullButtonBg,
                            disabledContentColor = FullButtonText
                        ),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("btn_join_${room.roomId}")
                    ) {
                        if (room.isFull) {
                            Text(
                                text = stringResource(R.string.btn_full),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.btn_join),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyRoomsStateCard(
    backendState: BackendConnectionState,
    searchQuery: String,
    onClearSearchClick: () -> Unit,
    onCreateRoomClick: () -> Unit,
    onJoinByCodeClick: () -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasActiveSearch = searchQuery.isNotBlank()
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(BrandPurpleSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasActiveSearch) Icons.Rounded.Search else Icons.Rounded.SportsEsports,
                    contentDescription = null,
                    tint = BrandPurple,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (hasActiveSearch) {
                    "ไม่พบห้องที่ตรงกับ \"$searchQuery\""
                } else {
                    when (backendState) {
                        BackendConnectionState.NOT_CONFIGURED -> "ยังไม่มีห้องออนไลน์ที่กำลังเปิดอยู่"
                        BackendConnectionState.OFFLINE -> "ไม่สามารถเชื่อมต่อรายการห้องออนไลน์ได้"
                        BackendConnectionState.CONNECTING -> "กำลังค้นหาห้องที่เปิดอยู่..."
                        BackendConnectionState.CONNECTED -> "ยังไม่มีห้องที่เปิดอยู่ในขณะนี้"
                    }
                },
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (hasActiveSearch) {
                    "ลองค้นหาด้วยชื่อห้องหรือชื่อเจ้าของห้องอื่น หรือกดล้างคำค้นหา"
                } else {
                    when (backendState) {
                        BackendConnectionState.NOT_CONFIGURED ->
                            "ระบบกำลังสแกนห้องบนเครือข่ายท้องถิ่นอัตโนมัติ คุณสามารถสร้างห้องหรือเข้าร่วมด้วยรหัสได้เมื่อเชื่อมต่อเซิร์ฟเวอร์"
                        BackendConnectionState.OFFLINE ->
                            "กำลังสแกนห้องบนเครือข่ายท้องถิ่นและลองเชื่อมต่อใหม่อัตโนมัติ"
                        else ->
                            "เป็นคนแรกที่สร้างห้องเล่นด้วยกัน หรือกรอกรหัสห้องจากเพื่อนได้เลย"
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            if (hasActiveSearch) {
                Button(
                    onClick = onClearSearchClick,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandPurple)
                ) {
                    Text("ล้างคำค้นหา")
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onCreateRoomClick,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPurple)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("สร้างห้อง")
                    }
                    Button(
                        onClick = onJoinByCodeClick,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandPurpleSoft,
                            contentColor = BrandPurpleDeep
                        )
                    ) {
                        Text("ใส่รหัสห้อง")
                    }
                    IconButton(onClick = onRefreshClick) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "รีเฟรช", tint = BrandPurpleDark)
                    }
                }
            }
        }
    }
}
