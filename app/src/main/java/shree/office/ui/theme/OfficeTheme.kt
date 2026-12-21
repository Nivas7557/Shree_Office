package shree.office.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.R

// Bundled local Google Font families installed into res/font/
val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val MerriweatherFamily = FontFamily(
    Font(R.font.merriweather, FontWeight.Normal),
    Font(R.font.merriweather, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

val CarlitoFamily = FontFamily(
    Font(R.font.carlito, FontWeight.Normal),
    Font(R.font.carlito, FontWeight.Medium),
    Font(R.font.carlito, FontWeight.SemiBold),
    Font(R.font.carlito, FontWeight.Bold)
)

val CaladeaFamily = FontFamily(
    Font(R.font.caladea, FontWeight.Normal),
    Font(R.font.caladea, FontWeight.Bold)
)

val ArimoFamily = FontFamily(
    Font(R.font.arimo, FontWeight.Normal),
    Font(R.font.arimo, FontWeight.Bold)
)

val TinosFamily = FontFamily(
    Font(R.font.tinos, FontWeight.Normal),
    Font(R.font.tinos, FontWeight.Bold)
)

val OpenSansFamily = FontFamily(
    Font(R.font.open_sans, FontWeight.Normal),
    Font(R.font.open_sans, FontWeight.Medium),
    Font(R.font.open_sans, FontWeight.SemiBold),
    Font(R.font.open_sans, FontWeight.Bold)
)

val RobotoFamily = FontFamily(
    Font(R.font.roboto, FontWeight.Normal),
    Font(R.font.roboto, FontWeight.Medium),
    Font(R.font.roboto, FontWeight.Bold)
)

val LatoFamily = FontFamily(
    Font(R.font.lato, FontWeight.Normal),
    Font(R.font.lato, FontWeight.Medium),
    Font(R.font.lato, FontWeight.Bold)
)

// 8 curated high-contrast theme palettes: 4 Solid + 4 Gradient
enum class AppThemePalette(
    val label: String,
    val isGradient: Boolean,
    val previewColorsDark: List<Color>,
    val previewColorsLight: List<Color>,
    val accentDark: Color,
    val accentLight: Color,
    val swatchStops: List<Color>
) {
    // --- 4 Solid Crystal Palettes ---
    EMERALD_GLASS(
        label = "Emerald",
        isGradient = false,
        previewColorsDark = listOf(Color(0xFF0A1412), Color(0xFF10B981)),
        previewColorsLight = listOf(Color(0xFFF1F9F6), Color(0xFF059669)),
        accentDark = Color(0xFF34D399),
        accentLight = Color(0xFF047857),
        swatchStops = listOf(Color(0xFF10B981), Color(0xFF047857))
    ),
    SAPPHIRE_BLUE(
        label = "Sapphire",
        isGradient = false,
        previewColorsDark = listOf(Color(0xFF0A101D), Color(0xFF38BDF8)),
        previewColorsLight = listOf(Color(0xFFF2F6FC), Color(0xFF2563EB)),
        accentDark = Color(0xFF38BDF8),
        accentLight = Color(0xFF1D4ED8),
        swatchStops = listOf(Color(0xFF38BDF8), Color(0xFF1D4ED8))
    ),
    ROYAL_VIOLET(
        label = "Violet",
        isGradient = false,
        previewColorsDark = listOf(Color(0xFF110C1D), Color(0xFFA78BFA)),
        previewColorsLight = listOf(Color(0xFFF6F3FD), Color(0xFF7C3AED)),
        accentDark = Color(0xFFA78BFA),
        accentLight = Color(0xFF6D28D9),
        swatchStops = listOf(Color(0xFFA78BFA), Color(0xFF6D28D9))
    ),
    AMBER_ROSE(
        label = "Amber Rose",
        isGradient = false,
        previewColorsDark = listOf(Color(0xFF160E0F), Color(0xFFFB923C)),
        previewColorsLight = listOf(Color(0xFFFDF5F3), Color(0xFFEA580C)),
        accentDark = Color(0xFFFB923C),
        accentLight = Color(0xFFC2410C),
        swatchStops = listOf(Color(0xFFFB923C), Color(0xFFC2410C))
    ),

    // --- 4 Fresh Modern Gradient Crystal Palettes ---
    AURORA_MIST(
        label = "Aurora Borealis",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF061C1B), Color(0xFF0A2438), Color(0xFF1A1238)),
        previewColorsLight = listOf(Color(0xFFE0FBF3), Color(0xFFE6F2FF), Color(0xFFF2EBFF)),
        accentDark = Color(0xFF2EE6C5),
        accentLight = Color(0xFF0D7A6E),
        swatchStops = listOf(Color(0xFF10D9B5), Color(0xFF3B82F6), Color(0xFF8B5CF6))
    ),
    OCEAN_TWILIGHT(
        label = "Deep Lagoon",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF051829), Color(0xFF0B2942), Color(0xFF0E1730)),
        previewColorsLight = listOf(Color(0xFFDCF3FF), Color(0xFFE6F0FF), Color(0xFFE8EDFC)),
        accentDark = Color(0xFF38BDF8),
        accentLight = Color(0xFF0369A1),
        swatchStops = listOf(Color(0xFF06B6D4), Color(0xFF2563EB), Color(0xFF3730A3))
    ),
    SUNSET_PRISM(
        label = "Solar Coral",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF241016), Color(0xFF23132E), Color(0xFF121024)),
        previewColorsLight = listOf(Color(0xFFFFEAE2), Color(0xFFFEEAF4), Color(0xFFF1EBFE)),
        accentDark = Color(0xFFFF7A90),
        accentLight = Color(0xFFC81E4C),
        swatchStops = listOf(Color(0xFFFB923C), Color(0xFFF43F5E), Color(0xFF9333EA))
    ),
    COSMIC_MINT(
        label = "Jade Horizon",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF061E19), Color(0xFF0B262B), Color(0xFF141833)),
        previewColorsLight = listOf(Color(0xFFDDFBEA), Color(0xFFE2F7F6), Color(0xFFECEFFD)),
        accentDark = Color(0xFF4ADE80),
        accentLight = Color(0xFF047857),
        swatchStops = listOf(Color(0xFF22C55E), Color(0xFF06B6D4), Color(0xFF4F46E5))
    );

    companion object {
        val SOLIDS: List<AppThemePalette> = entries.filter { !it.isGradient }
        val GRADIENTS: List<AppThemePalette> = entries.filter { it.isGradient }

        fun fromId(id: String?): AppThemePalette =
            entries.find { it.name.equals(id, ignoreCase = true) } ?: AURORA_MIST
    }
}

