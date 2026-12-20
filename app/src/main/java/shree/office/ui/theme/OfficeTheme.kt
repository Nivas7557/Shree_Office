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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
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

    // --- 4 Gradient Crystal Palettes ---
    AURORA_MIST(
        label = "Aurora",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF07191A), Color(0xFF0E2235), Color(0xFF181432)),
        previewColorsLight = listOf(Color(0xFFE6FAF5), Color(0xFFEAF4FF), Color(0xFFF3EEFF)),
        accentDark = Color(0xFF2DD4BF),
        accentLight = Color(0xFF0F766E),
        swatchStops = listOf(Color(0xFF14B8A6), Color(0xFF2563EB), Color(0xFF6D28D9))
    ),
    OCEAN_TWILIGHT(
        label = "Ocean",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF071525), Color(0xFF0C2338), Color(0xFF0B1120)),
        previewColorsLight = listOf(Color(0xFFE3F4FF), Color(0xFFEDF4FF), Color(0xFFE4ECFA)),
        accentDark = Color(0xFF38BDF8),
        accentLight = Color(0xFF0369A1),
        swatchStops = listOf(Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFF1E3A8A))
    ),
    SUNSET_PRISM(
        label = "Sunset",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF231018), Color(0xFF1E132B), Color(0xFF12101F)),
        previewColorsLight = listOf(Color(0xFFFFEDE6), Color(0xFFFCEEF6), Color(0xFFF1EFFE)),
        accentDark = Color(0xFFFB7185),
        accentLight = Color(0xFFBE123C),
        swatchStops = listOf(Color(0xFFFB7185), Color(0xFFE11D48), Color(0xFF6B21A8))
    ),
    COSMIC_MINT(
        label = "Cosmic Mint",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF071B18), Color(0xFF0D202F), Color(0xFF13132B)),
        previewColorsLight = listOf(Color(0xFFE4FBEF), Color(0xFFE6F6FB), Color(0xFFEEF0FE)),
        accentDark = Color(0xFF34D399),
        accentLight = Color(0xFF047857),
        swatchStops = listOf(Color(0xFF34D399), Color(0xFF0EA5E9), Color(0xFF4338CA))
    );

    companion object {
        val SOLIDS: List<AppThemePalette> = entries.filter { !it.isGradient }
        val GRADIENTS: List<AppThemePalette> = entries.filter { it.isGradient }

        fun fromId(id: String?): AppThemePalette =
            entries.find { it.name.equals(id, ignoreCase = true) } ?: AURORA_MIST
    }
}

// Semantic glossy crystal surface tokens exposed via CompositionLocal with guaranteed text legibility
@Immutable
data class CrystalPaletteTokens(
    val palette: AppThemePalette,
    val isDark: Boolean,
    val backgroundBrush: Brush,
    val cardBg: Color,
    val cardElevatedBg: Color,
    val popoverBg: Color,
    val dockBg: Color,
    val hairlineBorder: Color,
    val specularRim: Brush,
    val cardGradient: Brush,
    val glossTopHighlight: Color,
    val accent: Color
)

val LocalCrystalTheme = staticCompositionLocalOf {
    buildCrystalTokens(AppThemePalette.AURORA_MIST, isDark = true)
}

