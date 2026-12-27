package com.jchuang1977.numbertrail.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.jchuang1977.numbertrail.domain.model.BoardThemeId

// Warm Parchment (Light) Material 3 Tokens
val LightBackground = Color(0xFFF6F4EE)
val LightSurface = Color(0xFFFDFBF7)
val LightSurfaceVariant = Color(0xFFEAE4D7)
val LightPrimary = Color(0xFF0F766E)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFCCFBF1)
val LightOnPrimaryContainer = Color(0xFF042F2E)
val LightSecondary = Color(0xFF0369A1)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFE0F2FE)
val LightOnSecondaryContainer = Color(0xFF082F49)
val LightTertiary = Color(0xFFD97706)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFFEF3C7)
val LightOnTertiaryContainer = Color(0xFF451A03)
val LightOnBackground = Color(0xFF182226)
val LightOnSurface = Color(0xFF182226)
val LightOnSurfaceVariant = Color(0xFF526066)
val LightOutline = Color(0xFFC5BEB0)
val LightOutlineVariant = Color(0xFFDFD9CC)
val LightError = Color(0xFFDC2626)
val LightErrorContainer = Color(0xFFFEE2E2)
val LightOnErrorContainer = Color(0xFF7F1D1D)

// Obsidian Jade (Dark) Material 3 Tokens
val DarkBackground = Color(0xFF0B1117)
val DarkSurface = Color(0xFF121C24)
val DarkSurfaceVariant = Color(0xFF1A2833)
val DarkPrimary = Color(0xFF2DD4BF)
val DarkOnPrimary = Color(0xFF042F2E)
val DarkPrimaryContainer = Color(0xFF115E59)
val DarkOnPrimaryContainer = Color(0xFFCCFBF1)
val DarkSecondary = Color(0xFF38BDF8)
val DarkOnSecondary = Color(0xFF082F49)
val DarkSecondaryContainer = Color(0xFF0C4A6E)
val DarkOnSecondaryContainer = Color(0xFFE0F2FE)
val DarkTertiary = Color(0xFFFBBF24)
val DarkOnTertiary = Color(0xFF451A03)
val DarkTertiaryContainer = Color(0xFF78350F)
val DarkOnTertiaryContainer = Color(0xFFFEF3C7)
val DarkOnBackground = Color(0xFFF1F5F9)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF334756)
val DarkOutlineVariant = Color(0xFF21323F)
val DarkError = Color(0xFFF87171)
val DarkErrorContainer = Color(0xFF7F1D1D)
val DarkOnErrorContainer = Color(0xFFFEE2E2)

val StreakFlameStart = Color(0xFFEA580C)
val StreakFlameEnd = Color(0xFFF59E0B)
val CrownGold = Color(0xFFEAB308)
val ShieldBlue = Color(0xFF0284C7)

@Immutable
data class BoardPalette(
    val trayBackground: Color,
    val trayBorder: Color,
    val cellFill: Color,
    val cellGridStroke: Color,
    val trailStart: Color,
    val trailEnd: Color,
    val trailHeadGlow: Color,
    val nodeVisitedBg: Color,
    val nodeVisitedText: Color,
    val nodeUnvisitedBg: Color,
    val nodeUnvisitedBorder: Color,
    val nodeUnvisitedText: Color,
    val wallColor: Color,
    val arrowBg: Color,
    val arrowStroke: Color,
    val portalAColor: Color,
    val portalBColor: Color,
    val blindFrostBg: Color,
    val blindFrostText: Color,
    val hintGlow: Color,
    val rejectFlash: Color
)

