package com.example

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.example.model.GameMode
import com.example.model.MultiplayerRoom
import com.example.model.MyHostedRoom
import com.example.model.RoomVisibility
import com.example.ui.components.ServerRoomCard
import com.example.ui.sheets.CreateRoomBottomSheet
import com.example.ui.sheets.MyServersBottomSheet
import com.example.ui.theme.KpziPlayTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MaxPlayersConfigTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun createRoomSheet_maxPlayersSliderUpdatesAndSubmits() {
        var submittedMaxPlayers = 0

        composeRule.setContent {
            KpziPlayTheme {
                CreateRoomBottomSheet(
                    isLoading = false,
                    createdRoom = null,
                    errorMessage = null,
                    onCreateSubmit = { _, maxPlayers, _, _, _ ->
                        submittedMaxPlayers = maxPlayers
                    },
                    onCopyCode = {},
                    onShareCode = {},
                    onLaunchMinecraft = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_room_name").performTextInput("Slider Room")
        composeRule.onNodeWithTag("slider_create_max_players")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(12f) }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("text_create_max_players").assertTextContains("12 คน")
        composeRule.onNodeWithTag("btn_submit_create_room").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(12, submittedMaxPlayers)
    }

    @Test
    fun myServersSheet_hostMaxPlayersSliderUpdatesCapacity() {
        var updatedMaxPlayers = 0
        val hosted = MyHostedRoom(
            roomId = "KPZI-1234",
            hostSecret = "secret",
            name = "Host World",
            visibility = RoomVisibility.PUBLIC,
            gameMode = GameMode.SURVIVAL,
            currentPlayers = 3,
            maxPlayers = 8,
            isOpen = true,
            isOnlineOnBackend = true,
            isLocalWorldLive = true
        )

        composeRule.setContent {
            KpziPlayTheme {
                MyServersBottomSheet(
                    hostedRooms = listOf(hosted),
                    onCopyCode = {},
                    onShareCode = {},
                    onRenameRoom = { _, _ -> },
                    onUpdateMaxPlayers = { _, max -> updatedMaxPlayers = max },
                    onUpdateRoomPassword = { _, _, _ -> },
                    onToggleVisibility = {},
                    onToggleOpen = { _, _ -> },
                    onKickPlayer = { _, _ -> },
                    onDeleteRoom = {},
                    onCreateNewRoom = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("slider_host_max_players_KPZI-1234")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(14f) }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("text_host_max_players_KPZI-1234").assertTextContains("14 คน")
        composeRule.onNodeWithTag("btn_save_host_max_players_KPZI-1234").performClick()
        composeRule.waitForIdle()

        assertEquals(14, updatedMaxPlayers)
    }

    @Test
    fun serverRoomCard_displaysCurrentVsMaxCapacity() {
        val room = MultiplayerRoom(
            roomId = "KPZI-4321",
            name = "Capacity Check",
            ownerName = "Kpzi",
            ownerId = "u1",
            currentPlayers = 4,
            maxPlayers = 12,
            pingMs = 22,
            version = "v0.14.3",
            gameMode = GameMode.SURVIVAL,
            visibility = RoomVisibility.PUBLIC,
            isOpen = true,
            lastHeartbeat = 1000L
        )

        composeRule.setContent {
            KpziPlayTheme {
                ServerRoomCard(
                    room = room,
                    isFavorite = false,
                    onToggleFavorite = {},
                    onJoinClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("capacity_KPZI-4321").assertIsDisplayed()
        composeRule.onNodeWithTag("capacity_KPZI-4321").assertTextContains("4/12")
    }
}
