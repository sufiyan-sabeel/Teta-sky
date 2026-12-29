package ai.skydive.agent.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.skydive.agent.core.TetaAgentHub
import ai.skydive.agent.core.TetaCursorStyle
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Smooth 60-120fps Naruto Sharingan & Mangekyo Eye Orb!
 * - level 1 = Crimson 3-Tomoe Sharingan
 * - level 2 = Crimson Mangekyo Sharingan
 */
@Composable
fun TetaSharinganEyeOrb(
    modifier: Modifier = Modifier,
    size: Dp = 148.dp,
    level: Int = 1,
    audioLevel: Float = 0f,
    onClick: () -> Unit = {}
) {
    val infinite = rememberInfiniteTransition(label = "sharingan_eye")
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (level >= 2) 2400 else 3800,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "sharingan_spin"
    )
    val auraPulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sharingan_aura"
    )
    val smoothAudio by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "sharingan_audio"
    )
    val scale = auraPulse + smoothAudio * 0.09f

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val outerR = w * 0.44f

            // Pulsing chakra glow behind eye orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xAAEF4444), Color(0x33DC2626), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = w * 0.50f
                ),
                radius = w * 0.50f,
                center = Offset(cx, cy)
            )

            // Hard Neo-Brutalist ink ring shadow
            drawCircle(
                color = Color(0xFF131816),
                radius = outerR + 3.dp.toPx(),
                center = Offset(cx + 3.dp.toPx(), cy + 3.dp.toPx())
            )

            // Crimson Iris gradient (3D sphere feel)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFEF4444),
                        Color(0xFFDC2626),
                        Color(0xFF7F1D1D),
                        Color(0xFF131816)
                    ),
                    center = Offset(cx - outerR * 0.14f, cy - outerR * 0.18f),
                    radius = outerR * 1.15f
                ),
                radius = outerR,
                center = Offset(cx, cy)
            )

            // Outer thick Ink Black rim
            drawCircle(
                color = Color(0xFF131816),
                radius = outerR,
                center = Offset(cx, cy),
                style = Stroke(width = 4.dp.toPx())
            )

            // Inner Sharingan ring
            val ringR = outerR * 0.60f
            drawCircle(
                color = Color(0xFF131816),
                radius = ringR,
                center = Offset(cx, cy),
                style = Stroke(width = 2.6.dp.toPx())
            )

            // Rotating Sharingan pattern (3-Tomoe or Mangekyo)
            rotate(degrees = spinDeg, pivot = Offset(cx, cy)) {
                if (level >= 2) {
                    // Mangekyo 3-blade star
                    for (i in 0 until 3) {
                        rotate(degrees = i * 120f, pivot = Offset(cx, cy)) {
                            val blade = Path().apply {
                                moveTo(cx, cy - outerR * 0.86f)
                                quadraticTo(cx + outerR * 0.34f, cy - outerR * 0.16f, cx, cy + outerR * 0.18f)
                                quadraticTo(cx - outerR * 0.34f, cy - outerR * 0.16f, cx, cy - outerR * 0.86f)
                                close()
                            }
                            drawPath(blade, color = Color(0xFF131816))
                        }
                    }
                    // Center crimson diamond eye
                    drawCircle(
                        color = Color(0xFFDC2626),
                        radius = outerR * (0.14f + smoothAudio * 0.04f),
                        center = Offset(cx, cy)
                    )
                } else {
                    // Classic 3-Tomoe Sharingan
                    for (i in 0 until 3) {
                        val angleRad = (i * 120.0 - 90.0) * PI / 180.0
                        val tx = cx + (ringR * cos(angleRad)).toFloat()
                        val ty = cy + (ringR * sin(angleRad)).toFloat()
                        val tR = outerR * 0.115f
                        drawCircle(color = Color(0xFF131816), radius = tR, center = Offset(tx, ty))
                        // Curved tomoe tail
                        val tailAngle = angleRad - 0.55
                        val tailX = cx + ((ringR + tR * 0.3f) * cos(tailAngle)).toFloat()
                        val tailY = cy + ((ringR + tR * 0.3f) * sin(tailAngle)).toFloat()
                        drawLine(
                            color = Color(0xFF131816),
                            start = Offset(tx, ty),
                            end = Offset(tailX, tailY),
                            strokeWidth = tR * 0.88f,
                            cap = StrokeCap.Round
                        )
                    }
                    // Center black pupil (audio-reactive dilation)
                    drawCircle(
                        color = Color(0xFF131816),
                        radius = outerR * (0.20f + smoothAudio * 0.05f),
                        center = Offset(cx, cy)
                    )
                }
            }

            // Crisp anime specular eye gloss highlight
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = outerR * 0.13f,
                center = Offset(cx - outerR * 0.30f, cy - outerR * 0.30f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = outerR * 0.05f,
                center = Offset(cx - outerR * 0.14f, cy - outerR * 0.42f)
            )
        }
    }
}

/**
 * Smooth Neo-Brutalist 3D Anime Robot Orb renderer for custom anime companions.
 */
