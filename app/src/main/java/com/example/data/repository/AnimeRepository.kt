package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.data.local.ArtworkProgressDao
import com.example.data.local.ArtworkProgressEntity
import com.example.data.model.AnimeArtwork
import com.example.data.model.AnimeCatalog
import com.example.data.model.ColoringDifficulty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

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
        AnimeCatalog.bundledArtworks.map { art ->
            GalleryItem(artwork = art, progress = progressMap[art.id])
        }
    }

    suspend fun resolveArtwork(artworkId: String): AnimeArtwork? {
        return AnimeCatalog.findById(artworkId)
    }

    suspend fun getProgress(artworkId: String): ArtworkProgressEntity? = dao.getWorkById(artworkId)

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
                320,
                maxOf(1, (320f * previewBitmap.height / previewBitmap.width).toInt()),
                true
            )
            FileOutputStream(thumbFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 92, out)
            }
            if (scaled !== previewBitmap) scaled.recycle()
            thumbPath = thumbFile.absolutePath
        }

        dao.upsertWork(
            ArtworkProgressEntity(
                artworkId = artwork.id,
                title = artwork.title,
                subtitle = artwork.subtitle,
                categoryName = artwork.category.name,
                assetPath = artwork.assetPath,
                localFilePath = null,
                isUserImported = false,
                difficultyName = difficulty.name,
                filledRegionIdsCsv = filledIds.joinToString(","),
                totalRegions = total,
                filledCount = filledCount,
                isCompleted = isCompleted,
                thumbnailPath = thumbPath,
                lastUpdatedAt = System.currentTimeMillis(),
                engineVersion = CURRENT_ENGINE_VERSION
            )
        )
    }

    suspend fun resetArtworkProgress(artworkId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getWorkById(artworkId) ?: return@withContext
        existing.thumbnailPath?.let { File(it).delete() }
        dao.deleteWork(artworkId)
    }

    suspend fun exportBackupToUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val works = dao.observeAllWorks().first()
        val json = encodeBackupJson(works)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("Unable to open backup destination.")
        works.size
    }

    suspend fun restoreBackupFromUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val json = context.contentResolver.openInputStream(uri)?.use { input ->
            input.readBytes().toString(Charsets.UTF_8)
        } ?: throw IllegalStateException("Unable to read backup file.")

        val entries = decodeBackupJson(json)
        var restored = 0
        for (entry in entries) {
            if (AnimeCatalog.findById(entry.artworkId) != null) {
                dao.upsertWork(entry)
                restored++
            }
        }
        restored
    }

    companion object {
        const val CURRENT_ENGINE_VERSION = 2

        fun encodeBackupJson(works: List<ArtworkProgressEntity>): String {
            val root = JSONObject()
            root.put("format", "animecolor_backup")
            root.put("version", 1)
            root.put("exportedAt", System.currentTimeMillis())

            val array = JSONArray()
            for (w in works) {
                val obj = JSONObject()
                obj.put("artworkId", w.artworkId)
                obj.put("title", w.title)
                obj.put("subtitle", w.subtitle)
                obj.put("categoryName", w.categoryName)
                obj.put("assetPath", w.assetPath ?: "")
                obj.put("difficultyName", w.difficultyName)
                obj.put("filledRegionIdsCsv", w.filledRegionIdsCsv)
                obj.put("totalRegions", w.totalRegions)
                obj.put("filledCount", w.filledCount)
                obj.put("isCompleted", w.isCompleted)
                obj.put("lastUpdatedAt", w.lastUpdatedAt)
                obj.put("engineVersion", w.engineVersion)
                array.put(obj)
            }
            root.put("works", array)
            return root.toString(2)
        }

        fun decodeBackupJson(json: String): List<ArtworkProgressEntity> {
            val root = JSONObject(json)
            if (root.optString("format") != "animecolor_backup") {
                throw IllegalArgumentException("Invalid AnimeColor backup file.")
            }
            val array = root.optJSONArray("works") ?: return emptyList()
            val result = ArrayList<ArtworkProgressEntity>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val artworkId = obj.getString("artworkId")
                val catalogArt = AnimeCatalog.findById(artworkId)
                result.add(
                    ArtworkProgressEntity(
                        artworkId = artworkId,
                        title = catalogArt?.title ?: obj.optString("title", "Anime Artwork"),
                        subtitle = catalogArt?.subtitle ?: obj.optString("subtitle", ""),
                        categoryName = catalogArt?.category?.name ?: obj.optString("categoryName", "ALL"),
                        assetPath = catalogArt?.assetPath ?: obj.optString("assetPath").ifBlank { null },
                        localFilePath = null,
                        isUserImported = false,
                        difficultyName = obj.optString("difficultyName", ColoringDifficulty.CLASSIC.name),
                        filledRegionIdsCsv = obj.optString("filledRegionIdsCsv", ""),
                        totalRegions = obj.optInt("totalRegions", 0),
                        filledCount = obj.optInt("filledCount", 0),
                        isCompleted = obj.optBoolean("isCompleted", false),
                        thumbnailPath = null,
                        lastUpdatedAt = obj.optLong("lastUpdatedAt", System.currentTimeMillis()),
                        engineVersion = obj.optInt("engineVersion", 1)
                    )
                )
            }
            return result
        }
    }
}
