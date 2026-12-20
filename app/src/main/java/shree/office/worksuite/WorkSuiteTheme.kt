package shree.office.worksuite

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

// Crisp desktop WorkSuite color tokens matching the reference light Office aesthetic
@Immutable
data class WsPalette(
    val isDark: Boolean = false,
    // Chrome & ribbon surfaces
    val chromeBg: Color = Color(0xFFF3F4F6),
    val ribbonBg: Color = Color(0xFFFFFFFF),
    val ribbonBorder: Color = Color(0xFFE5E7EB),
    val activeTabBg: Color = Color(0xFFE5E7EB),
    val surfaceBg: Color = Color(0xFFFFFFFF),
    val elevatedBg: Color = Color(0xFFFFFFFF),
    val divider: Color = Color(0xFFE5E7EB),
    val strongDivider: Color = Color(0xFFD1D5DB),
    // Grid
    val gridBg: Color = Color(0xFFFFFFFF),
    val gridHeaderBg: Color = Color(0xFFF8F9FA),
    val gridHeaderSelectedBg: Color = Color(0xFFE8F5E9),
    val gridLine: Color = Color(0xFFE5E7EB),
    // Text & icons
    val textPrimary: Color = Color(0xFF1F2937),
    val textSecondary: Color = Color(0xFF4B5563),
    val textMuted: Color = Color(0xFF6B7280),
    val iconTint: Color = Color(0xFF374151),
    val iconMuted: Color = Color(0xFF9CA3AF),
    val hoverBg: Color = Color(0xFFF3F4F6),
    val inputBg: Color = Color(0xFFFFFFFF),
    val inputBorder: Color = Color(0xFFD1D5DB),
    // Brand accents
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

val LightWsPalette = WsPalette(isDark = false)

val DarkWsPalette = WsPalette(
    isDark = true,
    chromeBg = Color(0xFF181A1F),
    ribbonBg = Color(0xFF22252B),
    ribbonBorder = Color(0xFF31353D),
    activeTabBg = Color(0xFF31353D),
    surfaceBg = Color(0xFF1C1E24),
    elevatedBg = Color(0xFF262930),
    divider = Color(0xFF31353D),
    strongDivider = Color(0xFF3F444E),
    gridBg = Color(0xFF1A1C21),
    gridHeaderBg = Color(0xFF23262D),
    gridHeaderSelectedBg = Color(0xFF1A3A2A),
    gridLine = Color(0xFF2E323A),
    textPrimary = Color(0xFFF3F4F6),
    textSecondary = Color(0xFFD1D5DB),
    textMuted = Color(0xFF9CA3AF),
    iconTint = Color(0xFFE5E7EB),
    iconMuted = Color(0xFF6B7280),
    hoverBg = Color(0xFF2E323A),
    inputBg = Color(0xFF1A1C21),
    inputBorder = Color(0xFF3F444E),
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
    statusBarBg = Color(0xFF181A1F)
)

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
