package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AnimeArtwork
import com.example.data.model.ColoringDifficulty
import com.example.data.repository.AnimeRepository
import com.example.engine.PaintByNumberEngine
import com.example.engine.PaletteEntry
import com.example.engine.SegmentedPuzzle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ColoringScreenState {
    data object Loading : ColoringScreenState
    data class Error(val message: String) : ColoringScreenState
    data class Ready(
        val artwork: AnimeArtwork,
        val difficulty: ColoringDifficulty,
        val puzzle: SegmentedPuzzle,
        val displayImage: ImageBitmap,
        val originalImage: ImageBitmap,
        val palette: List<PaletteEntry>,
        val activeColorIndex: Int,
        val filledRegions: BooleanArray,
        val filledCount: Int,
        val totalRegions: Int,
        val canUndo: Boolean,
        val isCompleted: Boolean,
        val showOriginalPeek: Boolean,
        val preferences: UserPreferences,
        val persistentHintTarget: HintTargetEffect? = null,
        val wrongColorNudge: Int? = null,
        val statusBanner: String? = null,
        val renderVersion: Long = 0L
    ) : ColoringScreenState {
        val progressFraction: Float
            get() = if (totalRegions <= 0) 0f else (filledCount.toFloat() / totalRegions.toFloat()).coerceIn(0f, 1f)

        val activeRemainingCount: Int
            get() = palette.getOrNull(activeColorIndex)?.let { it.totalRegions - it.filledRegions } ?: 0
    }
}

data class FillSplashEffect(
    val x: Float,
    val y: Float,
    val color: Color,
    val id: Long
)

data class HintTargetEffect(
    val regionId: Int,
    val targetX: Float,
    val targetY: Float,
    val radius: Float,
    val colorNumber: Int,
    val id: Long
)

