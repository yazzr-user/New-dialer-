package com.sonic.dialer2.animation

import kotlinx.serialization.Serializable

@Serializable
enum class AnimationCategory {
    ENTRANCE,
    EXIT,
    ATTENTION,
    CONTINUOUS_LOOP,
    TEXT,
    IMAGE,
    SHAPE,
    TRANSITION,
    CUSTOM_KEYFRAMES
}

data class AnimationPresetMeta(
    val id: String,
    val name: String,
    val group: String, // "Combo" or "Effect"
    val category: AnimationCategory,
    val defaultDurationSec: Float,
    val defaultLoop: Boolean,
    val description: String
)

/**
 * Complete offline built-in library:
 *   - 25 Combo Animations
 *   - 22 Additional Effects
 * Every preset ID maps to its own distinct mathematical motion curve inside [AnimationEvaluator].
 */
object AnimationLibrary {

    val comboPresets: List<AnimationPresetMeta> = listOf(
        AnimationPresetMeta("blur_combo", "Blur Combo", "Combo", AnimationCategory.ENTRANCE, 0.8f, false, "De-blur focus snap with soft zoom and vertical settle"),
        AnimationPresetMeta("swing_combo", "Swing Combo", "Combo", AnimationCategory.ENTRANCE, 0.9f, false, "Arcing damped swing paired with scale pop and fade-in"),
        AnimationPresetMeta("mask_combo", "Mask Combo", "Combo", AnimationCategory.TRANSITION, 0.75f, false, "Centered mask reveal expanding horizontally with gentle lift"),
        AnimationPresetMeta("wipe_combo", "Wipe Combo", "Combo", AnimationCategory.TRANSITION, 0.7f, false, "Directional clip wipe synced with horizontal glide and fade"),
        AnimationPresetMeta("rise_spin", "Rise Spin", "Combo", AnimationCategory.ENTRANCE, 0.85f, false, "Upward launch accelerating into a crisp 360° spin settle"),
        AnimationPresetMeta("spin_rise", "Spin Rise", "Combo", AnimationCategory.ENTRANCE, 0.85f, false, "Pre-spin torque burst that unfolds upward into resting position"),
        AnimationPresetMeta("pendulum_1", "Pendulum 1", "Combo", AnimationCategory.CONTINUOUS_LOOP, 1.8f, true, "Balanced symmetric pendulum sway with slight vertical dip"),
        AnimationPresetMeta("pendulum_2", "Pendulum 2", "Combo", AnimationCategory.CONTINUOUS_LOOP, 2.2f, true, "Deeper double-phase pendulum arc with subtle breathing scale"),
        AnimationPresetMeta("yoyo_1", "Yo-Yo 1", "Combo", AnimationCategory.ATTENTION, 1.2f, true, "Vertical elastic drop and spring-recoil yo-yo oscillation"),
        AnimationPresetMeta("bounce_2", "Bounce 2", "Combo", AnimationCategory.ENTRANCE, 0.9f, false, "Double-impact vertical bounce with squash-and-stretch scaling"),
        AnimationPresetMeta("wobble", "Wobble", "Combo", AnimationCategory.ATTENTION, 0.85f, false, "Asymmetric lateral shift and decaying tilt wobble"),
        AnimationPresetMeta("sway_in", "Sway In", "Combo", AnimationCategory.ENTRANCE, 0.9f, false, "Side-drifting harmonic sway gliding smoothly into place"),
        AnimationPresetMeta("sway_out", "Sway Out", "Combo", AnimationCategory.EXIT, 0.85f, false, "Relaxed swaying drift outward as opacity dissolves"),
        AnimationPresetMeta("spinning_top_1", "Spinning Top 1", "Combo", AnimationCategory.ATTENTION, 1.4f, false, "Fast upright top spin decelerating with tight horizontal wobble"),
        AnimationPresetMeta("spinning_top_2", "Spinning Top 2", "Combo", AnimationCategory.CONTINUOUS_LOOP, 1.6f, true, "Counter-torque top spin pulsing gently across X/Y axes"),
        AnimationPresetMeta("distort_left", "Distort Left", "Combo", AnimationCategory.IMAGE, 0.65f, false, "Anamorphic X-stretch pull from left with rebound snap"),
        AnimationPresetMeta("distort_right", "Distort Right", "Combo", AnimationCategory.IMAGE, 0.65f, false, "Anamorphic X-stretch pull from right with rebound snap"),
        AnimationPresetMeta("train_1", "Train 1", "Combo", AnimationCategory.TRANSITION, 0.8f, false, "Chugging stepped forward slide with slight momentum tilt"),
        AnimationPresetMeta("train_2", "Train 2", "Combo", AnimationCategory.TRANSITION, 0.8f, false, "Reverse-entry rail slide decelerating into aligned lock"),
        AnimationPresetMeta("fall_left", "Fall Left", "Combo", AnimationCategory.EXIT, 0.75f, false, "Gravity drop tipping counter-clockwise off to the left"),
        AnimationPresetMeta("fall_right", "Fall Right", "Combo", AnimationCategory.EXIT, 0.75f, false, "Gravity drop tipping clockwise off to the right"),
        AnimationPresetMeta("fall_bottom_left", "Fall Bottom Left", "Combo", AnimationCategory.EXIT, 0.85f, false, "Diagonal lower-left plunge with tumble and fade-out"),
        AnimationPresetMeta("fall_bottom_right", "Fall Bottom Right", "Combo", AnimationCategory.EXIT, 0.85f, false, "Diagonal lower-right plunge with tumble and fade-out"),
        AnimationPresetMeta("spin_fall", "Spin Fall", "Combo", AnimationCategory.EXIT, 0.85f, false, "Accelerated spin dropping vertically while shrinking away"),
        AnimationPresetMeta("spin_out_zoom_2", "Spin Out Zoom 2", "Combo", AnimationCategory.EXIT, 0.8f, false, "Double-speed vortex zoom-out with dramatic fade and blur")
    )

