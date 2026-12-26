package com.tubeforge.studio.ui.theme

import android.app.Activity
import android.os.Build
import android.view.Display

/**
 * Unlocks the display's highest available refresh rate (90 Hz, 120 Hz, 144 Hz, etc.) at the
 * active physical resolution so animations, frosted glass scrolling, and transitions stay silky smooth.
 */
object DisplayRefreshHelper {
    fun applyHighestRefreshRate(activity: Activity) {
        runCatching {
            val window = activity.window ?: return
            val display: Display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            } ?: return

            val currentMode = display.mode
            val modes = display.supportedModes
            val sameResModes = modes.filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }
            val bestMode = (if (sameResModes.isNotEmpty()) sameResModes else modes.toList())
                .maxByOrNull { it.refreshRate }
                ?: return

            val lp = window.attributes
            if (lp.preferredDisplayModeId != bestMode.modeId || lp.preferredRefreshRate != bestMode.refreshRate) {
                lp.preferredDisplayModeId = bestMode.modeId
                lp.preferredRefreshRate = bestMode.refreshRate
                window.attributes = lp
            }
        }
    }
}
