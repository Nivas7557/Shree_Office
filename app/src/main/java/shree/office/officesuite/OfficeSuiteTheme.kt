package shree.office.officesuite

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import shree.office.ui.theme.CrystalPaletteTokens

// Crisp OfficeSuite color tokens dynamically driven by Light, Dark, and Glossy Polymorphic themes
@Immutable
data class WsPalette(
    val isDark: Boolean = false,
    val isGlossy: Boolean = false,
    // Chrome & ribbon surfaces
    val chromeBg: Color = Color(0xFFF3F4F6),
    val chromeBrush: Brush = Brush.verticalGradient(listOf(Color(0xFFF3F4F6), Color(0xFFECEFF3))),
    val ribbonBg: Color = Color(0xFFFFFFFF),
    val ribbonBrush: Brush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFFFFFF))),
    val ribbonBorder: Color = Color(0xFFE5E7EB),
    val activeTabBg: Color = Color(0xFFE5E7EB),
    val surfaceBg: Color = Color(0xFFFFFFFF),
    val elevatedBg: Color = Color(0xFFFFFFFF),
    val glassPopoverBg: Color = Color(0xF7FFFFFF),
    val glassRimColor: Color = Color(0x4594A3B8),
    val divider: Color = Color(0xFFE5E7EB),
    val strongDivider: Color = Color(0xFFD1D5DB),
    // Grid workspace paper tokens (kept crisp readable paper independent of chrome Dark Mode)
    val gridBg: Color = Color(0xFFFFFFFF),
    val gridHeaderBg: Color = Color(0xFFF3F4F6),
    val gridHeaderSelectedBg: Color = Color(0x0E107C41),
    val gridLine: Color = Color(0xFFE2E8F0),
    val gridTextPrimary: Color = Color(0xFF111827),
    val gridTextSecondary: Color = Color(0xFF475569),
    val selectionTint: Color = Color(0x0F107C41),
    // Text & icons
    val textPrimary: Color = Color(0xFF1F2937),
    val textSecondary: Color = Color(0xFF4B5563),
    val textMuted: Color = Color(0xFF6B7280),
    val iconTint: Color = Color(0xFF374151),
    val iconMuted: Color = Color(0xFF9CA3AF),
    val hoverBg: Color = Color(0xFFF3F4F6),
    val inputBg: Color = Color(0xFFFFFFFF),
    val inputBorder: Color = Color(0xFFD1D5DB),
    // Brand & theme accents
    val themeAccent: Color = Color(0xFF107C41),
    val sheetsGreen: Color = Color(0xFF107C41),
    val sheetsSidebar: Color = Color(0xFF185C37),
    val sheetsPillBg: Color = Color(0xFFE6F4EA),
    val writerBlue: Color = Color(0xFF2563EB),
    val writerSidebar: Color = Color(0xFF2855C8),
    val writerPillBg: Color = Color(0xFFE8F0FE),
    val slidesOrange: Color = Color(0xFFD24726),
    val slidesSidebar: Color = Color(0xFFC43E1C),
    val slidesPillBg: Color = Color(0xFFFCE8E6),
    val accentBlue: Color = Color(0xFF2563EB),
    val dangerRed: Color = Color(0xFFDC2626),
    val warnAmber: Color = Color(0xFFD97706),
    val statusBarBg: Color = Color(0xFFF8F9FA)
)

val LightWsPalette = WsPalette(isDark = false, isGlossy = false)

