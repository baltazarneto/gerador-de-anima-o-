package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.model.ActorKind
import com.example.model.CelestialType
import com.example.model.EasingType
import com.example.model.IdleMotionType
import com.example.model.KinoActor
import com.example.model.KinoProject
import com.example.model.KinoScene
import com.example.model.TerrainType
import com.example.model.TransitionType
import com.example.model.WeatherType
import com.example.model.parseHexColorInt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class TimelineLocation(
    val sceneIndex: Int,
    val scene: KinoScene,
    val localTimeSec: Double,
    val sceneProgress: Float
)

/**
 * Pixel-identical 60fps Canvas render engine shared by BOTH the Jetpack Compose live player
 * AND the MediaCodec MP4 video exporter.
 */
object KinoSceneRenderer {

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val terrainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val tmpPath = Path()
    private val tmpRect = RectF()

    fun locateAtTime(project: KinoProject, timeSec: Double): TimelineLocation? {
        if (project.scenes.isEmpty()) return null
        val total = project.totalDurationSec
        val clamped = timeSec.coerceIn(0.0, total)
        var acc = 0.0
        for (i in project.scenes.indices) {
            val s = project.scenes[i]
            val dur = s.durationSec.coerceAtLeast(2.0)
            if (clamped <= acc + dur || i == project.scenes.lastIndex) {
                val local = (clamped - acc).coerceIn(0.0, dur)
                return TimelineLocation(i, s, local, (local / dur).toFloat().coerceIn(0f, 1f))
            }
            acc += dur
        }
        val last = project.scenes.last()
        return TimelineLocation(project.scenes.lastIndex, last, last.durationSec, 1f)
    }

    fun sceneStartTime(project: KinoProject, index: Int): Double {
        var acc = 0.0
        for (i in 0 until index.coerceIn(0, project.scenes.size)) {
            acc += project.scenes[i].durationSec.coerceAtLeast(2.0)
        }
        return acc
    }

    fun drawProjectFrame(
        canvas: Canvas,
        width: Float,
        height: Float,
        project: KinoProject,
        globalTimeSec: Double,
        showHud: Boolean = true
    ) = synchronized(this) {
        if (width <= 0f || height <= 0f) return@synchronized
        val loc = locateAtTime(project, globalTimeSec) ?: run {
            canvas.drawColor(0xFF0B0D12.toInt())
            return@synchronized
        }
        val transitionSec = 0.55
        val transitionType = TransitionType.fromWire(loc.scene.transition)

        if (loc.sceneIndex > 0 && loc.localTimeSec < transitionSec) {
            val prevScene = project.scenes[loc.sceneIndex - 1]
            val frac = KinoEasing.ease(
                (loc.localTimeSec / transitionSec).toFloat(),
                EasingType.EASE_IN_OUT_CUBIC
            )
            // Draw previous scene at its ending frame
            drawScene(
                canvas, width, height, prevScene,
                progress = 1f,
                timeSec = globalTimeSec.toFloat(),
                sceneIndex = loc.sceneIndex - 1,
                showCaptions = false
            )
            // Overlay incoming scene with cinematic transition
            canvas.save()
            when (transitionType) {
                TransitionType.IRIS_OPEN -> {
                    val maxR = kotlin.math.hypot(width.toDouble(), height.toDouble()).toFloat() * 0.65f
                    tmpPath.reset()
                    tmpPath.addCircle(width * 0.5f, height * 0.5f, maxR * frac, Path.Direction.CW)
                    canvas.clipPath(tmpPath)
                    drawScene(canvas, width, height, loc.scene, loc.sceneProgress, globalTimeSec.toFloat(), loc.sceneIndex, showHud)
                }
                TransitionType.SLIDE_CINEMA -> {
                    canvas.translate(width * (1f - frac), 0f)
                    drawScene(canvas, width, height, loc.scene, loc.sceneProgress, globalTimeSec.toFloat(), loc.sceneIndex, showHud)
                }
                TransitionType.ZOOM_BURST -> {
                    val z = KinoEasing.lerp(1.32f, 1f, frac)
                    canvas.scale(z, z, width * 0.5f, height * 0.5f)
                    val layer = canvas.saveLayerAlpha(0f, 0f, width, height, (frac * 255).toInt())
                    drawScene(canvas, width, height, loc.scene, loc.sceneProgress, globalTimeSec.toFloat(), loc.sceneIndex, showHud)
                    canvas.restoreToCount(layer)
                }
                TransitionType.MORPH_FADE -> {
                    val layer = canvas.saveLayerAlpha(0f, 0f, width, height, (frac * 255).toInt())
                    drawScene(canvas, width, height, loc.scene, loc.sceneProgress, globalTimeSec.toFloat(), loc.sceneIndex, showHud)
                    canvas.restoreToCount(layer)
                }
            }
            canvas.restore()
        } else {
            drawScene(
                canvas, width, height, loc.scene, loc.sceneProgress,
                globalTimeSec.toFloat(), loc.sceneIndex, showCaptions = showHud
            )
        }

        if (showHud) {
            drawSubtleVignette(canvas, width, height)
            drawSceneTitleBadge(canvas, width, height, loc.sceneIndex + 1, project.scenes.size, loc.scene.title, loc.sceneProgress)
        } else {
            drawSubtleVignette(canvas, width, height)
        }
    }

