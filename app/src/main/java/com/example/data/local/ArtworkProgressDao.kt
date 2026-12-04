package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ArtworkProgressDao {
    @Query("SELECT * FROM artwork_progress ORDER BY lastUpdatedAt DESC")
    fun observeAllWorks(): Flow<List<ArtworkProgressEntity>>

    @Query("SELECT * FROM artwork_progress WHERE artworkId = :id LIMIT 1")
    fun observeWorkById(id: String): Flow<ArtworkProgressEntity?>

    @Query("SELECT * FROM artwork_progress WHERE artworkId = :id LIMIT 1")
    suspend fun getWorkById(id: String): ArtworkProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWork(entity: ArtworkProgressEntity)

    @Query("DELETE FROM artwork_progress WHERE artworkId = :id")
    suspend fun deleteWork(id: String)
}
