package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.engine.PaletteEntry
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SuccessMint
import com.example.ui.viewmodel.ColoringScreenState
import com.example.ui.viewmodel.ColoringViewModel
import com.example.ui.viewmodel.FillSplashEffect
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun ColoringScreen(
    viewModel: ColoringViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    var showMenu by remember { mutableStateOf(false) }
    var showRestartConfirm by remember { mutableStateOf(false) }
    var celebrationDismissed by remember { mutableStateOf(false) }

    val handleBack: () -> Unit = {
        viewModel.flushSave()
        onNavigateBack()
    }

    BackHandler(onBack = handleBack)

    DisposableEffect(Unit) {
        onDispose {
            viewModel.flushSave()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.hapticPulse.collect {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when (val s = state) {
            is ColoringScreenState.Loading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.5.dp
                    )
                    Text(
                        text = "Preparing High-Res Anime Canvas...",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Extracting rich anime colors & crisp regions",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            is ColoringScreenState.Error -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = s.message,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(onClick = handleBack, modifier = Modifier.height(48.dp)) {
                        Text("Back to Gallery")
                    }
                }
            }

            is ColoringScreenState.Ready -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    StudioTopBar(
                        state = s,
                        onBack = handleBack,
                        onUndo = { viewModel.undo() },
                        onTogglePeek = { viewModel.toggleOriginalPeek(!s.showOriginalPeek) },
                        showMenu = showMenu,
                        onMenuExpandedChange = { showMenu = it },
                        onToggleAutoSwitch = { viewModel.setAutoSwitchColor(it) },
                        onToggleHaptics = { viewModel.setHapticsEnabled(it) },
                        onShare = {
                            viewModel.getShareableBitmap()?.let { bmp ->
                                shareColoredArtwork(context, bmp, s.artwork.title)
                            }
                        },
                        onRequestRestart = {
                            showMenu = false
                            showRestartConfirm = true
                        }
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        InteractiveColoringCanvas(
                            state = s,
                            viewModel = viewModel,
                            onTapImagePoint = { ix, iy -> viewModel.onCanvasTap(ix, iy) },
                            onHintClick = { viewModel.locateHintRegion() }
                        )

                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp, start = 16.dp, end = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AnimatedVisibility(
                                visible = s.showOriginalPeek,
                                enter = fadeIn() + slideInVertically { -it },
                                exit = fadeOut() + slideOutVertically { -it }
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondary,
                                    shape = RoundedCornerShape(999.dp),
                                    shadowElevation = 4.dp
                                ) {
                                    Text(
                                        text = "Reference Art Preview (Tap Eye icon to resume)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = s.persistentHintTarget != null && !s.showOriginalPeek,
                                enter = fadeIn() + slideInVertically { -it },
                                exit = fadeOut() + slideOutVertically { -it }
                            ) {
                                val targetNum = s.persistentHintTarget?.colorNumber ?: (s.activeColorIndex + 1)
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(999.dp),
                                    shadowElevation = 6.dp,
                                    border = BorderStroke(1.5.dp, Color(0xFFE11D48))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Tap the glowing #$targetNum target",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        IconButton(
                                            onClick = { viewModel.clearHintTarget() },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Hide target marker",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = s.wrongColorNudge != null,
                                enter = fadeIn() + slideInVertically { -it },
                                exit = fadeOut() + slideOutVertically { -it }
                            ) {
                                val expected = s.wrongColorNudge ?: 1
                                Surface(
                                    modifier = Modifier.clickable { viewModel.selectColor(expected - 1) },
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(999.dp),
                                    shadowElevation = 6.dp,
                                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "This area is #$expected",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Switch",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = s.statusBanner != null,
                                enter = fadeIn() + slideInVertically { -it },
                                exit = fadeOut() + slideOutVertically { -it }
                            ) {
                                Surface(
                                    color = SuccessMint,
                                    shape = RoundedCornerShape(999.dp),
                                    shadowElevation = 4.dp
                                ) {
                                    Text(
                                        text = s.statusBanner ?: "",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    PaletteDock(
                        palette = s.palette,
                        activeColorIndex = s.activeColorIndex,
                        onSelectColor = { idx -> viewModel.selectColor(idx) }
                    )
                }

                if (s.isCompleted && !celebrationDismissed) {
                    CompletionCelebrationOverlay(
                        artworkTitle = s.artwork.title,
                        totalRegions = s.totalRegions,
                        colorCount = s.palette.size,
                        onShare = {
                            viewModel.getShareableBitmap()?.let { bmp ->
                                shareColoredArtwork(context, bmp, s.artwork.title)
                            }
                        },
                        onInspectCanvas = { celebrationDismissed = true },
                        onBackToGallery = handleBack
                    )
                }
            }
        }
    }

    if (showRestartConfirm) {
        AlertDialog(
            onDismissRequest = { showRestartConfirm = false },
            title = { Text("Restart Coloring Page?") },
            text = { Text("This will clear all colored regions on this canvas so you can paint it again from scratch.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestartConfirm = false
                        celebrationDismissed = false
                        viewModel.restartCanvas()
                    }
                ) {
                    Text("Restart", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestartConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StudioTopBar(
    state: ColoringScreenState.Ready,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onTogglePeek: () -> Unit,
    showMenu: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onToggleAutoSwitch: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onShare: () -> Unit,
    onRequestRestart: () -> Unit
) {
    val pct = (state.progressFraction * 100).toInt()
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.artwork.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$pct% · ${state.filledCount}/${state.totalRegions} regions",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.isCompleted) SuccessMint else MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = onUndo,
                    enabled = state.canUndo && !state.showOriginalPeek,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = stringResource(R.string.cd_undo)
                    )
                }

                IconButton(
                    onClick = onTogglePeek,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("peek_original_button")
                ) {
                    Icon(
                        imageVector = if (state.showOriginalPeek) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = stringResource(R.string.cd_preview_toggle),
                        tint = if (state.showOriginalPeek) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }

                Box {
                    IconButton(
                        onClick = { onMenuExpandedChange(true) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("studio_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Studio options"
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { onMenuExpandedChange(false) }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.auto_switch_label)) },
                            trailingIcon = {
                                Switch(
                                    checked = state.preferences.autoSwitchColor,
                                    onCheckedChange = onToggleAutoSwitch
                                )
                            },
                            onClick = { onToggleAutoSwitch(!state.preferences.autoSwitchColor) }
                        )
                        DropdownMenuItem(
                            text = { Text("Haptic Feedback") },
                            trailingIcon = {
                                Switch(
                                    checked = state.preferences.hapticsEnabled,
                                    onCheckedChange = onToggleHaptics
                                )
                            },
                            onClick = { onToggleHaptics(!state.preferences.hapticsEnabled) }
                        )
                        DropdownMenuItem(
                            text = { Text("Share Artwork") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Share, contentDescription = null)
                            },
                            onClick = {
                                onMenuExpandedChange(false)
                                onShare()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Restart Page") },
                            leadingIcon = {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                            },
                            onClick = onRequestRestart
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { state.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = if (state.isCompleted) SuccessMint else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun InteractiveColoringCanvas(
    state: ColoringScreenState.Ready,
    viewModel: ColoringViewModel,
    onTapImagePoint: (Float, Float) -> Unit,
    onHintClick: () -> Unit
) {
    val puzzle = state.puzzle
    val scope = rememberCoroutineScope()

    var canvasWidth by remember { mutableFloatStateOf(1f) }
    var canvasHeight by remember { mutableFloatStateOf(1f) }

    var userScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    var activeSplash by remember { mutableStateOf<FillSplashEffect?>(null) }
    val splashProgress = remember { Animatable(0f) }

    // Continuous smooth radar pulse when persistentHintTarget is active
    val infinitePulse = rememberInfiniteTransition(label = "hint_radar")
    val radarPhase by infinitePulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "radar_phase"
    )

    val baseScale = remember(canvasWidth, canvasHeight, puzzle.width, puzzle.height) {
        if (canvasWidth <= 1f || canvasHeight <= 1f) 1f
        else min(canvasWidth / puzzle.width.toFloat(), canvasHeight / puzzle.height.toFloat()) * 0.94f
    }
    val baseDrawW = puzzle.width * baseScale
    val baseDrawH = puzzle.height * baseScale
    val baseLeft = (canvasWidth - baseDrawW) / 2f
    val baseTop = (canvasHeight - baseDrawH) / 2f

    fun clampPan(rawPan: Offset, scale: Float): Offset {
        val maxPanX = max(0f, (baseDrawW * scale - canvasWidth * 0.35f) * 0.5f + canvasWidth * 0.25f)
        val maxPanY = max(0f, (baseDrawH * scale - canvasHeight * 0.35f) * 0.5f + canvasHeight * 0.25f)
        return Offset(
            x = rawPan.x.coerceIn(-maxPanX, maxPanX),
            y = rawPan.y.coerceIn(-maxPanY, maxPanY)
        )
    }

    fun screenToImage(screenPt: Offset): Offset {
        val unscaledX = (screenPt.x - panOffset.x - canvasWidth / 2f) / userScale + canvasWidth / 2f
        val unscaledY = (screenPt.y - panOffset.y - canvasHeight / 2f) / userScale + canvasHeight / 2f
        return Offset(
            x = (unscaledX - baseLeft) / baseScale,
            y = (unscaledY - baseTop) / baseScale
        )
    }

    fun imageToScreen(ix: Float, iy: Float): Offset {
        val unscaledX = baseLeft + ix * baseScale
        val unscaledY = baseTop + iy * baseScale
        return Offset(
            x = canvasWidth / 2f + (unscaledX - canvasWidth / 2f) * userScale + panOffset.x,
            y = canvasHeight / 2f + (unscaledY - canvasHeight / 2f) * userScale + panOffset.y
        )
    }

    LaunchedEffect(Unit) {
        viewModel.splashEvents.collect { effect ->
            activeSplash = effect
            splashProgress.snapTo(0f)
            splashProgress.animateTo(1f, animationSpec = tween(360, easing = FastOutSlowInEasing))
            activeSplash = null
        }
    }

    LaunchedEffect(Unit) {
        viewModel.hintCameraEvents.collect { hint ->
            val startScale = userScale
            // Zoom closer automatically for small regions so user can tap effortlessly
            val desiredScale = if (hint.radius < 10f) 5.5f else 4.2f
            val targetScale = max(userScale, desiredScale).coerceAtMost(8.5f)
            val unscaledX = baseLeft + hint.targetX * baseScale
            val unscaledY = baseTop + hint.targetY * baseScale
            val targetPan = clampPan(
                Offset(
                    x = -(unscaledX - canvasWidth / 2f) * targetScale,
                    y = -(unscaledY - canvasHeight / 2f) * targetScale
                ),
                targetScale
            )
            val startPan = panOffset

            val anim = Animatable(0f)
            anim.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing)) {
                val t = value
                userScale = startScale + (targetScale - startScale) * t
                panOffset = Offset(
                    x = startPan.x + (targetPan.x - startPan.x) * t,
                    y = startPan.y + (targetPan.y - startPan.y) * t
                )
            }
        }
    }

    val textMeasurer = rememberTextMeasurer()
    val normalLayouts = remember(puzzle.colorCount) {
        List(puzzle.colorCount) { idx ->
            textMeasurer.measure(
                text = (idx + 1).toString(),
                style = TextStyle(
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = Color(0xFF1E293B)
                )
            )
        }
    }
    val highlightLayouts = remember(puzzle.colorCount) {
        List(puzzle.colorCount) { idx ->
            textMeasurer.measure(
                text = (idx + 1).toString(),
                style = TextStyle(
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = Color(0xFF1E1B4B)
                )
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .clipToBounds()
            .onSizeChanged { size ->
                canvasWidth = size.width.toFloat().coerceAtLeast(1f)
                canvasHeight = size.height.toFloat().coerceAtLeast(1f)
            }
            .pointerInput(puzzle.artworkId, state.showOriginalPeek) {
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        val startScale = userScale
                        val startPan = panOffset
                        val targetScale = if (userScale > 1.8f) 1f else 3.0f
                        val targetPan = if (targetScale == 1f) {
                            Offset.Zero
                        } else {
                            val cx = tapOffset.x - canvasWidth / 2f
                            val cy = tapOffset.y - canvasHeight / 2f
                            val eff = targetScale / startScale
                            clampPan(
                                Offset(
                                    x = (startPan.x - cx) * eff + cx,
                                    y = (startPan.y - cy) * eff + cy
                                ),
                                targetScale
                            )
                        }
                        scope.launch {
                            val anim = Animatable(0f)
                            anim.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) {
                                userScale = startScale + (targetScale - startScale) * value
                                panOffset = Offset(
                                    x = startPan.x + (targetPan.x - startPan.x) * value,
                                    y = startPan.y + (targetPan.y - startPan.y) * value
                                )
                            }
                        }
                    },
                    onTap = { tapOffset ->
                        if (state.showOriginalPeek) return@detectTapGestures
                        val imgPt = screenToImage(tapOffset)
                        if (imgPt.x in 0f..puzzle.width.toFloat() && imgPt.y in 0f..puzzle.height.toFloat()) {
                            onTapImagePoint(imgPt.x, imgPt.y)
                        }
                    }
                )
            }
            .pointerInput(puzzle.artworkId) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val newScale = (userScale * zoom).coerceIn(1f, 10f)
                    val effZoom = newScale / userScale
                    val cx = centroid.x - canvasWidth / 2f
                    val cy = centroid.y - canvasHeight / 2f
                    val rawPan = Offset(
                        x = (panOffset.x - cx) * effZoom + cx + pan.x,
                        y = (panOffset.y - cy) * effZoom + cy + pan.y
                    )
                    userScale = newScale
                    panOffset = if (newScale <= 1.01f) {
                        clampPan(rawPan * 0.6f, 1f)
                    } else {
                        clampPan(rawPan, newScale)
                    }
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("coloring_canvas")
        ) {
            @Suppress("UNUSED_VARIABLE")
            val versionTick = state.renderVersion

            val topLeft = imageToScreen(0f, 0f)
            val bottomRight = imageToScreen(puzzle.width.toFloat(), puzzle.height.toFloat())
            val dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt())
            val dstSize = IntSize(
                width = (bottomRight.x - topLeft.x).roundToInt().coerceAtLeast(1),
                height = (bottomRight.y - topLeft.y).roundToInt().coerceAtLeast(1)
            )

            drawRect(
                color = Color.Black.copy(alpha = 0.08f),
                topLeft = Offset(topLeft.x + 6f, topLeft.y + 8f),
                size = Size(dstSize.width.toFloat(), dstSize.height.toFloat())
            )

            val imageToDraw = if (state.showOriginalPeek) state.originalImage else state.displayImage
            drawImage(
                image = imageToDraw,
                dstOffset = dstOffset,
                dstSize = dstSize,
                filterQuality = FilterQuality.Low
            )

            // High-visibility vector number labels with soft translucent pill halos
            if (!state.showOriginalPeek) {
                val scaleFactor = baseScale * userScale
                val filled = state.filledRegions
                val activeColorIdx = state.activeColorIndex
                for (region in puzzle.regions) {
                    if (filled[region.id]) continue

                    val isActive = region.colorIndex == activeColorIdx
                    val minDiameter = if (isActive) 5.5f else 10.5f
                    if (region.radius * 2f * scaleFactor < minDiameter) continue

                    val pt = imageToScreen(region.labelX, region.labelY)
                    if (pt.x < -36f || pt.x > size.width + 36f || pt.y < -36f || pt.y > size.height + 36f) {
                        continue
                    }

                    val layout = if (isActive) {
                        highlightLayouts[region.colorIndex]
                    } else {
                        normalLayouts[region.colorIndex]
                    }
                    val lw = layout.size.width.toFloat()
                    val lh = layout.size.height.toFloat()
                    val drawPos = Offset(x = pt.x - lw / 2f, y = pt.y - lh / 2f)

                    // Pill halo keeps number razor-sharp over stripes & line-art borders
                    val padX = if (isActive) 5f else 3.5f
                    val padY = if (isActive) 2.5f else 1.5f
                    drawRoundRect(
                        color = if (isActive) Color.White.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.72f),
                        topLeft = Offset(drawPos.x - padX, drawPos.y - padY),
                        size = Size(lw + padX * 2f, lh + padY * 2f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    if (isActive) {
                        drawRoundRect(
                            color = Color(0xFF4338CA).copy(alpha = 0.45f),
                            topLeft = Offset(drawPos.x - padX, drawPos.y - padY),
                            size = Size(lw + padX * 2f, lh + padY * 2f),
                            cornerRadius = CornerRadius(10f, 10f),
                            style = Stroke(width = 1.5f)
                        )
                    }

                    drawText(textLayoutResult = layout, topLeft = drawPos)
                }
            }

            // Fill splash ripple effect
            activeSplash?.let { splash ->
                val p = splashProgress.value
                val pt = imageToScreen(splash.x, splash.y)
                drawCircle(
                    color = splash.color.copy(alpha = (1f - p) * 0.75f),
                    radius = (18f + 56f * p),
                    center = pt,
                    style = Stroke(width = 4.5f * (1f - p * 0.5f))
                )
            }

            // Persistent radar crosshair beacon until region is colored
            state.persistentHintTarget?.let { hint ->
                if (!state.showOriginalPeek) {
                    val pt = imageToScreen(hint.targetX, hint.targetY)
                    val p = radarPhase
                    val outerRadius = 22f + p * 46f
                    // Expanding outer radar wave
                    drawCircle(
                        color = Color(0xFFE11D48).copy(alpha = (1f - p) * 0.95f),
                        radius = outerRadius,
                        center = pt,
                        style = Stroke(width = 5f)
                    )
                    // Steady inner precision ring
                    drawCircle(
                        color = Color(0xFFF59E0B),
                        radius = 18f,
                        center = pt,
                        style = Stroke(width = 3.5f)
                    )
                    // Crosshair ticks pointing straight at the region
                    val tickInner = 23f
                    val tickOuter = 36f
                    val tickColor = Color(0xFFE11D48)
                    drawLine(tickColor, Offset(pt.x - tickOuter, pt.y), Offset(pt.x - tickInner, pt.y), strokeWidth = 4f, cap = StrokeCap.Round)
                    drawLine(tickColor, Offset(pt.x + tickInner, pt.y), Offset(pt.x + tickOuter, pt.y), strokeWidth = 4f, cap = StrokeCap.Round)
                    drawLine(tickColor, Offset(pt.x, pt.y - tickOuter), Offset(pt.x, pt.y - tickInner), strokeWidth = 4f, cap = StrokeCap.Round)
                    drawLine(tickColor, Offset(pt.x, pt.y + tickInner), Offset(pt.x, pt.y + tickOuter), strokeWidth = 4f, cap = StrokeCap.Round)
                }
            }
        }

        // Right-side floating tools (Fit Screen + Prominent Find Target pill)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.End
        ) {
            AnimatedVisibility(
                visible = userScale > 1.06f || panOffset.getDistance() > 14f,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        val sScale = userScale
                        val sPan = panOffset
                        scope.launch {
                            val anim = Animatable(0f)
                            anim.animateTo(1f, tween(260, easing = FastOutSlowInEasing)) {
                                userScale = sScale + (1f - sScale) * value
                                panOffset = Offset(
                                    x = sPan.x * (1f - value),
                                    y = sPan.y * (1f - value)
                                )
                            }
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("reset_zoom_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomOutMap,
                        contentDescription = stringResource(R.string.cd_reset_zoom)
                    )
                }
            }

            if (!state.isCompleted) {
                val remaining = state.activeRemainingCount
                ExtendedFloatingActionButton(
                    onClick = onHintClick,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hint_button"),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = stringResource(R.string.cd_hint),
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    text = {
                        Text(
                            text = if (remaining > 0) "Find · $remaining" else "Find Next",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun PaletteDock(
    palette: List<PaletteEntry>,
    activeColorIndex: Int,
    onSelectColor: (Int) -> Unit
) {
    val listState = rememberLazyListState()

    LaunchedEffect(activeColorIndex) {
        if (activeColorIndex in palette.indices) {
            listState.animateScrollToItem(index = activeColorIndex)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 10.dp, bottom = 10.dp)
        ) {
            val activeEntry = palette.getOrNull(activeColorIndex)
            if (activeEntry != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Color #${activeEntry.number}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (activeEntry.isCompleted) {
                            "All regions filled"
                        } else {
                            "${activeEntry.filledRegions} of ${activeEntry.totalRegions} regions"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (activeEntry.isCompleted) SuccessMint else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(palette, key = { it.index }) { entry ->
                    PaletteSwatchItem(
                        entry = entry,
                        isSelected = entry.index == activeColorIndex,
                        onClick = { onSelectColor(entry.index) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PaletteSwatchItem(
    entry: PaletteEntry,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.1f else 1f,
        animationSpec = spring(dampingRatio = 0.65f),
        label = "swatch_scale"
    )
    val textColor = if (entry.color.luminance() > 0.56f) Color(0xFF18181B) else Color.White
    val primaryColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .size(56.dp)
            .scale(scale)
            .alpha(if (entry.isCompleted && !isSelected) 0.55f else 1f)
            .testTag("palette_swatch_${entry.number}")
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = if (isSelected) 3.5.dp.toPx() else 1.5.dp.toPx()
            val pad = strokePx / 2f
            drawArc(
                color = if (isSelected) primaryColor.copy(alpha = 0.25f) else Color.Gray.copy(alpha = 0.22f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = Size(size.width - strokePx, size.height - strokePx),
                style = Stroke(width = strokePx)
            )
            if (entry.progress > 0f) {
                drawArc(
                    color = if (entry.isCompleted) SuccessMint else primaryColor,
                    startAngle = -90f,
                    sweepAngle = 360f * entry.progress,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        Surface(
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            color = entry.color,
            border = BorderStroke(
                width = 1.dp,
                color = if (entry.color.luminance() > 0.9f) Color(0xFFD4D4D8) else Color.Transparent
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (entry.isCompleted) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Color #${entry.number} complete",
                        tint = textColor,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = entry.number.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletionCelebrationOverlay(
    artworkTitle: String,
    totalRegions: Int,
    colorCount: Int,
    onShare: () -> Unit,
    onInspectCanvas: () -> Unit,
    onBackToGallery: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "celebration_sparkle")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "sparkle_phase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val colors = listOf(
                Color(0xFFFB7185),
                Color(0xFF38BDF8),
                Color(0xFFFBBF24),
                Color(0xFF34D399),
                Color(0xFFA78BFA)
            )
            for (i in 0 until 26) {
                val xFrac = ((i * 37) % 100) / 100f
                val yFrac = (((i * 53) % 100) / 100f + phase) % 1f
                drawCircle(
                    color = colors[i % colors.size].copy(alpha = 0.7f),
                    radius = (4f + (i % 4) * 2.5f),
                    center = Offset(size.width * xFrac, size.height * yFrac)
                )
            }
        }

        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .testTag("completion_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = SuccessMint.copy(alpha = 0.16f),
                    shape = CircleShape,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = SuccessMint,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Text(
                    text = "Masterpiece Complete!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "You painted \"$artworkTitle\" across $totalRegions regions and $colorCount anime colors.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onShare,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("share_completed_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share Artwork")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onInspectCanvas,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Inspect")
                    }
                    OutlinedButton(
                        onClick = onBackToGallery,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Gallery")
                    }
                }
            }
        }
    }
}

private fun shareColoredArtwork(context: Context, bitmap: Bitmap, title: String) {
    val shareDir = File(context.cacheDir, "shared_artworks")
    if (!shareDir.exists()) shareDir.mkdirs()
    val safeName = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").lowercase()
    val file = File(shareDir, "${safeName}_colored.png")
    FileOutputStream(file).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "My $title anime painting in AnimeColor")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share Anime Artwork"))
}