    fun drawScene(
        canvas: Canvas,
        width: Float,
        height: Float,
        scene: KinoScene,
        progress: Float,
        timeSec: Float,
        sceneIndex: Int = 0,
        showCaptions: Boolean = true
    ) {
        val easedCam = KinoEasing.ease(progress, EasingType.EASE_IN_OUT_CUBIC)
        val zoom = KinoEasing.lerp(scene.cameraStartZoom.toFloat(), scene.cameraEndZoom.toFloat(), easedCam)
        val panX = KinoEasing.lerp(scene.cameraStartPanX.toFloat(), scene.cameraEndPanX.toFloat(), easedCam) * width
        val panY = KinoEasing.lerp(scene.cameraStartPanY.toFloat(), scene.cameraEndPanY.toFloat(), easedCam) * height
        val shakeMag = scene.cameraShake.toFloat() * min(width, height) * 0.016f
        val shakeX = sin(timeSec * 37f) * shakeMag
        val shakeY = cos(timeSec * 43f) * shakeMag

        val skyTop = parseHexColorInt(scene.skyTopHex, 0xFF0B1021.toInt())
        val skyMid = parseHexColorInt(scene.skyMidHex, 0xFF192647.toInt())
        val skyBottom = parseHexColorInt(scene.skyBottomHex, 0xFFFF5D3A.toInt())
        val terrainColor = parseHexColorInt(scene.terrainColorHex, 0xFF111626.toInt())
        val horizonY = scene.horizonY.toFloat().coerceIn(0.45f, 0.90f) * height

        // 1. Sky multi-stop atmospheric gradient (non-zoomed base)
        bgPaint.shader = LinearGradient(
            0f, 0f, 0f, height,
            intArrayOf(skyTop, skyMid, skyBottom),
            floatArrayOf(0f, 0.56f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width, height, bgPaint)
        bgPaint.shader = null

        // Subtle drifting aurora ribbon across mid sky
        drawAuroraRibbon(canvas, width, height, skyBottom, timeSec)

        // Apply camera rig for parallax layers
        canvas.save()
        canvas.translate(width * 0.5f + shakeX, height * 0.5f + shakeY)
        canvas.scale(zoom, zoom)
        canvas.translate(-width * 0.5f, -height * 0.5f)

        // 2. Far sky particles (0.2x parallax)
        canvas.save()
        canvas.translate(-panX * 0.2f, -panY * 0.2f)
        drawWeatherBack(canvas, width, height, WeatherType.fromWire(scene.weatherType), timeSec, sceneIndex)
        drawCelestial(canvas, width, height, scene, skyBottom, timeSec)
        drawSoftClouds(canvas, width, height, horizonY, skyBottom, timeSec, sceneIndex)
        canvas.restore()

        // 3. Mid terrain parallax layer (0.55x parallax)
        canvas.save()
        canvas.translate(-panX * 0.55f, -panY * 0.55f)
        drawTerrain(
            canvas, width, height, horizonY,
            TerrainType.fromWire(scene.terrainType),
            terrainColor, skyBottom, timeSec, sceneIndex
        )
        canvas.restore()

        // 4. Actors layer with full camera pan (1.0x parallax) + motion trails
        canvas.save()
        canvas.translate(-panX, -panY)
        val minDim = min(width, height)
        scene.actors.forEachIndexed { actorIdx, actor ->
            drawActorWithMotion(
                canvas, width, height, minDim, actor,
                progress = progress, timeSec = timeSec, actorIdx = actorIdx
            )
        }
        canvas.restore()

        // 5. Foreground atmospheric weather (1.25x parallax)
        canvas.save()
        canvas.translate(-panX * 1.25f, -panY * 1.25f)
        drawWeatherFront(canvas, width, height, WeatherType.fromWire(scene.weatherType), skyBottom, timeSec, sceneIndex)
        canvas.restore()

        canvas.restore()

        // 6. Kinetic word-by-word subtitle caption
        if (showCaptions && scene.caption.isNotBlank()) {
            drawKineticCaption(canvas, width, height, scene.caption, progress, skyBottom)
        }
    }

    private fun drawAuroraRibbon(canvas: Canvas, w: Float, h: Float, accent: Int, t: Float) {
        tmpPath.reset()
        tmpPath.moveTo(0f, h * 0.28f)
        val steps = 20
        for (i in 0..steps) {
            val f = i / steps.toFloat()
            val x = f * w
            val y = h * 0.26f + sin(f * 4.2f + t * 0.65f) * h * 0.06f
            tmpPath.lineTo(x, y)
        }
        tmpPath.lineTo(w, h * 0.52f)
        tmpPath.lineTo(0f, h * 0.48f)
        tmpPath.close()
        bgPaint.shader = LinearGradient(
            0f, h * 0.16f, 0f, h * 0.52f,
            intArrayOf(Color.TRANSPARENT, KinoEasing.withAlpha(accent, 0.10f), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(tmpPath, bgPaint)
        bgPaint.shader = null
    }

    private fun drawCelestial(
        canvas: Canvas,
        w: Float,
        h: Float,
        scene: KinoScene,
        accent: Int,
        t: Float
    ) {
        val type = CelestialType.fromWire(scene.celestialType)
        if (type == CelestialType.NONE) return
        val cx = scene.celestialX.toFloat() * w
        val cy = scene.celestialY.toFloat() * h
        val r = min(w, h) * 0.13f * scene.celestialScale.toFloat().coerceIn(0.4f, 2.2f)
        val pulse = 1f + 0.04f * sin(t * 2.1f)

        when (type) {
            CelestialType.SUN -> {
                // Soft volumetric corona
                bgPaint.shader = RadialGradient(
                    cx, cy, r * 3.1f * pulse,
                    intArrayOf(
                        KinoEasing.withAlpha(0xFFFFE599.toInt(), 0.72f),
                        KinoEasing.withAlpha(accent, 0.34f),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.38f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, r * 3.1f * pulse, bgPaint)
                bgPaint.shader = null
                terrainPaint.color = 0xFFFFF3CC.toInt()
                canvas.drawCircle(cx, cy, r, terrainPaint)
            }
            CelestialType.MOON -> {
                bgPaint.shader = RadialGradient(
                    cx, cy, r * 2.4f,
                    intArrayOf(KinoEasing.withAlpha(0xFFD8ECFF.toInt(), 0.42f), Color.TRANSPARENT),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, r * 2.4f, bgPaint)
                bgPaint.shader = null
                terrainPaint.color = 0xFFEAF3FF.toInt()
                canvas.drawCircle(cx, cy, r, terrainPaint)
                // Soft craters
                terrainPaint.color = KinoEasing.withAlpha(0xFF9BB2D1.toInt(), 0.35f)
                canvas.drawCircle(cx - r * 0.28f, cy - r * 0.18f, r * 0.22f, terrainPaint)
                canvas.drawCircle(cx + r * 0.25f, cy + r * 0.20f, r * 0.16f, terrainPaint)
                canvas.drawCircle(cx + r * 0.05f, cy - r * 0.40f, r * 0.11f, terrainPaint)
            }
            CelestialType.PLANET -> {
                canvas.save()
                canvas.translate(cx, cy)
                KinoActorDrawers.drawActor(
                    canvas = canvas,
                    kind = ActorKind.PLANET_PROP,
                    radius = r * 1.15f,
                    primary = KinoEasing.lerpColor(0xFF5D7BB0.toInt(), accent, 0.42f),
                    accent = 0xFFFFB84D.toInt(),
                    timeSec = t,
                    sceneProgress = 0.5f
                )
                canvas.restore()
            }
            CelestialType.ECLIPSE -> {
                bgPaint.shader = RadialGradient(
                    cx, cy, r * 2.6f * pulse,
                    intArrayOf(
                        KinoEasing.withAlpha(0xFFFFD8A8.toInt(), 0.78f),
                        KinoEasing.withAlpha(accent, 0.22f),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0.28f, 0.56f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, r * 2.6f * pulse, bgPaint)
                bgPaint.shader = null
                terrainPaint.color = 0xFF06080F.toInt()
                canvas.drawCircle(cx, cy, r * 0.92f, terrainPaint)
            }
            CelestialType.BLACK_HOLE -> {
                bgPaint.shader = RadialGradient(
                    cx, cy, r * 2.8f * pulse,
                    intArrayOf(
                        KinoEasing.withAlpha(0xFFFF8855.toInt(), 0.55f),
                        KinoEasing.withAlpha(0xFF2EE5C4.toInt(), 0.24f),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0.18f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, r * 2.8f * pulse, bgPaint)
                bgPaint.shader = null
                canvas.save()
                canvas.translate(cx, cy)
                canvas.rotate(-14f)
                strokePaint.color = KinoEasing.withAlpha(0xFFFF9E64.toInt(), 0.78f)
                strokePaint.strokeWidth = r * 0.16f
                tmpRect.set(-r * 1.95f, -r * 0.36f, r * 1.95f, r * 0.36f)
                canvas.drawArc(tmpRect, 180f, 180f, false, strokePaint)
                terrainPaint.color = 0xFF020307.toInt()
                canvas.drawCircle(0f, 0f, r * 0.86f, terrainPaint)
                strokePaint.color = KinoEasing.withAlpha(0xFFFFDFB0.toInt(), 0.92f)
                strokePaint.strokeWidth = r * 0.12f
                canvas.drawArc(tmpRect, 0f, 180f, false, strokePaint)
                canvas.restore()
            }
            CelestialType.NONE -> Unit
        }

        // Draw PLANET translated at cx, cy cleanly (replace un-translated call above)
    }

    private fun drawSoftClouds(
        canvas: Canvas,
        w: Float,
        h: Float,
        horizonY: Float,
        accent: Int,
        t: Float,
        seedBase: Int
    ) {
        val cloudColor = KinoEasing.withAlpha(KinoEasing.brighten(accent, 0.55f), 0.11f)
        terrainPaint.color = cloudColor
        for (i in 0..3) {
            val baseX = KinoEasing.hash01(seedBase * 31 + i * 17)
            val speed = 0.012f + i * 0.004f
            val x = ((baseX + t * speed) % 1.35f - 0.18f) * w
            val y = horizonY * (0.28f + 0.42f * KinoEasing.hash01(seedBase * 19 + i * 29))
            val cw = w * (0.18f + 0.08f * (i % 2))
            val ch = h * 0.042f
            tmpRect.set(x - cw * 0.5f, y, x + cw * 0.5f, y + ch)
            canvas.drawRoundRect(tmpRect, ch, ch, terrainPaint)
            canvas.drawCircle(x - cw * 0.18f, y, ch * 0.72f, terrainPaint)
            canvas.drawCircle(x + cw * 0.12f, y - ch * 0.15f, ch * 0.92f, terrainPaint)
        }
    }

    private fun drawTerrain(
        canvas: Canvas,
        w: Float,
        h: Float,
        horizonY: Float,
        type: TerrainType,
        baseColor: Int,
        accent: Int,
        t: Float,
        seed: Int
    ) {
        when (type) {
            TerrainType.NONE, TerrainType.SPACE -> Unit
            TerrainType.MOUNTAINS -> {
                // Far atmospheric ridge
                drawRidge(canvas, w, h, horizonY - h * 0.06f, h * 0.14f, KinoEasing.lerpColor(baseColor, accent, 0.18f), seed + 1, 6)
                // Near rich silhouette ridge
                drawRidge(canvas, w, h, horizonY, h * 0.09f, baseColor, seed + 7, 5)
            }
            TerrainType.DUNES -> {
                drawSmoothWaveHill(canvas, w, h, horizonY - h * 0.04f, h * 0.06f, KinoEasing.lerpColor(baseColor, accent, 0.25f), 0.15f, 1.4f)
                drawSmoothWaveHill(canvas, w, h, horizonY + h * 0.03f, h * 0.05f, baseColor, 1.8f, 1.1f)
            }
            TerrainType.OCEAN -> {
                bgPaint.shader = LinearGradient(
                    0f, horizonY, 0f, h,
                    intArrayOf(KinoEasing.lerpColor(baseColor, accent, 0.28f), baseColor, KinoEasing.darken(baseColor, 0.35f)),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 0.2f, horizonY, w * 1.2f, h * 1.2f, bgPaint)
                bgPaint.shader = null
                // Animated glistening wave crests
                for (row in 0..4) {
                    val y = horizonY + row * (h - horizonY) * 0.20f
                    tmpPath.reset()
                    val steps = 28
                    for (i in 0..steps) {
                        val f = i / steps.toFloat()
                        val x = f * w * 1.2f - w * 0.1f
                        val wy = y + sin(f * 8f + t * (2.2f + row * 0.4f) + row) * h * 0.014f
                        if (i == 0) tmpPath.moveTo(x, wy) else tmpPath.lineTo(x, wy)
                    }
                    strokePaint.color = KinoEasing.withAlpha(accent, 0.26f - row * 0.04f)
                    strokePaint.strokeWidth = 2.5f + row * 0.8f
                    canvas.drawPath(tmpPath, strokePaint)
                }
            }
            TerrainType.CITY_SKYLINE -> {
                terrainPaint.color = KinoEasing.lerpColor(baseColor, accent, 0.12f)
                val farCount = 14
                val fw = w / farCount
                for (i in 0..farCount) {
                    val bh = h * (0.14f + 0.18f * KinoEasing.hash01(seed * 13 + i * 7))
                    canvas.drawRect(i * fw, horizonY - bh, (i + 1) * fw + 2f, h * 1.2f, terrainPaint)
                }
                terrainPaint.color = baseColor
                val nearCount = 10
                val nw = w / nearCount
                for (i in 0..nearCount) {
                    val bh = h * (0.09f + 0.24f * KinoEasing.hash01(seed * 23 + i * 11))
                    val bx = i * nw
                    val by = horizonY - bh * 0.85f
                    canvas.drawRect(bx, by, bx + nw * 0.92f, h * 1.2f, terrainPaint)
                    // Lit glowing windows
                    val winColor = KinoEasing.withAlpha(accent, 0.72f)
                    badgePaint.color = winColor
                    var wy = by + 14f
                    while (wy < horizonY + h * 0.12f) {
                        for (c in 0..2) {
                            if (KinoEasing.hash01(i * 101 + wy.toInt() + c * 17) > 0.58f) {
                                val wx = bx + nw * (0.14f + c * 0.26f)
                                val twinkle = 0.55f + 0.45f * sin(t * 2.2f + i + c + wy * 0.05f)
                                badgePaint.color = KinoEasing.withAlpha(accent, twinkle * 0.7f)
                                canvas.drawRect(wx, wy, wx + nw * 0.14f, wy + 7f, badgePaint)
                            }
                        }
                        wy += 18f
                    }
                }
            }
            TerrainType.FOREST -> {
                drawSmoothWaveHill(canvas, w, h, horizonY - h * 0.02f, h * 0.04f, KinoEasing.lerpColor(baseColor, accent, 0.14f), 0.3f, 1.3f)
                terrainPaint.color = baseColor
                val trees = 14
                for (i in 0..trees) {
                    val tx = (i / trees.toFloat()) * w
                    val th = h * (0.10f + 0.09f * KinoEasing.hash01(seed * 17 + i * 9))
                    val sway = sin(t * 1.7f + i) * 4f
                    tmpPath.reset()
                    tmpPath.moveTo(tx + sway, horizonY - th)
                    tmpPath.lineTo(tx - w * 0.04f, horizonY + h * 0.04f)
                    tmpPath.lineTo(tx + w * 0.04f, horizonY + h * 0.04f)
                    tmpPath.close()
                    canvas.drawPath(tmpPath, terrainPaint)
                }
                canvas.drawRect(-w * 0.2f, horizonY + h * 0.02f, w * 1.2f, h * 1.2f, terrainPaint)
            }
            TerrainType.GRID -> {
                terrainPaint.color = baseColor
                canvas.drawRect(-w * 0.2f, horizonY, w * 1.2f, h * 1.2f, terrainPaint)
                strokePaint.color = KinoEasing.withAlpha(accent, 0.45f)
                strokePaint.strokeWidth = 2.2f
                // Horizon glow line
                canvas.drawLine(-w * 0.2f, horizonY, w * 1.2f, horizonY, strokePaint)
                // Moving horizontal perspective lines
                for (i in 0..8) {
                    val p = ((i / 9f) + (t * 0.32f) % (1f / 9f)).coerceIn(0f, 1f)
                    val y = horizonY + (h - horizonY) * p * p
                    strokePaint.color = KinoEasing.withAlpha(accent, 0.14f + p * 0.45f)
                    canvas.drawLine(-w * 0.2f, y, w * 1.2f, y, strokePaint)
                }
                // Perspective vanishing lines
                val vpX = w * 0.5f
                for (i in -6..6) {
                    strokePaint.color = KinoEasing.withAlpha(accent, 0.28f)
                    canvas.drawLine(vpX, horizonY, vpX + i * w * 0.18f, h * 1.15f, strokePaint)
                }
            }
        }
    }

    private fun drawRidge(canvas: Canvas, w: Float, h: Float, baseY: Float, amp: Float, color: Int, seed: Int, peaks: Int) {
        tmpPath.reset()
        tmpPath.moveTo(-w * 0.2f, h * 1.25f)
        for (i in 0..peaks) {
            val f = i / peaks.toFloat()
            val x = -w * 0.12f + f * w * 1.24f
            val peakOffset = KinoEasing.hash01(seed * 41 + i * 19) * amp
            val y = if (i % 2 == 0) baseY - peakOffset else baseY + peakOffset * 0.35f
            if (i == 0) tmpPath.lineTo(x, y) else {
                val prevX = -w * 0.12f + ((i - 1) / peaks.toFloat()) * w * 1.24f
                val midX = (prevX + x) * 0.5f
                tmpPath.quadTo(midX, y - amp * 0.25f, x, y)
            }
        }
        tmpPath.lineTo(w * 1.2f, h * 1.25f)
        tmpPath.close()
        terrainPaint.color = color
        canvas.drawPath(tmpPath, terrainPaint)
    }

    private fun drawSmoothWaveHill(canvas: Canvas, w: Float, h: Float, baseY: Float, amp: Float, color: Int, phase: Float, freq: Float) {
        tmpPath.reset()
        tmpPath.moveTo(-w * 0.2f, h * 1.25f)
        val steps = 28
        for (i in 0..steps) {
            val f = i / steps.toFloat()
            val x = -w * 0.15f + f * w * 1.3f
            val y = baseY + sin(f * freq * 2f * PI.toFloat() + phase) * amp
            tmpPath.lineTo(x, y)
        }
        tmpPath.lineTo(w * 1.2f, h * 1.25f)
        tmpPath.close()
        terrainPaint.color = color
        canvas.drawPath(tmpPath, terrainPaint)
    }

    private fun drawActorWithMotion(
        canvas: Canvas,
        w: Float,
        h: Float,
        minDim: Float,
        actor: KinoActor,
        progress: Float,
        timeSec: Float,
        actorIdx: Int
    ) {
        val delay = actor.delayFrac.toFloat().coerceIn(0f, 0.5f)
        val localP = ((progress - delay) / (1f - delay).coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val easing = EasingType.fromWire(actor.easing)
        val ep = KinoEasing.ease(localP, easing)

        val curX = KinoEasing.lerp(actor.startX.toFloat(), actor.endX.toFloat(), ep) * w
        val curY = KinoEasing.lerp(actor.startY.toFloat(), actor.endY.toFloat(), ep) * h
        val curScale = KinoEasing.lerp(actor.startScale.toFloat(), actor.endScale.toFloat(), ep)
        val curRot = KinoEasing.lerp(actor.startRotation.toFloat(), actor.endRotation.toFloat(), ep)

        val idle = IdleMotionType.fromWire(actor.idleMotion)
        var idleY = 0f
        var idleScale = 1f
        var idleRot = 0f
        when (idle) {
            IdleMotionType.BOB -> idleY = sin(timeSec * 2.8f + actorIdx) * minDim * 0.018f
            IdleMotionType.BREATHE -> idleScale = 1f + 0.045f * sin(timeSec * 2.4f + actorIdx)
            IdleMotionType.PULSE -> idleScale = 1f + 0.065f * sin(timeSec * 4.5f + actorIdx)
            IdleMotionType.SWAY -> idleRot = sin(timeSec * 1.8f + actorIdx) * 3.5f
            IdleMotionType.SPIN -> idleRot = timeSec * 18f
            else -> Unit
        }

        val primary = parseHexColorInt(actor.primaryColorHex, 0xFFF5F7FA.toInt())
        val accent = parseHexColorInt(actor.accentColorHex, 0xFFFF5D3A.toInt())
        val baseRadius = minDim * 0.135f * curScale * idleScale

        // Smooth fading motion trail behind moving actors
        val dx = kotlin.math.abs(actor.endX - actor.startX)
        val dy = kotlin.math.abs(actor.endY - actor.startY)
        if (dx + dy > 0.16 && localP > 0.04f && localP < 0.99f) {
            for (g in 1..4) {
                val gp = (localP - g * 0.032f).coerceAtLeast(0f)
                val gep = KinoEasing.ease(gp, easing)
                val gx = KinoEasing.lerp(actor.startX.toFloat(), actor.endX.toFloat(), gep) * w
                val gy = KinoEasing.lerp(actor.startY.toFloat(), actor.endY.toFloat(), gep) * h
                badgePaint.color = KinoEasing.withAlpha(accent, (1f - g / 5f) * 0.22f)
                canvas.drawCircle(gx, gy, baseRadius * (0.28f - g * 0.04f), badgePaint)
            }
        }

        val entryAlpha = (localP / 0.14f).coerceIn(0f, 1f)
        canvas.save()
        canvas.translate(curX, curY + idleY)
        canvas.rotate(curRot + idleRot)
        val layer = if (entryAlpha < 0.99f) {
            canvas.saveLayerAlpha(-baseRadius * 3f, -baseRadius * 3f, baseRadius * 3f, baseRadius * 3f, (entryAlpha * 255).toInt())
        } else -1

        KinoActorDrawers.drawActor(
            canvas = canvas,
            kind = ActorKind.fromWire(actor.kind),
            radius = baseRadius,
            primary = primary,
            accent = accent,
            timeSec = timeSec,
            sceneProgress = localP
        )

        if (layer != -1) canvas.restoreToCount(layer)
        canvas.restore()

        // Optional crisp callout pill badge beneath actor
        if (actor.label.isNotBlank() && localP > 0.15f) {
            val badgeAlpha = ((localP - 0.15f) / 0.22f).coerceIn(0f, 1f)
            textPaint.textSize = (minDim * 0.034f).coerceIn(13f, 24f)
            val tw = textPaint.measureText(actor.label)
            val padX = textPaint.textSize * 0.65f
            val padY = textPaint.textSize * 0.36f
            val by = curY + idleY + baseRadius * 1.05f
            tmpRect.set(curX - tw * 0.5f - padX, by, curX + tw * 0.5f + padX, by + textPaint.textSize + padY * 2f)
            badgePaint.color = KinoEasing.withAlpha(0xFF0B0D12.toInt(), 0.72f * badgeAlpha)
            canvas.drawRoundRect(tmpRect, 999f, 999f, badgePaint)
            strokePaint.color = KinoEasing.withAlpha(accent, 0.75f * badgeAlpha)
            strokePaint.strokeWidth = 2f
            canvas.drawRoundRect(tmpRect, 999f, 999f, strokePaint)
            textPaint.color = KinoEasing.withAlpha(Color.WHITE, badgeAlpha)
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(actor.label, curX, by + padY + textPaint.textSize * 0.85f, textPaint)
        }
    }

    private fun drawWeatherBack(canvas: Canvas, w: Float, h: Float, type: WeatherType, t: Float, seed: Int) {
        if (type == WeatherType.STARS || type == WeatherType.COMETS || type == WeatherType.NEBULA_DUST) {
            val count = 48
            for (i in 0 until count) {
                val sx = KinoEasing.hash01(seed * 73 + i * 19) * w
                val sy = KinoEasing.hash01(seed * 53 + i * 31) * h * 0.72f
                val twinkle = 0.25f + 0.75f * kotlin.math.abs(sin(t * (1.2f + i * 0.08f) + i))
                val sr = 1.2f + KinoEasing.hash01(i * 17) * 2.6f
                badgePaint.color = KinoEasing.withAlpha(Color.WHITE, twinkle * 0.88f)
                canvas.drawCircle(sx, sy, sr, badgePaint)
            }
        }
        if (type == WeatherType.COMETS) {
            for (i in 0..2) {
                val cycle = (t * 0.38f + i * 0.34f) % 1f
                val cx = w * (1.15f - cycle * 1.45f)
                val cy = h * (0.06f + i * 0.14f + cycle * 0.32f)
                strokePaint.strokeWidth = 3.2f
                strokePaint.shader = LinearGradient(
                    cx, cy, cx + w * 0.14f, cy - h * 0.06f,
                    intArrayOf(KinoEasing.withAlpha(0xFFFFFFFF.toInt(), 0.9f), Color.TRANSPARENT),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawLine(cx, cy, cx + w * 0.14f, cy - h * 0.06f, strokePaint)
                strokePaint.shader = null
                badgePaint.color = Color.WHITE
                canvas.drawCircle(cx, cy, 4f, badgePaint)
            }
        }
    }

    private fun drawWeatherFront(canvas: Canvas, w: Float, h: Float, type: WeatherType, accent: Int, t: Float, seed: Int) {
        when (type) {
            WeatherType.RAIN -> {
                strokePaint.strokeWidth = 2.0f
                for (i in 0..46) {
                    val speed = 0.85f + KinoEasing.hash01(i * 11) * 0.45f
                    val px = (KinoEasing.hash01(seed * 29 + i * 7) * 1.2f - (t * 0.25f) % 1.2f + 1.2f) % 1.2f * w - w * 0.1f
                    val py = ((KinoEasing.hash01(i * 37) + t * speed) % 1.15f) * h
                    strokePaint.color = KinoEasing.withAlpha(0xFFBFE6FF.toInt(), 0.42f)
                    canvas.drawLine(px, py, px - 10f, py + 28f, strokePaint)
                }
            }
            WeatherType.SNOW -> {
                for (i in 0..38) {
                    val speed = 0.10f + KinoEasing.hash01(i * 13) * 0.12f
                    val px = (KinoEasing.hash01(i * 23) + sin(t * 1.1f + i) * 0.03f) * w
                    val py = ((KinoEasing.hash01(i * 41) + t * speed) % 1.08f) * h
                    val sr = 2.2f + KinoEasing.hash01(i * 17) * 4.0f
                    badgePaint.color = KinoEasing.withAlpha(Color.WHITE, 0.72f)
                    canvas.drawCircle(px, py, sr, badgePaint)
                }
            }
            WeatherType.FIREFLIES -> {
                for (i in 0..20) {
                    val px = (KinoEasing.hash01(seed * 17 + i * 13) + sin(t * 0.7f + i * 1.4f) * 0.06f) * w
                    val py = (0.28f + 0.62f * KinoEasing.hash01(i * 29) + cos(t * 0.9f + i) * 0.05f) * h
                    val pulse = 0.25f + 0.75f * kotlin.math.abs(sin(t * 2.3f + i * 0.9f))
                    badgePaint.color = KinoEasing.withAlpha(0xFFFFD86B.toInt(), 0.25f * pulse)
                    canvas.drawCircle(px, py, 14f * pulse, badgePaint)
                    badgePaint.color = KinoEasing.withAlpha(0xFFFFF5C2.toInt(), 0.9f * pulse)
                    canvas.drawCircle(px, py, 3.6f, badgePaint)
                }
            }
            WeatherType.EMBER_SPARKS -> {
                for (i in 0..26) {
                    val speed = 0.22f + KinoEasing.hash01(i * 19) * 0.25f
                    val px = (KinoEasing.hash01(i * 31) + sin(t * 2.2f + i) * 0.03f) * w
                    val py = (1.05f - ((KinoEasing.hash01(i * 43) + t * speed) % 1.15f)) * h
                    val fade = (py / h).coerceIn(0f, 1f)
                    badgePaint.color = KinoEasing.withAlpha(accent, fade * 0.85f)
                    canvas.drawCircle(px, py, 2.5f + fade * 3.5f, badgePaint)
                }
            }
            WeatherType.NEBULA_DUST -> {
                for (i in 0..16) {
                    val px = (KinoEasing.hash01(i * 29) + t * 0.015f) % 1f * w
                    val py = KinoEasing.hash01(i * 59) * h
                    val dr = min(w, h) * (0.04f + 0.05f * KinoEasing.hash01(i * 13))
                    bgPaint.shader = RadialGradient(
                        px, py, dr,
                        intArrayOf(KinoEasing.withAlpha(accent, 0.14f), Color.TRANSPARENT),
                        null, Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(px, py, dr, bgPaint)
                    bgPaint.shader = null
                }
            }
            WeatherType.SPEED_LINES -> {
                strokePaint.strokeWidth = 2.6f
                for (i in 0..18) {
                    val p = ((KinoEasing.hash01(i * 17) + t * 2.4f) % 1f)
                    val angle = (i / 19f) * 2f * PI.toFloat()
                    val r0 = min(w, h) * (0.14f + p * 0.45f)
                    val r1 = r0 + min(w, h) * 0.22f
                    strokePaint.color = KinoEasing.withAlpha(Color.WHITE, (1f - p) * 0.34f)
                    canvas.drawLine(
                        w * 0.5f + cos(angle) * r0,
                        h * 0.5f + sin(angle) * r0,
                        w * 0.5f + cos(angle) * r1,
                        h * 0.5f + sin(angle) * r1,
                        strokePaint
                    )
                }
            }
            else -> Unit
        }
    }

    private fun drawKineticCaption(
        canvas: Canvas,
        w: Float,
        h: Float,
        caption: String,
        progress: Float,
        accent: Int
    ) {
        val words = caption.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return
        val fadeOut = if (progress > 0.90f) ((1f - progress) / 0.10f).coerceIn(0f, 1f) else 1f
        val fontSize = (min(w, h) * 0.056f).coerceIn(17f, 40f)
        textPaint.textSize = fontSize
        textPaint.textAlign = Paint.Align.LEFT

        val spaceW = textPaint.measureText(" ")
        val maxLineW = w * 0.84f
        val lines = mutableListOf<List<Int>>()
        var currentLine = mutableListOf<Int>()
        var lineW = 0f
        words.forEachIndexed { idx, word ->
            val ww = textPaint.measureText(word)
            if (currentLine.isNotEmpty() && lineW + spaceW + ww > maxLineW) {
                lines.add(currentLine)
                currentLine = mutableListOf(idx)
                lineW = ww
            } else {
                lineW += (if (currentLine.isEmpty()) 0f else spaceW) + ww
                currentLine.add(idx)
            }
        }
        if (currentLine.isNotEmpty()) lines.add(currentLine)

        val lineHeight = fontSize * 1.32f
        val blockH = lines.size * lineHeight + fontSize * 0.65f
        val baseY = h - blockH - h * 0.08f
        val activeIdx = (progress * 1.25f * words.size).toInt().coerceIn(0, words.lastIndex)

        // Frosted cinema pill behind entire caption block
        val widestLine = lines.maxOfOrNull { idxs ->
            idxs.sumOf { textPaint.measureText(words[it]).toDouble() }.toFloat() + spaceW * (idxs.size - 1)
        } ?: 0f
        val padX = fontSize * 0.72f
        tmpRect.set(
            w * 0.5f - widestLine * 0.5f - padX,
            baseY - fontSize * 0.20f,
            w * 0.5f + widestLine * 0.5f + padX,
            baseY + blockH - fontSize * 0.20f
        )
        badgePaint.color = KinoEasing.withAlpha(0xFF07090F.toInt(), 0.58f * fadeOut)
        canvas.drawRoundRect(tmpRect, fontSize * 0.55f, fontSize * 0.55f, badgePaint)

        lines.forEachIndexed { lineIdx, wordIndices ->
            val lw = wordIndices.sumOf { textPaint.measureText(words[it]).toDouble() }.toFloat() +
                spaceW * (wordIndices.size - 1)
            var cursorX = w * 0.5f - lw * 0.5f
            val y = baseY + (lineIdx + 1) * lineHeight - fontSize * 0.28f

            wordIndices.forEach { wordIdx ->
                val word = words[wordIdx]
                val ww = textPaint.measureText(word)
                val appearAt = (wordIdx.toFloat() / words.size.toFloat()) * 0.68f
                val localP = ((progress - appearAt) / 0.14f).coerceIn(0f, 1f)
                if (localP > 0.01f) {
                    val pop = KinoEasing.ease(localP, EasingType.SPRING_OVERSHOOT)
                    val isCurrent = wordIdx == activeIdx
                    val offsetY = (1f - pop) * fontSize * 0.45f
                    textPaint.color = if (isCurrent) {
                        KinoEasing.withAlpha(KinoEasing.brighten(accent, 0.35f), fadeOut * localP.coerceAtLeast(0.4f))
                    } else {
                        KinoEasing.withAlpha(Color.WHITE, fadeOut * localP)
                    }
                    canvas.save()
                    val cx = cursorX + ww * 0.5f
                    val cy = y - fontSize * 0.3f + offsetY
                    val sc = if (isCurrent) 1.07f else 1f
                    canvas.scale(sc, sc, cx, cy)
                    canvas.drawText(word, cursorX, y + offsetY, textPaint)
                    canvas.restore()
                }
                cursorX += ww + spaceW
            }
        }
    }

    private fun drawSceneTitleBadge(
        canvas: Canvas,
        w: Float,
        h: Float,
        sceneNum: Int,
        sceneTotal: Int,
        title: String,
        progress: Float
    ) {
        val alpha = when {
            progress < 0.08f -> (progress / 0.08f)
            progress > 0.90f -> ((1f - progress) / 0.10f)
            else -> 1f
        }.coerceIn(0f, 1f)
        if (alpha <= 0.02f) return
        val fs = (min(w, h) * 0.032f).coerceIn(12f, 22f)
        textPaint.textSize = fs
        textPaint.textAlign = Paint.Align.LEFT
        val label = "$sceneNum/$sceneTotal  •  $title"
        val tw = textPaint.measureText(label)
        val x = w * 0.035f
        val y = h * 0.055f
        tmpRect.set(x, y, x + tw + fs * 1.3f, y + fs * 1.85f)
        badgePaint.color = KinoEasing.withAlpha(0xFF090C14.toInt(), 0.62f * alpha)
        canvas.drawRoundRect(tmpRect, 999f, 999f, badgePaint)
        textPaint.color = KinoEasing.withAlpha(0xFFE8EEF8.toInt(), 0.92f * alpha)
        canvas.drawText(label, x + fs * 0.65f, y + fs * 1.28f, textPaint)
    }

    private fun drawSubtleVignette(canvas: Canvas, w: Float, h: Float) {
        val r = kotlin.math.hypot(w.toDouble(), h.toDouble()).toFloat() * 0.58f
        bgPaint.shader = RadialGradient(
            w * 0.5f, h * 0.5f, r,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, KinoEasing.withAlpha(Color.BLACK, 0.48f)),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null
    }
}
