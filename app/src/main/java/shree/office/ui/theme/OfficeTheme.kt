package shree.office.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.Serializable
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

// Custom user-created Solid or Gradient DIY theme persisted as JSON (max 6 slots)
@Serializable
data class CustomDiyTheme(
    val id: String,
    val name: String,
    val isGradient: Boolean = true,
    val stopHexes: List<String> = listOf("#06B6D4", "#3B82F6", "#8B5CF6"),
    val accentHex: String = "#38BDF8"
)

internal fun parseThemeHexColorOrNull(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return try {
        Color(android.graphics.Color.parseColor(hex.trim()))
    } catch (_: Exception) {
        null
    }
}

internal fun colorToHex6(color: Color): String {
    val r = (color.red * 255f).toInt().coerceIn(0, 255)
    val g = (color.green * 255f).toInt().coerceIn(0, 255)
    val b = (color.blue * 255f).toInt().coerceIn(0, 255)
    return String.format("#%02X%02X%02X", r, g, b)
}

// Curated high-contrast theme palettes: 6 Solid + 8 Modern Multi-Stop Gradients
enum class AppThemePalette(
    val label: String,
    val isGradient: Boolean,
    val previewColorsDark: List<Color>,
    val previewColorsLight: List<Color>,
    val accentDark: Color,
    val accentLight: Color,
    val swatchStops: List<Color>
) {
    // --- 6 Solid Crystal Palettes ---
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
        label = "Amber",
        isGradient = false,
        previewColorsDark = listOf(Color(0xFF160E0F), Color(0xFFFB923C)),
        previewColorsLight = listOf(Color(0xFFFDF5F3), Color(0xFFEA580C)),
        accentDark = Color(0xFFFB923C),
        accentLight = Color(0xFFC2410C),
        swatchStops = listOf(Color(0xFFFB923C), Color(0xFFC2410C))
    ),
    RUBY_CRIMSON(
        label = "Crimson",
        isGradient = false,
        previewColorsDark = listOf(Color(0xFF180A10), Color(0xFFF43F5E)),
        previewColorsLight = listOf(Color(0xFFFFF2F4), Color(0xFFE11D48)),
        accentDark = Color(0xFFFB7185),
        accentLight = Color(0xFFBE123C),
        swatchStops = listOf(Color(0xFFF43F5E), Color(0xFFBE123C))
    ),
    CYAN_FROST(
        label = "Cyan",
        isGradient = false,
        previewColorsDark = listOf(Color(0xFF07161B), Color(0xFF22D3EE)),
        previewColorsLight = listOf(Color(0xFFEFFBFE), Color(0xFF0891B2)),
        accentDark = Color(0xFF22D3EE),
        accentLight = Color(0xFF0E7490),
        swatchStops = listOf(Color(0xFF22D3EE), Color(0xFF0E7490))
    ),

    // --- 8 Rich Multi-Stop Gradient Crystal Palettes ---
    AURORA_MIST(
        label = "Aurora Borealis",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF052422), Color(0xFF0A2847), Color(0xFF221346)),
        previewColorsLight = listOf(Color(0xFFD5F9EF), Color(0xFFDEEFFF), Color(0xFFEEDFFF)),
        accentDark = Color(0xFF2EE6C5),
        accentLight = Color(0xFF0D7A6E),
        swatchStops = listOf(Color(0xFF10E8BD), Color(0xFF3B82F6), Color(0xFF9333EA))
    ),
    OCEAN_TWILIGHT(
        label = "Deep Lagoon",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF041C30), Color(0xFF0B3054), Color(0xFF151942)),
        previewColorsLight = listOf(Color(0xFFD2F0FF), Color(0xFFDFEAFF), Color(0xFFE5E6FD)),
        accentDark = Color(0xFF38BDF8),
        accentLight = Color(0xFF0369A1),
        swatchStops = listOf(Color(0xFF06B6D4), Color(0xFF2563EB), Color(0xFF4338CA))
    ),
    SUNSET_PRISM(
        label = "Solar Coral",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF2E1216), Color(0xFF2C1333), Color(0xFF15112E)),
        previewColorsLight = listOf(Color(0xFFFFE2D8), Color(0xFFFDE3F0), Color(0xFFEEE4FE)),
        accentDark = Color(0xFFFF7A90),
        accentLight = Color(0xFFC81E4C),
        swatchStops = listOf(Color(0xFFFB923C), Color(0xFFF43F5E), Color(0xFF9333EA))
    ),
    COSMIC_MINT(
        label = "Jade Horizon",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF05241D), Color(0xFF0A2E33), Color(0xFF161C3F)),
        previewColorsLight = listOf(Color(0xFFD2FBE5), Color(0xFFDCF6F7), Color(0xFFE8EBFE)),
        accentDark = Color(0xFF4ADE80),
        accentLight = Color(0xFF047857),
        swatchStops = listOf(Color(0xFF22C55E), Color(0xFF06B6D4), Color(0xFF4F46E5))
    ),
    MIDNIGHT_VELVET(
        label = "Midnight Velvet",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF260D38), Color(0xFF1B1344), Color(0xFF0D1B3E)),
        previewColorsLight = listOf(Color(0xFFF8E5FF), Color(0xFFEDE8FF), Color(0xFFE4EEFF)),
        accentDark = Color(0xFFE879F9),
        accentLight = Color(0xFFA21CAF),
        swatchStops = listOf(Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFF2563EB))
    ),
    CYBER_SUNRISE(
        label = "Cyber Sunrise",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF2A1809), Color(0xFF2E1222), Color(0xFF1A1030)),
        previewColorsLight = listOf(Color(0xFFFFF0D4), Color(0xFFFFE4DE), Color(0xFFF5E6FF)),
        accentDark = Color(0xFFFBBF24),
        accentLight = Color(0xFFB45309),
        swatchStops = listOf(Color(0xFFFACC15), Color(0xFFF97316), Color(0xFFE11D48))
    ),
    NORDIC_GLACIER(
        label = "Nordic Glacier",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF07212B), Color(0xFF0E263D), Color(0xFF19223B)),
        previewColorsLight = listOf(Color(0xFFD8F7FF), Color(0xFFE5F0FF), Color(0xFFEDF2FA)),
        accentDark = Color(0xFF67E8F9),
        accentLight = Color(0xFF0284C7),
        swatchStops = listOf(Color(0xFF22D3EE), Color(0xFF60A5FA), Color(0xFF6366F1))
    ),
    SAKURA_BREEZE(
        label = "Sakura Dusk",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF2B1022), Color(0xFF241438), Color(0xFF131936)),
        previewColorsLight = listOf(Color(0xFFFFE4EE), Color(0xFFF6E6FC), Color(0xFFE7EEFF)),
        accentDark = Color(0xFFF472B6),
        accentLight = Color(0xFFBE185D),
        swatchStops = listOf(Color(0xFFFB7185), Color(0xFFD946EF), Color(0xFF6366F1))
    ),
    GOLDEN_EMBER(
        label = "Golden Ember",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF281708), Color(0xFF331608), Color(0xFF1C0D26)),
        previewColorsLight = listOf(Color(0xFFFFF3E0), Color(0xFFFFE7D6), Color(0xFFF6E8FF)),
        accentDark = Color(0xFFF59E0B),
        accentLight = Color(0xFFD97706),
        swatchStops = listOf(Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFF8B5CF6))
    ),
    ELECTRIC_INDIGO(
        label = "Electric Indigo",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF2E1065)),
        previewColorsLight = listOf(Color(0xFFEEF2FF), Color(0xFFE0E7FF), Color(0xFFF3E8FF)),
        accentDark = Color(0xFF818CF8),
        accentLight = Color(0xFF4F46E5),
        swatchStops = listOf(Color(0xFF6366F1), Color(0xFFA855F7), Color(0xFFEC4899))
    ),
    EMERALD_MATRIX(
        label = "Emerald Matrix",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF062016), Color(0xFF062E25), Color(0xFF061E2E)),
        previewColorsLight = listOf(Color(0xFFD1FAE5), Color(0xFFCCFBF1), Color(0xFFE0F2FE)),
        accentDark = Color(0xFF34D399),
        accentLight = Color(0xFF059669),
        swatchStops = listOf(Color(0xFF10B981), Color(0xFF14B8A6), Color(0xFF0EA5E9))
    ),
    TITANIUM_SLATE(
        label = "Titanium Slate",
        isGradient = true,
        previewColorsDark = listOf(Color(0xFF1E293B), Color(0xFF111827), Color(0xFF1E1E2F)),
        previewColorsLight = listOf(Color(0xFFF1F5F9), Color(0xFFE2E8F0), Color(0xFFECEEF8)),
        accentDark = Color(0xFF94A3B8),
        accentLight = Color(0xFF475569),
        swatchStops = listOf(Color(0xFF64748B), Color(0xFF475569), Color(0xFF334155))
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
    val accent: Color,
    val glowStops: List<Color> = palette.swatchStops,
    val themeLabel: String = palette.label
) {
    // Theme-tinted backdrop scrim replacing stark flat black overlays
    fun scrimColor(alpha: Float): Color {
        val tint = glowStops.firstOrNull() ?: accent
        val base = if (isDark) Color(0xFF090E1A) else Color(0xFF0F172A)
        return lerp(base, tint, if (isDark) 0.22f else 0.16f).copy(alpha = alpha)
    }
}

