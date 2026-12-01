package com.cashmemer

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.cashmemer.core.ui.theme.Holiday

/**
 * Selects seasonal launcher artwork without allowing a missing optional alias
 * to crash application startup. The aliases are declared in AndroidManifest.xml.
 */
object LauncherIcon {
    fun apply(context: Context) {
        val pm = context.packageManager
        val packageName = context.packageName
        val normal = ComponentName(packageName, "$packageName.LauncherNormal")
        val seasonal = ComponentName(packageName, "$packageName.LauncherHalloween")

        // Check aliases against the installed/merged manifest, including disabled entries.
        val normalExists = componentExists(pm, normal)
        val seasonalExists = componentExists(pm, seasonal)

        // Enable the intended icon first. If an alias is missing in a build variant,
        // leave the manifest's default launcher state alone rather than crashing.
        if (Holiday.CHRISTMAS && seasonalExists) {
            setEnabledSafely(pm, seasonal, true)
            if (normalExists) setEnabledSafely(pm, normal, false)
        } else if (!Holiday.CHRISTMAS && normalExists) {
            setEnabledSafely(pm, normal, true)
            if (seasonalExists) setEnabledSafely(pm, seasonal, false)
        }
    }

    private fun componentExists(pm: PackageManager, component: ComponentName): Boolean =
        try {
            pm.getActivityInfo(component, PackageManager.MATCH_DISABLED_COMPONENTS)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    private fun setEnabledSafely(
        pm: PackageManager,
        component: ComponentName,
        enabled: Boolean,
    ) {
        runCatching {
            pm.setComponentEnabledSetting(
                component,
                if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
