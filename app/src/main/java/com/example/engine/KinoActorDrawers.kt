package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.ActorKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-craft articulated 2D vector actor drawers with rim lighting, soft bloom,
 * secondary motion (capes, flames, tethers, wing flaps, ripples), and crisp silhouettes.
 */
object KinoActorDrawers {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val rect = RectF()

    fun drawActor(
        canvas: Canvas,
        kind: ActorKind,
        radius: Float,
        primary: Int,
        accent: Int,
        timeSec: Float,
        sceneProgress: Float
    ) {
        when (kind) {
            ActorKind.EXPLORER -> drawExplorer(canvas, radius, primary, accent, timeSec)
            ActorKind.ASTRONAUT -> drawAstronaut(canvas, radius, primary, accent, timeSec)
            ActorKind.ROBOT -> drawRobot(canvas, radius, primary, accent, timeSec)
            ActorKind.BIRD_FLOCK -> drawBirdFlock(canvas, radius, primary, accent, timeSec)
            ActorKind.ROCKET -> drawRocket(canvas, radius, primary, accent, timeSec)
            ActorKind.PLANET_PROP -> drawPlanetProp(canvas, radius, primary, accent, timeSec)
            ActorKind.TREE_SWAY -> drawTreeSway(canvas, radius, primary, accent, timeSec)
            ActorKind.PORTAL -> drawPortal(canvas, radius, primary, accent, timeSec)
            ActorKind.DATA_NODE -> drawDataNode(canvas, radius, primary, accent, timeSec)
            ActorKind.WAVE_GRAPH -> drawWaveGraph(canvas, radius, primary, accent, timeSec)
            ActorKind.PAPER_PLANE -> drawPaperPlane(canvas, radius, primary, accent, timeSec)
            ActorKind.HOT_AIR_BALLOON -> drawHotAirBalloon(canvas, radius, primary, accent, timeSec)
            ActorKind.SUBMARINE -> drawSubmarine(canvas, radius, primary, accent, timeSec)
            ActorKind.CAMPFIRE -> drawCampfire(canvas, radius, primary, accent, timeSec)
            ActorKind.LIGHTHOUSE -> drawLighthouse(canvas, radius, primary, accent, timeSec)
            ActorKind.HEART_PULSE -> drawHeartPulse(canvas, radius, primary, accent, timeSec)
            ActorKind.FLOATING_ORB -> drawFloatingOrb(canvas, radius, primary, accent, timeSec)
            ActorKind.LIGHTNING -> drawLightning(canvas, radius, primary, accent, timeSec, sceneProgress)
            ActorKind.COMPASS -> drawCompass(canvas, radius, primary, accent, timeSec)
        }
    }