val LocalCrystalTheme = staticCompositionLocalOf {
    buildCrystalTokens(AppThemePalette.AURORA_MIST, customDiyTheme = null, isDark = true, glossyPolymorphic = true)
}

private data class ResolvedThemeStops(
    val label: String,
    val isGradient: Boolean,
    val darkStops: List<Color>,
    val lightStops: List<Color>,
    val accentDark: Color,
    val accentLight: Color,
    val swatchStops: List<Color>
)

private fun resolveThemeStops(
    palette: AppThemePalette,
    customDiyTheme: CustomDiyTheme?
): ResolvedThemeStops {
    if (customDiyTheme == null) {
        return ResolvedThemeStops(
            label = palette.label,
            isGradient = palette.isGradient,
            darkStops = palette.previewColorsDark,
            lightStops = palette.previewColorsLight,
            accentDark = palette.accentDark,
            accentLight = palette.accentLight,
            swatchStops = palette.swatchStops
        )
    }
    val parsedStops = customDiyTheme.stopHexes.mapNotNull { parseThemeHexColorOrNull(it) }
        .ifEmpty { listOf(Color(0xFF06B6D4), Color(0xFF6366F1)) }
    val rawAccent = parseThemeHexColorOrNull(customDiyTheme.accentHex) ?: parsedStops.first()
    val accentDark = if (rawAccent.luminance() < 0.34f) lerp(rawAccent, Color.White, 0.38f) else rawAccent
    val accentLight = if (rawAccent.luminance() > 0.45f) lerp(rawAccent, Color(0xFF0F172A), 0.38f) else rawAccent
    val darkStops = parsedStops.map { c -> lerp(Color(0xFF080D18), c, 0.24f) }
        .let { if (it.size == 1) listOf(it.first(), lerp(it.first(), accentDark, 0.14f)) else it }
    val lightStops = parsedStops.map { c -> lerp(Color(0xFFF6F9FE), c, 0.16f) }
        .let { if (it.size == 1) listOf(it.first(), lerp(it.first(), accentLight, 0.08f)) else it }
    return ResolvedThemeStops(
        label = customDiyTheme.name.ifBlank { "Custom DIY" },
        isGradient = customDiyTheme.isGradient,
        darkStops = darkStops,
        lightStops = lightStops,
        accentDark = accentDark,
        accentLight = accentLight,
        swatchStops = if (parsedStops.size == 1) listOf(parsedStops.first(), lerp(parsedStops.first(), Color.Black, 0.18f)) else parsedStops
    )
}

