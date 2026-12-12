package shree.office.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.ui.theme.GlossyTheme

@Composable
fun ThumbPillButton(
    icon: ImageVector,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (active) GlossyTheme.ElectricCyan.copy(0.24f) else Color.White.copy(0.07f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when {
                active -> GlossyTheme.ElectricCyan
                enabled -> Color.White
                else -> Color.White.copy(0.25f)
            },
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
fun RibbonIconToggle(
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(GlossyTheme.ChipRadius))
            .background(if (active) GlossyTheme.ElectricCyan.copy(0.22f) else Color.White.copy(0.06f))
            .border(
                width = 1.dp,
                color = if (active) GlossyTheme.ElectricCyan else Color.White.copy(0.12f),
                shape = RoundedCornerShape(GlossyTheme.ChipRadius)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) GlossyTheme.ElectricCyan else Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun RibbonChip(
    text: String,
    icon: ImageVector? = null,
    accentDot: Color? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(GlossyTheme.ChipRadius))
            .background(Color.White.copy(0.06f))
            .border(1.dp, Color.White.copy(0.14f), RoundedCornerShape(GlossyTheme.ChipRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = GlossyTheme.ElectricCyan, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        if (accentDot != null && accentDot != Color.Transparent) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(accentDot))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
