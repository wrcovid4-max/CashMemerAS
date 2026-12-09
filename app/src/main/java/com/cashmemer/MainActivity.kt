package com.cashmemer

import com.cashmemer.core.ui.theme.Holiday
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.cashmemer.ui.effects.NewYearDecor
import com.cashmemer.ui.effects.ChristmasSnowfall
import com.cashmemer.ui.effects.SantaReindeerFlyby
import com.cashmemer.ui.effects.ChristmasDecor
import com.cashmemer.ui.effects.SantaRopeDrop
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

        val app = application as CashMemerApplication
        val settingsFlow = app.settingsStore.settings

        setContent {
            val settings by settingsFlow.collectAsState(initial = AppSettings())
            val remoteFlags by app.remoteFeatureConfig.flags.collectAsState()
            LaunchedEffect(settings.appSounds, remoteFlags.holidayMusic) {
                AppSounds.enabled = settings.appSounds
                if (Holiday.CHRISTMAS_MUSIC && settings.appSounds) {
                    AppSounds.startMusic(this@MainActivity)
                } else {
                    AppSounds.stopMusic()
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
                    // Christmas until 29 December; the New Year artwork (kept in NewYearDecor.kt) takes over on 30 December.
                    val newYearSeason = Holiday.isNewYearSeason()
                    val christmas = remoteFlags.christmasDecorations && !newYearSeason
                    if (christmas) ChristmasSnowfall()
                    if (christmas) SantaReindeerFlyby()
                    if (christmas) ChristmasDecor()
                    if (christmas && LocalConfiguration.current.screenWidthDp >= 600) {
                        SantaRopeDrop()
                    }
                    if (!showSplash && remoteFlags.newYearDecorations && newYearSeason) NewYearDecor()
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        AppSounds.pauseMusic()
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            val settings = (application as CashMemerApplication).settingsStore.settings.first()
            val shouldPlay = Holiday.CHRISTMAS_MUSIC && settings.appSounds
            AppSounds.enabled = settings.appSounds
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
            intent?.action = null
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