// 3 top-level appearance modes: crisp Light, calm obsidian Dark, and Custom Glossy Polymorphic glass
enum class AppThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    GLOSSY("Glossy")
}

// Semantic crystal surface tokens exposed via CompositionLocal with guaranteed text legibility and zero double borders
@Immutable
data class CrystalPaletteTokens(
    val palette: AppThemePalette,
    val isDark: Boolean,
    val glossyPolymorphic: Boolean = true,
    val backgroundBrush: Brush,
    val cardBg: Color,
    val cardElevatedBg: Color,
    val popoverBg: Color,
    val glassPopoverBg: Color,
    val dockBg: Color,
    val hairlineBorder: Color,
    val glassRimColor: Color,
    val specularRim: Brush,
    val cardGradient: Brush,
    val glossTopHighlight: Color,
    val accent: Color
)

val LocalCrystalTheme = staticCompositionLocalOf {
    buildCrystalTokens(AppThemePalette.AURORA_MIST, isDark = true, glossyPolymorphic = true)
}

private fun buildCrystalTokens(
    palette: AppThemePalette,
    isDark: Boolean,
    glossyPolymorphic: Boolean
): CrystalPaletteTokens {
    val accent = if (isDark) palette.accentDark else palette.accentLight
    val bgBrush = when {
        glossyPolymorphic && palette.isGradient -> Brush.verticalGradient(if (isDark) palette.previewColorsDark else palette.previewColorsLight)
        isDark -> Brush.verticalGradient(listOf(Color(0xFF0B0F17), Color(0xFF0F1624)))
        else -> Brush.verticalGradient(listOf(Color(0xFFF3F6FA), Color(0xFFEDF2F7)))
    }

    // Clean tonal fills: matte & calm in Light/Dark, opaque-frosted glass in Glossy Polymorphic to prevent bleed-through
    val cardBg = when {
        isDark && glossyPolymorphic -> Color(0xFF101827).copy(alpha = 0.80f)
        isDark -> Color(0xFF131B2A)
        glossyPolymorphic -> Color.White.copy(alpha = 0.84f)
        else -> Color.White
    }
    val cardElevatedBg = when {
        isDark && glossyPolymorphic -> Color(0xFF162135).copy(alpha = 0.88f)
        isDark -> Color(0xFF192336)
        glossyPolymorphic -> Color.White.copy(alpha = 0.94f)
        else -> Color(0xFFF8FAFC)
    }
    // High-opacity popover and crystal frosted glass tokens preventing underlying grid/text bleed-through
    val popoverBg = if (isDark) Color(0xFF0E1523).copy(alpha = 0.985f) else Color(0xFFFFFFFF).copy(alpha = 0.985f)
    val glassPopoverBg = if (isDark) Color(0xFF0C1322).copy(alpha = 0.975f) else Color(0xFFF8FAFC).copy(alpha = 0.98f)
    val dockBg = when {
        isDark && glossyPolymorphic -> Color(0xFF0D1422).copy(alpha = 0.92f)
        isDark -> Color(0xFF0F1522).copy(alpha = 0.97f)
        glossyPolymorphic -> Color(0xFFF8FAFC).copy(alpha = 0.94f)
        else -> Color(0xFFFFFFFF).copy(alpha = 0.98f)
    }

    val cardGradient = when {
        isDark && glossyPolymorphic -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.03f),
                Color.Black.copy(alpha = 0.16f)
            )
        )
        !isDark && glossyPolymorphic -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.48f),
                Color.White.copy(alpha = 0.12f),
                accent.copy(alpha = 0.06f)
            )
        )
        else -> Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    val hairlineBorder = if (isDark) {
        Color.White.copy(alpha = if (glossyPolymorphic) 0.13f else 0.09f)
    } else {
        Color(0xFF0F172A).copy(alpha = if (glossyPolymorphic) 0.10f else 0.08f)
    }
    val glassRimColor = if (isDark) {
        Color.White.copy(alpha = 0.30f)
    } else {
        Color.White.copy(alpha = 0.88f)
    }

    val specularRim = if (glossyPolymorphic) {
        Brush.linearGradient(
            if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.24f),
                    accent.copy(alpha = 0.18f),
                    Color.White.copy(alpha = 0.08f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.85f),
                    accent.copy(alpha = 0.18f),
                    Color(0xFF0F172A).copy(alpha = 0.08f)
                )
            }
        )
    } else {
        Brush.verticalGradient(listOf(hairlineBorder, hairlineBorder))
    }

    val glossTopHighlight = if (isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.80f)

    return CrystalPaletteTokens(
        palette = palette,
        isDark = isDark,
        glossyPolymorphic = glossyPolymorphic,
        backgroundBrush = bgBrush,
        cardBg = cardBg,
        cardElevatedBg = cardElevatedBg,
        popoverBg = popoverBg,
        glassPopoverBg = glassPopoverBg,
        dockBg = dockBg,
        hairlineBorder = hairlineBorder,
        glassRimColor = glassRimColor,
        specularRim = specularRim,
        cardGradient = cardGradient,
        glossTopHighlight = glossTopHighlight,
        accent = accent
    )
}

