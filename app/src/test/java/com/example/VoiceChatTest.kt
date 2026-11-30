package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.model.ActiveSession
import com.example.model.VoiceChatState
import com.example.model.VoiceParticipant
import com.example.network.RakNetProtocol
import com.example.network.VoiceCodec
import com.example.ui.components.ActiveSessionBanner
import com.example.ui.theme.KpziPlayTheme
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoiceChatTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun voiceCodec_imaAdpcmCompressesAndReconstructsTone() {
        val input = ShortArray(VoiceCodec.FRAME_SAMPLES) { idx ->
            (sin(2.0 * PI * 440.0 * idx / VoiceCodec.SAMPLE_RATE_HZ) * 12000.0).toInt().toShort()
        }

        val encoded = VoiceCodec.encodeImaAdpcm(input)
        assertEquals(164, encoded.size)

        val decoded = VoiceCodec.decodeImaAdpcm(encoded, input.size)
        assertEquals(input.size, decoded.size)
        val decodedRms = VoiceCodec.computeNormalizedRms(decoded)
        assertTrue("Decoded RMS should remain audible", decodedRms > 0.1f)
    }

    @Test
    fun voiceCodec_rmsAndMixFramesHandleSilenceAndClipping() {
        val silence = ShortArray(VoiceCodec.FRAME_SAMPLES) { 0 }
        assertEquals(0f, VoiceCodec.computeNormalizedRms(silence), 0.0001f)

        val loudA = ShortArray(4) { 25000 }
        val loudB = ShortArray(4) { 20000 }
        val mixed = VoiceCodec.mixFrames(listOf(loudA, loudB), length = 4)
        assertEquals(Short.MAX_VALUE, mixed[0])
    }

    @Test
    fun rakNetProtocol_voiceAudioPacketRoundTripsCleanly() {
        val fakeAudio = byteArrayOf(1, 2, 3, 4, 5, 6)
        val packet = RakNetProtocol.wrapVoiceAudioPacket(
            roomId = "KPZI-5738",
            senderId = "player-123",
            sequence = 42,
            encodedAudio = fakeAudio
        )

        val parsed = RakNetProtocol.unwrapVoiceAudioPacket(packet, packet.size)
        assertNotNull(parsed)
        assertEquals("KPZI-5738", parsed!!.roomId)
        assertEquals("player-123", parsed.senderId)
        assertEquals(42, parsed.sequence)
        assertArrayEquals(fakeAudio, parsed.encodedAudio)
    }

    @Test
    fun activeSessionBanner_rendersVoiceControlsAndParticipants() {
        var startClicked = false
        var toggleMicClicked = false
        var voiceState by mutableStateOf(VoiceChatState(isActive = false))

        val session = ActiveSession(
            roomId = "KPZI-5738",
            roomName = "Survival 0.14",
            isHosting = true,
            isConnected = true,
            statusMessage = "ตรวจพบโลก Minecraft PE 0.14 (2/8 คน)"
        )

        composeRule.setContent {
            KpziPlayTheme {
                ActiveSessionBanner(
                    session = session,
                    voiceState = voiceState,
                    onLaunchMinecraft = {},
                    onStopSession = {},
                    onStartVoiceChat = { startClicked = true },
                    onToggleMic = { toggleMicClicked = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_start_voice_chat").assertIsDisplayed().performClick()
        assertTrue(startClicked)

        voiceState = VoiceChatState(
            isActive = true,
            roomId = "KPZI-5738",
            isMicMuted = false,
            isSpeakerOn = true,
            isSelfSpeaking = true,
            participants = listOf(
                VoiceParticipant("p1", "Kpzi", isMuted = false, isSpeaking = true, isSelf = true),
                VoiceParticipant("p2", "BeamXD", isMuted = true, isSpeaking = false, isSelf = false)
            )
        )

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_toggle_voice_mic")
            .assertIsDisplayed()
            .assertTextContains("ไมค์เปิด")
            .performClick()
        assertTrue(toggleMicClicked)
        composeRule.onNodeWithTag("voice_participants_row").assertIsDisplayed()
        composeRule.onNodeWithText("Kpzi (คุณ)").assertIsDisplayed()
        composeRule.onNodeWithText("BeamXD").assertIsDisplayed()
    }
}
