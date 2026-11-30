package com.example

import com.example.model.GameMode
import com.example.model.MultiplayerRoom
import com.example.model.RoomFilterTab
import com.example.model.RoomVisibility
import com.example.ui.PlayTogetherViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class RoomFilteringTest {

    private val sampleRooms = listOf(
        MultiplayerRoom(
            roomId = "KPZI-1111",
            name = "โลกของผม 0.14",
            ownerName = "Kpzi",
            ownerId = "u1",
            currentPlayers = 4,
            maxPlayers = 8,
            pingMs = 12,
            version = "v0.14.3",
            gameMode = GameMode.SURVIVAL,
            visibility = RoomVisibility.PUBLIC,
            isOpen = true,
            lastHeartbeat = 1000L
        ),
        MultiplayerRoom(
            roomId = "BEAM-2222",
            name = "สร้างเมืองกัน",
            ownerName = "AOF5",
            ownerId = "u2",
            currentPlayers = 2,
            maxPlayers = 8,
            pingMs = 25,
            version = "v0.14.3",
            gameMode = GameMode.CREATIVE,
            visibility = RoomVisibility.PUBLIC,
            isOpen = true,
            lastHeartbeat = 2000L
        )
    )

    @Test
    fun filterRooms_matchesByRoomNameCaseInsensitive() {
        val result = PlayTogetherViewModel.filterRooms(
            rooms = sampleRooms,
            query = "สร้างเมือง"
        )
        assertEquals(1, result.size)
        assertEquals("BEAM-2222", result.first().roomId)
    }

    @Test
    fun filterRooms_matchesByOwnerNameCaseInsensitive() {
        val result = PlayTogetherViewModel.filterRooms(
            rooms = sampleRooms,
            query = "kpzi"
        )
        assertEquals(1, result.size)
        assertEquals("KPZI-1111", result.first().roomId)
    }

    @Test
    fun filterRooms_combinesModeTabAndSearchQuery() {
        val result = PlayTogetherViewModel.filterRooms(
            rooms = sampleRooms,
            tab = RoomFilterTab.CREATIVE,
            query = "Kpzi"
        )
        assertEquals(0, result.size)
    }
}