// Paints the active solid or flowing gradient crystal backdrop with soft atmospheric ambient glow behind any screen
fun Modifier.crystalBackground(): Modifier = composed {
    val crystal = LocalCrystalTheme.current
    val primaryGlow = crystal.palette.swatchStops.firstOrNull() ?: crystal.accent
    val secondaryGlow = crystal.palette.swatchStops.lastOrNull() ?: crystal.accent
    this
        .background(crystal.backgroundBrush)
        .drawBehind {
            // Subtle ambient radial halo at top-right and bottom-left for spatial depth without reducing legibility
            val topAlpha = when {
                crystal.glossyPolymorphic && crystal.isDark -> 0.16f
                crystal.glossyPolymorphic -> 0.13f
                crystal.isDark -> 0.07f
                else -> 0.06f
            }
            val bottomAlpha = when {
                crystal.glossyPolymorphic && crystal.isDark -> 0.11f
                crystal.glossyPolymorphic -> 0.09f
                else -> 0.03f
            }
            val topRadius = size.maxDimension * 0.62f
            val bottomRadius = size.maxDimension * 0.54f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryGlow.copy(alpha = topAlpha), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.08f),
                    radius = topRadius
                ),
                radius = topRadius,
                center = Offset(size.width * 0.92f, size.height * 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryGlow.copy(alpha = bottomAlpha), Color.Transparent),
                    center = Offset(size.width * 0.10f, size.height * 0.88f),
                    radius = bottomRadius
                ),
                radius = bottomRadius,
                center = Offset(size.width * 0.10f, size.height * 0.88f)
            )
        }
}

