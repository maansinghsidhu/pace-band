package com.northfield.paceband

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.northfield.paceband.data.local.ThemeMode
import com.northfield.paceband.ui.PaceBandRootScreen
import com.northfield.paceband.ui.PaceBandViewModel
import com.northfield.paceband.ui.WorkspacePane
import com.northfield.paceband.ui.theme.PaceBandTheme

class MainActivity : ComponentActivity() {
    private val viewModel: PaceBandViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            val initialPane = intent?.getStringExtra("paceband_pane")
            if (initialPane != null) {
                WorkspacePane.entries.find { it.name == initialPane }?.let {
                    viewModel.selectPane(it)
                }
            }
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (state.preferences.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(darkTheme) {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            PaceBandTheme(
                themeMode = state.preferences.themeMode,
                dynamicColor = state.preferences.dynamicColorEnabled,
            ) {
                PaceBandRootScreen(state = state, viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
    }
}
