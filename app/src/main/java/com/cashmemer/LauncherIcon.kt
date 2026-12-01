package com.cashmemer

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.cashmemer.core.ui.theme.Holiday

/**
 * Selects the seasonal launcher artwork without allowing a missing optional alias
 * to crash application startup. Christmas currently uses the normal app icon;
 * only the Halloween alias is switched on for Halloween.
 */
object LauncherIcon {
    fun apply(context: Context) {
        val pm = context.packageManager
        val packageName = context.packageName
        val normal = ComponentName(packageName, "$packageName.LauncherNormal")
        val halloween = ComponentName(packageName, "$packageName.LauncherHalloween")

        val normalExists = componentExists(pm, normal)
        val halloweenExists = componentExists(pm, halloween)

        if (Holiday.HALLOWEEN && halloweenExists) {
            // Enable the seasonal alias first, then disable the normal one.
            setEnabledSafely(pm, halloween, true)
            if (normalExists) setEnabledSafely(pm, normal, false)
        } else {
            // Christmas has decorations, but no separate Christmas launcher alias.
            // Keep LauncherNormal enabled so Android Studio and the launcher can
            // always resolve the standard launch component.
            if (normalExists) setEnabledSafely(pm, normal, true)
            if (halloweenExists) setEnabledSafely(pm, halloween, false)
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
