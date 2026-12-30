package ai.skydive.agent.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily
import ai.skydive.agent.ui.theme.pressBounce

// Unified accent prism compatible with both Neo-Brutalist & Liquid Studio surfaces.
val StudioPrismColors = listOf(
    Color(0xFFC7F750), // Acid Lime
    Color(0xFF7AE5C8), // Mint
    Color(0xFFFBB964), // Amber
    Color(0xFFC4B5FD), // Lavender
    Color(0xFFC7F750)
)

/**
 * 1/7 LiquidAuroraStudioBackdrop — REPAIRED
 * Translucent layered dot-grid canvas with subtle corner accents and clean top rule.
 * Zero expensive runtime RenderScript blur; smooth 60–120fps cached draw.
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
                    drawCircle(color = accentA, radius = w * 0.28f, center = Offset(w * 0.92f, h * 0.08f))
                    drawCircle(color = accentB, radius = w * 0.24f, center = Offset(w * 0.06f, h * 0.90f))
                    var y = step * 0.5f
                    while (y < h) {
                        var x = step * 0.5f
                        while (x < w) {
                            drawCircle(dotColor, radius = dotRadius, center = Offset(x, y))
                            x += step
                        }
                        y += step
                    }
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
 * 2/7 LiquidGlassSurface — REPAIRED
 * Fixes clipped/misaligned hard offset shadows by deriving shadow geometry from [shape].createOutline().
 * Uses layered translucent fill + subtle specular rim highlight (does NOT claim OS background blur).
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    shadowElevation: Dp = 4.dp,
    darkMode: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.45f,
    tintColor: Color = if (darkMode) Color(0xFF171C1A).copy(alpha = 0.92f) else Color(0xFFFFFDF9).copy(alpha = 0.96f),
    content: @Composable BoxScope.() -> Unit
) {
    val outlineColor = if (darkMode) Color(0xFF394742) else Color(0xFF131816)
    val shadowColor = if (darkMode) Color(0xFF000000) else Color(0xFF131816)
    val rimHighlight = Brush.linearGradient(
        colors = if (darkMode) {
            listOf(Color.White.copy(alpha = 0.18f), Color.Transparent, Color(0xFFC7F750).copy(alpha = 0.10f))
        } else {
            listOf(Color.White.copy(alpha = 0.65f), Color.Transparent, Color(0xFF131816).copy(alpha = 0.08f))
        }
    )
    val offsetDp = if (shadowElevation > 0.dp) shadowElevation.coerceIn(2.dp, 6.dp) else 0.dp

    Box(
        modifier = modifier
            .drawBehind {
                if (offsetDp > 0.dp) {
                    val d = offsetDp.toPx()
                    val outline = shape.createOutline(size, layoutDirection, this)
                    translate(left = d, top = d) {
                        drawOutline(outline = outline, color = shadowColor)
                    }
                }
            }
            .clip(shape)
            .background(tintColor)
            .background(rimHighlight)
            .border(width = 2.dp, color = outlineColor, shape = shape),
        content = content
    )
}

/**
 * 3/7 BorderBeamPill — REPAIRED
 * Uses exact [shape] outline for hard offset shadow + accessible clickable pill.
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
            .semantics { role = Role.Button }
            .drawBehind {
                val d = shadowOffset.toPx()
                val outline = shape.createOutline(size, layoutDirection, this)
                translate(left = d, top = d) {
                    drawOutline(outline = outline, color = outlineColor)
                }
            }
            .clip(shape)
            .background(fillColor)
            .border(width = strokeWidth.coerceAtLeast(2.dp), color = outlineColor, shape = shape)
            .pressBounce(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * 4/7 StudioAcousticRings — REPAIRED
 * Smoothly damped real audio-level reactive concentric rings with reduced-motion fallback.
 */
