package com.cashmemer.core.ui.theme

/**
 * Local-safe defaults for seasonal feature switches.
 *
 * Remote Config may change these values, but the bundled defaults keep the
 * app fully functional offline and when Firebase is not configured.
 */
object Holiday {
    @Volatile var HALLOWEEN_DECORATIONS: Boolean = false
    @Volatile var CHRISTMAS_DECORATIONS: Boolean = true
    @Volatile var HALLOWEEN_SOUND_EFFECTS: Boolean = false
    @Volatile var CHRISTMAS_MUSIC: Boolean = true

    val HALLOWEEN: Boolean get() = HALLOWEEN_DECORATIONS
    val CHRISTMAS: Boolean get() = CHRISTMAS_DECORATIONS
}