val DarkWsPalette = WsPalette(
    isDark = true,
    isGlossy = false,
    chromeBg = Color(0xFF161920),
    chromeBrush = Brush.verticalGradient(listOf(Color(0xFF161920), Color(0xFF12151B))),
    ribbonBg = Color(0xFF1E222B),
    ribbonBrush = Brush.verticalGradient(listOf(Color(0xFF1E222B), Color(0xFF1B1F27))),
    ribbonBorder = Color(0xFF2D3340),
    activeTabBg = Color(0xFF2C3240),
    surfaceBg = Color(0xFF1A1D25),
    elevatedBg = Color(0xFF222630),
    glassPopoverBg = Color(0xF5141B29),
    glassRimColor = Color(0x3DFFFFFF),
    divider = Color(0xFF2B303C),
    strongDivider = Color(0xFF3C4352),
    gridBg = Color(0xFFFFFFFF),
    gridHeaderBg = Color(0xFFF1F5F9),
    gridHeaderSelectedBg = Color(0x12107C41),
    gridLine = Color(0xFFE2E8F0),
    gridTextPrimary = Color(0xFF111827),
    gridTextSecondary = Color(0xFF475569),
    selectionTint = Color(0x14107C41),
    textPrimary = Color(0xFFF3F4F6),
    textSecondary = Color(0xFFD1D5DB),
    textMuted = Color(0xFF9CA3AF),
    iconTint = Color(0xFFE5E7EB),
    iconMuted = Color(0xFF6B7280),
    hoverBg = Color(0xFF282E3A),
    inputBg = Color(0xFF15181F),
    inputBorder = Color(0xFF3A4150),
    themeAccent = Color(0xFF38BDF8),
    sheetsGreen = Color(0xFF22C55E),
    sheetsSidebar = Color(0xFF14532D),
    sheetsPillBg = Color(0xFF163A26),
    writerBlue = Color(0xFF60A5FA),
    writerSidebar = Color(0xFF1E3A8A),
    writerPillBg = Color(0xFF172554),
    slidesOrange = Color(0xFFFB923C),
    slidesSidebar = Color(0xFF9A3412),
    slidesPillBg = Color(0xFF431407),
    accentBlue = Color(0xFF60A5FA),
    statusBarBg = Color(0xFF161920)
)

