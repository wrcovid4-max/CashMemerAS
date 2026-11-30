package com.cashmemer

import com.cashmemer.core.ui.theme.Holiday
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.cashmemer.ui.effects.AutumnLeaves
import com.cashmemer.ui.effects.BatFlyer
import com.cashmemer.ui.effects.HalloweenDecor
import com.cashmemer.ui.effects.LaughingGhost
import com.cashmemer.ui.effects.SpiderDrop
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import com.cashmemer.audio.AppSounds
import com.cashmemer.ui.receipts.BarcodeScanBus
import androidx.core.view.WindowCompat
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import android.app.Activity
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.cashmemer.core.data.AppSettings
import com.cashmemer.core.ui.theme.CashMemerTheme
import com.cashmemer.lock.AppLockGate
import com.cashmemer.ui.CashMemerApp
import com.cashmemer.ui.SplashScreen
import kotlinx.coroutines.delay

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LauncherIcon.apply(this)
        handleBarcodeIntent(intent)

        val settingsFlow = (application as CashMemerApplication).settingsStore.settings

        setContent {
            val settings by settingsFlow.collectAsState(initial = AppSettings())
            LaunchedEffect(settings.appSounds) {
                // Halloween styling is enabled for CashMemerAS. Sound remains independently
                // controlled by the user's existing App Sounds setting.
                com.cashmemer.audio.AppSounds.enabled = Holiday.HALLOWEEN && settings.appSounds
                if (Holiday.HALLOWEEN && settings.appSounds) {
                    com.cashmemer.audio.AppSounds.startMusic(this@MainActivity)
                } else {
                    com.cashmemer.audio.AppSounds.stopMusic()
                }
            }
            CashMemerTheme(themeMode = settings.themeMode) {
                SystemBarIcons()
                var showSplash by remember { mutableStateOf(true) }
                LaunchedEffect(Unit) {
                    delay(SPLASH_MILLIS)
                    showSplash = false
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (showSplash) {
                        SplashScreen()
                    } else {
                        AppLockGate(settings = settings) {
                            CashMemerApp(settings = settings)
                        }
                    }
                    if (Holiday.HALLOWEEN) AutumnLeaves()
                    if (Holiday.HALLOWEEN) BatFlyer()
                    if (Holiday.HALLOWEEN) HalloweenDecor()
                    if (Holiday.HALLOWEEN) SpiderDrop()
                    // The laughing ghost is a tablet easter egg, as on iPad.
                    if (Holiday.HALLOWEEN && LocalConfiguration.current.screenWidthDp >= 600) {
                        LaughingGhost(
                            Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                                .size(200.dp),
                        )
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        com.cashmemer.audio.AppSounds.pauseMusic()
    }

    override fun onResume() {
        super.onResume()
        // onResume can run before Compose's first LaunchedEffect. Read the
        // persisted switch here too so the theme track always starts on return.
        lifecycleScope.launch {
            val settings = (application as CashMemerApplication).settingsStore.settings.first()
            val shouldPlay = Holiday.HALLOWEEN && settings.appSounds
            AppSounds.enabled = shouldPlay
            if (shouldPlay) AppSounds.startMusic(this@MainActivity)
            else AppSounds.stopMusic()
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleBarcodeIntent(intent)
    }

    private fun handleBarcodeIntent(intent: android.content.Intent?) {
        if (com.cashmemer.ui.receipts.ShortcutBus.handle(intent?.action)) {
            intent?.action = null   // don't replay on a configuration change
            return
        }
        if (intent?.getBooleanExtra(BarcodeScanBus.EXTRA_OPEN_BARCODE, false) == true) {
            BarcodeScanBus.request()
        }
    }

    private companion object {
        const val SPLASH_MILLIS = 1600L
    }
}

/**
 * Dark status bar icons on light backgrounds, light icons on dark ones. Without this,
 * Android keeps the system default, which is white icons on a light app.
 */
@Composable
private fun SystemBarIcons() {
    val view = LocalView.current
    val lightBackground = MaterialTheme.colorScheme.background.luminance() > 0.5f
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = lightBackground
            isAppearanceLightNavigationBars = lightBackground
        }
    }
}
