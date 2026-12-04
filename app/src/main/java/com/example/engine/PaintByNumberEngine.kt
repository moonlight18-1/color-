package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import com.example.data.model.AnimeArtwork
import com.example.data.model.ColoringDifficulty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

object PaintByNumberEngine {

    private const val MAX_DIMENSION = 1024
    private const val PAPER_COLOR = 0xFFFCFBF8.toInt()
    private const val LINE_COLOR = 0xFF475569.toInt()
    private const val HIGHLIGHT_LINE_COLOR = 0xFF312E81.toInt()
    private const val STRIPE_LIGHT = 0xFFE0E7FF.toInt()
    private const val STRIPE_DARK = 0xFFC7D2FE.toInt()

    suspend fun loadOrBuildPuzzle(
        context: Context,
        artwork: AnimeArtwork,
        difficulty: ColoringDifficulty
    ): SegmentedPuzzle = withContext(Dispatchers.Default) {
        PuzzleCacheManager.load(context, artwork.id, difficulty.name)?.let { return@withContext it }

        val sourceBitmap = decodeScaledBitmap(context, artwork)
            ?: throw IllegalStateException("Unable to load anime artwork: ${artwork.title}")

        val puzzle = segmentBitmap(
            artworkId = artwork.id,
            difficulty = difficulty,
            source = sourceBitmap
        )
        PuzzleCacheManager.save(context, puzzle)
        puzzle
    }

