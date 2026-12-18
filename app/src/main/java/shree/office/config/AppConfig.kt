package shree.office.config

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class EditorSettings(
    val fontSizeSp: Float = AppConfig.DEFAULT_FONT_SIZE,
    val fontFamilyIndex: Int = 0,
    val lineSpacingIndex: Int = 1,
    val marginIndex: Int = 1,
    val textColorIndex: Int = 0,
    val highlightColorIndex: Int = 0,
    val isDarkPaper: Boolean = true
)

object AppConfig {
    // App Identity References
    const val APP_NAME = "OmniOffice"
    const val ENGINE_TAG = "AMOLED Glossy • Native C++ Engine"
    const val FILE_EXTENSION = "omni"
    const val AUTHORITY = "shree.office.fileprovider"

    // Performance & History Limits
    const val MAX_UNDO_HISTORY = 50
    const val MIN_CANVAS_HEIGHT_DP = 440

    // Typography Presets
    const val DEFAULT_FONT_SIZE = 16f
    val FONT_SIZES = listOf(12f, 14f, 16f, 18f, 20f, 24f, 28f, 32f)
    val FONT_FAMILIES = listOf(
        "Sans" to FontFamily.SansSerif,
        "Serif" to FontFamily.Serif,
        "Mono" to FontFamily.Monospace
    )

    // Layout Presets (Reference-based)
    val MARGIN_PRESETS = listOf(
        "Narrow" to 12.dp,
        "Normal" to 20.dp,
        "Wide" to 30.dp
    )

    val LINE_SPACING_PRESETS = listOf(
        "Compact" to 1.15f,
        "Normal" to 1.40f,
        "Relaxed" to 1.80f
    )

    // Color Palettes (Reference-based)
    val TEXT_COLORS = listOf(
        "Adaptive" to Color.White,
        "Cyan" to Color(0xFF00E5FF),
        "Crimson" to Color(0xFFFF5252),
        "Emerald" to Color(0xFF69F0AE),
        "Amber" to Color(0xFFFFD740)
    )

    val HIGHLIGHT_COLORS = listOf(
        "None" to Color.Transparent,
        "Violet Glow" to Color(0x667C4DFF),
        "Cyan Glow" to Color(0x4D00E5FF),
        "Gold Glow" to Color(0x4DFFD740)
    )

    // Quick Snippets
    const val DIVIDER_SNIPPET = "\n────────────────────────\n"
    const val PAGE_BREAK_SNIPPET = "\n\n══════ PAGE BREAK ══════\n\n"
    const val QUOTE_SNIPPET = "\n“Enter quote text here...”\n"
    const val LINK_SNIPPET = "[Link Title](https://example.com)"
    const val COMMENT_SNIPPET = " [Comment: ] "

    // PDF Export Reference Dimensions (A4 Standard)
    const val PDF_PAGE_WIDTH = 595
    const val PDF_PAGE_HEIGHT = 842
    const val PDF_MARGIN_X = 40f
    const val PDF_START_Y = 50f
    const val PDF_LINE_STEP = 18f
    const val PDF_MAX_Y = 800f
}
