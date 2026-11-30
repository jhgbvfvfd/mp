package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.FavoriteRoomEntity
import com.example.model.FavoriteServerEntry
import com.example.model.GameMode
import com.example.model.MultiplayerRoom
import com.example.model.RoomVisibility
import com.example.ui.PlayTogetherViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FavoritesTest {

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
    fun favoriteDao_savesAndRemovesRoomMetadata() = runBlocking {
        val dao = database.multiplayerDao()
        dao.addFavorite(
            FavoriteRoomEntity(
                roomId = "KPZI-5738",
                roomName = "โลกเอาชีวิตรอด",
                ownerName = "Kpzi",
                gameMode = GameMode.SURVIVAL.apiValue,
                version = "v0.14.3",
                maxPlayers = 8,
                addedAt = 1000L
            )
        )
        dao.addFavorite(
            FavoriteRoomEntity(
                roomId = "BEAM-1024",
                roomName = "สร้างเมือง",
                ownerName = "BeamXD",
                gameMode = GameMode.CREATIVE.apiValue,
                version = "v0.14.3",
                maxPlayers = 10,
                addedAt = 2000L
            )
        )

        val favorites = dao.observeFavorites().first()
        assertEquals(2, favorites.size)
        assertEquals("BEAM-1024", favorites[0].roomId)
        assertEquals("โลกเอาชีวิตรอด", favorites[1].roomName)

        dao.removeFavorite("KPZI-5738")
        val remainingIds = dao.observeFavoriteIds().first()
        assertEquals(listOf("BEAM-1024"), remainingIds)
    }

    @Test
    fun favoriteServerEntry_reflectsOnlineStatusFromLiveRoom() {
        val offlineEntry = FavoriteServerEntry(
            roomId = "KPZI-5738",
            roomName = "Survival Hub",
            ownerName = "Kpzi",
            gameMode = GameMode.SURVIVAL,
            version = "v0.14.3",
            maxPlayers = 8,
            addedAt = 1000L,
            liveRoom = null
        )
        assertFalse(offlineEntry.isOnline)

        val liveRoom = MultiplayerRoom(
            roomId = "KPZI-5738",
            name = "Survival Hub",
            ownerName = "Kpzi",
            ownerId = "u1",
            currentPlayers = 3,
            maxPlayers = 8,
            pingMs = 24,
            version = "v0.14.3",
            gameMode = GameMode.SURVIVAL,
            visibility = RoomVisibility.PUBLIC,
            isOpen = true,
            lastHeartbeat = 2000L
        )
        val onlineEntry = offlineEntry.copy(liveRoom = liveRoom)
        assertTrue(onlineEntry.isOnline)
    }

    @Test
    fun filterRooms_favoritesOnlyFiltersStarredServers() {
        val rooms = listOf(
            MultiplayerRoom(
                roomId = "KPZI-1111",
                name = "Room A",
                ownerName = "Alice",
                ownerId = "u1",
                currentPlayers = 2,
                maxPlayers = 8,
                pingMs = 20,
                version = "v0.14.3",
                gameMode = GameMode.SURVIVAL,
                visibility = RoomVisibility.PUBLIC,
                isOpen = true,
                lastHeartbeat = 1000L
            ),
            MultiplayerRoom(
                roomId = "KPZI-2222",
                name = "Room B",
                ownerName = "Bob",
                ownerId = "u2",
                currentPlayers = 4,
                maxPlayers = 8,
                pingMs = 30,
                version = "v0.14.3",
                gameMode = GameMode.CREATIVE,
                visibility = RoomVisibility.PUBLIC,
                isOpen = true,
                lastHeartbeat = 2000L
            )
        )

        val result = PlayTogetherViewModel.filterRooms(
            rooms = rooms,
            favoritesOnly = true,
            favoriteIds = setOf("KPZI-2222")
        )
        assertEquals(1, result.size)
        assertEquals("KPZI-2222", result.first().roomId)
    }
}
