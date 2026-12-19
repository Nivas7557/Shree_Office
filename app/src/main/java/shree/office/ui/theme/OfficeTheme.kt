package shree.office.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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

// Centralized color & layout design tokens for the Shree Office suite
object OfficeTokens {
    // Suite signature accent colors (Docs = Cobalt Blue, Sheets = Emerald, Slides = Coral Orange)
    val DocBlue = Color(0xFF3B82F6)
    val DocBlueSoft = Color(0xFF60A5FA)
    val SheetGreen = Color(0xFF10B981)
    val SheetGreenSoft = Color(0xFF34D399)
    val SlideOrange = Color(0xFFF97316)
    val SlideOrangeSoft = Color(0xFFFB923C)
    val FolderAmber = Color(0xFFF59E0B)
    val AccentCyan = Color(0xFF38BDF8)
    val AccentViolet = Color(0xFF8B5CF6)
    val DangerRed = Color(0xFFEF4444)

    // Obsidian glass dark palette
    val DarkBg = Color(0xFF0A0D14)
    val DarkSurface = Color(0xFF111622)
    val DarkCard = Color(0xFF171E2E)
    val DarkCardElevated = Color(0xFF1F283D)
    val DarkBorder = Color(0xFF2B3752)
    val DarkRibbon = Color(0xFF131927)

    // Crisp studio light palette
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

    // Resolves a font key name stored in document/slide JSON to a Compose FontFamily
    fun resolveFontFamily(key: String): FontFamily = when (key) {
        "Jakarta", "Sans" -> PlusJakartaSansFamily
        "Merriweather", "Serif" -> MerriweatherFamily
        "JetBrains", "Mono" -> JetBrainsMonoFamily
        else -> PlusJakartaSansFamily
    }
}

private val OfficeDarkScheme = darkColorScheme(
    primary = OfficeTokens.AccentCyan,
    onPrimary = Color(0xFF041421),
    primaryContainer = Color(0xFF16324F),
    onPrimaryContainer = Color(0xFFD0ECFF),
    secondary = OfficeTokens.SheetGreen,
    onSecondary = Color(0xFF032116),
    tertiary = OfficeTokens.SlideOrange,
    onTertiary = Color(0xFF2B1002),
    background = OfficeTokens.DarkBg,
    onBackground = Color(0xFFF1F5F9),
    surface = OfficeTokens.DarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = OfficeTokens.DarkCard,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = OfficeTokens.DarkBorder,
    error = OfficeTokens.DangerRed
)

private val OfficeLightScheme = lightColorScheme(
    primary = OfficeTokens.DocBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = OfficeTokens.SheetGreen,
    onSecondary = Color.White,
    tertiary = OfficeTokens.SlideOrange,
    onTertiary = Color.White,
    background = OfficeTokens.LightBg,
    onBackground = Color(0xFF0F172A),
    surface = OfficeTokens.LightSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = OfficeTokens.LightCardElevated,
    onSurfaceVariant = Color(0xFF475569),
    outline = OfficeTokens.LightBorder,
    error = OfficeTokens.DangerRed
)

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

// Root Material 3 theme composable supporting Dark Obsidian and Light Studio modes
@Composable
fun ShreeOfficeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) OfficeDarkScheme else OfficeLightScheme,
        typography = OfficeTypography,
        content = content
    )
}