class ColoringViewModel(
    private val appContext: Context,
    private val repository: AnimeRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val artworkId: String,
    private val difficultyName: String
) : ViewModel() {

    private val _state = MutableStateFlow<ColoringScreenState>(ColoringScreenState.Loading)
    val state: StateFlow<ColoringScreenState> = _state.asStateFlow()

    private val _splashEvents = MutableSharedFlow<FillSplashEffect>(extraBufferCapacity = 8)
    val splashEvents: SharedFlow<FillSplashEffect> = _splashEvents.asSharedFlow()

    private val _hintCameraEvents = MutableSharedFlow<HintTargetEffect>(extraBufferCapacity = 4)
    val hintCameraEvents: SharedFlow<HintTargetEffect> = _hintCameraEvents.asSharedFlow()

    private val _hapticPulse = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val hapticPulse: SharedFlow<Unit> = _hapticPulse.asSharedFlow()

    private var currentArtwork: AnimeArtwork? = null
    private var currentDifficulty: ColoringDifficulty = ColoringDifficulty.fromName(difficultyName)
    private var currentPuzzle: SegmentedPuzzle? = null
    private var filledRegions: BooleanArray = BooleanArray(0)
    private var canvasPixels: IntArray = IntArray(0)
    private var canvasBitmap: Bitmap? = null
    private val undoStack = ArrayDeque<Int>()
    private var currentPrefs = UserPreferences()
    private var saveJob: Job? = null
    private var nudgeJob: Job? = null
    private var renderVersion = 0L
    private var hintCycleCursor = 0

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                currentPrefs = prefs
                val s = _state.value
                if (s is ColoringScreenState.Ready) {
                    _state.value = s.copy(preferences = prefs)
                }
            }
        }
        loadPuzzle()
    }

    private fun loadPuzzle() {
        viewModelScope.launch {
            _state.value = ColoringScreenState.Loading
            try {
                val artwork = repository.resolveArtwork(artworkId)
                    ?: throw IllegalStateException("Artwork not found.")
                currentArtwork = artwork
                val savedProgress = repository.getProgress(artworkId)
                val difficulty = ColoringDifficulty.fromName(difficultyName)
                currentDifficulty = difficulty

                val puzzle = PaintByNumberEngine.loadOrBuildPuzzle(appContext, artwork, difficulty)
                currentPuzzle = puzzle

                val regionCount = puzzle.regionCount
                filledRegions = BooleanArray(regionCount)
                if (savedProgress != null && savedProgress.difficultyName == difficulty.name) {
                    for (rId in savedProgress.decodeFilledSet()) {
                        if (rId in 0 until regionCount) {
                            filledRegions[rId] = true
                        }
                    }
                }

                canvasPixels = IntArray(puzzle.width * puzzle.height)
                val bmp = Bitmap.createBitmap(puzzle.width, puzzle.height, Bitmap.Config.ARGB_8888)
                canvasBitmap = bmp

                val initialColorIdx = findFirstIncompleteColorIndex(puzzle, filledRegions)
                refreshCanvasAndState(activeColorIdx = initialColorIdx)
            } catch (e: Exception) {
                _state.value = ColoringScreenState.Error(
                    e.message ?: "Failed to prepare coloring page."
                )
            }
        }
    }

    private fun refreshCanvasAndState(
        activeColorIdx: Int,
        showOriginalPeek: Boolean = (_state.value as? ColoringScreenState.Ready)?.showOriginalPeek ?: false,
        persistentHintTarget: HintTargetEffect? = (_state.value as? ColoringScreenState.Ready)?.persistentHintTarget,
        wrongColorNudge: Int? = null,
        statusBanner: String? = null
    ) {
        val puzzle = currentPuzzle ?: return
        val artwork = currentArtwork ?: return
        val bmp = canvasBitmap ?: return

        PaintByNumberEngine.renderCanvasBuffer(
            puzzle = puzzle,
            filledRegions = filledRegions,
            activeColorIndex = activeColorIdx,
            outPixels = canvasPixels
        )
        bmp.setPixels(canvasPixels, 0, puzzle.width, 0, 0, puzzle.width, puzzle.height)
        val snapshot = bmp.copy(Bitmap.Config.ARGB_8888, false).asImageBitmap()

        val paletteEntries = buildPaletteEntries(puzzle, filledRegions)
        val filledCount = filledRegions.count { it }
        val completed = puzzle.regionCount > 0 && filledCount >= puzzle.regionCount
        renderVersion++

        _state.value = ColoringScreenState.Ready(
            artwork = artwork,
            difficulty = currentDifficulty,
            puzzle = puzzle,
            displayImage = snapshot,
            originalImage = puzzle.originalBitmap.asImageBitmap(),
            palette = paletteEntries,
            activeColorIndex = activeColorIdx,
            filledRegions = filledRegions.copyOf(),
            filledCount = filledCount,
            totalRegions = puzzle.regionCount,
            canUndo = undoStack.isNotEmpty(),
            isCompleted = completed,
            showOriginalPeek = showOriginalPeek,
            preferences = currentPrefs,
            persistentHintTarget = persistentHintTarget,
            wrongColorNudge = wrongColorNudge,
            statusBanner = statusBanner,
            renderVersion = renderVersion
        )
    }

    fun selectColor(colorIndex: Int) {
        val s = _state.value as? ColoringScreenState.Ready ?: return
        if (colorIndex !in s.puzzle.paletteColors.indices) return
        hintCycleCursor = 0
        refreshCanvasAndState(
            activeColorIdx = colorIndex,
            persistentHintTarget = null,
            wrongColorNudge = null
        )
    }

    fun onCanvasTap(imageX: Float, imageY: Float) {
        val s = _state.value as? ColoringScreenState.Ready ?: return
        if (s.showOriginalPeek) return
        val puzzle = s.puzzle
        val regionId = PaintByNumberEngine.findTapTargetRegion(
            puzzle = puzzle,
            filledRegions = filledRegions,
            activeColorIndex = s.activeColorIndex,
            imageX = imageX,
            imageY = imageY,
            snapRadiusPx = 6
        )
        if (regionId !in 0 until puzzle.regionCount) return
        if (filledRegions[regionId]) return

        val region = puzzle.regions[regionId]
        if (region.colorIndex != s.activeColorIndex) {
            triggerWrongColorNudge(region.colorIndex + 1)
            return
        }

        filledRegions[regionId] = true
        undoStack.addLast(regionId)
        if (undoStack.size > 150) undoStack.removeFirst()

        if (currentPrefs.hapticsEnabled) {
            _hapticPulse.tryEmit(Unit)
        }
        _splashEvents.tryEmit(
            FillSplashEffect(
                x = region.labelX,
                y = region.labelY,
                color = Color(puzzle.paletteColors[region.colorIndex]),
                id = System.nanoTime()
            )
        )

        val clearedHint = if (s.persistentHintTarget?.regionId == regionId) null else s.persistentHintTarget

        var nextColorIdx = s.activeColorIndex
        var banner: String? = null
        val updatedEntries = buildPaletteEntries(puzzle, filledRegions)
        if (currentPrefs.autoSwitchColor && updatedEntries[s.activeColorIndex].isCompleted) {
            val next = findFirstIncompleteColorIndex(puzzle, filledRegions)
            if (next != s.activeColorIndex) {
                banner = "Color #${s.activeColorIndex + 1} complete! Switched to #${next + 1}"
                nextColorIdx = next
                hintCycleCursor = 0
            }
        }

        refreshCanvasAndState(
            activeColorIdx = nextColorIdx,
            persistentHintTarget = if (nextColorIdx != s.activeColorIndex) null else clearedHint,
            wrongColorNudge = null,
            statusBanner = banner
        )
        scheduleSaveProgress()

        if (banner != null) {
            nudgeJob?.cancel()
            nudgeJob = viewModelScope.launch {
                delay(2200)
                val curr = _state.value as? ColoringScreenState.Ready ?: return@launch
                _state.value = curr.copy(statusBanner = null)
            }
        }
    }

    private fun triggerWrongColorNudge(expectedNumber: Int) {
        val s = _state.value as? ColoringScreenState.Ready ?: return
        _state.value = s.copy(wrongColorNudge = expectedNumber)
        nudgeJob?.cancel()
        nudgeJob = viewModelScope.launch {
            delay(2600)
            val curr = _state.value as? ColoringScreenState.Ready ?: return@launch
            _state.value = curr.copy(wrongColorNudge = null)
        }
    }

    fun undo() {
        val s = _state.value as? ColoringScreenState.Ready ?: return
        if (undoStack.isEmpty()) return
        val lastRegionId = undoStack.removeLast()
        if (lastRegionId in filledRegions.indices) {
            filledRegions[lastRegionId] = false
            val targetColor = s.puzzle.regions[lastRegionId].colorIndex
            refreshCanvasAndState(activeColorIdx = targetColor, persistentHintTarget = null)
            scheduleSaveProgress()
        }
    }

    fun locateHintRegion() {
        val s = _state.value as? ColoringScreenState.Ready ?: return
        val puzzle = s.puzzle
        var targetColor = s.activeColorIndex
        var candidates = puzzle.regions
            .filter { !filledRegions[it.id] && it.colorIndex == targetColor }
            .sortedBy { it.pixelCount }

        if (candidates.isEmpty()) {
            targetColor = findFirstIncompleteColorIndex(puzzle, filledRegions)
            candidates = puzzle.regions
                .filter { !filledRegions[it.id] && it.colorIndex == targetColor }
                .sortedBy { it.pixelCount }
            hintCycleCursor = 0
        }
        if (candidates.isEmpty()) return

        val chosen = candidates[hintCycleCursor % candidates.size]
        hintCycleCursor++

        val hintEffect = HintTargetEffect(
            regionId = chosen.id,
            targetX = chosen.labelX,
            targetY = chosen.labelY,
            radius = chosen.radius,
            colorNumber = targetColor + 1,
            id = System.nanoTime()
        )

        if (targetColor != s.activeColorIndex) {
            refreshCanvasAndState(
                activeColorIdx = targetColor,
                persistentHintTarget = hintEffect,
                statusBanner = "Located #${targetColor + 1} (${candidates.size} left)"
            )
        } else {
            _state.value = s.copy(persistentHintTarget = hintEffect)
        }
        _hintCameraEvents.tryEmit(hintEffect)
    }

    fun clearHintTarget() {
        val s = _state.value as? ColoringScreenState.Ready ?: return
        if (s.persistentHintTarget != null) {
            _state.value = s.copy(persistentHintTarget = null)
        }
    }

    fun toggleOriginalPeek(show: Boolean) {
        val s = _state.value as? ColoringScreenState.Ready ?: return
        _state.value = s.copy(showOriginalPeek = show)
    }

    fun setAutoSwitchColor(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoSwitchColor(enabled)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHapticsEnabled(enabled)
        }
    }

    fun restartCanvas() {
        filledRegions.fill(false)
        undoStack.clear()
        hintCycleCursor = 0
        refreshCanvasAndState(activeColorIdx = 0, persistentHintTarget = null)
        viewModelScope.launch {
            repository.saveProgress(
                artwork = currentArtwork ?: return@launch,
                difficulty = currentDifficulty,
                filledRegions = filledRegions,
                previewBitmap = canvasBitmap
            )
        }
    }

    fun getShareableBitmap(): Bitmap? {
        val bmp = canvasBitmap ?: return null
        return bmp.copy(Bitmap.Config.ARGB_8888, false)
    }

    private fun scheduleSaveProgress() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(400)
            persistNow()
        }
    }

    fun flushSave() {
        viewModelScope.launch {
            persistNow()
        }
    }

    private suspend fun persistNow() {
        val artwork = currentArtwork ?: return
        if (filledRegions.isEmpty()) return
        withContext(Dispatchers.IO) {
            repository.saveProgress(
                artwork = artwork,
                difficulty = currentDifficulty,
                filledRegions = filledRegions,
                previewBitmap = canvasBitmap
            )
        }
    }

    override fun onCleared() {
        saveJob?.cancel()
        super.onCleared()
    }

    private fun buildPaletteEntries(puzzle: SegmentedPuzzle, filled: BooleanArray): List<PaletteEntry> {
        val counts = IntArray(puzzle.colorCount)
        val filledCounts = IntArray(puzzle.colorCount)
        for (region in puzzle.regions) {
            counts[region.colorIndex]++
            if (filled[region.id]) {
                filledCounts[region.colorIndex]++
            }
        }
        return puzzle.paletteColors.mapIndexed { idx, argb ->
            PaletteEntry(
                index = idx,
                number = idx + 1,
                argb = argb,
                totalRegions = counts[idx],
                filledRegions = filledCounts[idx]
            )
        }
    }

    private fun findFirstIncompleteColorIndex(puzzle: SegmentedPuzzle, filled: BooleanArray): Int {
        val entries = buildPaletteEntries(puzzle, filled)
        return entries.firstOrNull { !it.isCompleted }?.index ?: 0
    }

    class Factory(
        private val appContext: Context,
        private val repository: AnimeRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val artworkId: String,
        private val difficultyName: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ColoringViewModel(
                appContext = appContext,
                repository = repository,
                preferencesRepository = preferencesRepository,
                artworkId = artworkId,
                difficultyName = difficultyName
            ) as T
        }
    }
}