private fun buildCrystalTokens(palette: AppThemePalette, isDark: Boolean): CrystalPaletteTokens {
    val accent = if (isDark) palette.accentDark else palette.accentLight
    val bgBrush = if (palette.isGradient) {
        Brush.verticalGradient(if (isDark) palette.previewColorsDark else palette.previewColorsLight)
    } else {
        val solid = if (isDark) palette.previewColorsDark.first() else palette.previewColorsLight.first()
        Brush.verticalGradient(listOf(solid, solid))
    }

    // Crisp translucent glass base with zero milky white fog
    val cardBg = if (isDark) Color(0xFF0A0F1A).copy(alpha = 0.26f) else Color.White.copy(alpha = 0.50f)
    val cardElevatedBg = if (isDark) Color(0xFF0D1526).copy(alpha = 0.36f) else Color.White.copy(alpha = 0.68f)
    val popoverBg = if (isDark) Color(0xFF0A101D).copy(alpha = 0.80f) else Color(0xFFF8FAFC).copy(alpha = 0.88f)
    val dockBg = if (isDark) Color(0xFF0A101D).copy(alpha = 0.58f) else Color.White.copy(alpha = 0.68f)

    // Subtle vertical optical depth (no white wash across the face)
    val cardGradient = if (isDark) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.045f),
                0.35f to Color.Transparent,
                1.0f to Color.Black.copy(alpha = 0.18f)
            )
        )
    } else {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.22f),
                0.45f to Color.Transparent,
                1.0f to Color(0xFF0F172A).copy(alpha = 0.035f)
            )
        )
    }

    val hairlineBorder = if (isDark) {
        Color.White.copy(alpha = 0.18f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.10f)
    }

    // Diagonal cut-crystal specular outer rim (bright top-left lip, clear mid, faint bounce bottom-right)
    val specularRim = Brush.linearGradient(
        if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.44f),
                Color.White.copy(alpha = 0.10f),
                accent.copy(alpha = 0.24f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.96f),
                Color(0xFF0F172A).copy(alpha = 0.08f),
                accent.copy(alpha = 0.22f)
            )
        }
    )

    // Razor-thin edge catchlight color used strictly on the top inner hairline
    val glossTopHighlight = if (isDark) Color.White.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.92f)

    return CrystalPaletteTokens(
        palette = palette,
        isDark = isDark,
        backgroundBrush = bgBrush,
        cardBg = cardBg,
        cardElevatedBg = cardElevatedBg,
        popoverBg = popoverBg,
        dockBg = dockBg,
        hairlineBorder = hairlineBorder,
        specularRim = specularRim,
        cardGradient = cardGradient,
        glossTopHighlight = glossTopHighlight,
        accent = accent
    )
}

// Paints the active solid or flowing gradient crystal backdrop behind any screen
fun Modifier.crystalBackground(): Modifier = composed {
    val crystal = LocalCrystalTheme.current
    this.background(crystal.backgroundBrush)
}

// Renders true static optical glass using crisp edge bevels and depth gradient (zero shimmer, zero white paint wash)
fun Modifier.glossySurface(
    shape: Shape,
    elevated: Boolean = false,
    accentTint: Color? = null,
    borderWidth: Dp = 0.9.dp
): Modifier = composed {
    val crystal = LocalCrystalTheme.current
    val baseFill = when {
        accentTint != null && crystal.isDark -> lerp(Color(0xFF090E19), accentTint, 0.22f).copy(alpha = 0.56f)
        accentTint != null && !crystal.isDark -> accentTint.copy(alpha = 0.10f)
        elevated -> crystal.cardElevatedBg
        else -> crystal.cardBg
    }
    val rimBrush = if (accentTint != null) {
        Brush.linearGradient(
            if (crystal.isDark) {
                listOf(Color.White.copy(alpha = 0.46f), accentTint.copy(alpha = 0.40f), accentTint.copy(alpha = 0.18f))
            } else {
                listOf(Color.White, accentTint.copy(alpha = 0.42f), Color(0xFF0F172A).copy(alpha = 0.08f))
            }
        )
    } else {
        crystal.specularRim
    }
    val topEdgeColor = crystal.glossTopHighlight

    this
        .clip(shape)
        .background(baseFill)
        .background(crystal.cardGradient)
        .drawWithCache {
            val strokePx = 1.dp.toPx()
            val inset = borderWidth.toPx() + strokePx * 0.5f
            val innerSize = Size(
                width = (size.width - inset * 2f).coerceAtLeast(1f),
                height = (size.height - inset * 2f).coerceAtLeast(1f)
            )
            val innerOutline = shape.createOutline(innerSize, layoutDirection, this)
            // Tight inner edge bevel: bright crisp top lip fading cleanly into transparent sides and faint bottom bounce
            val innerBevelBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to topEdgeColor,
                    0.18f to Color.White.copy(alpha = if (crystal.isDark) 0.05f else 0.18f),
                    0.78f to Color.Transparent,
                    1.0f to if (crystal.isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.05f)
                ),
                startY = 0f,
                endY = innerSize.height
            )
            onDrawBehind {
                translate(left = inset, top = inset) {
                    drawOutline(
                        outline = innerOutline,
                        brush = innerBevelBrush,
                        style = Stroke(width = strokePx)
                    )
                }
            }
        }
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

// Renders a pure clear crystal glass surface (delegates to glossySurface for cohesive optical clarity)
fun Modifier.crystalSurface(
    shape: Shape,
    elevated: Boolean = false,
    accentTint: Color? = null
): Modifier = glossySurface(shape = shape, elevated = elevated, accentTint = accentTint)

