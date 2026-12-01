package com.cashmemer

import android.app.Application
import com.cashmemer.core.data.CashMemerRepository
import com.cashmemer.core.data.SettingsStore
import com.cashmemer.remote.RemoteFeatureConfig

class CashMemerApplication : Application() {

    val remoteFeatureConfig: RemoteFeatureConfig
        get() = RemoteFeatureConfig

    override fun onCreate() {
        super.onCreate()
        com.cashmemer.core.ui.theme.AccentPreference.init(this)
        RemoteFeatureConfig.initialize(this)
    }

    val repository: CashMemerRepository by lazy { CashMemerRepository.get(this) }
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }
}
