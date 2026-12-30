package ai.skydive.agent.ui

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.skydive.agent.ui.theme.ManropeDisplayFamily
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * Real device telemetry snapshot sampled strictly from Android system services.
 * Zero fake/simulated data.
 */
data class RealCockpitTelemetry(
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val ramUsedPercent: Int = 0,
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 0L,
    val networkLabel: String = "Offline",
    val isOnline: Boolean = false,
    val memoryFactsCount: Int = 0,
    val connectedMcpCount: Int = 0,
    val savedPdfCount: Int = 0
)

fun readRealCockpitTelemetry(
    context: Context,
    memoryFactsCount: Int,
    connectedMcpCount: Int,
    savedPdfCount: Int
): RealCockpitTelemetry {
    val batteryIntent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1

    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)
    val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
    val availMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)
    val usedMb = (totalMb - availMb).coerceAtLeast(0L)
    val usedPct = ((usedMb * 100L) / totalMb).toInt().coerceIn(0, 100)

    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val net = cm?.activeNetwork
    val caps = cm?.getNetworkCapabilities(net)
    val (online, netLabel) = when {
        caps == null -> false to "Offline"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true to "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true to "Cellular"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true to "Ethernet"
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> true to "Online"
        else -> false to "Offline"
    }

    return RealCockpitTelemetry(
        batteryPercent = batteryPct,
        isCharging = charging,
        ramUsedPercent = usedPct,
        ramUsedMb = usedMb,
        ramTotalMb = totalMb,
        networkLabel = netLabel,
        isOnline = online,
        memoryFactsCount = memoryFactsCount,
        connectedMcpCount = connectedMcpCount,
        savedPdfCount = savedPdfCount
    )
}

/**
 * Translucent Glass Cockpit Overlay card paired with Neo-Brutalist borders & real telemetry.
 */