// Builds a OfficeSuite palette seamlessly synced with Shree Office's Light / Dark / Glossy Polymorphic settings
fun wsPaletteFromCrystal(
    crystal: CrystalPaletteTokens,
    selectionTintPct: Int = 7
): WsPalette {
    val isDark = crystal.isDark
    val glossy = crystal.glossyPolymorphic
    val accent = crystal.accent
    val stops = crystal.palette.swatchStops
    val startTint = stops.firstOrNull() ?: accent
    val endTint = stops.lastOrNull() ?: accent
    val tintAlpha = selectionTintPct.coerceIn(1, 30) / 100f
    val headerSelectedAlpha = (tintAlpha * 1.15f).coerceIn(0.02f, 0.34f)

    if (!glossy) {
        return if (isDark) {
            val chromeTop = lerp(DarkWsPalette.chromeBg, startTint, 0.16f)
            val chromeBot = lerp(DarkWsPalette.chromeBg, endTint, 0.12f)
            val ribbonTop = lerp(DarkWsPalette.ribbonBg, startTint, 0.14f)
            val ribbonBot = lerp(DarkWsPalette.ribbonBg, endTint, 0.10f)
            DarkWsPalette.copy(
                themeAccent = accent,
                chromeBg = chromeTop,
                chromeBrush = Brush.horizontalGradient(listOf(chromeTop, chromeBot)),
                ribbonBg = ribbonTop,
                ribbonBrush = Brush.verticalGradient(listOf(ribbonTop, ribbonBot)),
                ribbonBorder = lerp(DarkWsPalette.ribbonBorder, accent, 0.24f),
                activeTabBg = accent.copy(alpha = 0.22f),
                surfaceBg = lerp(DarkWsPalette.surfaceBg, startTint, 0.10f),
                elevatedBg = lerp(DarkWsPalette.elevatedBg, startTint, 0.14f),
                glassPopoverBg = crystal.glassPopoverBg,
                glassRimColor = crystal.glassRimColor,
                gridHeaderSelectedBg = accent.copy(alpha = headerSelectedAlpha),
                selectionTint = accent.copy(alpha = tintAlpha),
                inputBorder = lerp(DarkWsPalette.inputBorder, accent, 0.24f),
                sheetsPillBg = accent.copy(alpha = 0.22f),
                statusBarBg = chromeBot
            )
        } else {
            val chromeTop = lerp(LightWsPalette.chromeBg, startTint, 0.10f)
            val chromeBot = lerp(LightWsPalette.chromeBg, endTint, 0.08f)
            val ribbonTop = lerp(Color.White, startTint, 0.05f)
            val ribbonBot = lerp(Color.White, endTint, 0.07f)
            LightWsPalette.copy(
                themeAccent = accent,
                chromeBg = chromeTop,
                chromeBrush = Brush.horizontalGradient(listOf(chromeTop, chromeBot)),
                ribbonBg = ribbonTop,
                ribbonBrush = Brush.verticalGradient(listOf(ribbonTop, ribbonBot)),
                ribbonBorder = lerp(LightWsPalette.ribbonBorder, accent, 0.22f),
                activeTabBg = accent.copy(alpha = 0.14f),
                elevatedBg = lerp(Color.White, startTint, 0.04f),
                glassPopoverBg = crystal.glassPopoverBg,
                glassRimColor = crystal.glassRimColor,
                gridHeaderSelectedBg = accent.copy(alpha = headerSelectedAlpha),
                selectionTint = accent.copy(alpha = tintAlpha),
                inputBorder = lerp(LightWsPalette.inputBorder, accent, 0.24f),
                sheetsPillBg = accent.copy(alpha = 0.13f),
                statusBarBg = chromeBot
            )
        }
    }

    return if (isDark) {
        val chromeTop = lerp(Color(0xFF111827), startTint, 0.28f)
        val chromeBot = lerp(Color(0xFF0E1420), endTint, 0.22f)
        val ribbonTop = lerp(Color(0xFF1A2233), startTint, 0.22f).copy(alpha = 0.90f)
        val ribbonBot = lerp(Color(0xFF141B29), endTint, 0.16f).copy(alpha = 0.94f)
        val border = lerp(Color.White.copy(alpha = 0.16f), accent, 0.24f)
        DarkWsPalette.copy(
            isGlossy = true,
            themeAccent = accent,
            chromeBg = chromeTop,
            chromeBrush = Brush.horizontalGradient(listOf(chromeTop, chromeBot)),
            ribbonBg = ribbonTop,
            ribbonBrush = Brush.verticalGradient(listOf(ribbonTop, ribbonBot)),
            ribbonBorder = border,
            activeTabBg = accent.copy(alpha = 0.26f),
            surfaceBg = lerp(Color(0xFF121826), startTint, 0.22f),
            elevatedBg = lerp(Color(0xFF161F30), startTint, 0.24f).copy(alpha = 0.96f),
            glassPopoverBg = crystal.glassPopoverBg,
            glassRimColor = crystal.glassRimColor,
            divider = Color.White.copy(alpha = 0.11f),
            strongDivider = Color.White.copy(alpha = 0.20f),
            gridBg = Color(0xFFFFFFFF),
            gridHeaderBg = lerp(Color(0xFFF1F5F9), startTint, 0.05f),
            gridHeaderSelectedBg = accent.copy(alpha = headerSelectedAlpha),
            gridLine = Color(0xFFE2E8F0),
            gridTextPrimary = Color(0xFF111827),
            gridTextSecondary = Color(0xFF475569),
            selectionTint = accent.copy(alpha = tintAlpha),
            inputBg = lerp(Color(0xFF101827), startTint, 0.18f).copy(alpha = 0.88f),
            inputBorder = lerp(Color.White.copy(alpha = 0.18f), accent, 0.28f),
            sheetsPillBg = accent.copy(alpha = 0.24f),
            statusBarBg = chromeBot
        )
    } else {
        val chromeTop = lerp(Color(0xFFF1F5F9), startTint, 0.15f)
        val chromeBot = lerp(Color(0xFFEEF2F7), endTint, 0.10f)
        val ribbonTop = Color.White.copy(alpha = 0.90f)
        val ribbonBot = lerp(Color.White, endTint, 0.08f).copy(alpha = 0.92f)
        val border = lerp(Color(0xFFCBD5E1), accent, 0.24f).copy(alpha = 0.76f)
        LightWsPalette.copy(
            isGlossy = true,
            themeAccent = accent,
            chromeBg = chromeTop,
            chromeBrush = Brush.horizontalGradient(listOf(chromeTop, chromeBot)),
            ribbonBg = ribbonTop,
            ribbonBrush = Brush.verticalGradient(listOf(ribbonTop, ribbonBot)),
            ribbonBorder = border,
            activeTabBg = accent.copy(alpha = 0.16f),
            surfaceBg = lerp(Color(0xFFF8FAFC), startTint, 0.07f),
            elevatedBg = Color.White.copy(alpha = 0.98f),
            glassPopoverBg = crystal.glassPopoverBg,
            glassRimColor = crystal.glassRimColor,
            divider = lerp(Color(0xFFE2E8F0), accent, 0.14f),
            strongDivider = lerp(Color(0xFFCBD5E1), accent, 0.18f),
            gridBg = Color(0xFFFFFFFF),
            gridHeaderBg = lerp(Color(0xFFF8FAFC), startTint, 0.06f),
            gridHeaderSelectedBg = accent.copy(alpha = headerSelectedAlpha),
            gridLine = Color(0xFFE5E7EB),
            selectionTint = accent.copy(alpha = tintAlpha),
            inputBg = Color.White.copy(alpha = 0.92f),
            inputBorder = lerp(Color(0xFFD1D5DB), accent, 0.26f),
            sheetsPillBg = accent.copy(alpha = 0.15f),
            statusBarBg = chromeBot
        )
    }
}