    private fun decodeScaledBitmap(context: Context, artwork: AnimeArtwork): Bitmap? {
        val openStream: () -> InputStream? = {
            when {
                artwork.assetPath != null -> context.assets.open(artwork.assetPath)
                artwork.uriString != null -> context.contentResolver.openInputStream(Uri.parse(artwork.uriString))
                else -> null
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        val maxSide = max(bounds.outWidth, bounds.outHeight)
        while (maxSide / (sampleSize * 2) >= MAX_DIMENSION) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = openStream()?.use { BitmapFactory.decodeStream(it, null, decodeOpts) } ?: return null

        val w = decoded.width
        val h = decoded.height
        val scale = MAX_DIMENSION.toFloat() / max(w, h).toFloat()
        val targetW = if (scale < 1f) max(1, (w * scale).toInt()) else w
        val targetH = if (scale < 1f) max(1, (h * scale).toInt()) else h

        val flattened = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(flattened)
        canvas.drawColor(Color.WHITE)
        val scaled = if (targetW != w || targetH != h) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        } else {
            decoded
        }
        canvas.drawBitmap(scaled, 0f, 0f, null)
        if (scaled !== decoded) scaled.recycle()
        if (decoded !== flattened) decoded.recycle()
        return flattened
    }

    fun segmentBitmap(
        artworkId: String,
        difficulty: ColoringDifficulty,
        source: Bitmap
    ): SegmentedPuzzle {
        val width = source.width
        val height = source.height
        val totalPixels = width * height
        val originalPixels = IntArray(totalPixels)
        source.getPixels(originalPixels, 0, width, 0, 0, width, height)

        // 1. Edge-preserving smooth pass to keep anime line-art sharp while grouping gradients
        val smoothed = edgePreservingSmooth(originalPixels, width, height)

        // 2. K-Means++ rich palette quantization
        val rawPalette = extractPaletteKMeans(smoothed, difficulty.colorCount)

        // 3. Assign every pixel to nearest palette color
        val colorGrid = IntArray(totalPixels)
        for (i in 0 until totalPixels) {
            colorGrid[i] = nearestColorIndex(smoothed[i], rawPalette)
        }

        // 4. Connected components (4-connected BFS)
        val rawRegionGrid = IntArray(totalPixels) { -1 }
        val rawColorOfRegion = ArrayList<Int>(4096)
        val rawSizeOfRegion = ArrayList<Int>(4096)
        val queue = IntArray(totalPixels)

        for (startIdx in 0 until totalPixels) {
            if (rawRegionGrid[startIdx] != -1) continue
            val regionId = rawColorOfRegion.size
            val targetColor = colorGrid[startIdx]
            rawColorOfRegion.add(targetColor)

            var head = 0
            var tail = 0
            queue[tail++] = startIdx
            rawRegionGrid[startIdx] = regionId

            while (head < tail) {
                val curr = queue[head++]
                val cx = curr % width
                val cy = curr / width

                if (cx > 0) {
                    val left = curr - 1
                    if (rawRegionGrid[left] == -1 && colorGrid[left] == targetColor) {
                        rawRegionGrid[left] = regionId
                        queue[tail++] = left
                    }
                }
                if (cx + 1 < width) {
                    val right = curr + 1
                    if (rawRegionGrid[right] == -1 && colorGrid[right] == targetColor) {
                        rawRegionGrid[right] = regionId
                        queue[tail++] = right
                    }
                }
                if (cy > 0) {
                    val up = curr - width
                    if (rawRegionGrid[up] == -1 && colorGrid[up] == targetColor) {
                        rawRegionGrid[up] = regionId
                        queue[tail++] = up
                    }
                }
                if (cy + 1 < height) {
                    val down = curr + width
                    if (rawRegionGrid[down] == -1 && colorGrid[down] == targetColor) {
                        rawRegionGrid[down] = regionId
                        queue[tail++] = down
                    }
                }
            }
            rawSizeOfRegion.add(tail)
        }

        // 5. Merge tiny speckle regions into largest/most-adjacent neighbor for finger-friendly tapping
        val rawCount = rawColorOfRegion.size
        val parent = IntArray(rawCount) { it }
        val sizes = IntArray(rawCount) { rawSizeOfRegion[it] }
        val minPixels = max(28, (totalPixels * difficulty.minRegionRatio).toInt())

        fun findRoot(id: Int): Int {
            var x = id
            while (parent[x] != x) {
                parent[x] = parent[parent[x]]
                x = parent[x]
            }
            return x
        }

        val (rawOffsets, rawIndices) = buildCsr(rawRegionGrid, rawCount)
        val sortedBySize = (0 until rawCount).sortedBy { sizes[it] }
        val neighborFreq = HashMap<Int, Int>(16)

        for (r in sortedBySize) {
            val root = findRoot(r)
            if (sizes[root] >= minPixels) continue

            neighborFreq.clear()
            val start = rawOffsets[r]
            val end = rawOffsets[r + 1]
            for (k in start until end) {
                val p = rawIndices[k]
                val px = p % width
                val py = p / width
                if (px > 0) {
                    val nr = findRoot(rawRegionGrid[p - 1])
                    if (nr != root) neighborFreq[nr] = (neighborFreq[nr] ?: 0) + 1
                }
                if (px + 1 < width) {
                    val nr = findRoot(rawRegionGrid[p + 1])
                    if (nr != root) neighborFreq[nr] = (neighborFreq[nr] ?: 0) + 1
                }
                if (py > 0) {
                    val nr = findRoot(rawRegionGrid[p - width])
                    if (nr != root) neighborFreq[nr] = (neighborFreq[nr] ?: 0) + 1
                }
                if (py + 1 < height) {
                    val nr = findRoot(rawRegionGrid[p + width])
                    if (nr != root) neighborFreq[nr] = (neighborFreq[nr] ?: 0) + 1
                }
            }

            if (neighborFreq.isNotEmpty()) {
                var bestNeighbor = -1
                var bestScore = -1.0
                val rootColor = rawPalette[rawColorOfRegion[root]]
                for ((nr, contactCount) in neighborFreq) {
                    val nrColor = rawPalette[rawColorOfRegion[nr]]
                    val colorPenalty = 1.0 + colorDistSq(rootColor, nrColor) / 65000.0
                    val score = contactCount / colorPenalty
                    if (score > bestScore) {
                        bestScore = score
                        bestNeighbor = nr
                    }
                }
                if (bestNeighbor != -1) {
                    parent[root] = bestNeighbor
                    sizes[bestNeighbor] += sizes[root]
                }
            }
        }

        // 6. Compact surviving regions and remap used palette colors
        val rootToFinalRegion = IntArray(rawCount) { -1 }
        val finalRegionRawColor = ArrayList<Int>()
        for (r in 0 until rawCount) {
            val root = findRoot(r)
            if (rootToFinalRegion[root] == -1) {
                rootToFinalRegion[root] = finalRegionRawColor.size
                finalRegionRawColor.add(rawColorOfRegion[root])
            }
        }

        val finalRegionCount = finalRegionRawColor.size
        val finalRegionGrid = IntArray(totalPixels)
        for (i in 0 until totalPixels) {
            finalRegionGrid[i] = rootToFinalRegion[findRoot(rawRegionGrid[i])]
        }

        val usedColorMask = BooleanArray(rawPalette.size)
        for (cIdx in finalRegionRawColor) usedColorMask[cIdx] = true

        val usedPaletteEntries = (rawPalette.indices)
            .filter { usedColorMask[it] }
            .sortedByDescending { luminance(rawPalette[it]) }

        val rawColorToFinalColor = IntArray(rawPalette.size) { -1 }
        val finalPalette = IntArray(usedPaletteEntries.size)
        usedPaletteEntries.forEachIndexed { finalIdx, oldIdx ->
            rawColorToFinalColor[oldIdx] = finalIdx
            finalPalette[finalIdx] = rawPalette[oldIdx]
        }

        // 7. Compute CSR & Pole of Inaccessibility for every final region
        val (finalOffsets, finalIndices) = buildCsr(finalRegionGrid, finalRegionCount)
        val regionMinX = IntArray(finalRegionCount) { width }
        val regionMinY = IntArray(finalRegionCount) { height }
        val regionMaxX = IntArray(finalRegionCount) { 0 }
        val regionMaxY = IntArray(finalRegionCount) { 0 }

        for (i in 0 until totalPixels) {
            val r = finalRegionGrid[i]
            val x = i % width
            val y = i / width
            if (x < regionMinX[r]) regionMinX[r] = x
            if (x > regionMaxX[r]) regionMaxX[r] = x
            if (y < regionMinY[r]) regionMinY[r] = y
            if (y > regionMaxY[r]) regionMaxY[r] = y
        }

        val regions = ArrayList<PuzzleRegion>(finalRegionCount)
        for (r in 0 until finalRegionCount) {
            val minX = regionMinX[r]
            val minY = regionMinY[r]
            val maxX = regionMaxX[r]
            val maxY = regionMaxY[r]
            val pCount = finalOffsets[r + 1] - finalOffsets[r]
            val (lx, ly, rad) = computeVisualCenter(
                regionId = r,
                regionGrid = finalRegionGrid,
                width = width,
                minX = minX,
                minY = minY,
                maxX = maxX,
                maxY = maxY
            )
            regions.add(
                PuzzleRegion(
                    id = r,
                    colorIndex = rawColorToFinalColor[finalRegionRawColor[r]],
                    labelX = lx,
                    labelY = ly,
                    radius = rad,
                    pixelCount = pCount,
                    minX = minX,
                    minY = minY,
                    maxX = maxX,
                    maxY = maxY
                )
            )
        }

        return SegmentedPuzzle(
            artworkId = artworkId,
            difficultyName = difficulty.name,
            width = width,
            height = height,
            paletteColors = finalPalette,
            originalPixels = originalPixels,
            regionGrid = finalRegionGrid,
            regions = regions,
            regionPixelOffsets = finalOffsets,
            regionPixelIndices = finalIndices,
            originalBitmap = source
        )
    }

    /**
     * Finds the best region for a finger tap, with a small 6px smart snap radius
     * so thin hair strands or small eye highlights matching activeColorIndex are easy to tap.
     */
    fun findTapTargetRegion(
        puzzle: SegmentedPuzzle,
        filledRegions: BooleanArray,
        activeColorIndex: Int,
        imageX: Float,
        imageY: Float,
        snapRadiusPx: Int = 6
    ): Int {
        val w = puzzle.width
        val h = puzzle.height
        val cx = imageX.toInt().coerceIn(0, w - 1)
        val cy = imageY.toInt().coerceIn(0, h - 1)
        val directRegion = puzzle.regionGrid[cy * w + cx]

        if (directRegion in 0 until puzzle.regionCount && !filledRegions[directRegion]) {
            if (puzzle.regions[directRegion].colorIndex == activeColorIndex) {
                return directRegion
            }
        }

        // Smart fingertip snap: search small circular radius for an unfilled region of activeColorIndex
        var bestRegion = -1
        var bestDistSq = Int.MAX_VALUE
        val maxR2 = snapRadiusPx * snapRadiusPx
        val yMin = max(0, cy - snapRadiusPx)
        val yMax = min(h - 1, cy + snapRadiusPx)
        val xMin = max(0, cx - snapRadiusPx)
        val xMax = min(w - 1, cx + snapRadiusPx)

        for (ny in yMin..yMax) {
            val dy = ny - cy
            val row = ny * w
            for (nx in xMin..xMax) {
                val dx = nx - cx
                val d2 = dx * dx + dy * dy
                if (d2 > maxR2 || d2 >= bestDistSq) continue
                val r = puzzle.regionGrid[row + nx]
                if (r in 0 until puzzle.regionCount &&
                    !filledRegions[r] &&
                    puzzle.regions[r].colorIndex == activeColorIndex
                ) {
                    bestDistSq = d2
                    bestRegion = r
                }
            }
        }

        return if (bestRegion != -1) bestRegion else directRegion
    }

    private fun computeVisualCenter(
        regionId: Int,
        regionGrid: IntArray,
        width: Int,
        minX: Int,
        minY: Int,
        maxX: Int,
        maxY: Int
    ): Triple<Float, Float, Float> {
        val bw = maxX - minX + 1
        val bh = maxY - minY + 1
        if (bw <= 2 || bh <= 2) {
            return Triple((minX + maxX) * 0.5f + 0.5f, (minY + maxY) * 0.5f + 0.5f, 1f)
        }

        val padW = bw + 2
        val padH = bh + 2
        val dist = IntArray(padW * padH)
        val inf = bw + bh + 10

        for (y in 0 until bh) {
            val srcRow = (minY + y) * width + minX
            val dstRow = (y + 1) * padW + 1
            for (x in 0 until bw) {
                if (regionGrid[srcRow + x] == regionId) {
                    dist[dstRow + x] = inf
                }
            }
        }

        for (y in 1 until padH - 1) {
            val row = y * padW
            val prevRow = (y - 1) * padW
            for (x in 1 until padW - 1) {
                val idx = row + x
                if (dist[idx] > 0) {
                    val m = min(dist[idx - 1], dist[prevRow + x]) + 1
                    if (m < dist[idx]) dist[idx] = m
                }
            }
        }

        var bestDist = 0
        var bestX = (minX + maxX) / 2
        var bestY = (minY + maxY) / 2

        for (y in padH - 2 downTo 1) {
            val row = y * padW
            val nextRow = (y + 1) * padW
            for (x in padW - 2 downTo 1) {
                val idx = row + x
                if (dist[idx] > 0) {
                    val m = min(dist[idx + 1], dist[nextRow + x]) + 1
                    if (m < dist[idx]) dist[idx] = m
                    if (dist[idx] > bestDist) {
                        bestDist = dist[idx]
                        bestX = minX + (x - 1)
                        bestY = minY + (y - 1)
                    }
                }
            }
        }

        return Triple(bestX + 0.5f, bestY + 0.5f, max(1f, bestDist.toFloat()))
    }

    fun buildCsr(regionGrid: IntArray, regionCount: Int): Pair<IntArray, IntArray> {
        val offsets = IntArray(regionCount + 1)
        for (r in regionGrid) {
            offsets[r + 1]++
        }
        for (i in 1..regionCount) {
            offsets[i] += offsets[i - 1]
        }
        val cursor = offsets.copyOf()
        val indices = IntArray(regionGrid.size)
        for (i in regionGrid.indices) {
            val r = regionGrid[i]
            indices[cursor[r]++] = i
        }
        return offsets to indices
    }

    private fun edgePreservingSmooth(pixels: IntArray, width: Int, height: Int): IntArray {
        val out = IntArray(pixels.size)
        val thresholdSq = 1250
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val center = pixels[row + x]
                val cr = (center shr 16) and 0xFF
                val cg = (center shr 8) and 0xFF
                val cb = center and 0xFF

                var sumR = cr * 2
                var sumG = cg * 2
                var sumB = cb * 2
                var count = 2

                val yStart = max(0, y - 1)
                val yEnd = min(height - 1, y + 1)
                val xStart = max(0, x - 1)
                val xEnd = min(width - 1, x + 1)

                for (ny in yStart..yEnd) {
                    val nRow = ny * width
                    for (nx in xStart..xEnd) {
                        if (nx == x && ny == y) continue
                        val np = pixels[nRow + nx]
                        val nr = (np shr 16) and 0xFF
                        val ng = (np shr 8) and 0xFF
                        val nb = np and 0xFF
                        val dr = nr - cr
                        val dg = ng - cg
                        val db = nb - cb
                        if (dr * dr + dg * dg + db * db < thresholdSq) {
                            sumR += nr
                            sumG += ng
                            sumB += nb
                            count++
                        }
                    }
                }
                out[row + x] = (0xFF shl 24) or ((sumR / count) shl 16) or ((sumG / count) shl 8) or (sumB / count)
            }
        }
        return out
    }

    private fun extractPaletteKMeans(pixels: IntArray, targetK: Int): IntArray {
        val sampleStep = max(1, pixels.size / 14_000)
        val samples = ArrayList<Int>(14_500)
        var idx = 0
        while (idx < pixels.size) {
            samples.add(pixels[idx])
            idx += sampleStep
        }

        val rng = Random(42)
        val centroids = IntArray(targetK)
        centroids[0] = samples[rng.nextInt(samples.size)]

        val minDistSq = DoubleArray(samples.size) { Double.MAX_VALUE }
        for (k in 1 until targetK) {
            var totalDist = 0.0
            for (i in samples.indices) {
                val d = colorDistSq(samples[i], centroids[k - 1]).toDouble()
                if (d < minDistSq[i]) minDistSq[i] = d
                totalDist += minDistSq[i]
            }
            if (totalDist <= 1.0) {
                centroids[k] = samples[rng.nextInt(samples.size)]
            } else {
                var target = rng.nextDouble() * totalDist
                var chosen = samples.last()
                for (i in samples.indices) {
                    target -= minDistSq[i]
                    if (target <= 0.0) {
                        chosen = samples[i]
                        break
                    }
                }
                centroids[k] = chosen
            }
        }

        val sumR = LongArray(targetK)
        val sumG = LongArray(targetK)
        val sumB = LongArray(targetK)
        val counts = IntArray(targetK)

        repeat(12) {
            sumR.fill(0)
            sumG.fill(0)
            sumB.fill(0)
            counts.fill(0)

            for (s in samples) {
                val c = nearestColorIndex(s, centroids)
                sumR[c] += (s shr 16) and 0xFF
                sumG[c] += (s shr 8) and 0xFF
                sumB[c] += s and 0xFF
                counts[c]++
            }
            for (k in 0 until targetK) {
                if (counts[k] > 0) {
                    val r = (sumR[k] / counts[k]).toInt()
                    val g = (sumG[k] / counts[k]).toInt()
                    val b = (sumB[k] / counts[k]).toInt()
                    centroids[k] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }

        val distinct = ArrayList<Int>(targetK)
        for (c in centroids) {
            if (distinct.none { colorDistSq(it, c) < 950 }) {
                distinct.add(c)
            }
        }
        return if (distinct.isEmpty()) centroids else distinct.toIntArray()
    }

    private fun nearestColorIndex(pixel: Int, palette: IntArray): Int {
        var bestIdx = 0
        var bestDist = Int.MAX_VALUE
        val r1 = (pixel shr 16) and 0xFF
        val g1 = (pixel shr 8) and 0xFF
        val b1 = pixel and 0xFF
        for (i in palette.indices) {
            val c = palette[i]
            val dr = r1 - ((c shr 16) and 0xFF)
            val dg = g1 - ((c shr 8) and 0xFF)
            val db = b1 - (c and 0xFF)
            val dist = 2 * dr * dr + 4 * dg * dg + 3 * db * db
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun colorDistSq(c1: Int, c2: Int): Int {
        val dr = ((c1 shr 16) and 0xFF) - ((c2 shr 16) and 0xFF)
        val dg = ((c1 shr 8) and 0xFF) - ((c2 shr 8) and 0xFF)
        val db = (c1 and 0xFF) - (c2 and 0xFF)
        return 2 * dr * dr + 4 * dg * dg + 3 * db * db
    }

    fun luminance(argb: Int): Float {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    fun blendColors(base: Int, overlay: Int, overlayWeight: Float): Int {
        val w = overlayWeight.coerceIn(0f, 1f)
        val inv = 1f - w
        val r = (((base shr 16) and 0xFF) * inv + ((overlay shr 16) and 0xFF) * w).toInt().coerceIn(0, 255)
        val g = (((base shr 8) and 0xFF) * inv + ((overlay shr 8) and 0xFF) * w).toInt().coerceIn(0, 255)
        val b = ((base and 0xFF) * inv + (overlay and 0xFF) * w).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * Renders the interactive canvas pixel buffer:
     * - Filled regions reveal rich 92% true-original anime artwork + 8% palette harmony so the finished
     *   painting matches the original illustration with full eye highlights, gradients, and shading.
     * - Unfilled regions matching activeColorIndex render with a crisp diagonal hatch highlight so they
     *   stand out clearly on any phone screen.
     */
    fun renderCanvasBuffer(
        puzzle: SegmentedPuzzle,
        filledRegions: BooleanArray,
        activeColorIndex: Int,
        outPixels: IntArray
    ) {
        val w = puzzle.width
        val h = puzzle.height
        val grid = puzzle.regionGrid
        val orig = puzzle.originalPixels
        val palette = puzzle.paletteColors
        val regions = puzzle.regions

        val activeColor = if (activeColorIndex in palette.indices) palette[activeColorIndex] else PAPER_COLOR
        val isActiveVeryLight = luminance(activeColor) > 0.80f
        val stripeEven = if (isActiveVeryLight) STRIPE_LIGHT else blendColors(STRIPE_LIGHT, activeColor, 0.25f)
        val stripeOdd = if (isActiveVeryLight) STRIPE_DARK else blendColors(STRIPE_DARK, activeColor, 0.35f)

        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val idx = row + x
                val r = grid[idx]
                val isFilled = filledRegions[r]

                val isBorder = (x + 1 < w && grid[idx + 1] != r) ||
                    (y + 1 < h && grid[idx + w] != r)

                if (isFilled) {
                    val palColor = palette[regions[r].colorIndex]
                    // 92% original high-res anime pixels + 8% palette harmony -> true-to-original finish!
                    var color = blendColors(orig[idx], palColor, 0.08f)
                    if (isBorder) {
                        val rightUnfilled = x + 1 < w && !filledRegions[grid[idx + 1]]
                        val bottomUnfilled = y + 1 < h && !filledRegions[grid[idx + w]]
                        if (rightUnfilled || bottomUnfilled) {
                            color = LINE_COLOR
                        }
                    }
                    outPixels[idx] = color
                } else {
                    val matchesActive = regions[r].colorIndex == activeColorIndex
                    outPixels[idx] = when {
                        isBorder && matchesActive -> HIGHLIGHT_LINE_COLOR
                        isBorder -> LINE_COLOR
                        matchesActive -> if (((x + y) / 6) % 2 == 0) stripeEven else stripeOdd
                        else -> PAPER_COLOR
                    }
                }
            }
        }
    }
}
