package dev.eknath.widgetkit

import kotlinx.serialization.Serializable

/** One colour for light mode and one for dark, as 0xAARRGGBB. */
@Serializable
public data class TokenColor(val light: Long, val dark: Long)

/** The app's look. Sizes are dp, text sizes are sp. */
@Serializable
public data class WidgetTokens(
    val background: TokenColor = TokenColor(0xFFFFFFFF, 0xFF1C1C1E),
    val text: TokenColor = TokenColor(0xFF1F1F1F, 0xFFF2F2F2),
    val mutedText: TokenColor = TokenColor(0xFF666666, 0xFFB0B0B0),
    val accent: TokenColor = TokenColor(0xFF3355CC, 0xFF9DB2FF),
    val onAccent: TokenColor = TokenColor(0xFFFFFFFF, 0xFF10182F),
    val padding: Int = 16,
    val spacing: Int = 8,
    val cornerRadius: Int = 20,
    val titleSize: Int = 24,
    val bodySize: Int = 14,
    val labelSize: Int = 12,
    val imageSize: Int = 24,
)
