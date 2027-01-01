package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.example.engine.KinoSceneRenderer
import com.example.model.KinoProject

/**
 * Pixel-accurate 60fps Jetpack Compose Canvas wrapper over KinoSceneRenderer.
 */
@Composable
fun KinoCanvasStage(
    project: KinoProject,
    timeSec: Double,
    showHud: Boolean = true,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        drawIntoCanvas { canvas ->
            KinoSceneRenderer.drawProjectFrame(
                canvas = canvas.nativeCanvas,
                width = size.width,
                height = size.height,
                project = project,
                globalTimeSec = timeSec,
                showHud = showHud
            )
        }
    }
}

/**
 * Self-animating 60fps preview loop for template cards, thumbnails, and the Auth backdrop.
 */
@Composable
fun KinoLivePreviewCanvas(
    project: KinoProject,
    showHud: Boolean = false,
    speedMultiplier: Double = 1.0,
    modifier: Modifier = Modifier
) {
    var timeSec by remember(project.id) { mutableDoubleStateOf(0.0) }
    val totalDur = project.totalDurationSec

    LaunchedEffect(project.id, totalDur, speedMultiplier) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).coerceIn(0.0, 0.05)
                    val next = timeSec + dt * speedMultiplier
                    timeSec = if (next >= totalDur) next % totalDur else next
                }
                lastNanos = frameNanos
            }
        }
    }

    KinoCanvasStage(
        project = project,
        timeSec = timeSec,
        showHud = showHud,
        modifier = modifier
    )
}