@Composable
fun TetaAnimeOrbAvatar(
    characterId: String,
    modifier: Modifier = Modifier,
    size: Dp = 148.dp,
    audioLevel: Float = 0f,
    sharinganLevel: Int = 0,
    onClick: () -> Unit = {}
) {
    if (sharinganLevel > 0 || characterId == "sharingan") {
        TetaSharinganEyeOrb(
            modifier = modifier,
            size = size,
            level = if (sharinganLevel > 0) sharinganLevel else 1,
            audioLevel = audioLevel,
            onClick = onClick
        )
        return
    }

    val infinite = rememberInfiniteTransition(label = "anime_orb")
    val bobY by infinite.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_bob"
    )
    val smoothAudio by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "orb_audio"
    )

    val (baseA, baseB, eyeColor) = when (characterId) {
        "kitsune_bot" -> Triple(Color(0xFFFBB964), Color(0xFFF87171), Color(0xFF131816))
        "cyber_ninja" -> Triple(Color(0xFF171C1A), Color(0xFF7AE5C8), Color(0xFFC7F750))
        "mecha_chibi" -> Triple(Color(0xFFC4B5FD), Color(0xFF7AE5C8), Color(0xFF131816))
        else -> Triple(Color(0xFFC7F750), Color(0xFF7AE5C8), Color(0xFF131816)) // void_sage / default 3D orb
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { translationY = bobY }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val cx = w / 2f
            val cy = this.size.height / 2f
            val r = w * 0.36f

            // Hard Neo-Brutalist offset shadow
            drawCircle(
                color = Color(0xFF131816),
                radius = r + 2.dp.toPx(),
                center = Offset(cx + 4.dp.toPx(), cy + 4.dp.toPx())
            )

            // Character ears / horns for anime silhouette
            when (characterId) {
                "kitsune_bot" -> {
                    val leftEar = Path().apply {
                        moveTo(cx - r * 0.65f, cy - r * 0.55f)
                        lineTo(cx - r * 0.90f, cy - r * 1.25f)
                        lineTo(cx - r * 0.18f, cy - r * 0.85f)
                        close()
                    }
                    val rightEar = Path().apply {
                        moveTo(cx + r * 0.65f, cy - r * 0.55f)
                        lineTo(cx + r * 0.90f, cy - r * 1.25f)
                        lineTo(cx + r * 0.18f, cy - r * 0.85f)
                        close()
                    }
                    drawPath(leftEar, color = baseB)
                    drawPath(leftEar, color = Color(0xFF131816), style = Stroke(3.dp.toPx()))
                    drawPath(rightEar, color = baseB)
                    drawPath(rightEar, color = Color(0xFF131816), style = Stroke(3.dp.toPx()))
                }
                "mecha_chibi" -> {
                    drawLine(
                        color = Color(0xFF131816),
                        start = Offset(cx - r * 0.55f, cy - r * 0.72f),
                        end = Offset(cx - r * 0.85f, cy - r * 1.20f),
                        strokeWidth = 5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFF131816),
                        start = Offset(cx + r * 0.55f, cy - r * 0.72f),
                        end = Offset(cx + r * 0.85f, cy - r * 1.20f),
                        strokeWidth = 5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                "cyber_ninja" -> {
                    // Floating orbital ninja halo
                    drawOval(
                        color = Color(0xFFC7F750),
                        topLeft = Offset(cx - r * 1.15f, cy - r * 0.28f),
                        size = Size(r * 2.3f, r * 0.56f),
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
            }

            // 3D-shaded spherical orb body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.75f), baseA, baseB),
                    center = Offset(cx - r * 0.32f, cy - r * 0.32f),
                    radius = r * 1.35f
                ),
                radius = r,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color(0xFF131816),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = 3.5.dp.toPx())
            )

            // Dark visor capsule face
            val visorW = r * 1.36f
            val visorH = r * 0.62f
            drawRoundRect(
                color = Color(0xFF131816),
                topLeft = Offset(cx - visorW / 2f, cy - visorH / 2f),
                size = Size(visorW, visorH),
                cornerRadius = CornerRadius(visorH / 2f, visorH / 2f)
            )

            // Glowing animated anime eyes inside visor
            val eyeR = r * (0.14f + smoothAudio * 0.04f)
            val eyeFill = if (characterId == "cyber_ninja") eyeColor else Color(0xFFC7F750)
            drawCircle(color = eyeFill, radius = eyeR, center = Offset(cx - r * 0.28f, cy - r * 0.03f))
            drawCircle(color = eyeFill, radius = eyeR, center = Offset(cx + r * 0.28f, cy - r * 0.03f))

            // Audio-reactive neon mouth bar
            val mouthW = r * (0.34f + smoothAudio * 0.22f)
            val mouthH = (2.5.dp.toPx() + smoothAudio * 6.dp.toPx())
            drawRoundRect(
                color = Color(0xFF7AE5C8),
                topLeft = Offset(cx - mouthW / 2f, cy + r * 0.14f),
                size = Size(mouthW, mouthH),
                cornerRadius = CornerRadius(mouthH / 2f, mouthH / 2f)
            )

            // Glossy sphere rim highlight
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = r * 0.15f,
                center = Offset(cx - r * 0.34f, cy - r * 0.42f)
            )
        }
    }
}

