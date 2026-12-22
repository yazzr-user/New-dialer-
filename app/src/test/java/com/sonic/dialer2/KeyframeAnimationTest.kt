package com.sonic.dialer2

import com.sonic.dialer2.data.EasingKind
import com.sonic.dialer2.data.ElementKind
import com.sonic.dialer2.data.ElementSpec
import com.sonic.dialer2.data.KeyframeEvaluator
import com.sonic.dialer2.data.KeyframeSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyframeAnimationTest {

    @Test
    fun springInterpolationSettlesAtEndValues() {
        val el = ElementSpec(
            id = "caller_photo",
            label = "Photo",
            kind = ElementKind.PHOTO,
            x = 100f,
            y = 140f,
            width = 150f,
            height = 150f,
            keyframes = listOf(
                KeyframeSpec("k0", timeSec = 0f, scale = 0.8f, opacity = 0f, easing = EasingKind.SPRING),
                KeyframeSpec("k1", timeSec = 1f, scale = 1.0f, opacity = 1f, easing = EasingKind.SPRING)
            )
        )

        val start = KeyframeEvaluator.evaluate(el, 0f)
        val mid = KeyframeEvaluator.evaluate(el, 0.5f)
        val end = KeyframeEvaluator.evaluate(el, 1.0f)

        assertEquals(0.8f, start.scale, 0.001f)
        assertEquals(0f, start.opacity, 0.001f)
        assertTrue(mid.opacity > 0.5f)
        assertEquals(1.0f, end.scale, 0.001f)
        assertEquals(1.0f, end.opacity, 0.001f)
    }

    @Test
    fun lowPerformanceDisabledModeReturnsIdentityTransform() {
        val el = ElementSpec(
            id = "k",
            label = "K",
            kind = ElementKind.BUTTON,
            x = 10f, y = 10f, width = 50f, height = 50f,
            keyframes = listOf(KeyframeSpec("k0", 0f, dy = 40f, opacity = 0f))
        )
        val result = KeyframeEvaluator.evaluate(el, 0f, enabled = false)
        assertEquals(0f, result.dy, 0.001f)
        assertEquals(1f, result.opacity, 0.001f)
    }
}