// Clean single-border polymorphic surface (NO double inner+outer outlines!)
fun Modifier.glossySurface(
    shape: Shape,
    elevated: Boolean = false,
    accentTint: Color? = null,
    borderWidth: Dp = 0.55.dp
): Modifier = composed {
    val crystal = LocalCrystalTheme.current
    val baseFill = when {
        accentTint != null && crystal.isDark -> lerp(Color(0xFF101827), accentTint, 0.16f).copy(alpha = if (crystal.glossyPolymorphic) 0.72f else 0.94f)
        accentTint != null && !crystal.isDark -> lerp(Color.White, accentTint, 0.08f)
        elevated -> crystal.cardElevatedBg
        else -> crystal.cardBg
    }
    val borderColor = when {
        accentTint != null -> accentTint.copy(alpha = if (crystal.isDark) 0.34f else 0.26f)
        else -> crystal.hairlineBorder
    }

    this
        .clip(shape)
        .background(baseFill)
        .then(if (crystal.glossyPolymorphic) Modifier.background(crystal.cardGradient) else Modifier)
        .border(width = borderWidth, color = borderColor, shape = shape)
}

// Clean crystal glass surface delegating to single-hairline glossySurface
fun Modifier.crystalSurface(
    shape: Shape,
    elevated: Boolean = false,
    accentTint: Color? = null
): Modifier = glossySurface(shape = shape, elevated = elevated, accentTint = accentTint)

// Clean polished jewel pill/button with subtle vertical depth gradient and SINGLE hairline border (zero double stroke)
fun Modifier.glossyPill(
    shape: Shape,
    colors: List<Color>,
    borderColor: Color = Color.White.copy(alpha = 0.24f),
    borderWidth: Dp = 0.55.dp
): Modifier = composed {
    val enriched = remember(colors) {
        if (colors.isEmpty()) listOf(OfficeTokens.DocBlue, Color(0xFF0F2D5C))
        else {
            val top = lerp(colors.first(), Color.White, 0.08f)
            val bottom = lerp(colors.last(), Color.Black, 0.14f)
            if (colors.size == 1) listOf(top, bottom)
            else listOf(top) + colors.subList(1, colors.lastIndex) + listOf(bottom)
        }
    }
    this
        .clip(shape)
        .background(Brush.verticalGradient(enriched))
        .border(width = borderWidth, color = borderColor, shape = shape)
}