fun boardPaletteFor(themeId: BoardThemeId, darkTheme: Boolean): BoardPalette = when (themeId) {
    BoardThemeId.DEFAULT -> if (!darkTheme) {
        BoardPalette(
            trayBackground = Color(0xFFE8E2D4),
            trayBorder = Color(0xFFD2C9B7),
            cellFill = Color(0xFFF7F4EC),
            cellGridStroke = Color(0xFFDCD5C5),
            trailStart = Color(0xFF0F766E),
            trailEnd = Color(0xFF0891B2),
            trailHeadGlow = Color(0x5506B6D4),
            nodeVisitedBg = Color(0xFF115E59),
            nodeVisitedText = Color(0xFFFFFFFF),
            nodeUnvisitedBg = Color(0xFFFFFFFF),
            nodeUnvisitedBorder = Color(0xFF0F766E),
            nodeUnvisitedText = Color(0xFF0F172A),
            wallColor = Color(0xFF2E3B46),
            arrowBg = Color(0xFFFEF3C7),
            arrowStroke = Color(0xFFD97706),
            portalAColor = Color(0xFF7C3AED),
            portalBColor = Color(0xFFE11D48),
            blindFrostBg = Color(0xFF475569),
            blindFrostText = Color(0xFFF8FAFC),
            hintGlow = Color(0xFFF59E0B),
            rejectFlash = Color(0xFFEF4444)
        )
    } else {
        BoardPalette(
            trayBackground = Color(0xFF0F1A22),
            trayBorder = Color(0xFF213644),
            cellFill = Color(0xFF16242E),
            cellGridStroke = Color(0xFF233847),
            trailStart = Color(0xFF14B8A6),
            trailEnd = Color(0xFF38BDF8),
            trailHeadGlow = Color(0x665EEAD4),
            nodeVisitedBg = Color(0xFF0F766E),
            nodeVisitedText = Color(0xFFF8FAFC),
            nodeUnvisitedBg = Color(0xFF1E2E3B),
            nodeUnvisitedBorder = Color(0xFF2DD4BF),
            nodeUnvisitedText = Color(0xFFF1F5F9),
            wallColor = Color(0xFFCBD5E1),
            arrowBg = Color(0xFF451A03),
            arrowStroke = Color(0xFFFBBF24),
            portalAColor = Color(0xFFC084FC),
            portalBColor = Color(0xFFFB7185),
            blindFrostBg = Color(0xFF334155),
            blindFrostText = Color(0xFFE2E8F0),
            hintGlow = Color(0xFFFBBF24),
            rejectFlash = Color(0xFFF87171)
        )
    }

    BoardThemeId.BLUEPRINT -> BoardPalette(
        trayBackground = Color(0xFF0D2240),
        trayBorder = Color(0xFF254E85),
        cellFill = Color(0xFF122C52),
        cellGridStroke = Color(0xFF1F4578),
        trailStart = Color(0xFF38BDF8),
        trailEnd = Color(0xFFE0F2FE),
        trailHeadGlow = Color(0x667DD3FC),
        nodeVisitedBg = Color(0xFF0284C7),
        nodeVisitedText = Color(0xFFFFFFFF),
        nodeUnvisitedBg = Color(0xFF183866),
        nodeUnvisitedBorder = Color(0xFF7DD3FC),
        nodeUnvisitedText = Color(0xFFF0F9FF),
        wallColor = Color(0xFFF8FAFC),
        arrowBg = Color(0xFF1E3A5F),
        arrowStroke = Color(0xFFFDE047),
        portalAColor = Color(0xFFF472B6),
        portalBColor = Color(0xFF34D399),
        blindFrostBg = Color(0xFF1E3A8A),
        blindFrostText = Color(0xFFDBEAFE),
        hintGlow = Color(0xFFFDE047),
        rejectFlash = Color(0xFFFB7185)
    )

    BoardThemeId.TERRACOTTA -> if (!darkTheme) {
        BoardPalette(
            trayBackground = Color(0xFFECD8CB),
            trayBorder = Color(0xFFD5B49F),
            cellFill = Color(0xFFFAF2EC),
            cellGridStroke = Color(0xFFE3C9B7),
            trailStart = Color(0xFFC2410C),
            trailEnd = Color(0xFFD97706),
            trailHeadGlow = Color(0x55F59E0B),
            nodeVisitedBg = Color(0xFF9A3412),
            nodeVisitedText = Color(0xFFFFFFFF),
            nodeUnvisitedBg = Color(0xFFFFFFFF),
            nodeUnvisitedBorder = Color(0xFFC2410C),
            nodeUnvisitedText = Color(0xFF431407),
            wallColor = Color(0xFF44271B),
            arrowBg = Color(0xFFCCFBF1),
            arrowStroke = Color(0xFF0F766E),
            portalAColor = Color(0xFF4F46E5),
            portalBColor = Color(0xFF0D9488),
            blindFrostBg = Color(0xFF57423B),
            blindFrostText = Color(0xFFFAF2EC),
            hintGlow = Color(0xFF0D9488),
            rejectFlash = Color(0xFFDC2626)
        )
    } else {
        BoardPalette(
            trayBackground = Color(0xFF211411),
            trayBorder = Color(0xFF4A2B22),
            cellFill = Color(0xFF2B1B17),
            cellGridStroke = Color(0xFF422820),
            trailStart = Color(0xFFFB923C),
            trailEnd = Color(0xFFFBBF24),
            trailHeadGlow = Color(0x66FDBA74),
            nodeVisitedBg = Color(0xFFC2410C),
            nodeVisitedText = Color(0xFFFFF7ED),
            nodeUnvisitedBg = Color(0xFF3A231C),
            nodeUnvisitedBorder = Color(0xFFFB923C),
            nodeUnvisitedText = Color(0xFFFFEDD5),
            wallColor = Color(0xFFE7D3C5),
            arrowBg = Color(0xFF134E4A),
            arrowStroke = Color(0xFF5EEAD4),
            portalAColor = Color(0xFF818CF8),
            portalBColor = Color(0xFF2DD4BF),
            blindFrostBg = Color(0xFF4B322A),
            blindFrostText = Color(0xFFFFEDD5),
            hintGlow = Color(0xFF5EEAD4),
            rejectFlash = Color(0xFFF87171)
        )
    }

    BoardThemeId.AURORA -> BoardPalette(
        trayBackground = Color(0xFF0D0F1D),
        trayBorder = Color(0xFF2A2F52),
        cellFill = Color(0xFF14182D),
        cellGridStroke = Color(0xFF242A4A),
        trailStart = Color(0xFF10B981),
        trailEnd = Color(0xFFA855F7),
        trailHeadGlow = Color(0x66C084FC),
        nodeVisitedBg = Color(0xFF6D28D9),
        nodeVisitedText = Color(0xFFFFFFFF),
        nodeUnvisitedBg = Color(0xFF1D2240),
        nodeUnvisitedBorder = Color(0xFF34D399),
        nodeUnvisitedText = Color(0xFFF8FAFC),
        wallColor = Color(0xFFE2E8F0),
        arrowBg = Color(0xFF3B2405),
        arrowStroke = Color(0xFFFBBF24),
        portalAColor = Color(0xFF38BDF8),
        portalBColor = Color(0xFFF43F5E),
        blindFrostBg = Color(0xFF2E3458),
        blindFrostText = Color(0xFFE2E8F0),
        hintGlow = Color(0xFFFDE047),
        rejectFlash = Color(0xFFFB7185)
    )
}