// Renders a polished 3D jewel pill/button with rich convex gradient, razor-thin inner bevel, and zero white wash
fun Modifier.glossyPill(
    shape: Shape,
    colors: List<Color>,
    borderColor: Color = Color.White.copy(alpha = 0.52f),
    borderWidth: Dp = 1.dp
): Modifier = composed {
    val enriched = remember(colors) {
        if (colors.isEmpty()) listOf(OfficeTokens.DocBlue, Color(0xFF0F2D5C))
        else {
            val top = lerp(colors.first(), Color.White, 0.10f)
            val bottom = lerp(colors.last(), Color.Black, 0.18f)
            if (colors.size == 1) listOf(top, bottom)
            else listOf(top) + colors.subList(1, colors.lastIndex) + listOf(bottom)
        }
    }
    this
        .clip(shape)
        .background(Brush.verticalGradient(enriched))
        .drawWithCache {
            val strokePx = 1.15.dp.toPx()
            val inset = borderWidth.toPx() + strokePx * 0.4f
            val innerSize = Size(
                width = (size.width - inset * 2f).coerceAtLeast(1f),
                height = (size.height - inset * 2f).coerceAtLeast(1f)
            )
            val innerOutline = shape.createOutline(innerSize, layoutDirection, this)
            // Razor-sharp optical lip reflection along the inner rim (no wide white paint band)
            val innerBevelBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0.58f),
                    0.22f to Color.White.copy(alpha = 0.08f),
                    0.72f to Color.Transparent,
                    1.0f to Color.Black.copy(alpha = 0.22f)
                ),
                startY = 0f,
                endY = innerSize.height
            )
            // Tiny convex top specular crescent strictly inside the upper 16% lip
            val lipGloss = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0.20f),
                    1.0f to Color.Transparent
                ),
                startY = 0f,
                endY = size.height * 0.18f
            )
            onDrawBehind {
                drawRect(brush = lipGloss, size = Size(size.width, size.height * 0.18f))
                translate(left = inset, top = inset) {
                    drawOutline(
                        outline = innerOutline,
                        brush = innerBevelBrush,
                        style = Stroke(width = strokePx)
                    )
                }
            }
        }
        .border(width = borderWidth, color = borderColor, shape = shape)
}

// Renders a crisp tinted glass tile with razor-sharp specular bevel (no shimmer, no milky white wash)
fun Modifier.crystalAuraSurface(
    shape: Shape,
    accent: Color,
    selected: Boolean = false
): Modifier = composed {
    val crystal = LocalCrystalTheme.current
    val fillBrush = if (crystal.isDark) {
        Brush.verticalGradient(
            listOf(
                lerp(Color(0xFF0A0F1A), accent, if (selected) 0.30f else 0.14f).copy(alpha = if (selected) 0.62f else 0.36f),
                lerp(Color(0xFF070B14), accent, if (selected) 0.16f else 0.06f).copy(alpha = if (selected) 0.68f else 0.42f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (selected) 0.80f else 0.56f),
                accent.copy(alpha = if (selected) 0.16f else 0.07f)
            )
        )
    }
    val rimBrush = if (selected) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (crystal.isDark) 0.68f else 0.96f),
                accent.copy(alpha = 0.82f),
                accent.copy(alpha = 0.40f)
            )
        )
    } else {
        crystal.specularRim
    }
    val borderW = if (selected) 1.3.dp else 0.85.dp

    this
        .clip(shape)
        .background(fillBrush)
        .drawWithCache {
            val strokePx = 1.dp.toPx()
            val inset = borderW.toPx() + strokePx * 0.4f
            val innerSize = Size(
                width = (size.width - inset * 2f).coerceAtLeast(1f),
                height = (size.height - inset * 2f).coerceAtLeast(1f)
            )
            val innerOutline = shape.createOutline(innerSize, layoutDirection, this)
            val innerBevel = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = if (crystal.isDark) 0.40f else 0.90f),
                    0.20f to Color.Transparent,
                    0.80f to Color.Transparent,
                    1.0f to if (crystal.isDark) accent.copy(alpha = 0.22f) else Color(0xFF0F172A).copy(alpha = 0.05f)
                ),
                startY = 0f,
                endY = innerSize.height
            )
            onDrawBehind {
                translate(left = inset, top = inset) {
                    drawOutline(
                        outline = innerOutline,
                        brush = innerBevel,
                        style = Stroke(width = strokePx)
                    )
                }
            }
        }
        .border(width = borderW, brush = rimBrush, shape = shape)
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
    content: @Composable () -> Unit
) {
    val colorScheme = remember(palette, darkTheme) { buildColorScheme(palette, darkTheme) }
    val crystalTokens = remember(palette, darkTheme) { buildCrystalTokens(palette, darkTheme) }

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
