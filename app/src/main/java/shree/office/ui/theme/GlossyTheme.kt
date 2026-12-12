package shree.office.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object GlossyTheme {
    // AMOLED Pitch Black & Translucent Glass Surfaces
    val AmoledBlack = Color(0xFF000000)
    val GlassSurface = Color(0xCC0E1117)
    val GlassCard = Color(0xE6131722)
    val DialogSurface = Color(0xFF12151E)

    // Paper Surfaces
    val DarkPaper = Color(0xFF090B0F)
    val LightPaper = Color(0xFFFAFAFA)
    val LightPaperInk = Color(0xFF111318)

    // Glossy Accent Glows
    val ElectricCyan = Color(0xFF00E5FF)
    val NeonViolet = Color(0xFF7C4DFF)

    // Specular Glossy Rim Border
    val SpecularBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.28f),
            ElectricCyan.copy(alpha = 0.36f),
            Color.White.copy(alpha = 0.08f)
        )
    )

    val AccentGradient = Brush.horizontalGradient(
        colors = listOf(ElectricCyan, NeonViolet)
    )

    // Corner Radii & Elevation Standards
    val CardRadius = 20.dp
    val RibbonRadius = 24.dp
    val ChipRadius = 10.dp
}
