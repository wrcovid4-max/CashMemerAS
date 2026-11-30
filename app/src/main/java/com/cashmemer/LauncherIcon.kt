package com.cashmemer

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.cashmemer.core.ui.theme.Holiday

/** Selects the seasonal launcher artwork; the launcher refreshes it shortly after the change. */
object LauncherIcon {
    fun apply(context: Context) {
        val pm = context.packageManager
        val base = MainActivity::class.java.name.substringBeforeLast('.')
        val seasonal = ComponentName(context.packageName, "$base.LauncherHalloween")
        val normal = ComponentName(context.packageName, "$base.LauncherNormal")
        pm.setComponentEnabledSetting(
            seasonal,
            if (Holiday.CHRISTMAS) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        pm.setComponentEnabledSetting(
            normal,
            if (Holiday.CHRISTMAS) PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            else PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
    }
}