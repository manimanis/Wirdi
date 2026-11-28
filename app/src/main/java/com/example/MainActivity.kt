package com.example

import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider
import com.example.reminders.WirdReminderScheduler
import com.example.ui.WirdiApp
import com.example.ui.viewmodel.WirdiViewModel

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: WirdiViewModel
    private val openTodaysWirdSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        volumeControlStream = AudioManager.STREAM_MUSIC

        val container = (application as WirdiApplication).container
        val factory = WirdiViewModel.Factory(
            appContext = applicationContext,
            repository = container.repository,
            tilawaController = container.tilawaController
        )
        viewModel = ViewModelProvider(this, factory)[WirdiViewModel::class.java]

        handleReminderLaunchIntent(intent)

        setContent {
            WirdiApp(
                viewModel = viewModel,
                openTodaysWirdSignal = openTodaysWirdSignal.intValue,
                onKeepScreenOnChanged = { keepOn ->
                    if (keepOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                },
                onDarkSystemBarsChanged = { isDark ->
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !isDark
                    controller.isAppearanceLightNavigationBars = !isDark
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleReminderLaunchIntent(intent)
    }

    private fun handleReminderLaunchIntent(launchIntent: Intent?) {
        if (launchIntent?.getBooleanExtra(WirdReminderScheduler.EXTRA_OPEN_TODAYS_WIRD, false) == true) {
            launchIntent.removeExtra(WirdReminderScheduler.EXTRA_OPEN_TODAYS_WIRD)
            openTodaysWirdSignal.intValue = openTodaysWirdSignal.intValue + 1
        }
    }
}
