package com.example.arrowescape.ui.gameplay

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.arrowescape.core.display.FrameMetricsMonitor
import com.example.arrowescape.core.display.PerfTelemetry
import com.example.arrowescape.core.display.RefreshRateManager
import com.example.arrowescape.core.theme.LocalArrowPalette
import com.example.arrowescape.game.engine.GamePhase
import com.example.arrowescape.game.engine.GameState
import com.example.arrowescape.game.models.GameMode
import com.example.arrowescape.game.models.GameSettings
import com.example.arrowescape.game.rendering.PuzzleBoardView
import kotlinx.coroutines.delay

@Composable
fun GameplayScreen(
    gameState: GameState,
    settings: GameSettings,
    hintsRemaining: Int,
    isGeneratingLevel: Boolean,
    hintEmptyMessage: Boolean,
    perfTelemetry: PerfTelemetry,
    frameMetricsMonitor: FrameMetricsMonitor,
    onArrowTapped: (Int) -> Unit,
    onExtractionFinished: () -> Unit,
    onMistakeFinished: () -> Unit,
    onRequestHint: () -> Unit,
    onDismissHintMessage: () -> Unit,
    onToggleGridGuides: (Boolean) -> Unit,
    onRestart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onNextLevel: () -> Unit,
    onBackToMenu: () -> Unit,
    modifier: Modifier = Modifier,
    autoClearsRemaining: Int = 100,
    xRaysRemaining: Int = 100,
    heartRefillsRemaining: Int = 100,
    isSuperSolving: Boolean = false,
    powerUpMessage: String? = null,
    onUseAutoClear: () -> Unit = {},
    onUseXRay: () -> Unit = {},
    onUseHeartRefill: () -> Unit = {},
    onActivateSuperPowerUp: (String) -> Boolean = { false },
    onStopSuperPowerUp: () -> Unit = {},
    onDismissPowerUpMessage: () -> Unit = {}
) {
    val palette = LocalArrowPalette.current
    val context = LocalContext.current
    val activity = context as? Activity

    var currentZoom by remember { mutableFloatStateOf(1f) }
    var boardViewRef by remember { mutableStateOf<PuzzleBoardView?>(null) }
    var showSuperPasswordDialog by remember { mutableStateOf(false) }

    // Apply preferred high refresh rate (120/90/60/30 Hz) on gameplay entry & restore on exit
    DisposableEffect(activity, settings.frameRatePreference, settings.showPerfOverlay) {
        RefreshRateManager.applyGameplayRefreshRate(activity, settings.frameRatePreference)
        if (settings.showPerfOverlay) {
            frameMetricsMonitor.start(activity)
        } else {
            frameMetricsMonitor.stop()
        }
        onDispose {
            frameMetricsMonitor.stop()
            RefreshRateManager.restoreMenuRefreshRate(activity)
        }
    }

    LaunchedEffect(hintEmptyMessage, powerUpMessage) {
        if (hintEmptyMessage || powerUpMessage != null) {
            delay(2200)
            if (hintEmptyMessage) onDismissHintMessage()
            if (powerUpMessage != null) onDismissPowerUpMessage()
        }
    }

    BackHandler {
        when (gameState.phase) {
            GamePhase.PAUSED -> onResume()
            GamePhase.LEVEL_COMPLETED, GamePhase.GAME_OVER -> onBackToMenu()
            else -> onBackToMenu()
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = gameState.progressFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "board_progress"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Back | Hearts | Restart + Pause
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBackToMenu,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(palette.secondaryBackground)
                        .testTag("gameplay_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.primaryLavender
                    )
                }

                // Hearts indicator
                if (gameState.unlimitedHearts) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.secondaryBackground)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AllInclusive,
                            contentDescription = "Unlimited Hearts",
                            tint = palette.primaryLavender,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Relaxed",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryText
                        )
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.testTag("hearts_row")
                    ) {
                        for (i in 1..gameState.maxHearts) {
                            val active = i <= gameState.heartsRemaining
                            val heartScale by animateFloatAsState(
                                targetValue = if (active) 1f else 0.78f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "heart_$i"
                            )
                            Icon(
                                imageVector = if (active) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (active) "Heart $i active" else "Heart $i lost",
                                tint = if (active) palette.heartRed else palette.disabledText,
                                modifier = Modifier
                                    .size(28.dp)
                                    .scale(heartScale)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onRestart,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(palette.secondaryBackground)
                            .testTag("gameplay_restart_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Restart Level",
                            tint = palette.primaryLavender
                        )
                    }
                    IconButton(
                        onClick = onPause,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(palette.secondaryBackground)
                            .testTag("gameplay_pause_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = "Pause",
                            tint = palette.primaryLavender
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Horizontal level progress bar (reference Screenshot 1)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val shapeSuffix = if (gameState.boardShape.displayName != "Classic") {
                        " • ${gameState.boardShape.displayName}"
                    } else ""
                    val headerLabel = when (gameState.mode) {
                        GameMode.CAMPAIGN -> "Level ${gameState.levelNumber}$shapeSuffix"
                        GameMode.DAILY -> "Daily$shapeSuffix"
                        GameMode.RELAXED -> "Relaxed #${gameState.levelNumber}$shapeSuffix"
                        GameMode.CHALLENGE -> "Challenge #${gameState.levelNumber}$shapeSuffix"
                    }
                    Text(
                        text = headerLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                        modifier = Modifier.testTag("gameplay_level_label")
                    )
                    Text(
                        text = "${gameState.extractedCount} / ${gameState.totalArrows}",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.secondaryText,
                        modifier = Modifier.testTag("gameplay_progress_text")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.secondaryBackground)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(palette.accentBlue)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Main centered Canvas puzzle board
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (isGeneratingLevel) {
                    CircularProgressIndicator(color = palette.accentBlue)
                } else {
                    AndroidView(
                        factory = { ctx ->
                            PuzzleBoardView(ctx).apply {
                                this.frameMetricsMonitor = frameMetricsMonitor
                                this.listener = object : PuzzleBoardView.Listener {
                                    override fun onArrowTapped(arrowId: Int) = onArrowTapped(arrowId)
                                    override fun onExtractionAnimationFinished() = onExtractionFinished()
                                    override fun onMistakeAnimationFinished() = onMistakeFinished()
                                    override fun onZoomChanged(zoom: Float) {
                                        currentZoom = zoom
                                    }
                                }
                                boardViewRef = this
                            }
                        },
                        update = { view ->
                            view.frameMetricsMonitor = frameMetricsMonitor
                            view.listener = object : PuzzleBoardView.Listener {
                                override fun onArrowTapped(arrowId: Int) = onArrowTapped(arrowId)
                                override fun onExtractionAnimationFinished() = onExtractionFinished()
                                override fun onMistakeAnimationFinished() = onMistakeFinished()
                                override fun onZoomChanged(zoom: Float) {
                                    currentZoom = zoom
                                }
                            }
                            view.updateRenderState(
                                boardWidth = gameState.boardWidth,
                                boardHeight = gameState.boardHeight,
                                boardShape = gameState.boardShape,
                                arrows = gameState.remainingArrows,
                                activeHint = gameState.activeHint,
                                activeAnimation = gameState.activeAnimation,
                                palette = palette,
                                showGridGuides = settings.showGridGuides,
                                reducedMotion = settings.reducedMotion,
                                animationSpeed = settings.animationSpeed,
                                xrayHints = gameState.xrayHints
                            )
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("puzzle_board_canvas")
                    )
                }

                // Developer-only performance overlay (off by default in production)
                if (settings.showPerfOverlay) {
                    Surface(
                        color = palette.secondaryBackground.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = "${perfTelemetry.measuredFps} FPS / ${perfTelemetry.displayRefreshHz}Hz",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primaryLavender
                            )
                            Text(
                                text = "avg %.1fms | p95 %.1fms | drop %d".format(
                                    perfTelemetry.avgFrameTimeMs,
                                    perfTelemetry.p95FrameTimeMs,
                                    perfTelemetry.droppedFrames
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText
                            )
                            Text(
                                text = "Thermal: ${perfTelemetry.thermalStatus}" + if (perfTelemetry.isPowerSave) " (PowerSave)" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText
                            )
                        }
                    }
                }
                // Floating Reset View pill above the bottom dock when zoomed
                androidx.compose.animation.AnimatedVisibility(
                    visible = currentZoom > 1.04f || currentZoom < 0.96f,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.secondaryBackground.copy(alpha = 0.94f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { boardViewRef?.resetViewport() }
                            .minimumInteractiveComponentSize()
                            .testTag("reset_zoom_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = "Reset Zoom",
                                tint = palette.primaryLavender,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Reset View",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primaryText
                            )
                        }
                    }
                }
            }

            // Bottom utility bar: Grid toggle on left, 5 Power-up buttons on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { onToggleGridGuides(!settings.showGridGuides) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (settings.showGridGuides) palette.controlBackground else palette.secondaryBackground)
                        .testTag("toggle_grid_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridOn,
                        contentDescription = "Toggle Grid Guides",
                        tint = if (settings.showGridGuides) palette.primaryText else palette.secondaryText
                    )
                }

                val isRelaxed = gameState.mode == GameMode.RELAXED
                val xrayActive = gameState.xrayHints.isNotEmpty()
                val canRefillHeart = !gameState.unlimitedHearts &&
                    gameState.heartsRemaining < gameState.maxHearts &&
                    heartRefillsRemaining > 0

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("powerups_dock")
                ) {
                    // Heart Refill power-up
                    PowerUpButton(
                        icon = Icons.Rounded.Favorite,
                        contentDescription = "Refill One Heart",
                        tint = palette.heartRed,
                        count = heartRefillsRemaining,
                        showBadge = !isRelaxed,
                        isActive = false,
                        isDimmed = isSuperSolving || !canRefillHeart,
                        testTag = "powerup_heart_button",
                        onClick = onUseHeartRefill
                    )

                    // X-Ray Scan power-up (highlights all clear arrows for 5s)
                    PowerUpButton(
                        icon = Icons.Rounded.Visibility,
                        contentDescription = "X-Ray Scan",
                        tint = if (xrayActive) palette.accentBlue else palette.primaryLavender,
                        count = xRaysRemaining,
                        showBadge = !isRelaxed,
                        isActive = xrayActive,
                        isDimmed = isSuperSolving || (!isRelaxed && xRaysRemaining <= 0 && !xrayActive),
                        testTag = "powerup_xray_button",
                        onClick = onUseXRay
                    )

                    // Auto-Clear / Zap power-up (extracts best clear arrow immediately)
                    PowerUpButton(
                        icon = Icons.Rounded.Bolt,
                        contentDescription = "Auto-Clear Arrow",
                        tint = palette.starGold,
                        count = autoClearsRemaining,
                        showBadge = !isRelaxed,
                        isActive = false,
                        isDimmed = isSuperSolving || (!isRelaxed && autoClearsRemaining <= 0),
                        testTag = "powerup_autoclear_button",
                        onClick = onUseAutoClear
                    )

                    // Hint power-up (highlights single best arrow)
                    PowerUpButton(
                        icon = Icons.Rounded.Lightbulb,
                        contentDescription = "Show Hint",
                        tint = palette.primaryLavender,
                        count = hintsRemaining,
                        showBadge = !isRelaxed,
                        isActive = gameState.activeHint != null,
                        isDimmed = isSuperSolving || (!isRelaxed && hintsRemaining <= 0 && gameState.activeHint == null),
                        testTag = "hint_button",
                        onClick = onRequestHint
                    )

                    // Super Power-Up (password-protected sequential full-level auto-clear)
                    SuperPowerUpButton(
                        isActive = isSuperSolving,
                        testTag = "powerup_super_button",
                        onClick = {
                            if (isSuperSolving) {
                                onStopSuperPowerUp()
                            } else if (gameState.phase == GamePhase.PLAYING && gameState.remainingArrows.isNotEmpty()) {
                                showSuperPasswordDialog = true
                            }
                        }
                    )
                }
            }
        }

        // Power-up status banner
        val bannerText = powerUpMessage ?: if (hintEmptyMessage) {
            "No hints left on this level!"
        } else null
        AnimatedVisibility(
            visible = bannerText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 84.dp)
        ) {
            Surface(
                color = palette.secondaryBackground.copy(alpha = 0.96f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = bannerText.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.primaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }

        // Level Completed Overlay
        AnimatedVisibility(
            visible = gameState.phase == GamePhase.LEVEL_COMPLETED,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut()
        ) {
            ResultModalOverlay(
                title = "Stage Cleared!",
                subtitle = "Completed in ${gameState.movesCount} moves • ${gameState.mistakesMade} mistakes",
                stars = gameState.earnedStars,
                primaryText = if (gameState.mode == GameMode.DAILY) "Back to Campaign" else "Next Level",
                primaryTag = "next_level_button",
                onPrimaryClick = onNextLevel,
                secondaryText = "Replay",
                onSecondaryClick = onRestart,
                onHomeClick = onBackToMenu
            )
        }

        // Game Over Overlay
        AnimatedVisibility(
            visible = gameState.phase == GamePhase.GAME_OVER,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut()
        ) {
            ResultModalOverlay(
                title = "Out of Hearts",
                subtitle = "Take a breath — every board has a clean exit sequence.",
                stars = 0,
                primaryText = "Try Again",
                primaryTag = "retry_button",
                onPrimaryClick = onRestart,
                secondaryText = "Back to Home",
                onSecondaryClick = onBackToMenu,
                onHomeClick = null
            )
        }

        // Pause Overlay
        AnimatedVisibility(
            visible = gameState.phase == GamePhase.PAUSED,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background.copy(alpha = 0.85f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = palette.secondaryBackground,
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Paused",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.primaryText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onResume,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accentBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Resume")
                        }
                        OutlinedButton(
                            onClick = onRestart,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = palette.primaryLavender)
                            Spacer(Modifier.width(8.dp))
                            Text("Restart Level", color = palette.primaryLavender)
                        }
                        OutlinedButton(
                            onClick = onBackToMenu,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = null, tint = palette.secondaryText)
                            Spacer(Modifier.width(8.dp))
                            Text("Exit to Menu", color = palette.secondaryText)
                        }
                    }
                }
            }
        }

        // Password modal for Super Power-Up
        AnimatedVisibility(
            visible = showSuperPasswordDialog && gameState.phase == GamePhase.PLAYING,
            enter = fadeIn() + scaleIn(initialScale = 0.94f),
            exit = fadeOut()
        ) {
            SuperPasswordDialog(
                onDismiss = { showSuperPasswordDialog = false },
                onSubmit = { enteredPassword ->
                    val valid = onActivateSuperPowerUp(enteredPassword)
                    if (valid) {
                        showSuperPasswordDialog = false
                    }
                    valid
                }
            )
        }
    }
}

