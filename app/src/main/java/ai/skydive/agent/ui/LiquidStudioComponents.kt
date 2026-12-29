package ai.skydive.agent.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ai.skydive.agent.ui.theme.pressBounce

// Neo-Brutalist accent prism used by teta(∅)-sky UI rings and badges
val StudioPrismColors = listOf(
    Color(0xFFC7F750), // Acid Lime
    Color(0xFF7AE5C8), // Mint
    Color(0xFFFBB964), // Amber
    Color(0xFFC4B5FD), // Lavender
    Color(0xFFC7F750)
)

/**
 * Neo-Brutalist dot-grid backdrop for teta(∅)-sky (by Umaiz Sufiyan).
 * Preserves composable signature for drop-in compatibility across all screens.
 */
@Composable
fun LiquidAuroraStudioBackdrop(
    modifier: Modifier = Modifier,
    darkMode: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.45f,
    content: @Composable BoxScope.() -> Unit
) {
    val baseBg = if (darkMode) Color(0xFF0D1110) else Color(0xFFF2EEE7)
    val dotColor = if (darkMode) Color(0xFF232C29) else Color(0xFFD5CFC4)
    val accentA = if (darkMode) Color(0xFFC7F750).copy(alpha = 0.08f) else Color(0xFFC7F750).copy(alpha = 0.22f)
    val accentB = if (darkMode) Color(0xFF7AE5C8).copy(alpha = 0.06f) else Color(0xFF7AE5C8).copy(alpha = 0.20f)
    val borderAccent = if (darkMode) Color(0xFF2E3A36) else Color(0xFF131816).copy(alpha = 0.10f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val step = 28.dp.toPx()
                val dotRadius = if (darkMode) 1.4.dp.toPx() else 1.5.dp.toPx()

                onDrawBehind {
                    // Subtle geometric corner accents (editorial neo-brutalist color blocks)
                    drawCircle(
                        color = accentA,
                        radius = w * 0.28f,
                        center = Offset(w * 0.92f, h * 0.08f)
                    )
                    drawCircle(
                        color = accentB,
                        radius = w * 0.24f,
                        center = Offset(w * 0.06f, h * 0.90f)
                    )

                    // Crisp Neo-Brutalist dot grid
                    var y = step * 0.5f
                    while (y < h) {
                        var x = step * 0.5f
                        while (x < w) {
                            drawCircle(dotColor, radius = dotRadius, center = Offset(x, y))
                            x += step
                        }
                        y += step
                    }

                    // Minimal top hairline rule
                    drawLine(
                        color = borderAccent,
                        start = Offset(0f, 0f),
                        end = Offset(w, 0f),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            },
        content = content
    )
}

/**
 * Neo-Brutalist card surface with thick rounded outline and hard offset drop shadow (zero blur).
 * Preserves composable signature for drop-in compatibility across all screens.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    shadowElevation: Dp = 4.dp,
    darkMode: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.45f,
    tintColor: Color = if (darkMode) Color(0xFF171C1A) else Color(0xFFFFFDF9),
    content: @Composable BoxScope.() -> Unit
) {
    val outlineColor = if (darkMode) Color(0xFF394742) else Color(0xFF131816)
    val shadowColor = if (darkMode) Color(0xFF000000) else Color(0xFF131816)
    val offsetPx = if (shadowElevation > 0.dp) 4.dp else 0.dp

    Box(
        modifier = modifier
            .drawBehind {
                if (offsetPx > 0.dp) {
                    val d = offsetPx.toPx()
                    drawRoundRect(
                        color = shadowColor,
                        topLeft = Offset(d, d),
                        size = size,
                        cornerRadius = CornerRadius(16.dp.toPx())
                    )
                }
            }
            .clip(shape)
            .background(tintColor)
            .border(width = 2.dp, color = outlineColor, shape = shape),
        content = content
    )
}

/**
 * Neo-Brutalist hard-shadow pill button with thick ink border.
 */
@Composable
fun BorderBeamPill(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    fillColor: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = 2.dp,
    active: Boolean = true,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val effectiveRadius = if (cornerRadius >= 900.dp) 999.dp else cornerRadius
    val shape = RoundedCornerShape(effectiveRadius)
    val outlineColor = Color(0xFF131816)
    val shadowOffset = if (active) 4.dp else 2.dp

    Box(
        modifier = modifier
            .drawBehind {
                val d = shadowOffset.toPx()
                val cr = if (effectiveRadius >= 900.dp) size.height * 0.5f else effectiveRadius.toPx()
                drawRoundRect(
                    color = outlineColor,
                    topLeft = Offset(d, d),
                    size = size,
                    cornerRadius = CornerRadius(cr)
                )
            }
            .clip(shape)
            .background(fillColor)
            .border(width = strokeWidth.coerceAtLeast(2.dp), color = outlineColor, shape = shape)
            .pressBounce(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun StudioAcousticRings(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    level: Float = 0f,
    active: Boolean = true
) {
    val progress = if (active && level > 0.02f) {
        val transition = rememberInfiniteTransition(label = "acoustic_rings")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2_200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ring_progress"
        )
    } else null
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val maxR = size.minDimension * 0.50f
        val minR = size.minDimension * 0.30f
        val boost = level.coerceIn(0f, 1f) * 0.14f
        drawCircle(
            color = color.copy(alpha = 0.25f),
            radius = minR * 1.18f,
            center = Offset(cx, cy),
            style = Stroke(width = 2.dp.toPx())
        )
        if (active && level > 0.02f) {
            for (i in 0 until 2) {
                val t = ((progress?.value ?: 0f) + i * 0.5f) % 1f
                val r = minR + (maxR - minR) * (t + boost * t)
                val alpha = ((1f - t) * (0.55f + boost)).coerceIn(0f, 0.85f)
                drawCircle(
                    color = color.copy(alpha = alpha),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = (2.6f - t * 1.1f).dp.toPx())
                )
            }
        }
    }
}