private fun buildCrystalTokens(
    palette: AppThemePalette,
    customDiyTheme: CustomDiyTheme?,
    isDark: Boolean,
    glossyPolymorphic: Boolean
): CrystalPaletteTokens {
    val resolved = resolveThemeStops(palette, customDiyTheme)
    val accent = if (isDark) resolved.accentDark else resolved.accentLight
    val bgBrush = when {
        glossyPolymorphic && resolved.isGradient -> Brush.linearGradient(
            colors = if (isDark) resolved.darkStops else resolved.lightStops,
            start = Offset.Zero,
            end = Offset(1200f, 2200f)
        )
        glossyPolymorphic && !resolved.isGradient -> Brush.verticalGradient(
            if (isDark) listOf(resolved.darkStops.first(), lerp(resolved.darkStops.first(), accent, 0.10f))
            else listOf(resolved.lightStops.first(), lerp(resolved.lightStops.first(), accent, 0.07f))
        )
        isDark -> Brush.verticalGradient(listOf(Color(0xFF0B0F17), Color(0xFF0F1624)))
        else -> Brush.verticalGradient(listOf(Color(0xFFF3F6FA), Color(0xFFEDF2F7)))
    }

    // Infuse active theme & gradient tints into cards, popovers, docks, and crystal frosted surfaces
    val themeTintBase = if (isDark) resolved.darkStops.first() else resolved.lightStops.first()
    val themeTintEnd = if (isDark) resolved.darkStops.last() else resolved.lightStops.last()
    val cardBg = when {
        isDark && glossyPolymorphic -> lerp(Color(0xFF101827), themeTintBase, 0.36f).copy(alpha = 0.80f)
        isDark -> lerp(Color(0xFF131B2A), themeTintBase, 0.18f)
        glossyPolymorphic -> lerp(Color.White, themeTintBase, 0.32f).copy(alpha = 0.86f)
        else -> Color.White
    }
    val cardElevatedBg = when {
        isDark && glossyPolymorphic -> lerp(Color(0xFF162135), themeTintBase, 0.38f).copy(alpha = 0.86f)
        isDark -> lerp(Color(0xFF192336), themeTintBase, 0.20f)
        glossyPolymorphic -> lerp(Color.White, themeTintBase, 0.24f).copy(alpha = 0.93f)
        else -> Color(0xFFF8FAFC)
    }
    val popoverBg = if (isDark) {
        lerp(Color(0xFF101828), themeTintBase, if (glossyPolymorphic) 0.34f else 0.20f).copy(alpha = 0.94f)
    } else {
        lerp(Color(0xFFFFFFFF), themeTintBase, if (glossyPolymorphic) 0.26f else 0.08f).copy(alpha = 0.96f)
    }
    val glassPopoverBg = if (isDark) {
        lerp(Color(0xFF0E1626), themeTintBase, if (glossyPolymorphic) 0.42f else 0.24f).copy(alpha = 0.88f)
    } else {
        lerp(Color(0xFFF8FAFC), themeTintEnd, if (glossyPolymorphic) 0.34f else 0.12f).copy(alpha = 0.92f)
    }
    val dockBg = when {
        isDark && glossyPolymorphic -> lerp(Color(0xFF0F1727), themeTintBase, 0.38f).copy(alpha = 0.90f)
        isDark -> lerp(Color(0xFF111827), themeTintBase, 0.20f).copy(alpha = 0.96f)
        glossyPolymorphic -> lerp(Color(0xFFF8FAFC), themeTintBase, 0.28f).copy(alpha = 0.92f)
        else -> Color(0xFFFFFFFF).copy(alpha = 0.98f)
    }

    val cardGradient = when {
        isDark && glossyPolymorphic -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.14f),
                accent.copy(alpha = 0.04f),
                accent.copy(alpha = 0.11f)
            )
        )
        isDark -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.05f),
                accent.copy(alpha = 0.05f)
            )
        )
        !isDark && glossyPolymorphic -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.48f),
                Color.White.copy(alpha = 0.12f),
                accent.copy(alpha = 0.07f)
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
        accent = accent,
        glowStops = resolved.swatchStops,
        themeLabel = resolved.label
    )
}

