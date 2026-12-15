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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "downloaded_episodes")
data class DownloadedEpisodeEntity(
    @PrimaryKey val episodeId: String,
    val userId: String,
    val seriesId: String,
    val seriesTitle: String,
    val channelName: String,
    val episodeNumber: Long,
    val episodeTitle: String,
    val coverUrl: String,
    val localFilePath: String,
    val fileSizeBytes: Long,
    val downloadedAtEpochMs: Long
)

@Dao
interface DownloadedEpisodeDao {
    @Query("SELECT * FROM downloaded_episodes WHERE userId = :userId ORDER BY downloadedAtEpochMs DESC")
    fun observeDownloads(userId: String): Flow<List<DownloadedEpisodeEntity>>

    @Query("SELECT * FROM downloaded_episodes WHERE episodeId = :episodeId AND userId = :userId LIMIT 1")
    suspend fun getDownload(userId: String, episodeId: String): DownloadedEpisodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(entity: DownloadedEpisodeEntity)

    @Query("DELETE FROM downloaded_episodes WHERE episodeId = :episodeId AND userId = :userId")
    suspend fun deleteDownload(userId: String, episodeId: String)
}

@Database(
    entities = [DownloadedEpisodeEntity::class],
    version = 1,
    exportSchema = false
)
abstract class DramaLocalDatabase : RoomDatabase() {
    abstract fun downloadedEpisodeDao(): DownloadedEpisodeDao

    companion object {
        @Volatile
        private var INSTANCE: DramaLocalDatabase? = null

        fun getInstance(context: Context): DramaLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DramaLocalDatabase::class.java,
                    "drama_ai_offline.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
