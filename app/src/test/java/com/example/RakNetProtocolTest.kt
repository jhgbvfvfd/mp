package com.example

import com.example.network.RakNetProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RakNetProtocolTest {

    @Test
    fun unconnectedPing_hasExpectedMagicAndLength() {
        val ping = RakNetProtocol.buildUnconnectedPing(123456L, 987654321L)
        assertEquals(33, ping.size)
        assertEquals(RakNetProtocol.ID_UNCONNECTED_PING, ping[0])
    }

    @Test
    fun unconnectedPong_roundTripParsesMcpe014Motd() {
        val motd = "MCPE;โลกของผม 0.14;45;0.14.3;4;8"
        val pong = RakNetProtocol.buildUnconnectedPong(999L, 777L, motd)
        val parsed = RakNetProtocol.parseUnconnectedPong(pong, pong.size)
        assertNotNull(parsed)
        assertEquals("โลกของผม 0.14", parsed!!.serverName)
        assertEquals(45, parsed.protocolVersion)
        assertEquals("0.14.3", parsed.gameVersion)
        assertEquals(4, parsed.currentPlayers)
        assertEquals(8, parsed.maxPlayers)
    }

    @Test
    fun relayData_roundTripPreservesSessionRoomAndPayload() {
        val payload = byteArrayOf(0x05, 0x10, 0x20, 0x7F)
        val wrapped = RakNetProtocol.wrapRelayData(
            sessionId = 4242,
            directionClientToHost = true,
            roomId = "KPZI-5738",
            rakNetPayload = payload,
            payloadLen = payload.size
        )
        val unwrapped = RakNetProtocol.unwrapRelayData(wrapped, wrapped.size)
        assertNotNull(unwrapped)
        assertEquals(4242, unwrapped!!.sessionId)
        assertTrue(unwrapped.fromClient)
        assertEquals("KPZI-5738", unwrapped.roomId)
        assertArrayEquals(payload, unwrapped.payload)
    }
}