// Paints the active solid or flowing gradient crystal backdrop with cached ambient radial glows behind any screen
fun Modifier.crystalBackground(): Modifier = composed {
    val crystal = LocalCrystalTheme.current
    val primaryGlow = crystal.glowStops.firstOrNull() ?: crystal.accent
    val secondaryGlow = crystal.glowStops.lastOrNull() ?: crystal.accent
    val topAlpha = when {
        crystal.glossyPolymorphic && crystal.isDark -> 0.21f
        crystal.glossyPolymorphic -> 0.16f
        crystal.isDark -> 0.08f
        else -> 0.07f
    }
    val bottomAlpha = when {
        crystal.glossyPolymorphic && crystal.isDark -> 0.16f
        crystal.glossyPolymorphic -> 0.12f
        else -> 0.04f
    }
    this
        .background(crystal.backgroundBrush)
        .drawWithCache {
            val topCenter = Offset(size.width * 0.92f, size.height * 0.08f)
            val bottomCenter = Offset(size.width * 0.10f, size.height * 0.88f)
            val topRadius = size.maxDimension * 0.66f
            val bottomRadius = size.maxDimension * 0.58f
            val topBrush = Brush.radialGradient(
                colors = listOf(primaryGlow.copy(alpha = topAlpha), Color.Transparent),
                center = topCenter,
                radius = topRadius
            )
            val bottomBrush = Brush.radialGradient(
                colors = listOf(secondaryGlow.copy(alpha = bottomAlpha), Color.Transparent),
                center = bottomCenter,
                radius = bottomRadius
            )
            onDrawBehind {
                drawCircle(brush = topBrush, radius = topRadius, center = topCenter)
                drawCircle(brush = bottomBrush, radius = bottomRadius, center = bottomCenter)
            }
        }
}

