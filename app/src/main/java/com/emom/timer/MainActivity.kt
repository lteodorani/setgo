package com.emom.timer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.emom.timer.ui.AppNavigation
import com.emom.timer.ui.AppViewModel
import com.emom.timer.ui.theme.EmomTheme
import com.emom.timer.ui.theme.luminance

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // Wait for stored values, so the wrong theme never flashes at launch.
            val settings = viewModel.settings.collectAsStateWithLifecycle().value
                ?: return@setContent
            val timers by viewModel.timers.collectAsStateWithLifecycle()
            val dark = luminance(settings.colors.background) < 0.5
            LaunchedEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(transparent)
                else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(style, style)
            }
            EmomTheme(settings.colors) {
                timers?.let { AppNavigation(viewModel, it, settings) }
            }
        }
    }
}
