package ai.skydive.agent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily

@Composable
internal fun CreatorChannelRow(youtube: Boolean, original: Boolean, open: () -> Unit) {
    val platform = if (youtube) "YouTube" else "WhatsApp"
    val title = if (!original) "$platform channel" else if (youtube) "Umaiz Sufiyan" else "teta(∅)-sky"
    val action = if (youtube) "Subscribe" else "Follow"
    val dark = MaterialTheme.colorScheme.surface.luminance() < .45f
    val ink = if (dark) Color(0xFFF2EEE7) else Color(0xFF131816)
    val shadowColor = if (dark) Color(0xFF000000) else Color(0xFF131816)
    val badgeBg = if (youtube) Color(0xFFC7F750) else Color(0xFF7AE5C8)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth < 268.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val cta: @Composable () -> Unit = {
            val pillShape = RoundedCornerShape(10.dp)
            Box(
                modifier = (if (stacked) Modifier.fillMaxWidth() else Modifier)
                    .drawBehind {
                        drawRoundRect(
                            color = shadowColor,
                            topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                            size = size,
                            cornerRadius = CornerRadius(10.dp.toPx())
                        )
                    }
                    .clip(pillShape)
                    .background(if (youtube) Color(0xFFC7F750) else Color(0xFF7AE5C8))
                    .clickable(onClick = open)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = action.uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = SpaceMonoLabelFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = Color(0xFF131816)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClickLabel = "Open $platform channel", onClick = open)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (original) {
                        Surface(
                            modifier = Modifier.size(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = badgeBg,
                            border = BorderStroke(2.dp, ink)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (youtube) "US" else "∅",
                                    fontFamily = SpaceMonoLabelFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Color(0xFF131816)
                                )
                            }
                        }
                    }
                    Column {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ink
                        )
                        if (original) {
                            Text(
                                "$platform • teta(∅)-sky",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = SpaceMonoLabelFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (!stacked) cta()
            }
            if (stacked) cta()
        }
    }
}
