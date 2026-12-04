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
    fun `catalog contains both anime artworks`() {
        val sailor = AnimeCatalog.findById("anime_01_rainy_sailor")
        val wisteria = AnimeCatalog.findById("anime_02_wisteria_water")
        assertNotNull(sailor)
        assertNotNull(wisteria)
        assertEquals("anime_pages/01_rainy_sailor.png", sailor?.assetPath)
        assertEquals("anime_pages/02_wisteria_water.png", wisteria?.assetPath)
    }

    @Test
    fun `difficulty presets have upgraded ascending color counts`() {
        assertEquals(20, ColoringDifficulty.RELAXED.colorCount)
        assertEquals(30, ColoringDifficulty.CLASSIC.colorCount)
        assertEquals(45, ColoringDifficulty.MASTER.colorCount)
    }

    @Test
    fun `csr builder maps all pixels accurately`() {
        val grid = intArrayOf(0, 0, 1, 2, 1, 0)
        val (offsets, indices) = PaintByNumberEngine.buildCsr(grid, 3)
        assertEquals(0, offsets[0])
        assertEquals(3, offsets[1])
        assertEquals(5, offsets[2])
        assertEquals(6, offsets[3])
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