@Composable
private fun PowerUpButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    count: Int,
    showBadge: Boolean,
    isActive: Boolean,
    isDimmed: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalArrowPalette.current
    val bgColor = if (isActive) palette.accentBlue.copy(alpha = 0.28f) else palette.controlBackground
    val badgeColor = if (count > 0) palette.accentBlue else palette.disabledText

    Box(contentAlignment = Alignment.TopEnd) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .background(bgColor)
                .then(
                    if (isActive) {
                        Modifier.border(width = 1.5.dp, color = palette.accentBlue, shape = CircleShape)
                    } else {
                        Modifier
                    }
                )
                .clickable(onClick = onClick)
                .alpha(if (isDimmed) 0.45f else 1f)
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }

        if (showBadge) {
            Box(
                modifier = Modifier
                    .offset(x = 6.dp, y = (-5).dp)
                    .clip(RoundedCornerShape(50))
                    .background(badgeColor)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primaryText,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SuperPowerUpButton(
    isActive: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalArrowPalette.current
    val bgColor = if (isActive) {
        palette.starGold.copy(alpha = 0.28f)
    } else {
        palette.controlBackground
    }
    val borderColor = if (isActive) palette.starGold else palette.starGold.copy(alpha = 0.55f)

    Box(contentAlignment = Alignment.TopEnd) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .background(bgColor)
                .border(width = 1.5.dp, color = borderColor, shape = CircleShape)
                .clickable(onClick = onClick)
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isActive) Icons.Rounded.Stop else Icons.Rounded.AutoAwesome,
                contentDescription = if (isActive) "Stop Super Power-Up" else "Super Power-Up (Password Required)",
                tint = palette.starGold,
                modifier = Modifier.size(22.dp)
            )
        }

        if (!isActive) {
            Box(
                modifier = Modifier
                    .offset(x = 4.dp, y = (-4).dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(palette.starGold),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Password Protected",
                    tint = palette.background,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

@Composable
private fun SuperPasswordDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Boolean
) {
    val palette = LocalArrowPalette.current
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun attemptUnlock() {
        val ok = onSubmit(password)
        if (!ok) {
            errorText = "Incorrect password. Try again."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background.copy(alpha = 0.85f))
            .imePadding()
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = palette.secondaryBackground,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .clickable(enabled = false) {}
                .testTag("super_password_dialog")
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(palette.starGold.copy(alpha = 0.16f))
                        .border(1.dp, palette.starGold.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = palette.starGold,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Super Power-Up",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.primaryText
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Enter the password to automatically release every arrow one by one and clear this level.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        if (errorText != null) errorText = null
                    },
                    label = { Text("Password") },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { msg ->
                        { Text(msg, color = palette.heartRed) }
                    },
                    visualTransformation = if (showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { showPassword = !showPassword },
                            modifier = Modifier.testTag("super_password_toggle_visibility")
                        ) {
                            Icon(
                                imageVector = if (showPassword) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                tint = palette.secondaryText
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { attemptUnlock() }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.starGold,
                        focusedLabelColor = palette.starGold,
                        cursorColor = palette.starGold,
                        unfocusedBorderColor = palette.primaryLavender.copy(alpha = 0.35f),
                        focusedTextColor = palette.primaryText,
                        unfocusedTextColor = palette.primaryText
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("super_password_input")
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("super_password_cancel_button")
                    ) {
                        Text("Cancel", color = palette.secondaryText)
                    }
                    Button(
                        onClick = ::attemptUnlock,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.starGold,
                            contentColor = palette.background
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("super_password_unlock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unlock", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultModalOverlay(
    title: String,
    subtitle: String,
    stars: Int,
    primaryText: String,
    primaryTag: String,
    onPrimaryClick: () -> Unit,
    secondaryText: String,
    onSecondaryClick: () -> Unit,
    onHomeClick: (() -> Unit)?
) {
    val palette = LocalArrowPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background.copy(alpha = 0.86f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = palette.secondaryBackground,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 400.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (stars > 0) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (s in 1..3) {
                            val earned = s <= stars
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (earned) palette.starGold else palette.disabledText.copy(alpha = 0.35f),
                                modifier = Modifier.size(if (s == 2) 48.dp else 40.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = palette.heartRed,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.primaryText
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.secondaryText
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onPrimaryClick,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentBlue,
                        contentColor = palette.primaryText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag(primaryTag)
                ) {
                    Text(primaryText, style = MaterialTheme.typography.titleMedium)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSecondaryClick,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(secondaryText, color = palette.primaryLavender)
                    }
                    if (onHomeClick != null) {
                        OutlinedButton(
                            onClick = onHomeClick,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Home", color = palette.secondaryText)
                        }
                    }
                }
            }
        }
    }
}
