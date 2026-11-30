package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorite_rooms")
data class FavoriteRoomEntity(
    @PrimaryKey val roomId: String,
    val roomName: String = "",
    val ownerName: String = "",
    val gameMode: String = "SURVIVAL",
    val version: String = "v0.14.3",
    val maxPlayers: Int = 8,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roomId: String,
    val roomName: String,
    val ownerName: String,
    val gameMode: String,
    val version: String,
    val joinedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "hosted_rooms")
data class HostedRoomEntity(
    @PrimaryKey val roomId: String,
    val hostSecret: String,
    val name: String,
    val visibility: String,
    val gameMode: String,
    val maxPlayers: Int,
    val isOpen: Boolean,
    val hasPassword: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface MultiplayerDao {
    @Query("SELECT roomId FROM favorite_rooms")
    fun observeFavoriteIds(): Flow<List<String>>

    @Query("SELECT * FROM favorite_rooms ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteRoomEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(entity: FavoriteRoomEntity)

    @Query("DELETE FROM favorite_rooms WHERE roomId = :roomId")
    suspend fun removeFavorite(roomId: String)

    @Query("SELECT * FROM play_history ORDER BY joinedAt DESC LIMIT 50")
    fun observePlayHistory(): Flow<List<PlayHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entity: PlayHistoryEntity)

    @Query("DELETE FROM play_history")
    suspend fun clearHistory()

    @Query("SELECT * FROM hosted_rooms ORDER BY createdAt DESC")
    fun observeHostedRooms(): Flow<List<HostedRoomEntity>>

    @Query("SELECT * FROM hosted_rooms ORDER BY createdAt DESC")
    suspend fun getHostedRoomsOnce(): List<HostedRoomEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHostedRoom(entity: HostedRoomEntity)

    @Query("DELETE FROM hosted_rooms WHERE roomId = :roomId")
    suspend fun deleteHostedRoom(roomId: String)
}

@Database(
    entities = [FavoriteRoomEntity::class, PlayHistoryEntity::class, HostedRoomEntity::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun multiplayerDao(): MultiplayerDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE favorite_rooms ADD COLUMN roomName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorite_rooms ADD COLUMN ownerName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorite_rooms ADD COLUMN gameMode TEXT NOT NULL DEFAULT 'SURVIVAL'")
                db.execSQL("ALTER TABLE favorite_rooms ADD COLUMN version TEXT NOT NULL DEFAULT 'v0.14.3'")
                db.execSQL("ALTER TABLE favorite_rooms ADD COLUMN maxPlayers INTEGER NOT NULL DEFAULT 8")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE hosted_rooms ADD COLUMN hasPassword INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kpzi_multiplayer.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
