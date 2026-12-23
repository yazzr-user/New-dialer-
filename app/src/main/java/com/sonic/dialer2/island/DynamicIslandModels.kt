package com.sonic.dialer2.island

import kotlinx.serialization.Serializable

@Serializable
enum class IslandMaterial {
    AMOLED,
    FROSTED,
    LIQUID_GLASS
}

@Serializable
enum class IslandTextAlign {
    START,
    CENTER
}

/**
 * Shared configuration for both the in-app Dynamic Island preview,
 * the Customise Centre live editor, Demo Call Simulator, and optional overlay window.
 */
@Serializable
data class DynamicIslandConfig(
    val enabled: Boolean = true,
    val useOverlayWhenPermitted: Boolean = false,
    val widthDp: Float = 260f,
    val expandedWidthDp: Float = 332f,
    val heightDp: Float = 54f,
    val expandedHeightDp: Float = 132f,
    val cornerRadiusDp: Float = 28f,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 12f,
    val material: IslandMaterial = IslandMaterial.LIQUID_GLASS,
    val backgroundHex: String = "#E604070D",
    val borderColorHex: String = "#4038BDF8",
    val borderWidthDp: Float = 1f,
    val shadowElevationDp: Float = 10f,
    val photoSizeDp: Float = 36f,
    val contentSpacingDp: Float = 10f,
    val textAlign: IslandTextAlign = IslandTextAlign.START,
    val showWaveform: Boolean = true,
    val showSimBadge: Boolean = true,
    val startExpandedOnIncoming: Boolean = true,
    val keepCallAliveOnDismiss: Boolean = true,
    val animationSpeed: Float = 1f
)