// Clean tinted card/tile with SINGLE crisp border (no inner double rectangle)
fun Modifier.crystalAuraSurface(
    shape: Shape,
    accent: Color,
    selected: Boolean = false
): Modifier = composed {
    val crystal = LocalCrystalTheme.current
    val fillBrush = if (crystal.isDark) {
        Brush.verticalGradient(
            listOf(
                lerp(Color(0xFF101827), accent, if (selected) 0.24f else 0.08f).copy(alpha = if (crystal.glossyPolymorphic) 0.78f else 0.96f),
                lerp(Color(0xFF0C1220), accent, if (selected) 0.14f else 0.04f).copy(alpha = if (crystal.glossyPolymorphic) 0.84f else 0.98f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                if (selected) lerp(Color.White, accent, 0.10f) else Color.White.copy(alpha = if (crystal.glossyPolymorphic) 0.82f else 1f),
                if (selected) lerp(Color.White, accent, 0.15f) else lerp(Color.White, accent, 0.03f)
            )
        )
    }
    val borderCol = if (selected) {
        accent.copy(alpha = if (crystal.isDark) 0.62f else 0.48f)
    } else {
        crystal.hairlineBorder
    }
    val borderW = if (selected) 0.85.dp else 0.55.dp

    this
        .clip(shape)
        .background(fillBrush)
        .border(width = borderW, color = borderCol, shape = shape)
}

// Centralized color & layout design tokens for the Shree Office suite
object OfficeTokens {
    // Suite signature accent colors (Docs = Cobalt Blue, Sheets = Emerald, Slides = Coral Orange)
    val DocBlue = Color(0xFF185ABD)
    val DocBlueSoft = Color(0xFF60A5FA)
    val SheetGreen = Color(0xFF107C41)
    val SheetGreenSoft = Color(0xFF34D399)
    val SlideOrange = Color(0xFFF97316)
    val SlideOrangeSoft = Color(0xFFFB923C)
    val FolderAmber = Color(0xFFF59E0B)
    val AccentCyan = Color(0xFF38BDF8)
    val AccentViolet = Color(0xFFA78BFA)
    val DangerRed = Color(0xFFEF4444)
    val DangerRedSoft = Color(0xFFF87171)

    // Obsidian glass dark defaults
    val DarkBg = Color(0xFF0A0D14)
    val DarkSurface = Color(0xFF111622)
    val DarkCard = Color(0xFF171E2E)
    val DarkCardElevated = Color(0xFF1F283D)
    val DarkBorder = Color(0xFF2B3752)
    val DarkRibbon = Color(0xFF131927)

    // Crisp studio light defaults
    val LightBg = Color(0xFFF4F6FA)
    val LightSurface = Color(0xFFFFFFFF)
    val LightCard = Color(0xFFFFFFFF)
    val LightCardElevated = Color(0xFFEEF2F8)
    val LightBorder = Color(0xFFD9E2EC)

    // Document paper presets
    val PaperDark = Color(0xFF111520)
    val PaperCrisp = Color(0xFFFFFFFF)
    val PaperSepia = Color(0xFFF8F2E4)
    val PaperSlate = Color(0xFF1A2234)

    // Shared glass rim and hero gradients
    val GlassRim = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.20f),
            AccentCyan.copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.06f)
        )
    )

    val BrandGradient = Brush.horizontalGradient(
        listOf(DocBlue, AccentCyan, SheetGreen)
    )

    // Standard corner radii on the 8dp grid
    val RadiusSm = 8.dp
    val RadiusMd = 12.dp
    val RadiusLg = 18.dp
    val RadiusRibbon = 22.dp

    // Reusable palette options for text & cell fill pickers across Docs, Sheets, and Slides
    val ColorPaletteHex = listOf(
        "#FFFFFF", "#111827", "#3B82F6", "#10B981", "#F97316",
        "#EF4444", "#8B5CF6", "#F59E0B", "#06B6D4", "#EC4899",
        "#64748B", "#DCFCE7", "#DBEAFE", "#FEF3C7", "#FEE2E2"
    )

    // Resolves a hex string (e.g. "#3B82F6" or "#663B82F6") safely into a Compose Color
    fun parseHexColor(hex: String?, fallback: Color = Color.Transparent): Color {
        if (hex.isNullOrBlank()) return fallback
        return try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (_: Exception) {
            fallback
        }
    }

    // All popular built-in fonts bundled offline in res/font/
    val PopularFonts = listOf(
        "Calibri",
        "Arial",
        "Times New Roman",
        "Cambria",
        "Open Sans",
        "Roboto",
        "Lato",
        "Jakarta",
        "Merriweather",
        "JetBrains Mono"
    )

    // Resolves a font key name stored in document/slide JSON to a Compose FontFamily
    fun resolveFontFamily(key: String): FontFamily = when (key.trim().lowercase()) {
        "calibri", "carlito", "aptos", "segoe ui" -> CarlitoFamily
        "cambria", "caladea", "georgia" -> CaladeaFamily
        "arial", "arimo", "helvetica" -> ArimoFamily
        "times new roman", "tinos", "serif" -> TinosFamily
        "merriweather" -> MerriweatherFamily
        "open sans", "opensans" -> OpenSansFamily
        "roboto" -> RobotoFamily
        "lato" -> LatoFamily
        "jakarta", "plus jakarta sans", "sans" -> PlusJakartaSansFamily
        "jetbrains", "mono", "consolas", "jetbrains mono" -> JetBrainsMonoFamily
        else -> CarlitoFamily
    }

    // Guarantees readable high-contrast foreground ink over any glossy surface or paper color
    fun contrastInkOn(background: Color): Color =
        if (background.luminance() > 0.44f) Color(0xFF0F172A) else Color(0xFFF8FAFC)

    // Shifts deep suite accents to luminous high-contrast tones on dark glass surfaces
    fun adaptiveAccent(base: Color, isDark: Boolean): Color {
        if (!isDark) return base
        return when (base) {
            DocBlue -> DocBlueSoft
            SheetGreen -> SheetGreenSoft
            SlideOrange -> SlideOrangeSoft
            DangerRed -> DangerRedSoft
            else -> if (base.luminance() < 0.28f) lerp(base, Color.White, 0.42f) else base
        }
    }
}

