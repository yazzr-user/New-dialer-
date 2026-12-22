package com.sonic.dialer2.animation

import com.sonic.dialer2.data.AnimDirection
import com.sonic.dialer2.data.AnimationSlotSpec
import com.sonic.dialer2.data.ElementSpec
import com.sonic.dialer2.data.InterpolatedMotion
import com.sonic.dialer2.data.KeyframeEvaluator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Real mathematical animation evaluator powering ALL 47 built-in presets,
 * combo animation stacking with deterministic conflict resolution,
 * and keyframe timeline blending.
 */
object AnimationEvaluator {

    private fun dirSign(direction: AnimDirection): Pair<Float, Float> = when (direction) {
        AnimDirection.UP -> 0f to -1f
        AnimDirection.DOWN -> 0f to 1f
        AnimDirection.LEFT -> -1f to 0f
        AnimDirection.RIGHT -> 1f to 0f
    }

    /**
     * Evaluate a single preset ID at normalized progress p ∈ [0, 1].
     */
    fun evaluatePreset(
        presetId: String,
        rawProgress: Float,
        intensity: Float = 1f,
        direction: AnimDirection = AnimDirection.UP
    ): InterpolatedMotion {
        val p = rawProgress.coerceIn(0f, 1f)
        val inv = 1f - p
        val k = intensity.coerceIn(0.1f, 2.5f)
        val (dirX, dirY) = dirSign(direction)
        val tau = (2.0 * PI).toFloat()

        return when (presetId) {
            "none", "" -> InterpolatedMotion()

            // ==================== 25 COMBO ANIMATIONS ====================
            "blur_combo" -> {
                val ease = 1f - inv * inv * inv
                InterpolatedMotion(
                    dy = (1f - ease) * 34f * k,
                    scaleX = 1.18f - 0.18f * ease,
                    scaleY = 1.18f - 0.18f * ease,
                    opacity = ease.coerceIn(0f, 1f),
                    blurDp = (1f - ease) * 14f * k
                )
            }
            "swing_combo" -> {
                val decay = expDecay(p, 3.8f)
                val angle = sin(p * tau * 2.2f) * 26f * decay * k
                InterpolatedMotion(
                    dy = inv * -28f * k,
                    scaleX = 0.78f + 0.22f * easeOut(p),
                    scaleY = 0.78f + 0.22f * easeOut(p),
                    rotation = angle,
                    opacity = (p * 1.4f).coerceIn(0f, 1f)
                )
            }
            "mask_combo" -> {
                val ease = easeInOut(p)
                InterpolatedMotion(
                    dy = (1f - ease) * 22f * k,
                    scaleX = 0.92f + 0.08f * ease,
                    scaleY = 0.92f + 0.08f * ease,
                    revealProgress = ease,
                    opacity = (p * 1.3f).coerceIn(0f, 1f)
                )
            }
            "wipe_combo" -> {
                val ease = easeOut(p)
                InterpolatedMotion(
                    dx = (1f - ease) * -28f * k,
                    wipeProgress = ease,
                    opacity = (0.35f + 0.65f * ease).coerceIn(0f, 1f)
                )
            }
            "rise_spin" -> {
                val ease = easeOut(p)
                InterpolatedMotion(
                    dy = (1f - ease) * 90f * k,
                    rotation = (1f - ease) * -360f * k,
                    scaleX = 0.7f + 0.3f * ease,
                    scaleY = 0.7f + 0.3f * ease,
                    opacity = (p * 1.5f).coerceIn(0f, 1f)
                )
            }
            "spin_rise" -> {
                val ease = easeInOut(p)
                InterpolatedMotion(
                    dy = (1f - ease) * 68f * k,
                    rotation = ease * 360f * k,
                    scaleX = 0.6f + 0.4f * ease,
                    scaleY = 0.6f + 0.4f * ease,
                    opacity = (p * 1.4f).coerceIn(0f, 1f)
                )
            }
            "pendulum_1" -> {
                val wave = sin(p * tau)
                InterpolatedMotion(
                    dy = abs(wave) * 8f * k,
                    rotation = wave * 20f * k
                )
            }
            "pendulum_2" -> {
                val w1 = sin(p * tau)
                val w2 = cos(p * tau * 2f)
                val sc = 1f + 0.05f * w2 * k
                InterpolatedMotion(
                    dx = w1 * 12f * k,
                    dy = abs(w1) * 14f * k,
                    scaleX = sc,
                    scaleY = sc,
                    rotation = w1 * 32f * k
                )
            }
            "yoyo_1" -> {
                val drop = sin(p * tau)
                val stretch = 1f + abs(drop) * 0.14f * k
                InterpolatedMotion(
                    dy = drop * 38f * k,
                    scaleX = 1f / stretch.coerceAtLeast(0.8f),
                    scaleY = stretch
                )
            }
            "bounce_2" -> {
                val b = bounceOut(p)
                val squash = if (p < 0.85f) sin(p * tau * 2.5f) * 0.1f * (1f - p) else 0f
                InterpolatedMotion(
                    dy = (1f - b) * -64f * k,
                    scaleX = (1f + squash * k).coerceIn(0.75f, 1.3f),
                    scaleY = (1f - squash * k).coerceIn(0.75f, 1.3f),
                    opacity = (p * 2.2f).coerceIn(0f, 1f)
                )
            }
            "wobble" -> {
                val env = (1f - p)
                InterpolatedMotion(
                    dx = sin(p * tau * 3f) * 20f * env * k,
                    rotation = sin(p * tau * 3f) * 12f * env * k
                )
            }
            "sway_in" -> {
                val ease = easeOut(p)
                InterpolatedMotion(
                    dx = (1f - ease) * -80f * k + sin(p * tau * 1.5f) * 14f * (1f - p) * k,
                    rotation = (1f - ease) * -18f * k,
                    opacity = (p * 1.4f).coerceIn(0f, 1f)
                )
            }
            "sway_out" -> {
                val ease = easeIn(p)
                InterpolatedMotion(
                    dx = ease * 85f * k + sin(p * tau * 1.5f) * 12f * p * k,
                    rotation = ease * 20f * k,
                    opacity = (1f - ease).coerceIn(0f, 1f)
                )
            }
            "spinning_top_1" -> {
                val spin = easeOut(p) * 1080f * k
                val wob = sin(p * tau * 5f) * 10f * (1f - p) * k
                InterpolatedMotion(
                    dx = wob,
                    rotation = spin,
                    scaleX = 0.85f + 0.15f * easeOut(p)
                )
            }
            "spinning_top_2" -> {
                val angle = p * 720f * k
                val pulse = 1f + sin(p * tau * 2f) * 0.14f * k
                InterpolatedMotion(
                    rotation = -angle,
                    scaleX = pulse,
                    scaleY = 2f - pulse
                )
            }
            "distort_left" -> {
                val env = sin(p * PI.toFloat())
                InterpolatedMotion(
                    dx = -env * 24f * k,
                    scaleX = 1f + env * 0.42f * k,
                    scaleY = 1f - env * 0.22f * k,
                    rotation = -env * 8f * k
                )
            }
            "distort_right" -> {
                val env = sin(p * PI.toFloat())
                InterpolatedMotion(
                    dx = env * 24f * k,
                    scaleX = 1f + env * 0.42f * k,
                    scaleY = 1f - env * 0.22f * k,
                    rotation = env * 8f * k
                )
            }
            "train_1" -> {
                val step = (p * 4f).let { kotlin.math.floor(it) / 4f + smoothstep(it % 1f) / 4f }
                InterpolatedMotion(
                    dx = (1f - step) * -120f * k,
                    rotation = sin(p * tau * 4f) * 4f * (1f - p) * k,
                    opacity = (p * 2f).coerceIn(0f, 1f)
                )
            }
            "train_2" -> {
                val step = (p * 4f).let { kotlin.math.floor(it) / 4f + smoothstep(it % 1f) / 4f }
                InterpolatedMotion(
                    dx = (1f - step) * 120f * k,
                    rotation = -sin(p * tau * 4f) * 4f * (1f - p) * k,
                    opacity = (p * 2f).coerceIn(0f, 1f)
                )
            }
            "fall_left" -> {
                val e = easeIn(p)
                InterpolatedMotion(
                    dx = -e * 68f * k,
                    dy = e * 120f * k,
                    rotation = -e * 65f * k,
                    opacity = (1f - e).coerceIn(0f, 1f)
                )
            }
            "fall_right" -> {
                val e = easeIn(p)
                InterpolatedMotion(
                    dx = e * 68f * k,
                    dy = e * 120f * k,
                    rotation = e * 65f * k,
                    opacity = (1f - e).coerceIn(0f, 1f)
                )
            }
            "fall_bottom_left" -> {
                val e = easeIn(p)
                InterpolatedMotion(
                    dx = -e * 110f * k,
                    dy = e * 165f * k,
                    rotation = -e * 115f * k,
                    scaleX = 1f - 0.35f * e,
                    scaleY = 1f - 0.35f * e,
                    opacity = (1f - e).coerceIn(0f, 1f)
                )
            }
            "fall_bottom_right" -> {
                val e = easeIn(p)
                InterpolatedMotion(
                    dx = e * 110f * k,
                    dy = e * 165f * k,
                    rotation = e * 115f * k,
                    scaleX = 1f - 0.35f * e,
                    scaleY = 1f - 0.35f * e,
                    opacity = (1f - e).coerceIn(0f, 1f)
                )
            }
            "spin_fall" -> {
                val e = easeIn(p)
                InterpolatedMotion(
                    dy = e * 150f * k,
                    rotation = e * 540f * k,
                    scaleX = (1f - 0.65f * e).coerceAtLeast(0.1f),
                    scaleY = (1f - 0.65f * e).coerceAtLeast(0.1f),
                    opacity = (1f - e).coerceIn(0f, 1f)
                )
            }
            "spin_out_zoom_2" -> {
                val e = easeIn(p)
                val sc = 1f + e * 1.4f * k
                InterpolatedMotion(
                    rotation = e * 720f * k,
                    scaleX = sc,
                    scaleY = sc,
                    blurDp = e * 12f * k,
                    opacity = (1f - e).coerceIn(0f, 1f)
                )
            }

            // ==================== 22 ADDITIONAL EFFECTS ====================
            "reveal" -> InterpolatedMotion(
                revealProgress = easeOut(p),
                scaleX = 0.94f + 0.06f * easeOut(p),
                scaleY = 0.94f + 0.06f * easeOut(p),
                opacity = (0.3f + 0.7f * easeOut(p)).coerceIn(0f, 1f)
            )
            "blur" -> {
                val e = easeOut(p)
                InterpolatedMotion(
                    blurDp = (1f - e) * 16f * k,
                    opacity = (0.25f + 0.75f * e).coerceIn(0f, 1f)
                )
            }
            "wave" -> InterpolatedMotion(
                dy = sin(p * tau) * 14f * k,
                rotation = cos(p * tau) * 7f * k
            )
            "exit" -> {
                val e = easeIn(p)
                InterpolatedMotion(
                    dy = e * 70f * k,
                    scaleX = 1f - 0.12f * e,
                    scaleY = 1f - 0.12f * e,
                    opacity = (1f - e).coerceIn(0f, 1f)
                )
            }
            "fade" -> InterpolatedMotion(opacity = easeInOut(p))
            "disappear" -> {
                val e = easeIn(p)
                val sc = (1f - e).coerceAtLeast(0.02f)
                InterpolatedMotion(scaleX = sc, scaleY = sc, opacity = (1f - e).coerceIn(0f, 1f))
            }
            "slide_away" -> {
                val e = easeIn(p)
                InterpolatedMotion(
                    dx = e * dirX * 140f * k,
                    dy = e * dirY * 140f * k,
                    opacity = (1f - e * 0.9f).coerceIn(0f, 1f)
                )
            }
            "zoom_out" -> {
                val e = easeOut(p)
                val sc = (1.35f - 0.75f * e).coerceAtLeast(0.25f)
                InterpolatedMotion(scaleX = sc, scaleY = sc, opacity = (1f - e * 0.85f).coerceIn(0f, 1f))
            }
            "typewriter_reverse" -> {
                // Reverse wipe from full text -> empty -> full text during preview
                val tri = if (p < 0.5f) 1f - p * 2f else (p - 0.5f) * 2f
                InterpolatedMotion(typewriterProgress = tri.coerceIn(0.05f, 1f))
            }
            "shatter" -> {
                val burst = sin(p * PI.toFloat()).pow(0.8f)
                InterpolatedMotion(
                    shatterProgress = burst * k.coerceAtMost(1.3f),
                    opacity = (1f - burst * 0.55f).coerceIn(0.15f, 1f),
                    scaleX = 1f + burst * 0.08f,
                    scaleY = 1f + burst * 0.08f
                )
            }
            "glitch" -> {
                val step = ((p * 24f).toInt() % 5)
                val jitter = when (step) {
                    1 -> -8f
                    2 -> 10f
                    3 -> -4f
                    4 -> 6f
                    else -> 0f
                } * k
                InterpolatedMotion(
                    dx = jitter * 0.35f,
                    glitchOffset = jitter,
                    opacity = if (step == 2) 0.78f else 1f
                )
            }
            "wipe" -> InterpolatedMotion(wipeProgress = easeInOut(p))
            "loop" -> {
                val w = sin(p * tau)
                val sc = 1f + w * 0.08f * k
                InterpolatedMotion(dy = -abs(w) * 10f * k, scaleX = sc, scaleY = sc)
            }
            "pulse" -> {
                val beat = abs(sin(p * tau))
                val sc = 1f + beat * 0.14f * k
                InterpolatedMotion(scaleX = sc, scaleY = sc)
            }
            "shake" -> {
                val env = (1f - p)
                InterpolatedMotion(dx = sin(p * tau * 6f) * 16f * env * k)
            }
            "bounce" -> {
                val b = bounceOut(p)
                InterpolatedMotion(dy = (1f - b) * -56f * k)
            }
            "floating" -> InterpolatedMotion(dy = sin(p * tau) * 12f * k)
            "flicker" -> {
                val phase = (p * 12f).toInt()
                val op = when (phase % 6) {
                    1, 4 -> 0.25f
                    2 -> 0.9f
                    3 -> 0.5f
                    else -> 1f
                }
                InterpolatedMotion(opacity = op)
            }
            "swing" -> InterpolatedMotion(rotation = sin(p * tau) * 18f * k)
            "neon" -> {
                val glow = 0.25f + 0.75f * (0.5f + 0.5f * sin(p * tau))
                val sc = 1f + 0.03f * glow * k
                InterpolatedMotion(neonGlow = glow.coerceIn(0f, 1f), scaleX = sc, scaleY = sc)
            }
            "breathing" -> {
                val breath = 0.5f + 0.5f * sin(p * tau - (PI / 2.0).toFloat())
                val sc = 0.96f + 0.09f * breath * k
                InterpolatedMotion(
                    scaleX = sc,
                    scaleY = sc,
                    opacity = (0.82f + 0.18f * breath).coerceIn(0f, 1f)
                )
            }
            "rotate" -> InterpolatedMotion(rotation = p * 360f * k)

            else -> InterpolatedMotion()
        }
    }

