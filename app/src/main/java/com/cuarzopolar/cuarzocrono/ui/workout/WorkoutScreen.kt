package com.cuarzopolar.cuarzocrono.ui.workout

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.min
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.cuarzopolar.cuarzocrono.R
import com.cuarzopolar.cuarzocrono.audio.TonePlayer
import com.cuarzopolar.cuarzocrono.engine.Phase
import com.cuarzopolar.cuarzocrono.engine.WorkoutEngine
import com.cuarzopolar.cuarzocrono.engine.WorkoutPlan
import com.cuarzopolar.cuarzocrono.model.AppSettings
import com.cuarzopolar.cuarzocrono.model.ClockFormat
import com.cuarzopolar.cuarzocrono.model.RgbColor
import com.cuarzopolar.cuarzocrono.ui.Proportion
import com.cuarzopolar.cuarzocrono.ui.WorkoutLayout
import com.cuarzopolar.cuarzocrono.ui.components.ConfirmDialog
import com.cuarzopolar.cuarzocrono.ui.components.size
import com.cuarzopolar.cuarzocrono.ui.textSize
import com.cuarzopolar.cuarzocrono.ui.theme.Accent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** How often the engine is polled. The countdown itself follows the monotonic clock. */
private const val TICK_MILLIS = 50L

/** How long the "Tap anywhere to pause" hint shows. */
private const val HINT_MILLIS = 4_000L

/** Ring animation between seconds while running. */
private const val RING_ANIMATION_MILLIS = 1_000

/** Opacity of the light fills (capsules, ring track, buttons) over the phase color. */
private const val FILL_ALPHA = 0.18f
private const val TRACK_ALPHA = 0.25f
private const val HINT_ALPHA = 0.85f
private const val OUTLINE_ALPHA = 0.8f
private const val DISABLED_ALPHA = 0.35f

/** How much the texts may shrink to fit (as iOS `minimumScaleFactor`). */
private const val TITLE_MIN_SCALE = 0.4f
private const val INFO_MIN_SCALE = 0.6f

/**
 * Runtime screen. While running: phase color, countdown ring, no buttons; a tap anywhere pauses.
 * While paused: ⏮ ▶ ⏭ and End workout; the ring can be turned to change the time left; a tap on
 * an empty area resumes. Same behavior and proportions as the iOS `WorkoutView`.
 */
