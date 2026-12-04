package com.example

import com.example.data.model.AnimeCatalog
import com.example.data.model.ColoringDifficulty
import com.example.engine.PaintByNumberEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `catalog contains initial rainy sailor anime artwork`() {
        val artwork = AnimeCatalog.findById("anime_01_rainy_sailor")
        assertNotNull(artwork)
        assertEquals("Rainy Day Sailor", artwork?.title)
        assertEquals("anime_pages/01_rainy_sailor.png", artwork?.assetPath)
    }

    @Test
    fun `difficulty presets have ascending color counts`() {
        assertTrue(ColoringDifficulty.RELAXED.colorCount < ColoringDifficulty.CLASSIC.colorCount)
        assertTrue(ColoringDifficulty.CLASSIC.colorCount < ColoringDifficulty.MASTER.colorCount)
    }

    @Test
    fun `csr builder maps all pixels accurately`() {
        val grid = intArrayOf(0, 0, 1, 2, 1, 0)
        val (offsets, indices) = PaintByNumberEngine.buildCsr(grid, 3)
        assertEquals(0, offsets[0])
        assertEquals(3, offsets[1]) // 3 pixels in region 0
        assertEquals(5, offsets[2]) // 2 pixels in region 1
        assertEquals(6, offsets[3]) // 1 pixel in region 2
        assertEquals(6, indices.size)
    }

    @Test
    fun `color luminance and blending stay within bounds`() {
        val whiteLum = PaintByNumberEngine.luminance(0xFFFFFFFF.toInt())
        val blackLum = PaintByNumberEngine.luminance(0xFF000000.toInt())
        assertTrue(whiteLum > 0.99f)
        assertTrue(blackLum < 0.01f)

        val blended = PaintByNumberEngine.blendColors(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0.5f)
        val r = (blended shr 16) and 0xFF
        assertTrue(r in 126..129)
    }
}
