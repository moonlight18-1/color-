package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.data.local.ArtworkProgressDao
import com.example.data.local.ArtworkProgressEntity
import com.example.data.model.AnimeArtwork
import com.example.data.model.AnimeCatalog
import com.example.data.model.AnimeCategory
import com.example.data.model.ColoringDifficulty
import com.example.engine.PuzzleCacheManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class GalleryItem(
    val artwork: AnimeArtwork,
    val progress: ArtworkProgressEntity?
)

class AnimeRepository(
    private val context: Context,
    private val dao: ArtworkProgressDao
) {
    val allProgress: Flow<List<ArtworkProgressEntity>> = dao.observeAllWorks()

    val galleryItems: Flow<List<GalleryItem>> = dao.observeAllWorks().map { savedList ->
        val progressMap = savedList.associateBy { it.artworkId }
        val bundled = AnimeCatalog.bundledArtworks.map { art ->
            GalleryItem(artwork = art, progress = progressMap[art.id])
        }
        val imported = savedList
            .filter { it.isUserImported }
            .map { entity ->
                GalleryItem(
                    artwork = AnimeArtwork(
                        id = entity.artworkId,
                        title = entity.title,
                        subtitle = entity.subtitle,
                        category = AnimeCategory.CUSTOM,
                        uriString = entity.localFilePath?.let { File(it).toURI().toString() },
                        recommendedDifficulty = ColoringDifficulty.fromName(entity.difficultyName),
                        isUserImported = true,
                        tags = listOf("Imported")
                    ),
                    progress = entity
                )
            }
        bundled + imported
    }

    suspend fun resolveArtwork(artworkId: String): AnimeArtwork? {
        AnimeCatalog.findById(artworkId)?.let { return it }
        val saved = dao.getWorkById(artworkId) ?: return null
        return AnimeArtwork(
            id = saved.artworkId,
            title = saved.title,
            subtitle = saved.subtitle,
            category = runCatching { AnimeCategory.valueOf(saved.categoryName) }.getOrDefault(AnimeCategory.CUSTOM),
            assetPath = saved.assetPath,
            uriString = saved.localFilePath?.let { File(it).toURI().toString() },
            recommendedDifficulty = ColoringDifficulty.fromName(saved.difficultyName),
            isUserImported = saved.isUserImported
        )
    }

    suspend fun getProgress(artworkId: String): ArtworkProgressEntity? = dao.getWorkById(artworkId)

    suspend fun importCustomAnimeImage(uri: Uri, title: String? = null): AnimeArtwork? = withContext(Dispatchers.IO) {
        val importDir = File(context.filesDir, "imported_anime")
        if (!importDir.exists()) importDir.mkdirs()

        val id = "custom_${UUID.randomUUID().toString().take(8)}"
        val destFile = File(importDir, "$id.img")
        val copied = context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
            true
        } ?: false

        if (!copied || !destFile.exists()) return@withContext null

        val cleanTitle = title?.takeIf { it.isNotBlank() } ?: "Custom Anime #${id.takeLast(4).uppercase()}"
        val entity = ArtworkProgressEntity(
            artworkId = id,
            title = cleanTitle,
            subtitle = "Imported from device",
            categoryName = AnimeCategory.CUSTOM.name,
            assetPath = null,
            localFilePath = destFile.absolutePath,
            isUserImported = true,
            difficultyName = ColoringDifficulty.CLASSIC.name,
            filledRegionIdsCsv = "",
            totalRegions = 0,
            filledCount = 0,
            isCompleted = false,
            thumbnailPath = null,
            lastUpdatedAt = System.currentTimeMillis()
        )
        dao.upsertWork(entity)

        AnimeArtwork(
            id = id,
            title = cleanTitle,
            subtitle = "Imported from device",
            category = AnimeCategory.CUSTOM,
            uriString = destFile.toURI().toString(),
            recommendedDifficulty = ColoringDifficulty.CLASSIC,
            isUserImported = true,
            tags = listOf("Imported")
        )
    }

    suspend fun saveProgress(
        artwork: AnimeArtwork,
        difficulty: ColoringDifficulty,
        filledRegions: BooleanArray,
        previewBitmap: Bitmap?
    ) = withContext(Dispatchers.IO) {
        val existing = dao.getWorkById(artwork.id)
        val filledIds = ArrayList<Int>()
        for (i in filledRegions.indices) {
            if (filledRegions[i]) filledIds.add(i)
        }
        val total = filledRegions.size
        val filledCount = filledIds.size
        val isCompleted = total > 0 && filledCount >= total

        var thumbPath = existing?.thumbnailPath
        if (previewBitmap != null) {
            val thumbDir = File(context.filesDir, "thumbnails")
            if (!thumbDir.exists()) thumbDir.mkdirs()
            val thumbFile = File(thumbDir, "${artwork.id}.png")
            val scaled = Bitmap.createScaledBitmap(
                previewBitmap,
                270,
                maxOf(1, (270f * previewBitmap.height / previewBitmap.width).toInt()),
                true
            )
            FileOutputStream(thumbFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
            if (scaled !== previewBitmap) scaled.recycle()
            thumbPath = thumbFile.absolutePath
        }

        val localPath = existing?.localFilePath ?: artwork.uriString?.let {
            runCatching { File(Uri.parse(it).path ?: "").takeIf { f -> f.exists() }?.absolutePath }.getOrNull()
        }

        dao.upsertWork(
            ArtworkProgressEntity(
                artworkId = artwork.id,
                title = artwork.title,
                subtitle = artwork.subtitle,
                categoryName = artwork.category.name,
                assetPath = artwork.assetPath,
                localFilePath = localPath,
                isUserImported = artwork.isUserImported,
                difficultyName = difficulty.name,
                filledRegionIdsCsv = filledIds.joinToString(","),
                totalRegions = total,
                filledCount = filledCount,
                isCompleted = isCompleted,
                thumbnailPath = thumbPath,
                lastUpdatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun resetArtworkProgress(artworkId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getWorkById(artworkId) ?: return@withContext
        existing.thumbnailPath?.let { File(it).delete() }
        if (existing.isUserImported) {
            dao.upsertWork(
                existing.copy(
                    filledRegionIdsCsv = "",
                    filledCount = 0,
                    isCompleted = false,
                    thumbnailPath = null,
                    lastUpdatedAt = System.currentTimeMillis()
                )
            )
        } else {
            dao.deleteWork(artworkId)
        }
    }

    suspend fun deleteImportedArtwork(artworkId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getWorkById(artworkId) ?: return@withContext
        if (existing.isUserImported) {
            existing.localFilePath?.let { File(it).delete() }
            existing.thumbnailPath?.let { File(it).delete() }
            PuzzleCacheManager.clearForArtwork(context, artworkId)
            dao.deleteWork(artworkId)
        }
    }
}
