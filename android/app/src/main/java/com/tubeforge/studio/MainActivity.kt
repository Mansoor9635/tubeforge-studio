package com.tubeforge.studio

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.tubeforge.studio.ui.TubeForgeRoot
import com.tubeforge.studio.ui.TubeForgeViewModel
import com.tubeforge.studio.ui.theme.DisplayRefreshHelper
import com.tubeforge.studio.ui.theme.TubeForgeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: TubeForgeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        DisplayRefreshHelper.applyHighestRefreshRate(this)
        handleIncomingIntent(intent)

        setContent {
            val state by viewModel.state.collectAsState()
            TubeForgeTheme(
                themeMode = state.themeMode,
                reduceTransparency = state.reduceTransparency,
            ) {
                TubeForgeRoot(viewModel = viewModel)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) DisplayRefreshHelper.applyHighestRefreshRate(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        intent?.getStringExtra("open_tab")?.takeIf { it.isNotBlank() }?.let { tabKey ->
            viewModel.openTabByKey(tabKey)
        }
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!shared.isNullOrBlank()) {
                viewModel.openPreviewForUrl(shared)
            }
        }
    }
}