/**
 * Always-clear Neo-Brutalist status strip announcing:
 * "Connected: Agent • Skill • Memory" before answering!
 */
@Composable
fun TetaConnectionStatusPill(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val state by TetaAgentHub.state.collectAsState()
    val accent = if (state.sharinganLevel > 0) Color(0xFFEF4444) else Color(0xFFC7F750)
    val ink = Color(0xFF131816)

    Box(
        modifier = modifier
            .drawBehind {
                drawRoundRect(
                    color = ink,
                    topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(10.dp.toPx())
                )
            }
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFFFFDF9))
            .border(2.dp, ink, RoundedCornerShape(10.dp))
            .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .border(1.dp, ink, CircleShape)
            )
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (compact) {
                    "AGENT • SKILL • MEM(${state.memoryCount})"
                } else {
                    "Connected: Agent • Skill (${state.activeSkillName}) • Memory (${state.memoryCount})"
                },
                fontFamily = SpaceMonoLabelFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 10.sp else 11.sp,
                color = ink
            )
        }
    }
}

/**
 * Compact Neo-Brutalist control panel for Sharingan Mode, Hide/Show Orb,
 * Voice Wake ("Hey teta"), and Custom Cursors.
 */
@Composable
fun TetaControlStrip(
    modifier: Modifier = Modifier,
    onHideOrbChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val state by TetaAgentHub.state.collectAsState()
    val cursorStyle by TetaAgentHub.currentCursorStyle.collectAsState()
    val ink = Color(0xFF131816)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Live Agent • Skill • Memory banner
        TetaConnectionStatusPill(modifier = Modifier.fillMaxWidth())

        // Quick action row: Sharingan Toggle + Hide/Show Orb + Wake word badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Sharingan Eye Mode cycler
            val sharinganLabel = when (state.sharinganLevel) {
                1 -> "Sharingan: 3-Tomoe"
                2 -> "Sharingan: Mangekyo"
                else -> "Sharingan: OFF"
            }
            val sharinganBg = if (state.sharinganLevel > 0) Color(0xFFF87171) else Color(0xFFFFFDF9)
            NeoActionChip(
                label = sharinganLabel,
                bg = sharinganBg,
                onClick = { TetaAgentHub.cycleSharinganMode(context) }
            )

            // Hide / Show Orb button
            NeoActionChip(
                label = if (state.orbHidden) "Show Orb" else "Hide Orb",
                bg = if (state.orbHidden) Color(0xFFC7F750) else Color(0xFFE7E2D8),
                icon = if (state.orbHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                onClick = {
                    val next = !state.orbHidden
                    TetaAgentHub.setOrbHidden(context, next)
                    onHideOrbChange(next)
                }
            )

            // Wake word status pill
            NeoActionChip(
                label = "Wake: \"teta\"",
                bg = Color(0xFF7AE5C8),
                icon = Icons.Rounded.Mic,
                onClick = {}
            )

            // Memory badge
            NeoActionChip(
                label = "Memory: ${state.memoryCount}",
                bg = Color(0xFFC4B5FD),
                icon = Icons.Rounded.Memory,
                onClick = {}
            )
        }

        // Cursor style picker row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CURSOR:",
                fontFamily = SpaceMonoLabelFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            for (style in TetaCursorStyle.entries) {
                val selected = style == cursorStyle
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) Color(android.graphics.Color.parseColor(style.accentHex)) else Color(0xFFFFFDF9),
                    border = BorderStroke(if (selected) 2.5.dp else 1.5.dp, ink),
                    modifier = Modifier.clickable {
                        TetaAgentHub.setCursorStyle(context, style)
                    }
                ) {
                    Text(
                        text = style.label,
                        fontFamily = SpaceMonoLabelFamily,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 10.sp,
                        color = ink,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Animated preview when orb is visible
        AnimatedVisibility(
            visible = !state.orbHidden && state.sharinganLevel > 0,
            enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
            exit = fadeOut() + scaleOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                TetaSharinganEyeOrb(
                    size = 92.dp,
                    level = state.sharinganLevel,
                    onClick = { TetaAgentHub.cycleSharinganMode(context) }
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (state.sharinganLevel >= 2) "MANGEKYO ACTIVE" else "SHARINGAN ACTIVE",
                        fontFamily = SpaceMonoLabelFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color(0xFFDC2626)
                    )
                    Text(
                        text = "Tap eye orb to evolve • Say \"normal orb\" to exit",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun NeoActionChip(
    label: String,
    bg: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    val ink = Color(0xFF131816)
    Box(
        modifier = Modifier
            .drawBehind {
                drawRoundRect(
                    color = ink,
                    topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(10.dp.toPx())
                )
            }
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(2.dp, ink, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(14.dp))
            }
            Text(
                text = label,
                fontFamily = SpaceMonoLabelFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = ink
            )
        }
    }
}