    /**
     * Evaluate element's full motion stack:
     *   Primary preset + compatible combo presets + Keyframe timeline
     * with deterministic conflict resolution.
     */
    fun evaluateElement(
        element: ElementSpec,
        timeSec: Float,
        animationsEnabled: Boolean = true,
        reducedMotion: Boolean = false
    ): InterpolatedMotion {
        if (!animationsEnabled || reducedMotion) return InterpolatedMotion()

        val slot: AnimationSlotSpec = element.animation
        var combined = InterpolatedMotion()

        val presets = buildList {
            if (slot.presetId.isNotBlank() && slot.presetId != "none") add(slot.presetId)
            addAll(element.comboPresetIds.filter { it.isNotBlank() && it != "none" && it != slot.presetId })
        }

        if (presets.isNotEmpty()) {
            val dur = slot.durationSec.coerceAtLeast(0.1f)
            val shifted = ((timeSec - slot.delaySec) * slot.speed.coerceIn(0.2f, 4f)).coerceAtLeast(0f)
            val rawCycle = if (slot.repeatCount < 0) {
                (shifted % dur) / dur
            } else {
                val maxCycles = (slot.repeatCount + 1).toFloat()
                val progressCycles = shifted / dur
                if (progressCycles >= maxCycles) {
                    if (slot.reverse) 0f else 1f
                } else {
                    val cycleIdx = progressCycles.toInt()
                    val f = progressCycles % 1f
                    if (slot.reverse && cycleIdx % 2 == 1) 1f - f else f
                }
            }
            val eased = KeyframeEvaluator.applyEasing(
                rawCycle,
                slot.easing,
                slot.bezierX1,
                slot.bezierY1,
                slot.bezierX2,
                slot.bezierY2
            ).coerceIn(0f, 1f)

            presets.forEach { pid ->
                val m = evaluatePreset(pid, eased, slot.intensity, slot.direction)
                combined = mergeMotions(combined, m)
            }
        }

        if (element.keyframes.isNotEmpty()) {
            val kf = KeyframeEvaluator.evaluate(element, timeSec, enabled = true)
            combined = mergeMotions(combined, kf)
        }

        return combined
    }

