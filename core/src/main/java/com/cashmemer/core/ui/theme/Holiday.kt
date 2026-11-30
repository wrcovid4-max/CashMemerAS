package com.cashmemer.core.ui.theme

/**
 * Central seasonal feature switches.
 *
 * Keep all holiday enable/disable controls here so decorations and audio can
 * be managed independently without deleting or editing effect implementations.
 */
object Holiday {
    // MARK: - Visual themes
    const val HALLOWEEN_DECORATIONS = false
    const val CHRISTMAS_DECORATIONS = true

    // MARK: - Seasonal audio
    const val HALLOWEEN_SOUND_EFFECTS = false
    const val CHRISTMAS_MUSIC = true

    // Backwards-compatible aliases for existing call sites.
    const val HALLOWEEN = HALLOWEEN_DECORATIONS
    const val CHRISTMAS = CHRISTMAS_DECORATIONS
}