// Soft non-interactive calligraphy "Srinivas" signature watermark tinted dynamically with the active theme gradient
@Composable
fun SrinivasSignatureWatermark(
    modifier: Modifier = Modifier,
    alpha: Float? = null
) {
    val crystal = LocalCrystalTheme.current
    val effectiveAlpha = alpha ?: if (crystal.isDark) 0.10f else 0.085f
    val gradientStops = remember(crystal.glowStops, crystal.accent, crystal.isDark) {
        val raw = if (crystal.glowStops.size >= 2) crystal.glowStops else listOf(crystal.accent, lerp(crystal.accent, Color.White, 0.28f))
        if (crystal.isDark) raw.map { lerp(it, Color.White, 0.22f) }
        else raw.map { lerp(it, Color.Black, 0.06f) }
    }
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.srinivas_signature_logo),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 380.dp)
                .padding(horizontal = 16.dp)
                .graphicsLayer(
                    alpha = effectiveAlpha,
                    compositingStrategy = CompositingStrategy.Offscreen
                )
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.linearGradient(colors = gradientStops),
                        blendMode = BlendMode.SrcIn
                    )
                }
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
        accentTint != null && crystal.isDark -> lerp(crystal.cardBg.copy(alpha = 1f), accentTint, 0.22f).copy(alpha = if (crystal.glossyPolymorphic) 0.76f else 0.94f)
        accentTint != null && !crystal.isDark -> lerp(Color.White, accentTint, 0.09f)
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
        val baseTop = lerp(crystal.cardElevatedBg.copy(alpha = 1f), crystal.glowStops.firstOrNull() ?: accent, 0.18f)
        val baseBot = lerp(crystal.cardBg.copy(alpha = 1f), crystal.glowStops.lastOrNull() ?: accent, 0.14f)
        Brush.verticalGradient(
            listOf(
                lerp(baseTop, accent, if (selected) 0.24f else 0.08f).copy(alpha = if (crystal.glossyPolymorphic) 0.80f else 0.96f),
                lerp(baseBot, accent, if (selected) 0.14f else 0.04f).copy(alpha = if (crystal.glossyPolymorphic) 0.86f else 0.98f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                if (selected) lerp(Color.White, accent, 0.10f) else Color.White.copy(alpha = if (crystal.glossyPolymorphic) 0.84f else 1f),
                if (selected) lerp(Color.White, accent, 0.15f) else lerp(Color.White, accent, 0.04f)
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

// Builds a guaranteed high-contrast Material 3 ColorScheme for any curated or DIY palette in Dark or Light mode
private fun buildColorScheme(
    palette: AppThemePalette,
    customDiyTheme: CustomDiyTheme?,
    isDark: Boolean
): ColorScheme {
    val resolved = resolveThemeStops(palette, customDiyTheme)
    val accent = if (isDark) resolved.accentDark else resolved.accentLight
    return if (isDark) {
        val baseBg = resolved.darkStops.first()
        val surfaceTone = resolved.darkStops.last()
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
        val baseBg = resolved.lightStops.first()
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

// Root Material 3 + Clear Crystal theme composable supporting Solid, multi-stop Gradient, and DIY palettes in Dark & Light modes
@Composable
fun ShreeOfficeTheme(
    darkTheme: Boolean = true,
    palette: AppThemePalette = AppThemePalette.AURORA_MIST,
    customDiyTheme: CustomDiyTheme? = null,
    glossyPolymorphic: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = remember(palette, customDiyTheme, darkTheme) {
        buildColorScheme(palette, customDiyTheme, darkTheme)
    }
    val crystalTokens = remember(palette, customDiyTheme, darkTheme, glossyPolymorphic) {
        buildCrystalTokens(palette, customDiyTheme, darkTheme, glossyPolymorphic)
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
