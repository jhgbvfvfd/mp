package com.example

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.HostedRoomEntity
import com.example.model.GameMode
import com.example.model.MultiplayerRoom
import com.example.model.RoomVisibility
import com.example.ui.PasswordPromptState
import com.example.ui.sheets.CreateRoomBottomSheet
import com.example.ui.sheets.RoomPasswordDialog
import com.example.ui.theme.KpziPlayTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomPasswordTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun hostedRoomDao_persistsHasPasswordFlag() = runBlocking {
        val dao = database.multiplayerDao()
        dao.upsertHostedRoom(
            HostedRoomEntity(
                roomId = "KPZI-9001",
                hostSecret = "secret123",
                name = "Private Survival",
                visibility = RoomVisibility.PUBLIC.apiValue,
                gameMode = GameMode.SURVIVAL.apiValue,
                maxPlayers = 8,
                isOpen = true,
                hasPassword = true
            )
        )
        val saved = dao.observeHostedRooms().first()
        assertEquals(1, saved.size)
        assertTrue(saved.first().hasPassword)
    }

    @Test
    fun createRoomSheet_optionalPasswordToggleSubmitsEnteredPassword() {
        var submittedName = ""
        var submittedPassword: String? = null

        composeRule.setContent {
            KpziPlayTheme {
                CreateRoomBottomSheet(
                    isLoading = false,
                    createdRoom = null,
                    errorMessage = null,
                    onCreateSubmit = { name, _, _, _, password ->
                        submittedName = name
                        submittedPassword = password
                    },
                    onCopyCode = {},
                    onShareCode = {},
                    onLaunchMinecraft = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_room_name").performTextInput("My Protected World")
        composeRule.onNodeWithTag("switch_create_room_password").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_create_room_password").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_create_room_password").performTextInput("mcpe014!")
        composeRule.onNodeWithTag("btn_submit_create_room").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("My Protected World", submittedName)
        assertEquals("mcpe014!", submittedPassword)
    }

    @Test
    fun roomPasswordDialog_masksInputAndSubmitsPassword() {
        var submittedPassword = ""
        val sampleRoom = MultiplayerRoom(
            roomId = "KPZI-5738",
            name = "Protected Arena",
            ownerName = "Kpzi",
            ownerId = "host-1",
            currentPlayers = 3,
            maxPlayers = 8,
            pingMs = 18,
            version = "v0.14.3",
            gameMode = GameMode.PVP,
            visibility = RoomVisibility.PUBLIC,
            isOpen = true,
            hasPassword = true,
            lastHeartbeat = 1000L
        )

        composeRule.setContent {
            KpziPlayTheme {
                RoomPasswordDialog(
                    prompt = PasswordPromptState(
                        room = sampleRoom,
                        isSubmitting = false,
                        errorMessage = "รหัสผ่านไม่ถูกต้อง กรุณาลองใหม่"
                    ),
                    onSubmitPassword = { submittedPassword = it },
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_join_password_error").assertIsDisplayed()
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
            .assertIsDisplayed()

        composeRule.onNodeWithTag("input_join_room_password").performTextInput("secret99")
        composeRule.onNodeWithTag("btn_submit_join_password").performClick()
        composeRule.waitForIdle()

        assertEquals("secret99", submittedPassword)
    }
}
