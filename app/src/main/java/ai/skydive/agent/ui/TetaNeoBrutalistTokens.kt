package ai.skydive.agent.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.skydive.agent.ui.theme.ManropeDisplayFamily
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily

/**
 * Shared Neo-Brutalist design tokens for teta(∅)-sky by Umaiz Sufiyan.
 * Works harmoniously alongside LiquidStudioComponents across Light and Dark themes.
 */
object TetaPalette {
    val CanvasLight = Color(0xFFF2EEE7)
    val PaperLight = Color(0xFFFFFDF9)
    val Ink = Color(0xFF131816)
    val AcidLime = Color(0xFFC7F750)
    val Mint = Color(0xFF7AE5C8)
    val Amber = Color(0xFFFBB964)
    val Coral = Color(0xFFFF6B57)
    val DarkBg = Color(0xFF0D1110)
    val DarkSurface = Color(0xFF171C1A)
    val DarkBorder = Color(0xFF2D3833)
    val MutedLight = Color(0xFF5A6560)
    val MutedDark = Color(0xFF9FB0A8)

    @Composable
    fun isDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.45f

    @Composable
    fun bg(): Color = if (isDark()) DarkBg else CanvasLight

    @Composable
    fun surface(): Color = if (isDark()) DarkSurface else PaperLight

    @Composable
    fun border(): Color = if (isDark()) AcidLime.copy(alpha = 0.55f) else Ink

    @Composable
    fun shadow(): Color = if (isDark()) Color.Black.copy(alpha = 0.72f) else Ink

    @Composable
    fun text(): Color = if (isDark()) Color(0xFFF4F7F5) else Ink

    @Composable
    fun muted(): Color = if (isDark()) MutedDark else MutedLight

    @Composable
    fun accentFill(): Color = AcidLime

    @Composable
    fun onAccent(): Color = Ink
}

/**
 * Applies a crisp Neo-Brutalist bordered card surface with a solid hard-offset shadow.
 */
fun Modifier.neoBrutalistCard(
    fillColor: Color,
    borderColor: Color,
    shadowColor: Color,
    cornerRadius: Dp = 16.dp,
    borderWidth: Dp = 2.dp,
    shadowOffset: Dp = 4.dp
): Modifier = this
    .drawBehind {
        val off = shadowOffset.toPx()
        val r = cornerRadius.toPx()
        drawRoundRect(
            color = shadowColor,
            topLeft = Offset(off, off),
            size = size,
            cornerRadius = CornerRadius(r, r)
        )
    }
    .clip(RoundedCornerShape(cornerRadius))
    .background(fillColor)
    .border(borderWidth, borderColor, RoundedCornerShape(cornerRadius))

@Composable
fun TetaLogoMark(
    size: Dp = 40.dp,
    showShadow: Boolean = true,
    modifier: Modifier = Modifier
) {
    val bg = TetaPalette.AcidLime
    val ink = TetaPalette.Ink
    val mint = TetaPalette.Mint
    Box(
        modifier = modifier
            .size(size)
            .let {
                if (showShadow) it.neoBrutalistCard(
                    fillColor = bg,
                    borderColor = ink,
                    shadowColor = TetaPalette.shadow(),
                    cornerRadius = size * 0.24f,
                    borderWidth = 2.dp,
                    shadowOffset = 3.dp
                ) else it.clip(RoundedCornerShape(size * 0.24f)).background(bg).border(2.dp, ink, RoundedCornerShape(size * 0.24f))
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.62f)) {
            val w = this.size.width
            val h = this.size.height
            val stroke = w * 0.14f
            drawCircle(
                color = ink,
                radius = w * 0.34f,
                center = Offset(w * 0.5f, h * 0.5f),
                style = Stroke(width = stroke)
            )
            drawLine(
                color = ink,
                start = Offset(w * 0.18f, h * 0.82f),
                end = Offset(w * 0.82f, h * 0.18f),
                strokeWidth = stroke,
                cap = StrokeCap.Square
            )
            drawCircle(
                color = mint,
                radius = w * 0.10f,
                center = Offset(w * 0.80f, h * 0.22f)
            )
        }
    }
}

@Composable
fun NeoBrutalistBadge(
    text: String,
    bgColor: Color = TetaPalette.AcidLime,
    textColor: Color = TetaPalette.Ink,
    modifier: Modifier = Modifier
) {
    val border = if (TetaPalette.isDark()) bgColor.copy(alpha = 0.8f) else TetaPalette.Ink
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.5.dp, border, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text.uppercase(),
            fontFamily = SpaceMonoLabelFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
    }
}

@Composable
fun NeoBrutalistButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    bgColor: Color = TetaPalette.AcidLime,
    contentColor: Color = TetaPalette.Ink,
    enabled: Boolean = true
) {
    val effectiveBg = if (enabled) bgColor else TetaPalette.surface()
    val effectiveFg = if (enabled) contentColor else TetaPalette.muted()
    val borderCol = if (enabled) TetaPalette.border() else TetaPalette.muted().copy(alpha = 0.5f)
    Row(
        modifier = modifier
            .neoBrutalistCard(
                fillColor = effectiveBg,
                borderColor = borderCol,
                shadowColor = if (enabled) TetaPalette.shadow() else Color.Transparent,
                cornerRadius = 12.dp,
                borderWidth = 2.dp,
                shadowOffset = if (enabled) 3.dp else 0.dp
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = effectiveFg,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = text,
            fontFamily = ManropeDisplayFamily,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = effectiveFg,
            maxLines = 1
        )
    }
}
