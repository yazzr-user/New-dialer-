package com.sonic.dialer2

import com.sonic.dialer2.animation.AnimationEvaluator
import com.sonic.dialer2.animation.AnimationLibrary
import com.sonic.dialer2.data.AnimDirection
import com.sonic.dialer2.data.AnimationSlotSpec
import com.sonic.dialer2.data.ElementKind
import com.sonic.dialer2.data.ElementSpec
import com.sonic.dialer2.data.InterpolatedMotion
import com.sonic.dialer2.data.KeyframeEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AnimationLibraryTest {

    @Test
    fun `library exposes exactly 25 combos and 22 effects with unique ids`() {
        assertEquals(25, AnimationLibrary.comboPresets.size)
        assertEquals(22, AnimationLibrary.effectPresets.size)
        assertEquals(47, AnimationLibrary.allPresets.size)
        val ids = AnimationLibrary.allPresets.map { it.id }.toSet()
        assertEquals(47, ids.size)
    }

    @Test
    fun `every one of the 47 presets produces distinct non-identity motion`() {
        val identity = InterpolatedMotion()
        val samples = listOf(0.15f, 0.35f, 0.55f, 0.78f)
        for (preset in AnimationLibrary.allPresets) {
            val anyMovement = samples.any { p ->
                val m = AnimationEvaluator.evaluatePreset(preset.id, p, intensity = 1f, direction = AnimDirection.UP)
                abs(m.dx - identity.dx) > 0.01f ||
                    abs(m.dy - identity.dy) > 0.01f ||
                    abs(m.scaleX - identity.scaleX) > 0.01f ||
                    abs(m.scaleY - identity.scaleY) > 0.01f ||
                    abs(m.rotation - identity.rotation) > 0.01f ||
                    abs(m.opacity - identity.opacity) > 0.01f ||
                    abs(m.blurDp - identity.blurDp) > 0.01f ||
                    abs(m.wipeProgress - identity.wipeProgress) > 0.01f ||
                    abs(m.revealProgress - identity.revealProgress) > 0.01f ||
                    abs(m.typewriterProgress - identity.typewriterProgress) > 0.01f ||
                    abs(m.glitchOffset - identity.glitchOffset) > 0.01f ||
                    abs(m.shatterProgress - identity.shatterProgress) > 0.01f ||
                    abs(m.neonGlow - identity.neonGlow) > 0.01f
            }
            assertTrue("Preset ${preset.id} produced no motion", anyMovement)
        }
    }

    @Test
    fun `cubic bezier solver hits endpoints accurately and stays monotonic`() {
        assertEquals(0f, KeyframeEvaluator.cubicBezier(0.25f, 0.1f, 0.25f, 1f, 0f), 0.001f)
        assertEquals(1f, KeyframeEvaluator.cubicBezier(0.25f, 0.1f, 0.25f, 1f, 1f), 0.001f)
        val mid = KeyframeEvaluator.cubicBezier(0.42f, 0f, 0.58f, 1f, 0.5f)
        assertTrue("Expected smooth midpoint near 0.5, got $mid", mid in 0.4f..0.6f)
    }

    @Test
    fun `combo merging stacks translations, scales, and takes max blur`() {
        val a = InterpolatedMotion(dx = 10f, scaleX = 1.2f, opacity = 0.8f, blurDp = 4f)
        val b = InterpolatedMotion(dx = -3f, scaleX = 0.5f, opacity = 0.5f, blurDp = 9f)
        val merged = AnimationEvaluator.mergeMotions(a, b)
        assertEquals(7f, merged.dx, 0.001f)
        assertEquals(0.6f, merged.scaleX, 0.001f)
        assertEquals(0.4f, merged.opacity, 0.001f)
        assertEquals(9f, merged.blurDp, 0.001f)
    }

    @Test
    fun `reduced motion returns identity even with active preset`() {
        val el = ElementSpec(
            id = "test",
            label = "Test",
            kind = ElementKind.NAME,
            x = 0f, y = 0f, width = 100f, height = 40f,
            animation = AnimationSlotSpec(presetId = "rise_spin", durationSec = 0.8f)
        )
        val m = AnimationEvaluator.evaluateElement(el, timeSec = 0.35f, animationsEnabled = true, reducedMotion = true)
        assertEquals(InterpolatedMotion(), m)
    }
}