    /**
     * Deterministic conflict resolution for stacking multiple compatible animations:
     * translations & rotations add, scales & opacities multiply, blur & glow take max,
     * clips (wipe/reveal/typewriter) take min, explicit keyframe overrides win.
     */
    fun mergeMotions(a: InterpolatedMotion, b: InterpolatedMotion): InterpolatedMotion {
        return InterpolatedMotion(
            dx = a.dx + b.dx,
            dy = a.dy + b.dy,
            scaleX = (a.scaleX * b.scaleX).coerceIn(0.05f, 3.0f),
            scaleY = (a.scaleY * b.scaleY).coerceIn(0.05f, 3.0f),
            rotation = a.rotation + b.rotation,
            opacity = (a.opacity * b.opacity).coerceIn(0f, 1f),
            blurDp = maxOf(a.blurDp, b.blurDp),
            wipeProgress = minOf(a.wipeProgress, b.wipeProgress),
            revealProgress = minOf(a.revealProgress, b.revealProgress),
            typewriterProgress = minOf(a.typewriterProgress, b.typewriterProgress),
            glitchOffset = if (abs(b.glitchOffset) > abs(a.glitchOffset)) b.glitchOffset else a.glitchOffset,
            shatterProgress = maxOf(a.shatterProgress, b.shatterProgress),
            neonGlow = maxOf(a.neonGlow, b.neonGlow),
            cornerRadiusOverride = b.cornerRadiusOverride ?: a.cornerRadiusOverride,
            colorHexOverride = b.colorHexOverride ?: a.colorHexOverride,
            visible = a.visible && b.visible
        )
    }

    private fun easeIn(t: Float) = t * t * t
    private fun easeOut(t: Float): Float {
        val i = 1f - t
        return 1f - i * i * i
    }
    private fun easeInOut(t: Float): Float =
        if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f
    private fun smoothstep(t: Float) = t * t * (3f - 2f * t)
    private fun expDecay(t: Float, rate: Float) = kotlin.math.exp(-rate * t)
    private fun bounceOut(t: Float): Float {
        val n1 = 7.5625f
        val d1 = 2.75f
        return when {
            t < 1f / d1 -> n1 * t * t
            t < 2f / d1 -> { val x = t - 1.5f / d1; n1 * x * x + 0.75f }
            t < 2.5f / d1 -> { val x = t - 2.25f / d1; n1 * x * x + 0.9375f }
            else -> { val x = t - 2.625f / d1; n1 * x * x + 0.984375f }
        }
    }
}
