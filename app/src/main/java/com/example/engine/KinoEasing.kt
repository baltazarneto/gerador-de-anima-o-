package com.example.engine

import android.graphics.Color
import com.example.model.EasingType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

object KinoEasing {

    fun ease(tRaw: Float, type: EasingType): Float {
        val t = tRaw.coerceIn(0f, 1f)
        return when (type) {
            EasingType.SPRING_OVERSHOOT -> springOvershoot(t)
            EasingType.EASE_OUT_EXPO -> if (t >= 1f) 1f else 1f - 2f.pow(-10f * t)
            EasingType.EASE_IN_OUT_CUBIC ->
                if (t < 0.5f) 4f * t * t * t
                else 1f - (-2f * t + 2f).pow(3) / 2f
            EasingType.ANTICIPATION -> {
                val c1 = 1.70158f
                val c3 = c1 + 1f
                if (t < 0.5f) {
                    val u = 2f * t
                    (u * u * ((c3 + 1f) * u - c1)) / 2f
                } else {
                    val u = 2f * t - 2f
                    (u * u * ((c3 + 1f) * u + c1) + 2f) / 2f
                }
            }
            EasingType.BOUNCE -> easeOutBounce(t)
            EasingType.SMOOTH_FLOAT -> (0.5f - 0.5f * cos(t * PI.toFloat()))
        }
    }

    private fun springOvershoot(t: Float): Float {
        if (t == 0f || t == 1f) return t
        val freq = 7.2f
        val decay = 5.4f
        return 1f - exp(-decay * t) * cos(freq * t)
    }

    private fun easeOutBounce(x: Float): Float {
        val n1 = 7.5625f
        val d1 = 2.75f
        var t = x
        return when {
            t < 1f / d1 -> n1 * t * t
            t < 2f / d1 -> {
                t -= 1.5f / d1
                n1 * t * t + 0.75f
            }
            t < 2.5f / d1 -> {
                t -= 2.25f / d1
                n1 * t * t + 0.9375f
            }
            else -> {
                t -= 2.625f / d1
                n1 * t * t + 0.984375f
            }
        }
    }

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun lerpColor(c1: Int, c2: Int, tRaw: Float): Int {
        val t = tRaw.coerceIn(0f, 1f)
        val a = lerp(Color.alpha(c1).toFloat(), Color.alpha(c2).toFloat(), t).toInt().coerceIn(0, 255)
        val r = lerp(Color.red(c1).toFloat(), Color.red(c2).toFloat(), t).toInt().coerceIn(0, 255)
        val g = lerp(Color.green(c1).toFloat(), Color.green(c2).toFloat(), t).toInt().coerceIn(0, 255)
        val b = lerp(Color.blue(c1).toFloat(), Color.blue(c2).toFloat(), t).toInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }

    fun withAlpha(color: Int, alphaFrac: Float): Int {
        val a = (alphaFrac.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    fun brighten(color: Int, factor: Float): Int = lerpColor(color, Color.WHITE, factor.coerceIn(0f, 1f))

    fun darken(color: Int, factor: Float): Int = lerpColor(color, Color.BLACK, factor.coerceIn(0f, 1f))

    /** Deterministic pseudo-random float in [0, 1) so scrubbing & MP4 export are 100% jitter-free. */
    fun hash01(seed: Int): Float {
        var x = seed * 374761393 + 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    fun smoothWave(timeSec: Float, freqHz: Float, phase: Float = 0f): Float =
        sin((timeSec * freqHz * 2f * PI.toFloat()) + phase)
}
