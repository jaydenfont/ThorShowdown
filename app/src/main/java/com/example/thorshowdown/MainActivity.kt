package com.example.thorshowdown

import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.thorshowdown.ui.BottomScreen
import com.example.thorshowdown.ui.GameViewModel
import com.example.thorshowdown.ui.TopScreen
import com.example.thorshowdown.ui.theme.ThorShowdownTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels { GameViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Added first, so every Back handler on screen comes before it: with nothing open, Back does
        // nothing rather than sending the app to the background (#9).
        onBackPressedDispatcher.addCallback(this) {}

        setContent {
            ThorShowdownTheme {
                val state by viewModel.topState.collectAsState()
                TopScreen(state)
            }
        }

        lifecycle.addObserver(BottomScreenLifecycle(::openBottomScreen))
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.logsToShare.collect(::shareLog) }
        }
    }

    /** Opens the bottom screen on the first non-default display, or returns null if there is none. */
    private fun openBottomScreen(): BottomScreenWindow? {
        val display =
            getSystemService(DisplayManager::class.java)
                .displays
                .firstOrNull { it.displayId != Display.DEFAULT_DISPLAY } ?: return null
        return PresentationBottomScreen(this, display, bottomScreenContent(), onBackPressedDispatcher::onBackPressed)
    }

    // The bottom screen never opens dialog windows: one opened from this (the Activity's) context
    // would land on the top display, and the Presentation's context refuses them. It uses
    // InlineDialog instead.
    private fun bottomScreenContent(): ComposeView =
        ComposeView(this).apply {
            setContent {
                ThorShowdownTheme {
                    val state by viewModel.bottomState.collectAsState()
                    BottomScreen(state, viewModel::onAction)
                }
            }
        }
}
