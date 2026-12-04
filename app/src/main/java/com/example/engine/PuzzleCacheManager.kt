package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PuzzleCacheManager {
    private const val MAGIC = 0x414E494D // "ANIM"
    private const val FORMAT_VERSION = 2

    private fun cacheFile(context: Context, artworkId: String, difficultyName: String): File {
        val dir = File(context.filesDir, "puzzle_cache")
        if (!dir.exists()) dir.mkdirs()
        val safeId = artworkId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(dir, "${safeId}_${difficultyName}.bin")
    }

    fun load(context: Context, artworkId: String, difficultyName: String): SegmentedPuzzle? {
        val file = cacheFile(context, artworkId, difficultyName)
        if (!file.exists()) return null
        return try {
            DataInputStream(BufferedInputStream(FileInputStream(file), 65536)).use { input ->
                val magic = input.readInt()
                val version = input.readInt()
                if (magic != MAGIC || version != FORMAT_VERSION) return null

                val width = input.readInt()
                val height = input.readInt()
                val pixelCount = width * height
                if (width <= 0 || height <= 0 || pixelCount > 4_000_000) return null

                val colorCount = input.readInt()
                val paletteColors = IntArray(colorCount) { input.readInt() }

                val originalPixels = IntArray(pixelCount) { input.readInt() }
                val regionGrid = IntArray(pixelCount) { input.readInt() }

                val regionCount = input.readInt()
                val regions = ArrayList<PuzzleRegion>(regionCount)
                for (i in 0 until regionCount) {
                    regions.add(
                        PuzzleRegion(
                            id = i,
                            colorIndex = input.readInt(),
                            labelX = input.readFloat(),
                            labelY = input.readFloat(),
                            radius = input.readFloat(),
                            pixelCount = input.readInt(),
                            minX = input.readInt(),
                            minY = input.readInt(),
                            maxX = input.readInt(),
                            maxY = input.readInt()
                        )
                    )
                }

                val (offsets, indices) = PaintByNumberEngine.buildCsr(regionGrid, regionCount)
                val originalBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                originalBitmap.setPixels(originalPixels, 0, width, 0, 0, width, height)

                SegmentedPuzzle(
                    artworkId = artworkId,
                    difficultyName = difficultyName,
                    width = width,
                    height = height,
                    paletteColors = paletteColors,
                    originalPixels = originalPixels,
                    regionGrid = regionGrid,
                    regions = regions,
                    regionPixelOffsets = offsets,
                    regionPixelIndices = indices,
                    originalBitmap = originalBitmap
                )
            }
        } catch (_: Exception) {
            file.delete()
            null
        }
    }

    fun save(context: Context, puzzle: SegmentedPuzzle) {
        val file = cacheFile(context, puzzle.artworkId, puzzle.difficultyName)
        try {
            DataOutputStream(BufferedOutputStream(FileOutputStream(file), 65536)).use { out ->
                out.writeInt(MAGIC)
                out.writeInt(FORMAT_VERSION)
                out.writeInt(puzzle.width)
                out.writeInt(puzzle.height)

                out.writeInt(puzzle.paletteColors.size)
                for (c in puzzle.paletteColors) out.writeInt(c)

                for (p in puzzle.originalPixels) out.writeInt(p)
                for (r in puzzle.regionGrid) out.writeInt(r)

                out.writeInt(puzzle.regions.size)
                for (region in puzzle.regions) {
                    out.writeInt(region.colorIndex)
                    out.writeFloat(region.labelX)
                    out.writeFloat(region.labelY)
                    out.writeFloat(region.radius)
                    out.writeInt(region.pixelCount)
                    out.writeInt(region.minX)
                    out.writeInt(region.minY)
                    out.writeInt(region.maxX)
                    out.writeInt(region.maxY)
                }
            }
        } catch (_: Exception) {
            // Ignore cache write errors gracefully
        }
    }

    fun clearForArtwork(context: Context, artworkId: String) {
        val dir = File(context.filesDir, "puzzle_cache")
        if (!dir.exists()) return
        val safeId = artworkId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        dir.listFiles()?.filter { it.name.startsWith("${safeId}_") }?.forEach { it.delete() }
    }
}