val LocalWsPalette = compositionLocalOf { LightWsPalette }

data class WsColorThemePreset(
    val name: String,
    val colors: List<Color>
)

val WsOfficeColorThemes = listOf(
    WsColorThemePreset("Craft", listOf(Color(0xFF2B579A), Color(0xFF107C41), Color(0xFFD24726), Color(0xFF7030A0))),
    WsColorThemePreset("Slate", listOf(Color(0xFF334155), Color(0xFF475569), Color(0xFF64748B), Color(0xFF94A3B8))),
    WsColorThemePreset("Meadow", listOf(Color(0xFF15803D), Color(0xFF65A30D), Color(0xFF0D9488), Color(0xFFCA8A04))),
    WsColorThemePreset("Ember", listOf(Color(0xFFB91C1C), Color(0xFFEA580C), Color(0xFFD97706), Color(0xFF7C2D12))),
    WsColorThemePreset("Ocean", listOf(Color(0xFF0369A1), Color(0xFF0284C7), Color(0xFF0891B2), Color(0xFF4F46E5))),
    WsColorThemePreset("Orchid", listOf(Color(0xFF7E22CE), Color(0xFFC026D3), Color(0xFFDB2777), Color(0xFF4338CA))),
    WsColorThemePreset("Graphite", listOf(Color(0xFF18181B), Color(0xFF3F3F46), Color(0xFF71717A), Color(0xFFA1A1AA)))
)

val WsPaperSizes = listOf(
    "Letter",
    "Legal",
    "Tabloid",
    "Executive",
    "A3",
    "A4",
    "A5",
    "A6",
    "B4",
    "B5",
    "B6",
    "Japanese Postcard",
    "Japanese Double Postcard",
    "Japanese Envelope #3",
    "Japanese Envelope #4",
    "Japanese Envelope Kaku #2",
    "Japanese Envelope Kaku #3",
    "B4 (ISO)",
    "B5 (ISO)",
    "B6 (ISO)"
)

val WsFontFamilies = listOf(
    "Calibri",
    "Arial",
    "Carlito",
    "Lato",
    "Open Sans",
    "Roboto",
    "Times New Roman",
    "Georgia",
    "Courier New",
    "JetBrains Mono"
)

val WsFontSizes = listOf(8, 9, 10, 11, 12, 14, 16, 18, 20, 22, 24, 28, 32, 36, 48, 72)