@Composable
fun WorkoutScreen(plan: WorkoutPlan, settings: AppSettings, player: TonePlayer, onStop: () -> Unit) {
    val state = remember {
        EngineState(WorkoutEngine(plan, settings.readySeconds).apply {
            onCue = { cue -> if (settings.soundEnabled) player.play(settings.tone(cue)) }
        })
    }
    val display = state.display()
    var confirmingStop by remember { mutableStateOf(false) }
    var showsHint by remember { mutableStateOf(true) }
    var stopped by remember { mutableStateOf(false) }
    val stop = { if (!stopped) { stopped = true; onStop() } }

    // Runs while the screen is shown; the engine keeps time, the handler only polls it.
    DisposableEffect(state) {
        val handler = Handler(Looper.getMainLooper())
        val ticker = object : Runnable {
            override fun run() {
                state.tick()
                handler.postDelayed(this, TICK_MILLIS)
            }
        }
        state.act { resume() }
        handler.post(ticker)
        onDispose {
            handler.removeCallbacks(ticker)
            state.engine.pause()
            state.engine.onCue = null
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { state.act { pause() } }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(HINT_MILLIS)
        showsHint = false
    }
    KeepScreenOnAndHideBars()

    BackHandler {
        if (display.phase == Phase.Finished) {
            stop()
        } else {
            state.act { pause() }
            confirmingStop = true
        }
    }

    val background = display.backgroundColor(settings)
    val foreground = if (background.prefersDarkText) Color.Black else Color.White
    val pauseLabel = stringResource(if (display.isRunning) R.string.pause else R.string.resume)
    val toggle = { if (state.engine.phase != Phase.Finished) state.act { togglePause() } }

    Box(
        Modifier
            .fillMaxSize()
            .background(background.toColor())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .pointerInput(state) { detectTapGestures { toggle() } }
            .semantics { onClick(label = pauseLabel) { toggle(); true } }
            .testTag("workout.surface"),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val landscape = maxWidth > maxHeight * WorkoutLayout.LANDSCAPE_ASPECT
            // Little height for the width (phone in landscape): smaller controls so everything fits.
            val compact = landscape && maxHeight < maxWidth * WorkoutLayout.COMPACT_HEIGHT_RATIO
            // Estimate for text sizes; the landscape ring is sized from the space actually left.
            val ringEstimate = if (landscape) {
                min(maxHeight * WorkoutLayout.RING_LANDSCAPE_HEIGHT, maxWidth * WorkoutLayout.RING_LANDSCAPE_WIDTH)
            } else {
                min(maxWidth * WorkoutLayout.RING_PORTRAIT_WIDTH, maxHeight * WorkoutLayout.RING_PORTRAIT_HEIGHT)
            }
            val titleSize = ringEstimate * WorkoutLayout.PHASE_TEXT
            val infoSize = ringEstimate * WorkoutLayout.INFO_TEXT

            val ring: @Composable (Dp) -> Unit = { side ->
                CountdownRing(
                    display = display,
                    color = foreground,
                    onSetRemaining = { seconds -> state.act { setRemaining(seconds) } },
                    modifier = Modifier.size(side),
                )
            }
            val bottomArea: @Composable () -> Unit = {
                BottomArea(
                    display = display,
                    showsHint = showsHint,
                    compact = compact,
                    foreground = foreground,
                    background = background.toColor(),
                    onSkipBack = { state.act { skipBackward() } },
                    onResume = { state.act { resume() } },
                    onSkipForward = { state.act { skipForward() } },
                    onEnd = { confirmingStop = true },
                )
            }

            Column(Modifier.fillMaxSize().padding(size(Proportion.WorkoutPadding))) {
                Header(display, infoSize, foreground)

                if (landscape) {
                    BoxWithConstraints(
                        Modifier.weight(1f).fillMaxWidth().padding(top = size(Proportion.SpacingLarge)),
                    ) {
                        val ringSide = min(maxHeight, maxWidth * WorkoutLayout.RING_LANDSCAPE_WIDTH)
                        Row(
                            Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(size(Proportion.WorkoutColumnSpacing)),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.Start) {
                                Spacer(Modifier.weight(1f))
                                Titles(display, titleSize, Alignment.Start, foreground)
                                Spacer(Modifier.weight(1f))
                                Spacer(Modifier.height(size(Proportion.SpacingLarge)))
                                bottomArea()
                            }
                            ring(ringSide)
                        }
                    }
                } else {
                    Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height(size(Proportion.SpacingMedium)))
                        Spacer(Modifier.weight(1f))
                        Titles(display, titleSize, Alignment.CenterHorizontally, foreground)
                        Spacer(Modifier.height(size(Proportion.WorkoutRingTopPadding)))
                        ring(ringEstimate)
                        Spacer(Modifier.height(size(Proportion.SpacingMedium)))
                        Spacer(Modifier.weight(1f))
                        bottomArea()
                    }
                }
            }
        }
    }

    if (confirmingStop) {
        ConfirmDialog(
            title = stringResource(R.string.end_workout_question),
            confirmText = stringResource(R.string.end_workout),
            confirmTag = "workout.confirmStop",
            onConfirm = stop,
            onDismiss = { confirmingStop = false },
        )
    }
    if (display.phase == Phase.Finished && !stopped) {
        AlertDialog(
            onDismissRequest = stop,
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text(stringResource(R.string.workout_complete)) },
            text = { Text(stringResource(R.string.workout_complete_message, plan.exerciseCount, plan.totalRounds)) },
            confirmButton = {
                TextButton(onClick = stop, modifier = Modifier.testTag("workout.finishedBack")) {
                    Text(stringResource(R.string.back), color = Accent)
                }
            },
        )
    }
}

// region State

/**
 * The engine (plain Kotlin) plus a version that changes whenever what it shows changes, so
 * Compose redraws once per second, not on every poll.
 */
