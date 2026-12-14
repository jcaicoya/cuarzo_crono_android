package com.cuarzopolar.cuarzocrono.model

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageAndColorTest {

    // region Language

    @Test
    fun emptyOrUnknownTagsFollowTheSystem() {
        assertEquals(AppLanguage.System, AppLanguage.fromLanguageTags(null))
        assertEquals(AppLanguage.System, AppLanguage.fromLanguageTags(""))
        assertEquals(AppLanguage.System, AppLanguage.fromLanguageTags("fr-FR,de"))
    }

    @Test
    fun regionsAreIgnoredAndTheFirstKnownLanguageWins() {
        assertEquals(AppLanguage.Spanish, AppLanguage.fromLanguageTags("es"))
        assertEquals(AppLanguage.Spanish, AppLanguage.fromLanguageTags("es-ES"))
        assertEquals(AppLanguage.English, AppLanguage.fromLanguageTags("en-US"))
        assertEquals(AppLanguage.English, AppLanguage.fromLanguageTags("de-DE,en-GB,es"))
        assertEquals(AppLanguage.Spanish, AppLanguage.fromLanguageTags("es-419, en"))
    }

    // endregion

    // region Colors

    @Test
    fun hexRoundTrips() {
        for (value in listOf(0x000000, 0xFFFFFF, 0x43A047, 0xFFEB3B, 0xE53935, 0x101010, 0x1E88E5)) {
            assertEquals(value, RgbColor.hex(value).hex)
        }
    }

    @Test
    fun primariesHaveTheExpectedHsv() {
        assertEquals(Hsv(0.0, 1.0, 1.0), RgbColor.hex(0xFF0000).hsv)
        assertEquals(Hsv(120.0, 1.0, 1.0), RgbColor.hex(0x00FF00).hsv)
        assertEquals(Hsv(240.0, 1.0, 1.0), RgbColor.hex(0x0000FF).hsv)
        assertEquals(Hsv(0.0, 0.0, 0.0), RgbColor.hex(0x000000).hsv)
        assertEquals(Hsv(0.0, 0.0, 1.0), RgbColor.hex(0xFFFFFF).hsv)
    }

    @Test
    fun hsvRoundTripsEveryDefaultColor() {
        val defaults = AppSettings()
        for (color in listOf(defaults.restColor, defaults.readyColor, defaults.trainingColor, defaults.finishedColor)) {
            val hsv = color.hsv
            assertEquals(color.hex, RgbColor.hsv(hsv.hue, hsv.saturation, hsv.value).hex)
        }
    }

    @Test
    fun hueWrapsAround() {
        assertEquals(RgbColor.hsv(0.0, 1.0, 1.0).hex, RgbColor.hsv(360.0, 1.0, 1.0).hex)
        assertEquals(0xFFFF00, RgbColor.hsv(60.0, 1.0, 1.0).hex)
        assertEquals(0xFF00FF, RgbColor.hsv(300.0, 1.0, 1.0).hex)
    }

    // endregion
}
