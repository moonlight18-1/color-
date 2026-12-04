package com.example.engine

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color

data class PaletteEntry(
    val index: Int,
    val number: Int,
    val argb: Int,
    val totalRegions: Int,
    val filledRegions: Int
) {
    val color: Color get() = Color(argb)
    val isCompleted: Boolean get() = totalRegions > 0 && filledRegions >= totalRegions
    val progress: Float get() = if (totalRegions == 0) 1f else filledRegions.toFloat() / totalRegions.toFloat()
}

data class PuzzleRegion(
    val id: Int,
    val colorIndex: Int,
    val labelX: Float,
    val labelY: Float,
    val radius: Float,
    val pixelCount: Int,
    val minX: Int,
    val minY: Int,
    val maxX: Int,
    val maxY: Int
)

class SegmentedPuzzle(
    val artworkId: String,
    val difficultyName: String,
    val width: Int,
    val height: Int,
    val paletteColors: IntArray,
    val originalPixels: IntArray,
    val regionGrid: IntArray,
    val regions: List<PuzzleRegion>,
    val regionPixelOffsets: IntArray,
    val regionPixelIndices: IntArray,
    val originalBitmap: Bitmap
) {
    val regionCount: Int get() = regions.size
    val colorCount: Int get() = paletteColors.size
}