private class EngineState(val engine: WorkoutEngine) {
    private var version by mutableIntStateOf(0)

    fun act(action: WorkoutEngine.() -> Unit) {
        engine.action()
        version++
    }

    fun tick() {
        val before = Triple(engine.index, engine.remainingSeconds, engine.isRunning)
        engine.tick()
        if (Triple(engine.index, engine.remainingSeconds, engine.isRunning) != before) version++
    }

    /** What the screen shows. Reading [version] makes the caller redraw when it changes. */
    fun display(): Display {
        @Suppress("UNUSED_VARIABLE") val observed = version
        return Display(
            phase = engine.phase,
            isReady = engine.isReady,
            isRunning = engine.isRunning,
            exerciseName = engine.exerciseName,
            remaining = engine.remainingSeconds,
            phaseDuration = engine.phaseDuration,
            fraction = if (engine.phase == Phase.Finished) 1f else engine.phaseRemainingFraction.toFloat(),
            progress = engine.progress.toFloat(),
            round = engine.round,
            totalRounds = engine.totalRounds,
            station = engine.station,
            stationsInRound = engine.stationsInRound,
            totalRemaining = engine.totalRemainingSeconds,
            canSkipBackward = engine.canSkipBackward,
            canSkipForward = engine.canSkipForward,
        )
    }
}

/** A snapshot of the engine for drawing (plain values, so composables can skip when unchanged). */
private data class Display(
    val phase: Phase,
    val isReady: Boolean,
    val isRunning: Boolean,
    val exerciseName: String?,
    val remaining: Int,
    val phaseDuration: Int,
    val fraction: Float,
    val progress: Float,
    val round: Int,
    val totalRounds: Int,
    val station: Int,
    val stationsInRound: Int,
    val totalRemaining: Int,
    val canSkipBackward: Boolean,
    val canSkipForward: Boolean,
) {
    val isPaused: Boolean get() = !isRunning && phase != Phase.Finished

    fun backgroundColor(settings: AppSettings): RgbColor = when {
        phase == Phase.Finished -> settings.finishedColor
        isReady -> settings.readyColor
        phase == Phase.Training -> settings.trainingColor
        else -> settings.restColor
    }
}

private fun RgbColor.toColor() = Color(red.toFloat(), green.toFloat(), blue.toFloat())

// endregion

// region Pieces

/** Thin whole-workout progress, then round · station · total time left. */
@Composable
private fun Header(display: Display, infoSize: Dp, foreground: Color) {
    val style = TextStyle(color = foreground, fontSize = infoSize.asSp(), fontWeight = FontWeight.SemiBold,
                          fontFeatureSettings = "tnum")
    Column(verticalArrangement = Arrangement.spacedBy(size(Proportion.SpacingLarge))) {
        ProgressStrip(display.progress, foreground)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(size(Proportion.SpacingMedium)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfoCapsule(stringResource(R.string.round_progress, display.round, display.totalRounds), style, foreground)
            InfoCapsule(stringResource(R.string.station_progress, display.station, display.stationsInRound), style, foreground)
            Spacer(Modifier.weight(1f))
            FittingText(ClockFormat.duration(display.totalRemaining), style, INFO_MIN_SCALE,
                        tag = "workout.remaining")
        }
    }
}

@Composable
private fun InfoCapsule(text: String, style: TextStyle, foreground: Color) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(foreground.copy(alpha = FILL_ALPHA))
            .padding(horizontal = size(Proportion.CapsulePaddingH), vertical = size(Proportion.CapsulePaddingV)),
    ) {
        FittingText(text, style, INFO_MIN_SCALE)
    }
}

@Composable
private fun ProgressStrip(progress: Float, color: Color) {
    val label = stringResource(R.string.progress)
    val percent = "${(progress * 100).roundToInt()} %"
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(size(Proportion.ProgressStripHeight))
            .semantics { contentDescription = label; stateDescription = percent },
    ) {
        val radius = androidx.compose.ui.geometry.CornerRadius(this.size.height / 2)
        drawRoundRect(color.copy(alpha = TRACK_ALPHA), cornerRadius = radius)
        drawRoundRect(
            color,
            size = Size(this.size.width * progress.coerceIn(0f, 1f), this.size.height),
            cornerRadius = radius,
        )
    }
}

