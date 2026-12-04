package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AnimeCatalog
import com.example.data.model.ColoringDifficulty
import com.example.engine.PaintByNumberEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name is AnimeColor`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AnimeColor", appName)
    }

    @Test
    fun `bundled anime asset exists and loads`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = AnimeCatalog.bundledArtworks.first()
        val stream = context.assets.open(first.assetPath!!)
        assertNotNull(stream)
        stream.close()
    }

    @Test
    fun `segmentation engine extracts valid regions and palette`() {
        val bmp = Bitmap.createBitmap(120, 160, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint()
        paint.color = Color.rgb(225, 29, 72)
        canvas.drawRect(10f, 10f, 60f, 80f, paint)
        paint.color = Color.rgb(14, 116, 144)
        canvas.drawCircle(85f, 110f, 25f, paint)

        val puzzle = PaintByNumberEngine.segmentBitmap(
            artworkId = "test_art",
            difficulty = ColoringDifficulty.RELAXED,
            source = bmp
        )

        assertTrue(puzzle.regionCount >= 3)
        assertTrue(puzzle.colorCount >= 2)
        assertEquals(120 * 160, puzzle.regionGrid.size)
        for (region in puzzle.regions) {
            assertTrue(region.labelX in 0f..120f)
            assertTrue(region.labelY in 0f..160f)
            assertTrue(region.colorIndex in 0 until puzzle.colorCount)
        }
    }
}
