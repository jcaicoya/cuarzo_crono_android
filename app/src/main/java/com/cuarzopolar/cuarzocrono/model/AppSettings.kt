package com.cuarzopolar.cuarzocrono.model

import com.cuarzopolar.cuarzocrono.engine.Cue
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

@Serializable
enum class AppLanguage(val tag: String?) {
    /** Follows the system language. */
    @SerialName("system") System(null),
    @SerialName("es") Spanish("es"),
    @SerialName("en") English("en"),
    ;

    companion object {
        /**
         * The language chosen in the system's per-app setting (a BCP 47 list such as "es-ES" or
         * "en-US,es"): the first one the app has, or [System] when none (or the list is empty).
         */
        fun fromLanguageTags(tags: String?): AppLanguage {
            val languages = tags.orEmpty().split(',').map { it.trim().substringBefore('-').substringBefore('_').lowercase() }
            for (language in languages) {
                entries.firstOrNull { it.tag != null && it.tag == language }?.let { return it }
            }
            return System
        }
    }
}

/** Catalog of generated tones the user can pick for each sound event (same as iOS). */
@Serializable
enum class Tone(
    /** Sequence of (frequency in Hz, duration in seconds). Frequency 0 is silence. */
    val segments: List<Pair<Double, Double>>,
) {
    @SerialName("none") None(emptyList()),
    @SerialName("shortBeep") ShortBeep(listOf(880.0 to 0.12)),
    @SerialName("longBeep") LongBeep(listOf(880.0 to 1.0)),
    @SerialName("highBeep") HighBeep(listOf(1320.0 to 0.15)),
    @SerialName("lowBeep") LowBeep(listOf(440.0 to 0.4)),
    @SerialName("doubleBeep") DoubleBeep(listOf(880.0 to 0.1, 0.0 to 0.08, 880.0 to 0.1)),
    @SerialName("chime") Chime(listOf(660.0 to 0.2, 990.0 to 0.45)),
}

/** Hue in degrees (0 … 360), saturation and value (brightness) 0 … 1. */
data class Hsv(val hue: Double, val saturation: Double, val value: Double)

/** sRGB color that can be persisted (components 0 … 1). */
@Serializable
data class RgbColor(val red: Double, val green: Double, val blue: Double) {

    /** WCAG relative luminance (0 = black, 1 = white). */
    val luminance: Double
        get() {
            fun linear(c: Double) = if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
            return 0.2126 * linear(red) + 0.7152 * linear(green) + 0.0722 * linear(blue)
        }

    /** Whether text on this background should be dark (light colors) rather than white. */
    val prefersDarkText: Boolean get() = luminance > 0.4

    /** As a 0xRRGGBB integer. */
    val hex: Int
        get() = (channel(red) shl 16) or (channel(green) shl 8) or channel(blue)

    /** Hue (0 … 360), saturation and brightness (0 … 1). */
    val hsv: Hsv
        get() {
            val max = maxOf(red, green, blue)
            val min = minOf(red, green, blue)
            val delta = max - min
            val hue = when {
                delta == 0.0 -> 0.0
                max == red -> 60 * (((green - blue) / delta).mod(6.0))
                max == green -> 60 * ((blue - red) / delta + 2)
                else -> 60 * ((red - green) / delta + 4)
            }
            return Hsv(hue, if (max == 0.0) 0.0 else delta / max, max)
        }

    companion object {
        private fun channel(value: Double) = (value.coerceIn(0.0, 1.0) * 255).roundToInt()

        fun hsv(hue: Double, saturation: Double, value: Double): RgbColor {
            val h = hue.mod(360.0) / 60
            val c = value * saturation
            val x = c * (1 - abs(h.mod(2.0) - 1))
            val m = value - c
            val (r, g, b) = when (h.toInt()) {
                0 -> Triple(c, x, 0.0)
                1 -> Triple(x, c, 0.0)
                2 -> Triple(0.0, c, x)
                3 -> Triple(0.0, x, c)
                4 -> Triple(x, 0.0, c)
                else -> Triple(c, 0.0, x)
            }
            return RgbColor(r + m, g + m, b + m)
        }

        fun hex(value: Int) = RgbColor(
            red = ((value shr 16) and 0xFF) / 255.0,
            green = ((value shr 8) and 0xFF) / 255.0,
            blue = (value and 0xFF) / 255.0,
        )
    }
}

/** User preferences, persisted between launches. Same defaults and JSON names as the iOS app. */
@Serializable
data class AppSettings(
    val language: AppLanguage = AppLanguage.System,
    val restColor: RgbColor = RgbColor.hex(0x43A047),
    val readyColor: RgbColor = RgbColor.hex(0xFFEB3B),
    val trainingColor: RgbColor = RgbColor.hex(0xE53935),
    val finishedColor: RgbColor = RgbColor.hex(0x101010),
    /** Last seconds of each phase with countdown beeps; in rest they are shown as "ready". */
    val readySeconds: Int = 3,
    val soundEnabled: Boolean = true,
    val countdownTone: Tone = Tone.ShortBeep,
    val trainingStartTone: Tone = Tone.LongBeep,
    val restStartTone: Tone = Tone.LongBeep,
    val finishTone: Tone = Tone.LongBeep,
) {
    /** Values forced into their valid ranges. */
    fun limited(): AppSettings = copy(readySeconds = readySeconds.coerceIn(READY_RANGE))

    fun tone(cue: Cue): Tone = when (cue) {
        Cue.Countdown -> countdownTone
        Cue.TrainingStart -> trainingStartTone
        Cue.RestStart -> restStartTone
        Cue.Finish -> finishTone
    }

    companion object {
        val READY_RANGE = 1..10
    }
}