/**
 * (PAUSED) · phase or exercise · Next: X. The paused badge always takes its space (invisible
 * while running) so nothing moves on pause.
 */
@Composable
private fun Titles(display: Display, titleSize: Dp, alignment: Alignment.Horizontal, foreground: Color) {
    val phaseText = when (display.phase) {
        Phase.Rest -> stringResource(if (display.isReady) R.string.phase_ready else R.string.phase_rest)
        Phase.Training -> display.exerciseName?.uppercase() ?: stringResource(R.string.phase_training)
        Phase.Finished -> stringResource(R.string.phase_finished)
    }
    // During a rest, the exercise coming next (advanced mode).
    val next = if (display.phase == Phase.Rest) display.exerciseName else null

    Column(horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(size(Proportion.TitlesSpacing))) {
        PausedBadge(display.isPaused, titleSize * WorkoutLayout.PAUSED_BADGE_TEXT, foreground)
        FittingText(
            phaseText,
            TextStyle(color = foreground, fontSize = titleSize.asSp(), fontWeight = FontWeight.ExtraBold),
            TITLE_MIN_SCALE,
            tag = "workout.phase",
        )
        if (next != null) {
            FittingText(
                stringResource(R.string.next_exercise, next),
                TextStyle(color = foreground, fontSize = (titleSize * WorkoutLayout.NEXT_TEXT).asSp(), fontWeight = FontWeight.Bold),
                TITLE_MIN_SCALE,
                tag = "workout.next",
            )
        }
    }
}

