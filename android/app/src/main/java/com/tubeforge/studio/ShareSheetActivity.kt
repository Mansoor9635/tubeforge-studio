package com.tubeforge.studio

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.tubeforge.studio.engine.FriendlyErrorKind
import com.tubeforge.studio.ui.TubeForgeViewModel
import com.tubeforge.studio.ui.screens.PreviewSheetOverlay
import com.tubeforge.studio.ui.theme.DisplayRefreshHelper
import com.tubeforge.studio.ui.theme.TubeForgeTheme

/**
 * Lightweight floating overlay sheet invoked straight from Android's Share menu
 * (YouTube, Instagram, Facebook, Chrome, etc.) without pulling the user out of their current app.
 */
class ShareSheetActivity : ComponentActivity() {
    private val viewModel: TubeForgeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        DisplayRefreshHelper.applyHighestRefreshRate(this)
        extractAndPreview(intent)

        setContent {
            val state by viewModel.state.collectAsState()
            LaunchedEffect(Unit) {
                viewModel.messages.collect { msg ->
                    Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
                }
            }
            TubeForgeTheme(
                themeMode = state.themeMode,
                reduceTransparency = state.reduceTransparency,
                updateSystemBars = false,
            ) {
                PreviewSheetOverlay(
                    visible = state.showPreviewSheet,
                    state = state,
                    autoDismissOnComplete = true,
                    onDismiss = { finish() },
                    onModeChange = viewModel::setDownloadMode,
                    onQualityChange = { viewModel.updateDownloadOptions(quality = it) },
                    onFormatChange = { viewModel.updateDownloadOptions(format = it) },
                    onPresetChange = { viewModel.updateDownloadOptions(preset = it) },
                    onBitrateChange = { viewModel.updateDownloadOptions(bitrate = it) },
                    onTrimStartChange = { viewModel.updateDownloadOptions(trimStart = it) },
                    onTrimEndChange = { viewModel.updateDownloadOptions(trimEnd = it) },
                    onCompatChange = { viewModel.updateDownloadOptions(compatReencode = it) },
                    onDownload = {
                        viewModel.startDownloadFromPreview()
                        Toast.makeText(applicationContext, "Downloading in background", Toast.LENGTH_SHORT).show()
                    },
                    onOpenDownloads = { finish() },
                    onErrorAction = { kind ->
                        when (kind) {
                            FriendlyErrorKind.OFFLINE -> viewModel.openPreviewForUrl(state.urlInput)
                            FriendlyErrorKind.WIFI_ONLY -> {
                                startActivity(Intent(this@ShareSheetActivity, MainActivity::class.java).apply {
                                    putExtra("open_tab", "settings")
                                })
                                finish()
                            }
                            else -> finish()
                        }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractAndPreview(intent)
    }

    private fun extractAndPreview(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val urls = com.tubeforge.studio.engine.LocalValidators.extractUrls(text)
            val url = urls.firstOrNull()
            if (!url.isNullOrBlank()) {
                if (urls.size > 1) {
                    Toast.makeText(this, "Found ${urls.size} links. Previewing the first one.", Toast.LENGTH_SHORT).show()
                }
                viewModel.openPreviewForUrl(url)
            } else {
                Toast.makeText(this, "No link found in shared text.", Toast.LENGTH_SHORT).show()
                finish()
            }
        } else {
            finish()
        }
    }
}