    private fun drawGlow(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int, alpha: Float) {
        fillPaint.shader = RadialGradient(
            cx, cy, r.coerceAtLeast(1f),
            intArrayOf(
                KinoEasing.withAlpha(color, alpha),
                KinoEasing.withAlpha(color, alpha * 0.3f),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r, fillPaint)
        fillPaint.shader = null
    }

    private fun drawRocket(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val flicker = 0.85f + 0.30f * sin(t * 42f) + 0.14f * cos(t * 67f)
        // Outer exhaust bloom
        drawGlow(canvas, 0f, r * 0.92f, r * 1.15f * flicker, accent, 0.55f)
        // Shockwave exhaust rings
        for (i in 0..2) {
            val phase = (t * 2.4f + i / 3f) % 1f
            strokePaint.color = KinoEasing.withAlpha(accent, (1f - phase) * 0.45f)
            strokePaint.strokeWidth = r * 0.045f * (1f - phase * 0.5f)
            rect.set(-r * (0.28f + phase * 0.52f), r * (0.76f + phase * 0.65f), r * (0.28f + phase * 0.52f), r * (0.94f + phase * 0.65f))
            canvas.drawOval(rect, strokePaint)
        }
        // Main flame
        path.reset()
        path.moveTo(-r * 0.23f, r * 0.62f)
        path.quadTo(0f, r * (1.72f * flicker), r * 0.23f, r * 0.62f)
        path.close()
        fillPaint.shader = LinearGradient(
            0f, r * 0.6f, 0f, r * 1.7f * flicker,
            intArrayOf(Color.WHITE, KinoEasing.brighten(accent, 0.35f), accent, Color.TRANSPARENT),
            floatArrayOf(0f, 0.22f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, fillPaint)
        fillPaint.shader = null

        // Fins
        fillPaint.color = accent
        path.reset()
        path.moveTo(-r * 0.30f, r * 0.18f)
        path.lineTo(-r * 0.62f, r * 0.68f)
        path.lineTo(-r * 0.22f, r * 0.56f)
        path.close()
        canvas.drawPath(path, fillPaint)

        path.reset()
        path.moveTo(r * 0.30f, r * 0.18f)
        path.lineTo(r * 0.62f, r * 0.68f)
        path.lineTo(r * 0.22f, r * 0.56f)
        path.close()
        canvas.drawPath(path, fillPaint)

        // Body with 3D cylindrical gradient
        path.reset()
        path.moveTo(0f, -r * 0.96f)
        path.cubicTo(r * 0.42f, -r * 0.50f, r * 0.40f, r * 0.25f, r * 0.26f, r * 0.62f)
        path.lineTo(-r * 0.26f, r * 0.62f)
        path.cubicTo(-r * 0.40f, r * 0.25f, -r * 0.42f, -r * 0.50f, 0f, -r * 0.96f)
        path.close()
        fillPaint.shader = LinearGradient(
            -r * 0.38f, 0f, r * 0.38f, 0f,
            intArrayOf(KinoEasing.darken(primary, 0.28f), primary, Color.WHITE, KinoEasing.darken(primary, 0.18f)),
            floatArrayOf(0f, 0.3f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, fillPaint)
        fillPaint.shader = null

        // Nose cone accent
        canvas.save()
        canvas.clipPath(path)
        fillPaint.color = accent
        canvas.drawRect(-r, -r, r, -r * 0.56f, fillPaint)
        canvas.restore()

        // Glowing cockpit porthole
        drawGlow(canvas, 0f, -r * 0.14f, r * 0.30f, 0xFF2EE5C4.toInt(), 0.4f)
        fillPaint.color = 0xFF0E1B2A.toInt()
        canvas.drawCircle(0f, -r * 0.14f, r * 0.19f, fillPaint)
        fillPaint.color = 0xFF2EE5C4.toInt()
        canvas.drawCircle(0f, -r * 0.14f, r * 0.135f, fillPaint)
        fillPaint.color = KinoEasing.withAlpha(Color.WHITE, 0.85f)
        canvas.drawCircle(-r * 0.045f, -r * 0.185f, r * 0.045f, fillPaint)
    }

    private fun drawExplorer(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val stride = sin(t * 7.5f)
        val bob = kotlin.math.abs(cos(t * 7.5f)) * r * 0.06f
        val capeWave = sin(t * 6.2f) * r * 0.18f

        // Ground shadow
        fillPaint.color = KinoEasing.withAlpha(Color.BLACK, 0.32f)
        rect.set(-r * 0.42f, r * 0.78f, r * 0.42f, r * 0.94f)
        canvas.drawOval(rect, fillPaint)

        canvas.save()
        canvas.translate(0f, -bob)

        // Flowing animated scarf/cape
        path.reset()
        path.moveTo(-r * 0.08f, -r * 0.24f)
        path.cubicTo(
            -r * 0.48f, -r * 0.18f + capeWave * 0.4f,
            -r * 0.78f, r * 0.06f - capeWave * 0.5f,
            -r * 0.96f, r * 0.36f + capeWave
        )
        path.lineTo(-r * 0.74f, r * 0.46f + capeWave)
        path.cubicTo(
            -r * 0.54f, r * 0.18f - capeWave * 0.3f,
            -r * 0.32f, -r * 0.02f + capeWave * 0.2f,
            r * 0.02f, -r * 0.10f
        )
        path.close()
        fillPaint.color = accent
        canvas.drawPath(path, fillPaint)

        // Articulated legs
        strokePaint.strokeWidth = r * 0.14f
        strokePaint.color = KinoEasing.darken(primary, 0.25f)
        canvas.drawLine(-r * 0.08f, r * 0.26f, -r * 0.08f + stride * r * 0.28f, r * 0.76f, strokePaint)
        strokePaint.color = primary
        canvas.drawLine(r * 0.08f, r * 0.26f, r * 0.08f - stride * r * 0.28f, r * 0.76f, strokePaint)

        // Backpack
        fillPaint.color = KinoEasing.darken(accent, 0.35f)
        rect.set(-r * 0.32f, -r * 0.18f, -r * 0.06f, r * 0.24f)
        canvas.drawRoundRect(rect, r * 0.08f, r * 0.08f, fillPaint)

        // Torso
        fillPaint.color = primary
        rect.set(-r * 0.20f, -r * 0.24f, r * 0.20f, r * 0.30f)
        canvas.drawRoundRect(rect, r * 0.16f, r * 0.16f, fillPaint)

        // Swinging arm holding lantern/beacon
        val handX = r * 0.36f - stride * r * 0.10f
        val handY = r * 0.04f - bob * 0.6f
        strokePaint.strokeWidth = r * 0.11f
        strokePaint.color = primary
        canvas.drawLine(r * 0.16f, -r * 0.12f, handX, handY, strokePaint)
        drawGlow(canvas, handX, handY + r * 0.06f, r * 0.42f, 0xFFFFB84D.toInt(), 0.5f)
        fillPaint.color = 0xFFFFE599.toInt()
        canvas.drawCircle(handX, handY + r * 0.06f, r * 0.085f, fillPaint)

        // Helmet & visor
        fillPaint.color = primary
        canvas.drawCircle(r * 0.02f, -r * 0.48f, r * 0.24f, fillPaint)
        drawGlow(canvas, r * 0.10f, -r * 0.48f, r * 0.22f, accent, 0.3f)
        fillPaint.color = 0xFF0D1826.toInt()
        rect.set(-r * 0.02f, -r * 0.58f, r * 0.24f, -r * 0.38f)
        canvas.drawRoundRect(rect, r * 0.10f, r * 0.10f, fillPaint)
        fillPaint.color = KinoEasing.withAlpha(accent, 0.9f)
        canvas.drawLine(r * 0.05f, -r * 0.52f, r * 0.16f, -r * 0.52f, strokePaint.apply { strokeWidth = r * 0.04f; color = accent })

        canvas.restore()
    }

    private fun drawAstronaut(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val drift = sin(t * 2.2f) * 9f
        canvas.save()
        canvas.rotate(drift)

        // Flowing oxygen tether
        path.reset()
        path.moveTo(-r * 0.22f, r * 0.05f)
        path.cubicTo(
            -r * 0.72f, -r * 0.18f + sin(t * 3.1f) * r * 0.22f,
            -r * 0.95f, r * 0.48f + cos(t * 2.6f) * r * 0.22f,
            -r * 1.45f, r * 0.22f
        )
        strokePaint.color = KinoEasing.withAlpha(accent, 0.75f)
        strokePaint.strokeWidth = r * 0.05f
        canvas.drawPath(path, strokePaint)

        // Jet pack
        fillPaint.color = KinoEasing.darken(primary, 0.28f)
        rect.set(-r * 0.44f, -r * 0.24f, -r * 0.08f, r * 0.28f)
        canvas.drawRoundRect(rect, r * 0.12f, r * 0.12f, fillPaint)

        // Limbs floating
        strokePaint.strokeWidth = r * 0.16f
        strokePaint.color = primary
        val wave = sin(t * 2.8f) * r * 0.12f
        canvas.drawLine(-r * 0.12f, r * 0.28f, -r * 0.28f, r * 0.72f + wave, strokePaint)
        canvas.drawLine(r * 0.12f, r * 0.28f, r * 0.34f, r * 0.68f - wave, strokePaint)
        canvas.drawLine(r * 0.18f, -r * 0.12f, r * 0.56f, -r * 0.24f + wave, strokePaint)
        canvas.drawLine(-r * 0.18f, -r * 0.10f, -r * 0.48f, r * 0.18f - wave, strokePaint)

        // Suit torso
        fillPaint.color = primary
        rect.set(-r * 0.25f, -r * 0.24f, r * 0.25f, r * 0.34f)
        canvas.drawRoundRect(rect, r * 0.20f, r * 0.20f, fillPaint)
        fillPaint.color = accent
        rect.set(-r * 0.12f, -r * 0.06f, r * 0.12f, r * 0.12f)
        canvas.drawRoundRect(rect, r * 0.05f, r * 0.05f, fillPaint)

        // Helmet & gold visor reflection
        fillPaint.color = primary
        canvas.drawCircle(0f, -r * 0.48f, r * 0.32f, fillPaint)
        drawGlow(canvas, r * 0.04f, -r * 0.48f, r * 0.42f, accent, 0.32f)
        fillPaint.shader = LinearGradient(
            -r * 0.18f, -r * 0.68f, r * 0.24f, -r * 0.26f,
            intArrayOf(KinoEasing.brighten(accent, 0.35f), accent, KinoEasing.darken(accent, 0.55f)),
            null,
            Shader.TileMode.CLAMP
        )
        rect.set(-r * 0.16f, -r * 0.64f, r * 0.24f, -r * 0.32f)
        canvas.drawRoundRect(rect, r * 0.16f, r * 0.16f, fillPaint)
        fillPaint.shader = null
        fillPaint.color = KinoEasing.withAlpha(Color.WHITE, 0.72f)
        canvas.drawCircle(-r * 0.04f, -r * 0.54f, r * 0.055f, fillPaint)
        canvas.restore()
    }

    private fun drawRobot(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val hover = sin(t * 3.8f) * r * 0.08f
        val pulse = 0.85f + 0.25f * sin(t * 6.5f)
        canvas.save()
        canvas.translate(0f, hover)

        // Anti-grav thruster glow
        drawGlow(canvas, 0f, r * 0.56f, r * 0.55f * pulse, accent, 0.55f)
        fillPaint.color = KinoEasing.withAlpha(accent, 0.9f)
        rect.set(-r * 0.18f, r * 0.42f, r * 0.18f, r * 0.54f)
        canvas.drawOval(rect, fillPaint)

        // Antenna
        strokePaint.color = primary
        strokePaint.strokeWidth = r * 0.05f
        canvas.drawLine(0f, -r * 0.72f, 0f, -r * 0.95f, strokePaint)
        drawGlow(canvas, 0f, -r * 0.96f, r * 0.22f * pulse, accent, 0.7f)
        fillPaint.color = accent
        canvas.drawCircle(0f, -r * 0.96f, r * 0.07f, fillPaint)

        // Floating arms
        val armWave = sin(t * 3.2f) * r * 0.12f
        fillPaint.color = KinoEasing.darken(primary, 0.12f)
        rect.set(-r * 0.74f, -r * 0.06f + armWave, -r * 0.48f, r * 0.30f + armWave)
        canvas.drawRoundRect(rect, r * 0.13f, r * 0.13f, fillPaint)
        rect.set(r * 0.48f, -r * 0.06f - armWave, r * 0.74f, r * 0.30f - armWave)
        canvas.drawRoundRect(rect, r * 0.13f, r * 0.13f, fillPaint)

        // Torso rounded pod
        fillPaint.shader = LinearGradient(
            -r * 0.42f, -r * 0.12f, r * 0.42f, r * 0.44f,
            intArrayOf(Color.WHITE, primary, KinoEasing.darken(primary, 0.24f)),
            null,
            Shader.TileMode.CLAMP
        )
        rect.set(-r * 0.40f, -r * 0.10f, r * 0.40f, r * 0.44f)
        canvas.drawRoundRect(rect, r * 0.24f, r * 0.24f, fillPaint)
        fillPaint.shader = null

        // Head
        fillPaint.color = primary
        rect.set(-r * 0.48f, -r * 0.72f, r * 0.48f, -r * 0.14f)
        canvas.drawRoundRect(rect, r * 0.28f, r * 0.28f, fillPaint)

        // Screen face
        fillPaint.color = 0xFF0A101C.toInt()
        rect.set(-r * 0.36f, -r * 0.62f, r * 0.36f, -r * 0.24f)
        canvas.drawRoundRect(rect, r * 0.18f, r * 0.18f, fillPaint)

        // Expressive blinking eyes
        val blink = if ((t % 3.6f) in 3.45f..3.58f) 0.18f else 1f
        drawGlow(canvas, -r * 0.16f, -r * 0.43f, r * 0.20f, accent, 0.45f)
        drawGlow(canvas, r * 0.16f, -r * 0.43f, r * 0.20f, accent, 0.45f)
        fillPaint.color = accent
        rect.set(-r * 0.24f, -r * 0.43f - r * 0.10f * blink, -r * 0.08f, -r * 0.43f + r * 0.10f * blink)
        canvas.drawRoundRect(rect, r * 0.08f, r * 0.08f, fillPaint)
        rect.set(r * 0.08f, -r * 0.43f - r * 0.10f * blink, r * 0.24f, -r * 0.43f + r * 0.10f * blink)
        canvas.drawRoundRect(rect, r * 0.08f, r * 0.08f, fillPaint)

        // Core heart badge
        drawGlow(canvas, 0f, r * 0.16f, r * 0.22f * pulse, accent, 0.5f)
        fillPaint.color = accent
        canvas.drawCircle(0f, r * 0.16f, r * 0.09f, fillPaint)
        canvas.restore()
    }

    private fun drawBirdFlock(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val offsets = arrayOf(
            floatArrayOf(0f, 0f, 0.34f, 0f),
            floatArrayOf(-0.56f, -0.32f, 0.25f, 1.3f),
            floatArrayOf(-0.48f, 0.38f, 0.22f, 2.7f),
            floatArrayOf(-0.98f, -0.04f, 0.19f, 4.1f),
            floatArrayOf(0.52f, 0.26f, 0.20f, 5.2f)
        )
        strokePaint.strokeCap = Paint.Cap.ROUND
        offsets.forEachIndexed { idx, data ->
            val bx = data[0] * r
            val by = data[1] * r + sin(t * 2.5f + data[3]) * r * 0.08f
            val bs = data[2] * r
            val flap = sin(t * 9.5f + data[3]) * bs * 0.72f
            strokePaint.strokeWidth = (bs * 0.16f).coerceAtLeast(2.2f)
            strokePaint.color = if (idx == 0) accent else primary
            path.reset()
            path.moveTo(bx - bs, by - flap)
            path.quadTo(bx - bs * 0.45f, by - flap * 0.3f - bs * 0.28f, bx, by)
            path.quadTo(bx + bs * 0.45f, by - flap * 0.3f - bs * 0.28f, bx + bs, by - flap)
            canvas.drawPath(path, strokePaint)
        }
    }

    private fun drawPlanetProp(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        drawGlow(canvas, 0f, 0f, r * 1.48f, accent, 0.36f)
        // Back ring arc
        canvas.save()
        canvas.rotate(-18f)
        strokePaint.color = KinoEasing.withAlpha(accent, 0.55f)
        strokePaint.strokeWidth = r * 0.12f
        rect.set(-r * 1.42f, -r * 0.32f, r * 1.42f, r * 0.32f)
        canvas.drawArc(rect, 180f, 180f, false, strokePaint)
        canvas.restore()

        // Planet sphere
        fillPaint.shader = RadialGradient(
            -r * 0.28f, -r * 0.30f, r * 1.35f,
            intArrayOf(KinoEasing.brighten(primary, 0.3f), primary, KinoEasing.darken(primary, 0.65f)),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, r * 0.78f, fillPaint)
        fillPaint.shader = null

        // Subtle rotating band lines
        path.reset()
        path.addCircle(0f, 0f, r * 0.78f, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(path)
        val drift = (t * r * 0.12f) % (r * 0.6f)
        fillPaint.color = KinoEasing.withAlpha(accent, 0.25f)
        rect.set(-r, -r * 0.22f, r, -r * 0.04f)
        canvas.drawRect(rect, fillPaint)
        fillPaint.color = KinoEasing.withAlpha(Color.WHITE, 0.16f)
        rect.set(-r + drift, r * 0.12f, r * 0.4f + drift, r * 0.28f)
        canvas.drawRoundRect(rect, r * 0.08f, r * 0.08f, fillPaint)
        canvas.restore()

        // Front ring arc
        canvas.save()
        canvas.rotate(-18f)
        strokePaint.color = KinoEasing.withAlpha(KinoEasing.brighten(accent, 0.25f), 0.85f)
        strokePaint.strokeWidth = r * 0.11f
        rect.set(-r * 1.42f, -r * 0.32f, r * 1.42f, r * 0.32f)
        canvas.drawArc(rect, 0f, 180f, false, strokePaint)
        canvas.restore()
    }

    private fun drawPortal(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        drawGlow(canvas, 0f, 0f, r * 1.6f, primary, 0.52f)
        drawGlow(canvas, 0f, 0f, r * 0.85f, accent, 0.48f)

        // Core dark singularity
        fillPaint.color = 0xFF070614.toInt()
        canvas.drawCircle(0f, 0f, r * 0.44f, fillPaint)

        // Spinning concentric kinetic arcs
        for (i in 0..4) {
            val arcR = r * (0.50f + i * 0.155f)
            val speed = (if (i % 2 == 0) 1f else -1f) * (72f + i * 28f)
            val angle = (t * speed + i * 54f) % 360f
            strokePaint.color = KinoEasing.withAlpha(
                if (i % 2 == 0) primary else accent,
                0.92f - i * 0.14f
            )
            strokePaint.strokeWidth = r * (0.08f - i * 0.01f).coerceAtLeast(0.025f)
            rect.set(-arcR, -arcR, arcR, arcR)
            canvas.drawArc(rect, angle, 210f - i * 18f, false, strokePaint)
            canvas.drawArc(rect, angle + 245f, 70f, false, strokePaint)
        }
    }

    private fun drawDataNode(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val count = 6
        val pts = Array(count) { i ->
            val a = (i * 2f * PI.toFloat() / count) + t * 0.45f
            val dist = r * (0.72f + 0.14f * sin(t * 2.1f + i))
            floatArrayOf(cos(a) * dist, sin(a) * dist)
        }
        // Pulsing connecting edges
        for (i in 0 until count) {
            val next = (i + 1) % count
            strokePaint.strokeWidth = r * 0.032f
            strokePaint.color = KinoEasing.withAlpha(primary, 0.45f)
            canvas.drawLine(0f, 0f, pts[i][0], pts[i][1], strokePaint)
            strokePaint.color = KinoEasing.withAlpha(accent, 0.28f)
            canvas.drawLine(pts[i][0], pts[i][1], pts[next][0], pts[next][1], strokePaint)

            // Traveling signal packet along spoke
            val pFrac = (t * 1.15f + i / count.toFloat()) % 1f
            val px = pts[i][0] * pFrac
            val py = pts[i][1] * pFrac
            fillPaint.color = Color.WHITE
            canvas.drawCircle(px, py, r * 0.048f, fillPaint)
        }

        // Outer nodes
        for (i in 0 until count) {
            val c = if (i % 2 == 0) primary else accent
            drawGlow(canvas, pts[i][0], pts[i][1], r * 0.28f, c, 0.45f)
            fillPaint.color = c
            canvas.drawCircle(pts[i][0], pts[i][1], r * 0.11f, fillPaint)
            fillPaint.color = Color.WHITE
            canvas.drawCircle(pts[i][0], pts[i][1], r * 0.045f, fillPaint)
        }

        // Central pulsing core
        val corePulse = 1f + 0.10f * sin(t * 4.6f)
        drawGlow(canvas, 0f, 0f, r * 0.56f * corePulse, primary, 0.65f)
        fillPaint.color = primary
        canvas.drawCircle(0f, 0f, r * 0.24f * corePulse, fillPaint)
        fillPaint.color = 0xFF0B0D12.toInt()
        canvas.drawCircle(0f, 0f, r * 0.13f * corePulse, fillPaint)
        fillPaint.color = accent
        canvas.drawCircle(0f, 0f, r * 0.075f * corePulse, fillPaint)
    }

    private fun drawWaveGraph(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val w = r * 2.2f
        val h = r * 0.9f
        // Frame card backdrop
        fillPaint.color = KinoEasing.withAlpha(0xFF0E1320.toInt(), 0.72f)
        rect.set(-w * 0.56f, -h * 0.72f, w * 0.56f, h * 0.72f)
        canvas.drawRoundRect(rect, r * 0.16f, r * 0.16f, fillPaint)
        strokePaint.color = KinoEasing.withAlpha(primary, 0.35f)
        strokePaint.strokeWidth = r * 0.025f
        canvas.drawRoundRect(rect, r * 0.16f, r * 0.16f, strokePaint)

        // Two flowing sine waves with gradient fill
        for (waveIdx in 0..1) {
            val col = if (waveIdx == 0) primary else accent
            val freq = if (waveIdx == 0) 2.2f else 3.1f
            val speed = if (waveIdx == 0) 3.4f else -2.6f
            path.reset()
            val steps = 36
            for (i in 0..steps) {
                val frac = i / steps.toFloat()
                val x = -w * 0.5f + frac * w
                val env = sin(frac * PI.toFloat())
                val y = sin(frac * freq * 2f * PI.toFloat() + t * speed) * h * 0.42f * env
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            strokePaint.color = KinoEasing.withAlpha(col, 0.32f)
            strokePaint.strokeWidth = r * 0.14f
            canvas.drawPath(path, strokePaint)
            strokePaint.color = col
            strokePaint.strokeWidth = r * 0.055f
            canvas.drawPath(path, strokePaint)
        }
    }

    private fun drawPaperPlane(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val bank = sin(t * 3.8f) * 6f
        canvas.save()
        canvas.rotate(bank)
        // Dashed flight trail behind plane
        for (i in 1..6) {
            val dx = -r * (0.65f + i * 0.32f)
            val dy = r * (0.08f + sin(t * 5f - i * 0.6f) * 0.07f)
            fillPaint.color = KinoEasing.withAlpha(accent, (1f - i / 7f) * 0.72f)
            canvas.drawCircle(dx, dy, r * 0.055f * (1f - i * 0.1f), fillPaint)
        }
        // Upper wing
        path.reset()
        path.moveTo(r * 0.92f, -r * 0.10f)
        path.lineTo(-r * 0.76f, -r * 0.46f)
        path.lineTo(-r * 0.42f, r * 0.08f)
        path.close()
        fillPaint.color = primary
        canvas.drawPath(path, fillPaint)
        // Fold shadow
        path.reset()
        path.moveTo(r * 0.92f, -r * 0.10f)
        path.lineTo(-r * 0.42f, r * 0.08f)
        path.lineTo(-r * 0.34f, r * 0.48f)
        path.close()
        fillPaint.color = KinoEasing.darken(primary, 0.25f)
        canvas.drawPath(path, fillPaint)
        // Accent wingtip stripe
        path.reset()
        path.moveTo(r * 0.92f, -r * 0.10f)
        path.lineTo(-r * 0.34f, r * 0.48f)
        path.lineTo(-r * 0.60f, r * 0.24f)
        path.close()
        fillPaint.color = accent
        canvas.drawPath(path, fillPaint)
        canvas.restore()
    }

    private fun drawHotAirBalloon(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val sway = sin(t * 1.9f) * 5f
        canvas.save()
        canvas.rotate(sway)
        // Ropes
        strokePaint.color = KinoEasing.withAlpha(Color.WHITE, 0.7f)
        strokePaint.strokeWidth = r * 0.025f
        canvas.drawLine(-r * 0.22f, r * 0.24f, -r * 0.14f, r * 0.56f, strokePaint)
        canvas.drawLine(r * 0.22f, r * 0.24f, r * 0.14f, r * 0.56f, strokePaint)

        // Burner glow
        drawGlow(canvas, 0f, r * 0.36f, r * 0.28f * (0.85f + 0.2f * sin(t * 11f)), 0xFFFFB84D.toInt(), 0.7f)

        // Basket
        fillPaint.color = 0xFF7B4A2D.toInt()
        rect.set(-r * 0.18f, r * 0.56f, r * 0.18f, r * 0.78f)
        canvas.drawRoundRect(rect, r * 0.06f, r * 0.06f, fillPaint)

        // Balloon envelope
        path.reset()
        path.moveTo(-r * 0.22f, r * 0.26f)
        path.cubicTo(-r * 0.78f, -r * 0.12f, -r * 0.72f, -r * 0.88f, 0f, -r * 0.88f)
        path.cubicTo(r * 0.72f, -r * 0.88f, r * 0.78f, -r * 0.12f, r * 0.22f, r * 0.26f)
        path.close()
        fillPaint.color = primary
        canvas.drawPath(path, fillPaint)

        // Center stripe
        path.reset()
        path.moveTo(-r * 0.10f, r * 0.26f)
        path.cubicTo(-r * 0.30f, -r * 0.15f, -r * 0.28f, -r * 0.86f, 0f, -r * 0.88f)
        path.cubicTo(r * 0.28f, -r * 0.86f, r * 0.30f, -r * 0.15f, r * 0.10f, r * 0.26f)
        path.close()
        fillPaint.color = accent
        canvas.drawPath(path, fillPaint)
        canvas.restore()
    }

    private fun drawSubmarine(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val bob = sin(t * 2.4f) * r * 0.08f
        canvas.save()
        canvas.translate(0f, bob)
        // Searchlight cone
        path.reset()
        path.moveTo(r * 0.72f, 0f)
        path.lineTo(r * 2.0f, -r * 0.56f)
        path.lineTo(r * 2.0f, r * 0.56f)
        path.close()
        fillPaint.shader = LinearGradient(
            r * 0.7f, 0f, r * 2.0f, 0f,
            intArrayOf(KinoEasing.withAlpha(0xFFFFE799.toInt(), 0.45f), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, fillPaint)
        fillPaint.shader = null

        // Trailing bubbles
        for (i in 0..3) {
            val p = (t * 1.4f + i * 0.25f) % 1f
            fillPaint.color = KinoEasing.withAlpha(0xFF9DF5FF.toInt(), (1f - p) * 0.7f)
            canvas.drawCircle(-r * (0.9f + p * 0.9f), sin(t * 5f + i) * r * 0.15f - p * r * 0.35f, r * (0.04f + p * 0.06f), fillPaint)
        }

        // Conning tower
        fillPaint.color = accent
        rect.set(-r * 0.22f, -r * 0.58f, r * 0.22f, -r * 0.20f)
        canvas.drawRoundRect(rect, r * 0.12f, r * 0.12f, fillPaint)

        // Hull
        fillPaint.color = primary
        rect.set(-r * 0.85f, -r * 0.30f, r * 0.85f, r * 0.30f)
        canvas.drawRoundRect(rect, r * 0.30f, r * 0.30f, fillPaint)

        // Portholes
        for (i in -1..1) {
            drawGlow(canvas, i * r * 0.32f, 0f, r * 0.18f, 0xFFFFE799.toInt(), 0.45f)
            fillPaint.color = 0xFF0E1A26.toInt()
            canvas.drawCircle(i * r * 0.32f, 0f, r * 0.11f, fillPaint)
            fillPaint.color = 0xFFFFE799.toInt()
            canvas.drawCircle(i * r * 0.32f, 0f, r * 0.075f, fillPaint)
        }
        canvas.restore()
    }

    private fun drawCampfire(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val f1 = 0.88f + 0.18f * sin(t * 14f)
        val f2 = 0.90f + 0.20f * cos(t * 19f)
        drawGlow(canvas, 0f, -r * 0.08f, r * 1.45f * f1, accent, 0.52f)

        // Logs
        strokePaint.color = 0xFF4A2B1C.toInt()
        strokePaint.strokeWidth = r * 0.16f
        canvas.drawLine(-r * 0.52f, r * 0.38f, r * 0.52f, r * 0.14f, strokePaint)
        canvas.drawLine(-r * 0.52f, r * 0.14f, r * 0.52f, r * 0.38f, strokePaint)

        // Outer flame
        path.reset()
        path.moveTo(-r * 0.36f, r * 0.22f)
        path.cubicTo(-r * 0.48f, -r * 0.18f, -r * 0.08f, -r * 0.65f * f1, sin(t * 10f) * r * 0.08f, -r * 0.92f * f1)
        path.cubicTo(r * 0.18f, -r * 0.58f * f2, r * 0.48f, -r * 0.14f, r * 0.36f, r * 0.22f)
        path.close()
        fillPaint.color = accent
        canvas.drawPath(path, fillPaint)

        // Inner warm core
        path.reset()
        path.moveTo(-r * 0.20f, r * 0.20f)
        path.quadTo(0f, -r * 0.56f * f2, r * 0.20f, r * 0.20f)
        path.close()
        fillPaint.color = primary
        canvas.drawPath(path, fillPaint)
    }

    private fun drawLighthouse(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val beamSweep = sin(t * 1.3f) * 0.36f
        // Sweeping volumetric beams
        canvas.save()
        canvas.translate(0f, -r * 0.62f)
        path.reset()
        path.moveTo(0f, 0f)
        path.lineTo(r * 3.1f, -r * (0.62f + beamSweep))
        path.lineTo(r * 3.1f, r * (0.48f - beamSweep))
        path.close()
        fillPaint.shader = LinearGradient(
            0f, 0f, r * 3.0f, 0f,
            intArrayOf(KinoEasing.withAlpha(accent, 0.56f), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, fillPaint)
        path.reset()
        path.moveTo(0f, 0f)
        path.lineTo(-r * 3.1f, -r * (0.48f - beamSweep))
        path.lineTo(-r * 3.1f, r * (0.62f + beamSweep))
        path.close()
        fillPaint.shader = LinearGradient(
            0f, 0f, -r * 3.0f, 0f,
            intArrayOf(KinoEasing.withAlpha(accent, 0.38f), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, fillPaint)
        fillPaint.shader = null
        canvas.restore()

        // Rock base
        fillPaint.color = 0xFF141C2B.toInt()
        path.reset()
        path.moveTo(-r * 0.72f, r * 0.88f)
        path.lineTo(-r * 0.42f, r * 0.46f)
        path.lineTo(r * 0.46f, r * 0.42f)
        path.lineTo(r * 0.76f, r * 0.88f)
        path.close()
        canvas.drawPath(path, fillPaint)

        // Tower
        path.reset()
        path.moveTo(-r * 0.28f, r * 0.50f)
        path.lineTo(-r * 0.16f, -r * 0.50f)
        path.lineTo(r * 0.16f, -r * 0.50f)
        path.lineTo(r * 0.28f, r * 0.50f)
        path.close()
        fillPaint.color = primary
        canvas.drawPath(path, fillPaint)

        // Red/coral stripes
        canvas.save()
        canvas.clipPath(path)
        fillPaint.color = 0xFFE64935.toInt()
        canvas.drawRect(-r, -r * 0.22f, r, r * 0.02f, fillPaint)
        canvas.drawRect(-r, r * 0.18f, r, r * 0.36f, fillPaint)
        canvas.restore()

        // Lantern room & beacon glow
        drawGlow(canvas, 0f, -r * 0.62f, r * 0.62f, accent, 0.8f)
        fillPaint.color = accent
        rect.set(-r * 0.17f, -r * 0.76f, r * 0.17f, -r * 0.48f)
        canvas.drawRect(rect, fillPaint)

        // Roof cap
        fillPaint.color = 0xFFE64935.toInt()
        path.reset()
        path.moveTo(-r * 0.24f, -r * 0.74f)
        path.lineTo(0f, -r * 0.98f)
        path.lineTo(r * 0.24f, -r * 0.74f)
        path.close()
        canvas.drawPath(path, fillPaint)
    }

    private fun drawTreeSway(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val sway = sin(t * 2.1f) * r * 0.12f
        // Trunk
        strokePaint.color = 0xFF3E2920.toInt()
        strokePaint.strokeWidth = r * 0.14f
        path.reset()
        path.moveTo(0f, r * 0.72f)
        path.quadTo(sway * 0.3f, r * 0.18f, sway * 0.6f, -r * 0.15f)
        canvas.drawPath(path, strokePaint)

        // Layered canopy
        fillPaint.color = KinoEasing.darken(primary, 0.25f)
        canvas.drawCircle(sway * 0.5f - r * 0.26f, -r * 0.12f, r * 0.36f, fillPaint)
        fillPaint.color = primary
        canvas.drawCircle(sway * 0.8f + r * 0.22f, -r * 0.22f, r * 0.38f, fillPaint)
        fillPaint.color = accent
        canvas.drawCircle(sway, -r * 0.44f, r * 0.42f, fillPaint)
    }

    private fun drawHeartPulse(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val beat = 1f + 0.12f * kotlin.math.abs(sin(t * 3.8f))
        canvas.save()
        canvas.scale(beat, beat)
        drawGlow(canvas, 0f, 0f, r * 1.4f, primary, 0.5f)
        path.reset()
        path.moveTo(0f, r * 0.64f)
        path.cubicTo(-r * 0.95f, r * 0.08f, -r * 0.82f, -r * 0.76f, 0f, -r * 0.26f)
        path.cubicTo(r * 0.82f, -r * 0.76f, r * 0.95f, r * 0.08f, 0f, r * 0.64f)
        path.close()
        fillPaint.shader = LinearGradient(
            -r * 0.6f, -r * 0.5f, r * 0.6f, r * 0.6f,
            intArrayOf(accent, primary), null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, fillPaint)
        fillPaint.shader = null
        canvas.restore()
    }

    private fun drawFloatingOrb(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        val pulse = 0.92f + 0.14f * sin(t * 3.2f)
        drawGlow(canvas, 0f, 0f, r * 1.55f * pulse, primary, 0.55f)
        fillPaint.shader = RadialGradient(
            -r * 0.2f, -r * 0.2f, r * 0.9f,
            intArrayOf(Color.WHITE, accent, primary),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, 0f, r * 0.56f * pulse, fillPaint)
        fillPaint.shader = null
        // Orbiting ring
        canvas.save()
        canvas.rotate(t * 48f)
        strokePaint.color = KinoEasing.withAlpha(accent, 0.8f)
        strokePaint.strokeWidth = r * 0.045f
        rect.set(-r * 0.96f, -r * 0.24f, r * 0.96f, r * 0.24f)
        canvas.drawOval(rect, strokePaint)
        canvas.restore()
    }

    private fun drawLightning(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float, progress: Float) {
        val flash = if (((t * 1.8f + progress * 2f) % 1f) < 0.22f) 1f else 0.35f
        drawGlow(canvas, 0f, 0f, r * 1.25f * flash, primary, 0.45f * flash)
        path.reset()
        path.moveTo(r * 0.12f, -r * 0.95f)
        path.lineTo(-r * 0.22f, -r * 0.18f)
        path.lineTo(r * 0.14f, -r * 0.12f)
        path.lineTo(-r * 0.28f, r * 0.95f)
        strokePaint.color = KinoEasing.withAlpha(primary, 0.55f * flash)
        strokePaint.strokeWidth = r * 0.22f
        canvas.drawPath(path, strokePaint)
        strokePaint.color = KinoEasing.withAlpha(accent, flash)
        strokePaint.strokeWidth = r * 0.08f
        canvas.drawPath(path, strokePaint)
    }

    private fun drawCompass(canvas: Canvas, r: Float, primary: Int, accent: Int, t: Float) {
        strokePaint.color = primary
        strokePaint.strokeWidth = r * 0.06f
        canvas.drawCircle(0f, 0f, r * 0.72f, strokePaint)
        canvas.save()
        canvas.rotate(sin(t * 1.6f) * 38f)
        path.reset()
        path.moveTo(0f, -r * 0.60f)
        path.lineTo(r * 0.16f, 0f)
        path.lineTo(-r * 0.16f, 0f)
        path.close()
        fillPaint.color = accent
        canvas.drawPath(path, fillPaint)
        path.reset()
        path.moveTo(0f, r * 0.60f)
        path.lineTo(r * 0.16f, 0f)
        path.lineTo(-r * 0.16f, 0f)
        path.close()
        fillPaint.color = primary
        canvas.drawPath(path, fillPaint)
        canvas.restore()
        fillPaint.color = Color.WHITE
        canvas.drawCircle(0f, 0f, r * 0.08f, fillPaint)
    }
}
