package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "artwork_progress")
data class ArtworkProgressEntity(
    @PrimaryKey val artworkId: String,
    val title: String,
    val subtitle: String,
    val categoryName: String,
    val assetPath: String?,
    val localFilePath: String?,
    val isUserImported: Boolean,
    val difficultyName: String,
    val filledRegionIdsCsv: String,
    val totalRegions: Int,
    val filledCount: Int,
    val isCompleted: Boolean,
    val thumbnailPath: String?,
    val lastUpdatedAt: Long,
    val engineVersion: Int = 2
) {
    val progressFraction: Float
        get() = if (totalRegions <= 0) 0f else (filledCount.toFloat() / totalRegions.toFloat()).coerceIn(0f, 1f)

    fun decodeFilledSet(): Set<Int> {
        if (filledRegionIdsCsv.isBlank()) return emptySet()
        return filledRegionIdsCsv.split(',').mapNotNull { it.toIntOrNull() }.toSet()
    }
}