@Composable
fun StudioAcousticRings(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    level: Float = 0f,
    active: Boolean = true,
    reducedMotion: Boolean = false
) {
    val smoothLevel by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "acoustic_smooth_level"
    )
    val progress = if (active && !reducedMotion && smoothLevel > 0.02f) {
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
        val boost = smoothLevel * 0.16f

        drawCircle(
            color = color.copy(alpha = 0.22f + smoothLevel * 0.25f),
            radius = minR * (1.14f + boost * 0.6f),
            center = Offset(cx, cy),
            style = Stroke(width = 2.dp.toPx())
        )
        if (active && smoothLevel > 0.02f) {
            if (reducedMotion) {
                drawCircle(
                    color = color.copy(alpha = 0.40f + smoothLevel * 0.30f),
                    radius = minR + (maxR - minR) * smoothLevel,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.2.dp.toPx())
                )
            } else {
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
}

/**
 * 5/7 StudioTelemetryPill — RESTORED & FIXED
 * Original bug: `pulsing: Boolean = true` parameter had NO visible animation!
 * Fix: drives smooth scale + alpha pulse on the indicator dot when `pulsing && !reducedMotion`.
 */
@Composable
fun StudioTelemetryPill(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    monoBadge: String? = null,
    pulsing: Boolean = true,
    reducedMotion: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val darkMode = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val pillModifier = if (onClick != null) modifier.pressBounce(onClick = onClick) else modifier

    val pulseScale = if (pulsing && !reducedMotion) {
        val inf = rememberInfiniteTransition(label = "telemetry_dot_pulse")
        inf.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_scale"
        ).value
    } else 1f

    val pulseAlpha = if (pulsing && !reducedMotion) {
        val inf = rememberInfiniteTransition(label = "telemetry_dot_alpha")
        inf.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_alpha"
        ).value
    } else 1f

    LiquidGlassSurface(
        modifier = pillModifier.semantics {
            contentDescription = if (monoBadge.isNullOrBlank()) label else "$label: $monoBadge"
        },
        shape = RoundedCornerShape(999.dp),
        shadowElevation = 3.dp,
        darkMode = darkMode
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                        alpha = pulseAlpha
                    }
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!monoBadge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = dotColor.copy(alpha = if (darkMode) 0.24f else 0.14f)
                ) {
                    Text(
                        text = monoBadge,
                        fontFamily = SpaceMonoLabelFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (darkMode) Color.White else Color(0xFF131816),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

/**
 * 6/7 StudioQuickActionTile — RESTORED & CONNECTED
 * Used in GlassCockpitOverlay and quick action grids with press bounce and accessibility semantics.
 */
@Composable
fun StudioQuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val darkMode = MaterialTheme.colorScheme.background.luminance() < 0.45f
    LiquidGlassSurface(
        modifier = modifier
            .semantics { role = Role.Button; contentDescription = "$title, $subtitle" }
            .pressBounce(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 4.dp,
        darkMode = darkMode
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (darkMode) 0.24f else 0.16f))
                    .border(1.5.dp, if (darkMode) Color(0xFF394742) else Color(0xFF131816), CircleShape)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = if (darkMode) accent else Color(0xFF131816), modifier = Modifier.size(16.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 7/7 StudioGlassChip — RESTORED (fixes caller in SkydiveScreens.kt:6516!)
 */
@Composable
fun StudioGlassChip(
    label: String,
    icon: ImageVector,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val darkMode = MaterialTheme.colorScheme.background.luminance() < 0.45f
    LiquidGlassSurface(
        modifier = modifier
            .semantics { role = Role.Button; contentDescription = label }
            .pressBounce(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        shadowElevation = 3.dp,
        darkMode = darkMode
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Polished Floating Answer Card (compact/expandable, scrollable, speak/retry/close).
 */
@Composable
fun FloatingAnswerCard(
    visible: Boolean,
    title: String,
    answerText: String,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    modifier: Modifier = Modifier,
    onSpeak: () -> Unit = {},
    onRetry: () -> Unit = {},
    onDismiss: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val ink = if (dark) Color(0xFFF2EEE7) else Color(0xFF131816)
    val cardBg = if (dark) Color(0xFF171C1A) else Color(0xFFFFFDF9)
    val badgeBg = when {
        errorMessage != null -> Color(0xFFF87171)
        isLoading -> Color(0xFFFBB964)
        else -> Color(0xFFC7F750)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(140)),
        modifier = modifier
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 4.dp,
            darkMode = dark,
            tintColor = cardBg
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeBg,
                        border = BorderStroke(1.5.dp, Color(0xFF131816))
                    ) {
                        Text(
                            text = when {
                                errorMessage != null -> "ERROR"
                                isLoading -> "THINKING"
                                else -> title.uppercase()
                            },
                            fontFamily = SpaceMonoLabelFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = Color(0xFF131816),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onSpeak, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak answer", tint = ink, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(30.dp)) {
                            Icon(
                                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (expanded) "Collapse" else "Expand",
                                tint = ink,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close answer", tint = ink, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                when {
                    errorMessage != null -> {
                        Text(text = errorMessage, color = Color(0xFFDC2626), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFC7F750),
                            border = BorderStroke(1.5.dp, Color(0xFF131816)),
                            modifier = Modifier.clickable(onClick = onRetry)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color(0xFF131816), modifier = Modifier.size(14.dp))
                                Text("Retry", fontFamily = SpaceMonoLabelFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF131816))
                            }
                        }
                    }
                    isLoading -> {
                        Text(
                            text = "Connected to Agent, Skill & Memory — generating response...",
                            color = ink.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = if (expanded) 340.dp else 120.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = answerText,
                                color = ink,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = if (expanded) Int.MAX_VALUE else 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
