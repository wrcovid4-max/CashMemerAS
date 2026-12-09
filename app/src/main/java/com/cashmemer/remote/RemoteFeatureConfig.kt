package com.cashmemer.remote

import android.content.Context
import com.cashmemer.core.ui.theme.Holiday
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Server-controlled presentation switches. No executable code is downloaded. */
object RemoteFeatureConfig {
    data class Flags(
        val newYearDecorations: Boolean = false,
        val christmasDecorations: Boolean = true,
        val holidayMusic: Boolean = true,
        val halloweenDecorations: Boolean = false,
        val halloweenSoundEffects: Boolean = false,
    )

    private val mutableFlags = MutableStateFlow(Flags())
    val flags: StateFlow<Flags> = mutableFlags.asStateFlow()

    @Volatile private var initialized = false
    private var remoteConfig: FirebaseRemoteConfig? = null

    fun initialize(context: Context) {
        if (initialized) return
        if (FirebaseApp.getApps(context).isEmpty()) return

        synchronized(this) {
            if (initialized || FirebaseApp.getApps(context).isEmpty()) return
            val config = FirebaseRemoteConfig.getInstance()
            remoteConfig = config
            config.setConfigSettingsAsync(
                FirebaseRemoteConfigSettings.Builder()
                    .setMinimumFetchIntervalInSeconds(60L * 60L)
                    .build()
            )
            config.setDefaultsAsync(
                mapOf(
                    KEY_NEW_YEAR_DECORATIONS to false,
                    KEY_CHRISTMAS_DECORATIONS to true,
                    KEY_HOLIDAY_MUSIC to true,
                    KEY_HALLOWEEN_DECORATIONS to false,
                    KEY_HALLOWEEN_SOUND_EFFECTS to false,
                )
            )
            config.fetchAndActivate().addOnCompleteListener { task ->
                if (task.isSuccessful) applyValues(config)
            }
            config.addOnConfigUpdateListener(object : ConfigUpdateListener {
                override fun onUpdate(configUpdate: ConfigUpdate) {
                    config.activate().addOnSuccessListener { applyValues(config) }
                }

                override fun onError(error: FirebaseRemoteConfigException) {
                    // Keep the last activated or bundled values when offline.
                }
            })
            initialized = true
        }
    }

    private fun applyValues(config: FirebaseRemoteConfig) {
        val next = Flags(
            newYearDecorations = config.getBoolean(KEY_NEW_YEAR_DECORATIONS),
            christmasDecorations = config.getBoolean(KEY_CHRISTMAS_DECORATIONS),
            holidayMusic = config.getBoolean(KEY_HOLIDAY_MUSIC),
            halloweenDecorations = config.getBoolean(KEY_HALLOWEEN_DECORATIONS),
            halloweenSoundEffects = config.getBoolean(KEY_HALLOWEEN_SOUND_EFFECTS),
        )
        Holiday.NEW_YEAR_DECORATIONS = next.newYearDecorations
        Holiday.CHRISTMAS_DECORATIONS = next.christmasDecorations
        Holiday.HOLIDAY_MUSIC = next.holidayMusic
        Holiday.CHRISTMAS_MUSIC = next.holidayMusic
        Holiday.HALLOWEEN_DECORATIONS = next.halloweenDecorations
        Holiday.HALLOWEEN_SOUND_EFFECTS = next.halloweenSoundEffects
        mutableFlags.value = next
    }

    private const val KEY_NEW_YEAR_DECORATIONS = "cashmemer_new_year_decorations"
    private const val KEY_CHRISTMAS_DECORATIONS = "cashmemer_christmas_decorations"
    private const val KEY_HOLIDAY_MUSIC = "cashmemer_holiday_music"
    private const val KEY_HALLOWEEN_DECORATIONS = "cashmemer_halloween_decorations"
    private const val KEY_HALLOWEEN_SOUND_EFFECTS = "cashmemer_halloween_sound_effects"
}
