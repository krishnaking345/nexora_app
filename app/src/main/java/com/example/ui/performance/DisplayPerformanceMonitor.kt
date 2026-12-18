package com.example.ui.performance

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Display
import android.view.FrameMetrics
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt

@Immutable
data class DisplayPerformanceProfile(
    val hardwareMaxHz: Int = 60,
    val activeRefreshHz: Int = 60,
    val isPowerSaveMode: Boolean = false,
    val measuredFrameMs: Float? = null,
    val reduceHeavyEffects: Boolean = false
) {
    val tierLabel: String
        get() = when {
            activeRefreshHz >= 115 -> "120Hz ProMotion / LTPO"
            activeRefreshHz >= 85 -> "90Hz High Refresh"
            else -> "60Hz Standard"
        }
}

val LocalDisplayPerformanceProfile = staticCompositionLocalOf { DisplayPerformanceProfile() }

fun detectDisplayModes(context: Context): Pair<Int, Int> {
    return try {
        val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display
        } else {
            @Suppress("DEPRECATION")
            (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
        }
        val activeHz = display?.refreshRate?.roundToInt()?.coerceAtLeast(60) ?: 60
        val maxHz = display?.supportedModes?.maxOfOrNull { it.refreshRate.roundToInt() }
            ?.coerceAtLeast(activeHz)
            ?: activeHz
        maxHz to activeHz
    } catch (_: Exception) {
        60 to 60
    }
}

fun isDeviceInPowerSaveMode(context: Context): Boolean {
    return try {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        powerManager?.isPowerSaveMode == true
    } catch (_: Exception) {
        false
    }
}

fun applyPreferredWindowRefreshRate(
    activity: ComponentActivity?,
    preferHighRefresh: Boolean
) {
    if (activity == null) return
    try {
        val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }
        val currentMode = display?.mode ?: return
        val sameResolutionModes = display.supportedModes.filter {
            it.physicalWidth == currentMode.physicalWidth &&
                it.physicalHeight == currentMode.physicalHeight
        }.ifEmpty { listOf(currentMode) }

        val chosenMode = if (preferHighRefresh) {
            sameResolutionModes.maxByOrNull { it.refreshRate }
        } else {
            sameResolutionModes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
        } ?: return

        val attrs = activity.window.attributes
        if (attrs.preferredDisplayModeId != chosenMode.modeId) {
            attrs.preferredDisplayModeId = chosenMode.modeId
            activity.window.attributes = attrs
        }
    } catch (_: Exception) {
        // Gracefully ignore on devices/windows that lock display mode switching.
    }
}

@Composable
fun rememberAdaptivePerformanceProfile(
    lowEndMode: Boolean
): DisplayPerformanceProfile {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val powerSave = remember(context) { isDeviceInPowerSaveMode(context) }
    val (maxHz, initialActiveHz) = remember(context) { detectDisplayModes(context) }

    var profile by remember(lowEndMode, powerSave, maxHz, initialActiveHz) {
        mutableStateOf(
            DisplayPerformanceProfile(
                hardwareMaxHz = maxHz,
                activeRefreshHz = initialActiveHz,
                isPowerSaveMode = powerSave,
                measuredFrameMs = null,
                reduceHeavyEffects = lowEndMode || powerSave
            )
        )
    }

    DisposableEffect(activity, lowEndMode, powerSave) {
        val preferHighRefresh = !lowEndMode && !powerSave
        applyPreferredWindowRefreshRate(activity, preferHighRefresh)

        val (_, updatedActiveHz) = detectDisplayModes(context)
        profile = profile.copy(
            activeRefreshHz = updatedActiveHz,
            reduceHeavyEffects = lowEndMode || powerSave
        )

        val window: Window? = activity?.window
        if (window == null) {
            onDispose { }
        } else {
            var emaFrameMs = 0f
            var sampleCount = 0
            val handler = Handler(Looper.getMainLooper())
            val budgetMs = (1000f / updatedActiveHz.coerceAtLeast(60)) * 1.25f

            val listener = Window.OnFrameMetricsAvailableListener { _, frameMetrics, _ ->
                val totalNs = frameMetrics.getMetric(FrameMetrics.TOTAL_DURATION)
                if (totalNs > 0L) {
                    val frameMs = totalNs / 1_000_000f
                    emaFrameMs = if (sampleCount == 0) frameMs else (emaFrameMs * 0.85f + frameMs * 0.15f)
                    sampleCount++
                    if (sampleCount % 24 == 0) {
                        val throttled = lowEndMode || powerSave || (emaFrameMs > budgetMs && sampleCount >= 48)
                        profile = profile.copy(
                            measuredFrameMs = (emaFrameMs * 10f).roundToInt() / 10f,
                            reduceHeavyEffects = throttled
                        )
                    }
                }
            }

            try {
                window.addOnFrameMetricsAvailableListener(listener, handler)
            } catch (_: Exception) {
                // Ignore if window is not hardware-accelerated in unit test host.
            }

            onDispose {
                try {
                    window.removeOnFrameMetricsAvailableListener(listener)
                } catch (_: Exception) {
                }
            }
        }
    }

    return profile
}