@Composable
fun rememberAdaptiveAccent(base: Color): Color {
    val isDark = LocalCrystalTheme.current.isDark
    return remember(base, isDark) { OfficeTokens.adaptiveAccent(base, isDark) }
}

// Builds a guaranteed high-contrast Material 3 ColorScheme for any of the 8 palettes in Dark or Light mode
private fun buildColorScheme(palette: AppThemePalette, isDark: Boolean): ColorScheme {
    val accent = if (isDark) palette.accentDark else palette.accentLight
    return if (isDark) {
        val baseBg = palette.previewColorsDark.first()
        val surfaceTone = palette.previewColorsDark.last()
        darkColorScheme(
            primary = accent,
            onPrimary = OfficeTokens.contrastInkOn(accent),
            primaryContainer = accent.copy(alpha = 0.24f),
            onPrimaryContainer = Color(0xFFF8FAFC),
            secondary = OfficeTokens.SheetGreenSoft,
            onSecondary = Color(0xFF032116),
            tertiary = OfficeTokens.SlideOrangeSoft,
            onTertiary = Color(0xFF2B1002),
            background = baseBg,
            onBackground = Color(0xFFF8FAFC),
            surface = surfaceTone,
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = Color(0xFF1E293B),
            onSurfaceVariant = Color(0xFFDDE5F0),
            outline = Color(0xFF64748B),
            error = OfficeTokens.DangerRedSoft
        )
    } else {
        val baseBg = palette.previewColorsLight.first()
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.16f),
            onPrimaryContainer = Color(0xFF0F172A),
            secondary = Color(0xFF059669),
            onSecondary = Color.White,
            tertiary = Color(0xFFEA580C),
            onTertiary = Color.White,
            background = baseBg,
            onBackground = Color(0xFF0F172A),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFEAF0F7),
            onSurfaceVariant = Color(0xFF334155),
            outline = Color(0xFF94A3B8),
            error = OfficeTokens.DangerRed
        )
    }
}

// Custom Material 3 typography powered by Plus Jakarta Sans
val OfficeTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp
    )
)

// Root Material 3 + Clear Crystal theme composable supporting 4 Solid + 4 Gradient palettes in Dark & Light modes
@Composable
fun ShreeOfficeTheme(
    darkTheme: Boolean = true,
    palette: AppThemePalette = AppThemePalette.AURORA_MIST,
    glossyPolymorphic: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = remember(palette, darkTheme) { buildColorScheme(palette, darkTheme) }
    val crystalTokens = remember(palette, darkTheme, glossyPolymorphic) {
        buildCrystalTokens(palette, darkTheme, glossyPolymorphic)
    }

    CompositionLocalProvider(
        LocalCrystalTheme provides crystalTokens
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OfficeTypography,
            content = content
        )
    }
}