    val effectPresets: List<AnimationPresetMeta> = listOf(
        AnimationPresetMeta("reveal", "Reveal", "Effect", AnimationCategory.ENTRANCE, 0.65f, false, "Smooth expanding center aperture reveal"),
        AnimationPresetMeta("blur", "Blur", "Effect", AnimationCategory.IMAGE, 0.7f, false, "Focus-pull clarity sweep from blurred to sharp"),
        AnimationPresetMeta("wave", "Wave", "Effect", AnimationCategory.CONTINUOUS_LOOP, 2.0f, true, "Fluid harmonic sine-wave bob and tilt"),
        AnimationPresetMeta("exit", "Exit", "Effect", AnimationCategory.EXIT, 0.55f, false, "Clean slide-down exit fading to zero opacity"),
        AnimationPresetMeta("fade", "Fade", "Effect", AnimationCategory.ENTRANCE, 0.5f, false, "Pure smooth opacity fade-in"),
        AnimationPresetMeta("disappear", "Disappear", "Effect", AnimationCategory.EXIT, 0.45f, false, "Quick implosion collapse into zero scale and opacity"),
        AnimationPresetMeta("slide_away", "Slide Away", "Effect", AnimationCategory.EXIT, 0.6f, false, "Directional glide carrying element off canvas"),
        AnimationPresetMeta("zoom_out", "Zoom Out", "Effect", AnimationCategory.EXIT, 0.55f, false, "Steady shrink-out with soft fade"),
        AnimationPresetMeta("typewriter_reverse", "Typewriter Reverse", "Effect", AnimationCategory.TEXT, 0.9f, false, "Reverses character visibility out then back in"),
        AnimationPresetMeta("shatter", "Shatter", "Effect", AnimationCategory.SHAPE, 0.9f, false, "Lightweight glass-shard burst drawing across Canvas"),
        AnimationPresetMeta("glitch", "Glitch", "Effect", AnimationCategory.ATTENTION, 0.9f, true, "RGB offset jitter with rapid horizontal displacement"),
        AnimationPresetMeta("wipe", "Wipe", "Effect", AnimationCategory.TRANSITION, 0.65f, false, "Linear horizontal edge wipe clipping content"),
        AnimationPresetMeta("loop", "Loop", "Effect", AnimationCategory.CONTINUOUS_LOOP, 2.4f, true, "Smooth cyclical scale and lift showcase loop"),
        AnimationPresetMeta("pulse", "Pulse", "Effect", AnimationCategory.ATTENTION, 1.4f, true, "Heartbeat scale pulse drawing caller focus"),
        AnimationPresetMeta("shake", "Shake", "Effect", AnimationCategory.ATTENTION, 0.6f, false, "Tight high-frequency lateral alert shake"),
        AnimationPresetMeta("bounce", "Bounce", "Effect", AnimationCategory.ATTENTION, 0.8f, false, "Elastic multi-peak vertical hop"),
        AnimationPresetMeta("floating", "Floating", "Effect", AnimationCategory.CONTINUOUS_LOOP, 2.8f, true, "Gentle zero-gravity upward/downward drift"),
        AnimationPresetMeta("flicker", "Flicker", "Effect", AnimationCategory.ATTENTION, 1.0f, true, "Deterministic neon-sign opacity flicker"),
        AnimationPresetMeta("swing", "Swing", "Effect", AnimationCategory.CONTINUOUS_LOOP, 1.6f, true, "Crisp rotational sway left and right"),
        AnimationPresetMeta("neon", "Neon", "Effect", AnimationCategory.SHAPE, 1.8f, true, "Glowing pulsing rim highlight intensity"),
        AnimationPresetMeta("breathing", "Breathing", "Effect", AnimationCategory.CONTINUOUS_LOOP, 2.6f, true, "Calm inhale/exhale micro-scale and alpha cycle"),
        AnimationPresetMeta("rotate", "Rotate", "Effect", AnimationCategory.CONTINUOUS_LOOP, 3.0f, true, "Continuous silky 360° angular rotation")
    )

    val allPresets: List<AnimationPresetMeta> = comboPresets + effectPresets

    private val byId: Map<String, AnimationPresetMeta> = allPresets.associateBy { it.id }

    fun find(id: String): AnimationPresetMeta? = byId[id]

    fun search(query: String, category: AnimationCategory?): List<AnimationPresetMeta> {
        val q = query.trim().lowercase()
        return allPresets.filter { preset ->
            val catOk = category == null || preset.category == category
            val qOk = q.isEmpty() || preset.name.lowercase().contains(q) ||
                preset.description.lowercase().contains(q) ||
                preset.group.lowercase().contains(q)
            catOk && qOk
        }
    }
}
