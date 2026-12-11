package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class ChatTheme(
    val label: String,
    val subtitle: String,
    val swatchPrimary: Color,
    val swatchSecondary: Color,
) {
    SHONGI_SAGE(
        label = "SHONGI Sage",
        subtitle = "Warm cream & editorial olive",
        swatchPrimary = Color(0xFF6B8051),
        swatchSecondary = Color(0xFFF6EED4)
    ),
    MIDNIGHT_AURORA(
        label = "Midnight Aurora",
        subtitle = "Deep cosmos & aurora cyan",
        swatchPrimary = Color(0xFF0EA5E9),
        swatchSecondary = Color(0xFF0F172A)
    ),
    OCEAN_MIST(
        label = "Ocean Mist",
        subtitle = "Crisp sky & coastal teal",
        swatchPrimary = Color(0xFF0284C7),
        swatchSecondary = Color(0xFFE0F2FE)
    ),
    ROSE_SUNSET(
        label = "Rose Sunset",
        subtitle = "Warm coral & soft blush",
        swatchPrimary = Color(0xFFE11D48),
        swatchSecondary = Color(0xFFFFE4E6)
    ),
    LAVENDER_DUSK(
        label = "Lavender Dusk",
        subtitle = "Soft violet & twilight",
        swatchPrimary = Color(0xFF7C3AED),
        swatchSecondary = Color(0xFFF3E8FF)
    ),
    EMERALD_FOREST(
        label = "Emerald Forest",
        subtitle = "Fresh mint & deep pine",
        swatchPrimary = Color(0xFF059669),
        swatchSecondary = Color(0xFFD1FAE5)
    ),
    OBSIDIAN_GOLD(
        label = "Obsidian Gold",
        subtitle = "Velvet dark & warm gold",
        swatchPrimary = Color(0xFFD97706),
        swatchSecondary = Color(0xFF1C1917)
    );

    companion object {
        fun fromRaw(raw: String?): ChatTheme =
            entries.firstOrNull { it.name == raw } ?: SHONGI_SAGE
    }
}

data class ChatThemePalette(
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val motifTint: Color,
    val ownBubble: Color,
    val ownText: Color,
    val peerBubble: Color,
    val peerText: Color,
    val accent: Color,
)