@Composable
fun TetaGlassCockpitPanel(
    aiStatusLabel: String,
    isListening: Boolean,
    voiceAmplitude: Float,
    memoryFactsCount: Int,
    connectedMcpCount: Int,
    savedPdfCount: Int,
    onOpenMemory: () -> Unit,
    onOpenPdfStudio: () -> Unit,
    onOpenMcpServers: () -> Unit,
    onOpenGameCenter: () -> Unit,
    onOpenAgentWorkspace: () -> Unit,
    onOpenAbout: () -> Unit,
    onMicClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dark = TetaPalette.isDark()
    var telemetry by remember {
        mutableStateOf(readRealCockpitTelemetry(context, memoryFactsCount, connectedMcpCount, savedPdfCount))
    }

    LaunchedEffect(memoryFactsCount, connectedMcpCount, savedPdfCount) {
        while (true) {
            telemetry = readRealCockpitTelemetry(context, memoryFactsCount, connectedMcpCount, savedPdfCount)
            delay(4_000L)
        }
    }

    val reflectionShift by rememberInfiniteTransition(label = "cockpit_reflection").animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "reflection_x"
    )

    val glassFill = if (dark) {
        Color(0xFF141B19).copy(alpha = 0.82f)
    } else {
        Color(0xFFFFFDF9).copy(alpha = 0.88f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .neoBrutalistCard(
                fillColor = glassFill,
                borderColor = TetaPalette.border(),
                shadowColor = TetaPalette.shadow(),
                cornerRadius = 20.dp,
                borderWidth = 2.dp,
                shadowOffset = 4.dp
            )
            .drawWithContent {
                drawContent()
                // Subtle specular glass reflection sweep
                val rx = size.width * reflectionShift
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (dark) 0.06f else 0.22f),
                            Color.Transparent
                        ),
                        start = Offset(rx - 90f, 0f),
                        end = Offset(rx + 90f, size.height)
                    )
                )
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row: Logo, Brand, Live AI Status pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TetaLogoMark(size = 36.dp, showShadow = false)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "teta(∅)-sky cockpit",
                    fontFamily = ManropeDisplayFamily,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TetaPalette.text(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (telemetry.isOnline) "NET: ${telemetry.networkLabel}" else "NET: OFFLINE MODE",
                    fontFamily = SpaceMonoLabelFamily,
                    fontSize = 10.sp,
                    color = TetaPalette.muted(),
                    maxLines = 1
                )
            }
            NeoBrutalistBadge(
                text = aiStatusLabel,
                bgColor = if (isListening) TetaPalette.AcidLime else if (telemetry.isOnline) TetaPalette.Mint else TetaPalette.Amber,
                textColor = TetaPalette.Ink
            )
        }

        // Real Voice Activity Visualizer
        VoiceActivityBar(
            active = isListening || voiceAmplitude > 0.04f,
            amplitude = voiceAmplitude,
            onClick = onMicClick
        )

        // Real System Telemetry Meters
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CockpitMetricTile(
                label = "BAT",
                value = if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%${if (telemetry.isCharging) "⚡" else ""}" else "N/A",
                progress = if (telemetry.batteryPercent >= 0) telemetry.batteryPercent / 100f else 0f,
                accent = if (telemetry.batteryPercent in 0..20 && !telemetry.isCharging) TetaPalette.Coral else TetaPalette.AcidLime,
                modifier = Modifier.weight(1f)
            )
            CockpitMetricTile(
                label = "RAM",
                value = "${telemetry.ramUsedPercent}%",
                progress = telemetry.ramUsedPercent / 100f,
                accent = TetaPalette.Mint,
                modifier = Modifier.weight(1f)
            )
            CockpitMetricTile(
                label = "MEM",
                value = "${telemetry.memoryFactsCount}",
                progress = (telemetry.memoryFactsCount / 50f).coerceIn(0f, 1f),
                accent = TetaPalette.Amber,
                modifier = Modifier.weight(1f)
            )
            CockpitMetricTile(
                label = "MCP",
                value = "${telemetry.connectedMcpCount}",
                progress = if (telemetry.connectedMcpCount > 0) 1f else 0f,
                accent = if (telemetry.connectedMcpCount > 0) TetaPalette.AcidLime else TetaPalette.muted(),
                modifier = Modifier.weight(1f)
            )
        }

        // Quick Actions Grid — every button wired to a real screen
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CockpitActionChip(
                icon = Icons.Rounded.Psychology,
                label = "Memory",
                sub = "${telemetry.memoryFactsCount} facts",
                accent = TetaPalette.AcidLime,
                onClick = onOpenMemory,
                modifier = Modifier.weight(1f)
            )
            CockpitActionChip(
                icon = Icons.Rounded.Description,
                label = "PDF Studio",
                sub = "${telemetry.savedPdfCount} docs",
                accent = TetaPalette.Mint,
                onClick = onOpenPdfStudio,
                modifier = Modifier.weight(1f)
            )
            CockpitActionChip(
                icon = Icons.Rounded.Dns,
                label = "MCP",
                sub = "${telemetry.connectedMcpCount} live",
                accent = TetaPalette.Amber,
                onClick = onOpenMcpServers,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CockpitActionChip(
                icon = Icons.Rounded.Games,
                label = "Games",
                sub = "12 offline",
                accent = TetaPalette.Coral,
                onClick = onOpenGameCenter,
                modifier = Modifier.weight(1f)
            )
            CockpitActionChip(
                icon = Icons.Rounded.AutoAwesome,
                label = "Workspace",
                sub = "Agent",
                accent = TetaPalette.Mint,
                onClick = onOpenAgentWorkspace,
                modifier = Modifier.weight(1f)
            )
            CockpitActionChip(
                icon = Icons.Rounded.Info,
                label = "About",
                sub = "Umaiz",
                accent = TetaPalette.AcidLime,
                onClick = onOpenAbout,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun VoiceActivityBar(
    active: Boolean,
    amplitude: Float,
    onClick: () -> Unit
) {
    val dark = TetaPalette.isDark()
    val waveBarColor = if (active) TetaPalette.AcidLime else TetaPalette.muted().copy(alpha = 0.55f)
    val phase by rememberInfiniteTransition(label = "voice_wave").animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (dark) Color(0xFF0A0F0E) else Color(0xFFE7E2D8))
            .border(1.5.dp, TetaPalette.border().copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (active) TetaPalette.AcidLime else TetaPalette.surface())
                .border(1.5.dp, TetaPalette.Ink, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = "Voice Input",
                tint = if (active) TetaPalette.Ink else TetaPalette.text(),
                modifier = Modifier.size(16.dp)
            )
        }
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(22.dp)
        ) {
            val barCount = 24
            val gap = 4f
            val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
            val midY = size.height / 2f
            val amp = if (active) amplitude.coerceIn(0.22f, 1f) else 0.12f
            for (i in 0 until barCount) {
                val wave = ((sin(phase + i * 0.55f) + 1f) * 0.5f)
                val h = (size.height * (0.18f + wave * amp * 0.82f)).coerceIn(3f, size.height)
                val x = i * (barW + gap)
                drawRoundRect(
                    color = waveBarColor,
                    topLeft = Offset(x, midY - h / 2f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
        Text(
            text = if (active) "LIVE" else "TAP",
            fontFamily = SpaceMonoLabelFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) TetaPalette.AcidLime else TetaPalette.muted()
        )
    }
}

@Composable
private fun CockpitMetricTile(
    label: String,
    value: String,
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val dark = TetaPalette.isDark()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (dark) Color(0xFF0E1412) else Color(0xFFF6F3EC))
            .border(1.2.dp, TetaPalette.border().copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            fontFamily = SpaceMonoLabelFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = TetaPalette.muted(),
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = SpaceMonoLabelFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = TetaPalette.text(),
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(TetaPalette.muted().copy(alpha = 0.22f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
        }
    }
}

@Composable
private fun CockpitActionChip(
    icon: ImageVector,
    label: String,
    sub: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = TetaPalette.isDark()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (dark) Color(0xFF1A2220) else Color(0xFFFFFFFF))
            .border(1.5.dp, TetaPalette.border().copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent)
                    .border(1.dp, TetaPalette.Ink, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = TetaPalette.Ink,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                fontFamily = ManropeDisplayFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = TetaPalette.text(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = sub,
            fontFamily = SpaceMonoLabelFamily,
            fontSize = 9.sp,
            color = TetaPalette.muted(),
            maxLines = 1
        )
    }
}

/**
 * Expandable Floating Answer Card integrated into Liquid Studio & Neo-Brutalist Glass Cockpit.
 */
@Composable
fun TetaFloatingAnswerCard(
    title: String,
    answerText: String,
    onSpeak: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember(answerText) { mutableStateOf(false) }
    val dark = TetaPalette.isDark()

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, TetaPalette.border(), RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 6.dp,
        darkMode = dark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NeoBrutalistBadge(text = "ANSWER", bgColor = TetaPalette.AcidLime)
                Text(
                    text = title,
                    fontFamily = ManropeDisplayFamily,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TetaPalette.text(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (onSpeak != null) {
                    IconButton(onClick = onSpeak, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak answer", tint = TetaPalette.text(), modifier = Modifier.size(18.dp))
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = TetaPalette.text(),
                    modifier = Modifier.size(20.dp)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TetaPalette.muted(), modifier = Modifier.size(17.dp))
                }
            }
            AnimatedVisibility(
                visible = true,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (expanded) 340.dp else 96.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    TetaRichMessageContent(
                        content = answerText,
                        darkMode = dark
                    )
                }
            }
        }
    }
}