@Composable
private fun PausedBadge(visible: Boolean, textSize: Dp, foreground: Color) {
    Row(
        Modifier
            .alpha(if (visible) 1f else 0f)
            .then(if (visible) Modifier.testTag("workout.paused") else Modifier.clearAndSetSemantics { })
            .clip(CircleShape)
            .background(foreground.copy(alpha = FILL_ALPHA))
            .padding(horizontal = size(Proportion.CapsulePaddingH), vertical = size(Proportion.BadgePaddingV)),
        horizontalArrangement = Arrangement.spacedBy(size(Proportion.SpacingSmall)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(GlyphShape.Pause, foreground, Modifier.size(textSize))
        Text(
            stringResource(R.string.paused).uppercase(),
            color = foreground,
            fontSize = textSize.asSp(),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

/**
 * Countdown inside a ring showing the time left of the current interval. When paused, a handle
 * can be dragged around the ring to set the time left (clockwise from the top = more).
 */
@Composable
private fun CountdownRing(display: Display, color: Color, onSetRemaining: (Int) -> Unit, modifier: Modifier) {
    val interactive = display.isPaused
    val shown by animateFloatAsState(
        targetValue = display.fraction,
        animationSpec = if (interactive) snap() else tween(RING_ANIMATION_MILLIS, easing = LinearEasing),
        label = "ring",
    )
    val text = if (display.phase == Phase.Finished) "🎉" else ClockFormat.string(display.remaining)
    val haptics = LocalHapticFeedback.current
    val threshold = with(LocalDensity.current) { size(Proportion.DragThreshold).toPx() }
    val current by rememberUpdatedState(display)
    val timeLeft = stringResource(R.string.time_left)

    BoxWithConstraints(
        modifier
            .semantics {
                contentDescription = timeLeft
                stateDescription = text
                if (interactive && display.phaseDuration > 1) {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = display.remaining.toFloat(),
                        range = 1f..display.phaseDuration.toFloat(),
                        steps = display.phaseDuration - 2,
                    )
                    setProgress { value -> onSetRemaining(value.roundToInt()); true }
                }
            }
            .testTag("workout.ring")
            .pointerInput(interactive, threshold) {
                if (!interactive) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dragging = false
                    var last: Float? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (!dragging && (change.position - down.position).getDistance() >= threshold) dragging = true
                        if (!dragging) continue
                        change.consume() // a drag never counts as the tap that resumes
                        val center = Offset(this.size.width / 2f, this.size.height / 2f)
                        val dx = change.position.x - center.x
                        val dy = change.position.y - center.y
                        var turn = (atan2(dx, -dy) / (2 * PI)).toFloat() // 0 at the top, clockwise
                        if (turn < 0) turn += 1f
                        // Don't wrap from full to empty (or back) when crossing the top.
                        val previous = last ?: current.fraction
                        if (abs(turn - previous) > 0.5f) turn = if (previous > 0.5f) 1f else 0f
                        last = turn
                        val before = current.remaining
                        val seconds = (turn * current.phaseDuration).roundToInt()
                        onSetRemaining(seconds)
                        if (seconds.coerceIn(1, current.phaseDuration) != before) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val side = min(maxWidth, maxHeight)
        val line = side * WorkoutLayout.RING_LINE

        Canvas(Modifier.fillMaxSize()) {
            val stroke = line.toPx()
            val diameter = this.size.minDimension - stroke
            val topLeft = Offset((this.size.width - diameter) / 2, (this.size.height - diameter) / 2)
            val arcSize = Size(diameter, diameter)
            drawArc(color.copy(alpha = TRACK_ALPHA), 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            drawArc(color, -90f, 360f * shown, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            if (interactive) {
                val angle = (2 * PI * shown - PI / 2).toFloat()
                val radius = diameter / 2
                drawCircle(
                    color,
                    radius = stroke * WorkoutLayout.RING_HANDLE / 2,
                    center = center + Offset(radius * cos(angle), radius * sin(angle)),
                )
            }
        }
        FittingText(
            text,
            TextStyle(color = color, fontSize = (side * WorkoutLayout.RING_COUNTDOWN_TEXT).asSp(),
                      fontWeight = FontWeight.Black, fontFeatureSettings = "tnum"),
            TITLE_MIN_SCALE,
            Modifier.padding(line * WorkoutLayout.RING_TEXT_INSET),
            tag = "workout.countdown",
        )
    }
}

/** Fixed-height area so the ring does not jump when pausing: the hint while running, the controls while paused. */
@Composable
private fun BottomArea(
    display: Display,
    showsHint: Boolean,
    compact: Boolean,
    foreground: Color,
    background: Color,
    onSkipBack: () -> Unit,
    onResume: () -> Unit,
    onSkipForward: () -> Unit,
    onEnd: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(size(if (compact) Proportion.BottomAreaCompact else Proportion.BottomArea)),
        contentAlignment = Alignment.Center,
    ) {
        if (display.isPaused) {
            PauseControls(display, compact, foreground, background, onSkipBack, onResume, onSkipForward, onEnd)
        } else if (showsHint && display.phase != Phase.Finished) {
            Text(
                stringResource(R.string.tap_to_pause),
                color = foreground,
                fontSize = textSize(Proportion.Subheadline),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.alpha(HINT_ALPHA).testTag("workout.hint"),
            )
        }
    }
}

/** ⏮ ▶ ⏭, then End workout. */
@Composable
private fun PauseControls(
    display: Display,
    compact: Boolean,
    foreground: Color,
    background: Color,
    onSkipBack: () -> Unit,
    onResume: () -> Unit,
    onSkipForward: () -> Unit,
    onEnd: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(size(if (compact) Proportion.PauseSpacingCompact else Proportion.PauseSpacing)),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                size(if (compact) Proportion.PauseButtonsSpacingCompact else Proportion.PauseButtonsSpacing),
                Alignment.CenterHorizontally,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleButton(GlyphShape.Previous, stringResource(R.string.previous), "workout.skipBack",
                         compact, display.canSkipBackward, foreground, onSkipBack)

            // Only the ▶ icon; "Resume" stays as its accessibility label.
            val resume = stringResource(R.string.resume)
            Box(
                Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = size(Proportion.ResumeMaxWidth))
                    .fillMaxWidth()
                    .height(size(if (compact) Proportion.ResumeHeightCompact else Proportion.ResumeHeight))
                    .clip(CircleShape)
                    .background(foreground)
                    .clickable(onClick = onResume)
                    .semantics { contentDescription = resume }
                    .testTag("workout.resume"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = background,
                     modifier = Modifier.size(size(Proportion.Title)))
            }

            CircleButton(GlyphShape.Next, stringResource(R.string.next), "workout.skipForward",
                         compact, display.canSkipForward, foreground, onSkipForward)
        }

        Row(
            Modifier
                .height(size(if (compact) Proportion.EndButtonHeightCompact else Proportion.EndButtonHeight))
                .clip(CircleShape)
                .border(size(Proportion.Hairline), foreground.copy(alpha = OUTLINE_ALPHA), CircleShape)
                .clickable(onClick = onEnd)
                .padding(horizontal = size(Proportion.EndButtonPaddingH))
                .testTag("workout.stop"),
            horizontalArrangement = Arrangement.spacedBy(size(Proportion.SpacingSmall)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Close, contentDescription = null, tint = foreground,
                 modifier = Modifier.size(size(Proportion.Callout)))
            Text(stringResource(R.string.end_workout), color = foreground, fontSize = textSize(Proportion.Callout),
                 fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun CircleButton(
    shape: GlyphShape,
    label: String,
    tag: String,
    compact: Boolean,
    enabled: Boolean,
    foreground: Color,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(size(if (compact) Proportion.SkipButtonCompact else Proportion.SkipButton))
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clip(CircleShape)
            .background(foreground.copy(alpha = FILL_ALPHA))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(shape, foreground, Modifier.size(size(if (compact) Proportion.Title3 else Proportion.Title2)))
    }
}

private enum class GlyphShape { Pause, Previous, Next }

/** ⏸ ⏮ ⏭ drawn as shapes (not in the core icon set). */
@Composable
private fun Glyph(shape: GlyphShape, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val w = this.size.width
        val h = this.size.height
        val bar = w * 0.16f
        val inset = h * 0.12f
        when (shape) {
            GlyphShape.Pause -> {
                drawRoundRect(color, Offset(w * 0.18f, inset), Size(w * 0.22f, h - 2 * inset))
                drawRoundRect(color, Offset(w * 0.60f, inset), Size(w * 0.22f, h - 2 * inset))
            }
            GlyphShape.Previous, GlyphShape.Next -> {
                val triangle = Path().apply {
                    moveTo(w * 0.85f, inset)
                    lineTo(w * 0.85f, h - inset)
                    lineTo(w * 0.15f + bar, h / 2)
                    close()
                }
                val mirror = shape == GlyphShape.Next
                val path = if (mirror) Path().apply {
                    moveTo(w * 0.15f, inset)
                    lineTo(w * 0.15f, h - inset)
                    lineTo(w * 0.85f - bar, h / 2)
                    close()
                } else triangle
                drawPath(path, color)
                val barX = if (mirror) w * 0.85f - bar else w * 0.15f
                drawRect(color, Offset(barX, inset), Size(bar, h - 2 * inset))
            }
        }
    }
}

/**
 * One line of text that shrinks (down to [minScale]) to fit the width it gets, like iOS
 * `minimumScaleFactor`. Measured before drawing, so it never flickers.
 */
@Composable
private fun FittingText(text: String, style: TextStyle, minScale: Float, modifier: Modifier = Modifier, tag: String? = null) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val available = constraints.maxWidth
        val scale = if (available == Constraints.Infinity) 1f else {
            val width = measurer.measure(text, style, maxLines = 1, softWrap = false).size.width
            if (width <= available) 1f else max(minScale, available.toFloat() / width)
        }
        Text(
            text,
            style = style.copy(fontSize = style.fontSize * scale),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = if (tag != null) Modifier.testTag(tag) else Modifier,
        )
    }
}

/** A proportional size as a text size (dp → sp: the system font scale does not change it). */
@Composable
private fun Dp.asSp(): TextUnit = with(LocalDensity.current) { this@asSp.toSp() }

// endregion

/** Screen kept on and system bars hidden (a swipe from the edge shows them for a moment). */
@Composable
private fun KeepScreenOnAndHideBars() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            view.keepScreenOn = false
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
