package com.cashmemer.core.ui.theme

/**
 * Local-safe defaults for seasonal feature switches.
 *
 * Remote Config may change these values, but the bundled defaults keep the
 * app fully functional offline and when Firebase is not configured.
 */
object Holiday {
    @Volatile var HALLOWEEN_DECORATIONS: Boolean = false
    /** The New Year artwork is kept in the code and shows itself from 26 December (see [isNewYearSeason]). */
    @Volatile var NEW_YEAR_DECORATIONS: Boolean = true
    @Volatile var CHRISTMAS_DECORATIONS: Boolean = true
    @Volatile var HALLOWEEN_SOUND_EFFECTS: Boolean = false
    /** The bundled Christmas background song. */
    @Volatile var HOLIDAY_MUSIC: Boolean = true
    @Volatile var CHRISTMAS_MUSIC: Boolean = true

    val HALLOWEEN: Boolean get() = HALLOWEEN_DECORATIONS
    /** New Year takes over from 26 December until 5 January; Christmas covers the time before it. */
    fun isNewYearSeason(today: java.time.LocalDate = java.time.LocalDate.now()): Boolean =
        (today.monthValue == 12 && today.dayOfMonth >= 26) || (today.monthValue == 1 && today.dayOfMonth <= 5)

    val NEW_YEAR: Boolean get() = NEW_YEAR_DECORATIONS && isNewYearSeason()
    val CHRISTMAS: Boolean get() = CHRISTMAS_DECORATIONS && !isNewYearSeason()
    /** The Christmas song stops once the New Year theme takes over. */
    val CHRISTMAS_SONG: Boolean get() = CHRISTMAS_MUSIC && !isNewYearSeason()
}
