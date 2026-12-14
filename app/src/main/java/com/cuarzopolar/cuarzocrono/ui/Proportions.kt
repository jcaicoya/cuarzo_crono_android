package com.cuarzopolar.cuarzocrono.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min

/**
 * Every size used by the screens, as a fraction of the shorter side of the window. Same names
 * and values as the iOS app (`Proportions.swift`), so both look the same: the "≈" comments are the
 * sizes on the iOS reference (375, iPhone SE); on a typical small Android phone (360 dp) body text
 * is ≈ 16.3 dp, close to the Material default. Screens never use literal sizes.
 */
enum class Proportion(val fraction: Float) {
    // Type (iOS text styles)
    LargeTitle(0.09067f),   // ≈ 34
    Title(0.07467f),        // ≈ 28
    Title2(0.05867f),       // ≈ 22
    Title3(0.05333f),       // ≈ 20
    Body(0.04533f),         // ≈ 17 (also headline)
    Callout(0.04267f),      // ≈ 16
    Subheadline(0.04000f),  // ≈ 15
    Footnote(0.03467f),     // ≈ 13
    Caption(0.03200f),      // ≈ 12

    // Spacing and margins
    SpacingSmall(0.01067f),  // ≈ 4
    SpacingMedium(0.02133f), // ≈ 8
    SpacingLarge(0.03200f),  // ≈ 12
    Margin(0.04267f),        // ≈ 16
    CornerRadius(0.03200f),  // ≈ 12

    // Lists and controls
    ListRowHeight(0.11733f),       // ≈ 44
    PrimaryButtonHeight(0.13333f), // ≈ 50
    StepButton(0.09600f),          // ≈ 36, − / + circles
    StepValueWidth(0.17067f),      // ≈ 64, value between − and +
    TitleBottomSpacing(0.04267f),  // ≈ 16, screen title → list
    TitleLogo(0.09600f),           // ≈ 36, Cuarzito next to the title
    TitleIcon(0.05867f),           // ≈ 22, ⚙︎ at the top of Home
    DurationWheelHeight(0.40000f), // ≈ 150

    // Workout screen
    WorkoutPadding(0.05333f),             // ≈ 20
    WorkoutColumnSpacing(0.08533f),       // ≈ 32, landscape
    WorkoutRingTopPadding(0.05333f),      // ≈ 20, portrait
    ProgressStripHeight(0.01600f),        // ≈ 6
    CapsulePaddingH(0.03200f),            // ≈ 12
    CapsulePaddingV(0.01600f),            // ≈ 6
    BadgePaddingV(0.01333f),              // ≈ 5
    TitlesSpacing(0.01600f),              // ≈ 6
    BottomArea(0.37333f),                 // ≈ 140
    BottomAreaCompact(0.30933f),          // ≈ 116
    PauseSpacing(0.03733f),               // ≈ 14
    PauseSpacingCompact(0.02667f),        // ≈ 10
    PauseButtonsSpacing(0.04800f),        // ≈ 18
    PauseButtonsSpacingCompact(0.03733f), // ≈ 14
    ResumeMaxWidth(0.64000f),             // ≈ 240
    ResumeHeight(0.17067f),               // ≈ 64
    ResumeHeightCompact(0.14933f),        // ≈ 56
    SkipButton(0.16000f),                 // ≈ 60
    SkipButtonCompact(0.13867f),          // ≈ 52
    EndButtonHeight(0.11733f),            // ≈ 44
    EndButtonHeightCompact(0.10667f),     // ≈ 40
    EndButtonPaddingH(0.05333f),          // ≈ 20
    Hairline(0.00400f),                   // ≈ 1.5, outlines
    DragThreshold(0.00533f),              // ≈ 2, ring handle
}

/**
 * Proportions of the workout screen that depend on its own space or on the ring, not on the
 * window's reference length (same as iOS).
 */
object WorkoutLayout {
    /** Width / height above which the workout screen uses the side-by-side layout. */
    const val LANDSCAPE_ASPECT = 1.15f
    /** Height / width below which (in landscape) the controls get their compact sizes. */
    const val COMPACT_HEIGHT_RATIO = 0.6f
    /** Ring side, as a fraction of the screen's width and height (the smaller one wins). */
    const val RING_PORTRAIT_WIDTH = 0.84f
    const val RING_PORTRAIT_HEIGHT = 0.46f
    const val RING_LANDSCAPE_HEIGHT = 0.80f
    const val RING_LANDSCAPE_WIDTH = 0.46f
    /** Text sizes as fractions of the ring side. */
    const val PHASE_TEXT = 0.11f
    const val INFO_TEXT = 0.05f
    /** Relative to the phase text. */
    const val PAUSED_BADGE_TEXT = 0.38f
    const val NEXT_TEXT = 0.6f
    /** Relative to the ring side. */
    const val RING_LINE = 0.06f
    const val RING_COUNTDOWN_TEXT = 0.34f
    /** Relative to the ring line. */
    const val RING_HANDLE = 1.9f
    const val RING_TEXT_INSET = 2f
}

/** The window's reference length (its shorter side) and the sizes derived from it. */
data class ScreenMetrics(val reference: Dp) {

    /** The size of a proportion on this screen. */
    operator fun invoke(proportion: Proportion): Dp = reference * proportion.fraction

    /** How much larger than the design screen this one is (1 on the iOS reference). */
    val scale: Float get() = reference / DESIGN_REFERENCE

    companion object {
        /** iPhone SE's shorter side: the iOS app keeps the system sizes there. */
        val DESIGN_REFERENCE: Dp = 375.dp

        /** From the whole window (drawn edge to edge), so rotating or the keyboard change nothing. */
        fun forWindow(width: Dp, height: Dp) = ScreenMetrics(min(width, height))
    }
}

val LocalMetrics = staticCompositionLocalOf { ScreenMetrics(ScreenMetrics.DESIGN_REFERENCE) }

/**
 * A proportional text size. Converted from dp, so the system font size setting does not change
 * it (as in iOS, sizes depend only on the screen).
 */
@Composable
@ReadOnlyComposable
fun textSize(proportion: Proportion): TextUnit =
    with(LocalDensity.current) { LocalMetrics.current(proportion).toSp() }

/**
 * Measures the window once, at the root of the app, and provides [LocalMetrics] to everything
 * inside. The activity must draw edge to edge so the constraints are the whole window.
 */
@Composable
fun ProvideScreenMetrics(content: @Composable () -> Unit) {
    BoxWithConstraints {
        CompositionLocalProvider(LocalMetrics provides ScreenMetrics.forWindow(maxWidth, maxHeight)) {
            content()
        }
    }
}