fun ChatTheme.resolvePalette(isDark: Boolean): ChatThemePalette = when (this) {
    ChatTheme.SHONGI_SAGE -> if (isDark) {
        ChatThemePalette(
            backgroundTop = Color(0xFF12150F),
            backgroundBottom = Color(0xFF181D14),
            glowPrimary = Color(0xFF96AE77),
            glowSecondary = Color(0xFFE7D996),
            motifTint = Color(0xFF96AE77).copy(alpha = 0.045f),
            ownBubble = Color(0xFF6E8354),
            ownText = Color.White,
            peerBubble = Color(0xFF252A20),
            peerText = Color(0xFFF5F3EC),
            accent = Color(0xFF96AE77)
        )
    } else {
        ChatThemePalette(
            backgroundTop = Color(0xFFFAF8F2),
            backgroundBottom = Color(0xFFF3EFE2),
            glowPrimary = Color(0xFF6B8051),
            glowSecondary = Color(0xFFE7D996),
            motifTint = Color(0xFF6B8051).copy(alpha = 0.055f),
            ownBubble = Color(0xFF6B8051),
            ownText = Color.White,
            peerBubble = Color.White,
            peerText = Color(0xFF171A12),
            accent = Color(0xFF6B8051)
        )
    }

    ChatTheme.MIDNIGHT_AURORA -> ChatThemePalette(
        backgroundTop = Color(0xFF090D16),
        backgroundBottom = Color(0xFF111B2E),
        glowPrimary = Color(0xFF38BDF8),
        glowSecondary = Color(0xFF818CF8),
        motifTint = Color(0xFF38BDF8).copy(alpha = 0.055f),
        ownBubble = Color(0xFF0284C7),
        ownText = Color.White,
        peerBubble = Color(0xFF1E293B),
        peerText = Color(0xFFF1F5F9),
        accent = Color(0xFF38BDF8)
    )

    ChatTheme.OCEAN_MIST -> if (isDark) {
        ChatThemePalette(
            backgroundTop = Color(0xFF0B151E),
            backgroundBottom = Color(0xFF11212F),
            glowPrimary = Color(0xFF38BDF8),
            glowSecondary = Color(0xFF2DD4BF),
            motifTint = Color(0xFF38BDF8).copy(alpha = 0.05f),
            ownBubble = Color(0xFF0369A1),
            ownText = Color.White,
            peerBubble = Color(0xFF1A2C3B),
            peerText = Color(0xFFE2F1F8),
            accent = Color(0xFF38BDF8)
        )
    } else {
        ChatThemePalette(
            backgroundTop = Color(0xFFF2F9FF),
            backgroundBottom = Color(0xFFE5F3FD),
            glowPrimary = Color(0xFF0284C7),
            glowSecondary = Color(0xFF14B8A6),
            motifTint = Color(0xFF0284C7).copy(alpha = 0.05f),
            ownBubble = Color(0xFF0284C7),
            ownText = Color.White,
            peerBubble = Color.White,
            peerText = Color(0xFF0F172A),
            accent = Color(0xFF0284C7)
        )
    }

    ChatTheme.ROSE_SUNSET -> if (isDark) {
        ChatThemePalette(
            backgroundTop = Color(0xFF1A0F14),
            backgroundBottom = Color(0xFF26151C),
            glowPrimary = Color(0xFFFB7185),
            glowSecondary = Color(0xFFF59E0B),
            motifTint = Color(0xFFFB7185).copy(alpha = 0.05f),
            ownBubble = Color(0xFFBE123C),
            ownText = Color.White,
            peerBubble = Color(0xFF311D25),
            peerText = Color(0xFFFFF1F2),
            accent = Color(0xFFFB7185)
        )
    } else {
        ChatThemePalette(
            backgroundTop = Color(0xFFFFF5F7),
            backgroundBottom = Color(0xFFFFEAEF),
            glowPrimary = Color(0xFFE11D48),
            glowSecondary = Color(0xFFFB923C),
            motifTint = Color(0xFFE11D48).copy(alpha = 0.05f),
            ownBubble = Color(0xFFE11D48),
            ownText = Color.White,
            peerBubble = Color.White,
            peerText = Color(0xFF1F1216),
            accent = Color(0xFFE11D48)
        )
    }

    ChatTheme.LAVENDER_DUSK -> if (isDark) {
        ChatThemePalette(
            backgroundTop = Color(0xFF141020),
            backgroundBottom = Color(0xFF1D1730),
            glowPrimary = Color(0xFFA78BFA),
            glowSecondary = Color(0xFFF472B6),
            motifTint = Color(0xFFA78BFA).copy(alpha = 0.05f),
            ownBubble = Color(0xFF6D28D9),
            ownText = Color.White,
            peerBubble = Color(0xFF27203B),
            peerText = Color(0xFFF5F3FF),
            accent = Color(0xFFA78BFA)
        )
    } else {
        ChatThemePalette(
            backgroundTop = Color(0xFFF9F6FF),
            backgroundBottom = Color(0xFFF1E9FF),
            glowPrimary = Color(0xFF7C3AED),
            glowSecondary = Color(0xFFEC4899),
            motifTint = Color(0xFF7C3AED).copy(alpha = 0.05f),
            ownBubble = Color(0xFF7C3AED),
            ownText = Color.White,
            peerBubble = Color.White,
            peerText = Color(0xFF1B1528),
            accent = Color(0xFF7C3AED)
        )
    }

    ChatTheme.EMERALD_FOREST -> if (isDark) {
        ChatThemePalette(
            backgroundTop = Color(0xFF0B1813),
            backgroundBottom = Color(0xFF10241C),
            glowPrimary = Color(0xFF34D399),
            glowSecondary = Color(0xFFA3E635),
            motifTint = Color(0xFF34D399).copy(alpha = 0.05f),
            ownBubble = Color(0xFF047857),
            ownText = Color.White,
            peerBubble = Color(0xFF193026),
            peerText = Color(0xFFECFDF5),
            accent = Color(0xFF34D399)
        )
    } else {
        ChatThemePalette(
            backgroundTop = Color(0xFFF1FDF7),
            backgroundBottom = Color(0xFFE3FAEE),
            glowPrimary = Color(0xFF059669),
            glowSecondary = Color(0xFF65A30D),
            motifTint = Color(0xFF059669).copy(alpha = 0.05f),
            ownBubble = Color(0xFF059669),
            ownText = Color.White,
            peerBubble = Color.White,
            peerText = Color(0xFF0F2119),
            accent = Color(0xFF059669)
        )
    }

    ChatTheme.OBSIDIAN_GOLD -> ChatThemePalette(
        backgroundTop = Color(0xFF12100E),
        backgroundBottom = Color(0xFF1D1914),
        glowPrimary = Color(0xFFF59E0B),
        glowSecondary = Color(0xFFE7D996),
        motifTint = Color(0xFFF59E0B).copy(alpha = 0.05f),
        ownBubble = Color(0xFFB45309),
        ownText = Color.White,
        peerBubble = Color(0xFF28231D),
        peerText = Color(0xFFFAF6EE),
        accent = Color(0xFFF59E0B)
    )
}
