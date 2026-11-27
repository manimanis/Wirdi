package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider
import com.example.ui.WirdiApp
import com.example.ui.viewmodel.WirdiViewModel

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: WirdiViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as WirdiApplication).container
        val factory = WirdiViewModel.Factory(
            appContext = applicationContext,
            repository = container.repository,
            tilawaController = container.tilawaController
        )
        viewModel = ViewModelProvider(this, factory)[WirdiViewModel::class.java]

        setContent {
            WirdiApp(
                viewModel = viewModel,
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
}
