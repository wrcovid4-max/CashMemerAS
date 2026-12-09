package com.cashmemer.core.ui.theme

/**
 * Local-safe defaults for seasonal feature switches.
 *
 * Remote Config may change these values, but the bundled defaults keep the
 * app fully functional offline and when Firebase is not configured.
 */
object Holiday {
    @Volatile var HALLOWEEN_DECORATIONS: Boolean = false
    @Volatile var NEW_YEAR_DECORATIONS: Boolean = false
    @Volatile var CHRISTMAS_DECORATIONS: Boolean = true
    @Volatile var HALLOWEEN_SOUND_EFFECTS: Boolean = false
    /** The bundled background song (the same one used before), now part of the New Year theme. */
    @Volatile var HOLIDAY_MUSIC: Boolean = true
    @Volatile var CHRISTMAS_MUSIC: Boolean = true

    val HALLOWEEN: Boolean get() = HALLOWEEN_DECORATIONS
    val NEW_YEAR: Boolean get() = NEW_YEAR_DECORATIONS
    val CHRISTMAS: Boolean get() = CHRISTMAS_DECORATIONS
}
