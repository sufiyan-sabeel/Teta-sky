package ai.skydive.agent.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.skydive.agent.BuildConfig
import ai.skydive.agent.core.JarvisIdentity
import ai.skydive.agent.ui.theme.ManropeDisplayFamily
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily

@Composable
fun TetaAboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var starred by remember { mutableStateOf(false) }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TetaPalette.bg())
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .neoBrutalistCard(
                        fillColor = TetaPalette.surface(),
                        borderColor = TetaPalette.border(),
                        shadowColor = TetaPalette.shadow(),
                        cornerRadius = 10.dp,
                        borderWidth = 2.dp,
                        shadowOffset = 3.dp
                    )
            ) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = TetaPalette.text())
            }
            Text(
                text = "About teta(∅)-sky",
                fontFamily = ManropeDisplayFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = TetaPalette.text()
            )
        }

        // Hero Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neoBrutalistCard(
                    fillColor = TetaPalette.surface(),
                    borderColor = TetaPalette.border(),
                    shadowColor = TetaPalette.shadow(),
                    cornerRadius = 20.dp,
                    borderWidth = 2.dp,
                    shadowOffset = 5.dp
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TetaLogoMark(size = 64.dp, showShadow = true)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = JarvisIdentity.APP_BRAND,
                        fontFamily = ManropeDisplayFamily,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = TetaPalette.text()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NeoBrutalistBadge(text = "v${BuildConfig.VERSION_NAME}", bgColor = TetaPalette.AcidLime)
                        NeoBrutalistBadge(text = "NEO-BRUTALIST", bgColor = TetaPalette.Mint)
                    }
                }
            }
            Text(
                text = "A voice-first Android AI productivity cockpit featuring SQLite Memory Vault with interactive Obsidian-style graph, AI Graph Maker, In-Chat Image Rendering, real multi-page PDF Studio, custom MCP Server Manager, and 12 offline playable games.",
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = TetaPalette.text()
            )
        }

        // Creator Info Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neoBrutalistCard(
                    fillColor = TetaPalette.AcidLime,
                    borderColor = TetaPalette.Ink,
                    shadowColor = TetaPalette.shadow(),
                    cornerRadius = 20.dp,
                    borderWidth = 2.dp,
                    shadowOffset = 5.dp
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NeoBrutalistBadge(text = "CREATOR", bgColor = TetaPalette.Ink, textColor = TetaPalette.AcidLime)
            Text(
                text = JarvisIdentity.CREATOR_NAME,
                fontFamily = ManropeDisplayFamily,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = TetaPalette.Ink
            )
            Text(
                text = "${JarvisIdentity.CREATOR_HANDLE} · Chikkamagaluru, Karnataka, India",
                fontFamily = SpaceMonoLabelFamily,
                fontSize = 11.5.sp,
                color = TetaPalette.Ink.copy(alpha = 0.85f)
            )
            Text(
                text = "Student developer building mobile-first AI assistants, Android productivity tools, CloudZen, MovieZen, and Neo-Brutalist interfaces.",
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                color = TetaPalette.Ink
            )
            Spacer(modifier = Modifier.height(4.dp))
            NeoBrutalistButton(
                text = if (starred) "Starred on GitHub ★" else "Star this Repo on GitHub",
                icon = if (starred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                bgColor = TetaPalette.Ink,
                contentColor = TetaPalette.AcidLime,
                onClick = {
                    starred = true
                    openUrl(JarvisIdentity.GITHUB_REPO_URL)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Social & Repository Links
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neoBrutalistCard(
                    fillColor = TetaPalette.surface(),
                    borderColor = TetaPalette.border(),
                    shadowColor = TetaPalette.shadow(),
                    cornerRadius = 20.dp,
                    borderWidth = 2.dp,
                    shadowOffset = 4.dp
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Connect & Links",
                fontFamily = ManropeDisplayFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TetaPalette.text()
            )
            NeoBrutalistButton(
                text = "GitHub · @sufiyan-sabeel",
                icon = Icons.Rounded.Code,
                bgColor = TetaPalette.Mint,
                contentColor = TetaPalette.Ink,
                onClick = { openUrl(JarvisIdentity.GITHUB_PROFILE_URL) },
                modifier = Modifier.fillMaxWidth()
            )
            NeoBrutalistButton(
                text = "Instagram · @sufiyan_sabeel",
                icon = Icons.Rounded.Public,
                bgColor = TetaPalette.Amber,
                contentColor = TetaPalette.Ink,
                onClick = { openUrl(JarvisIdentity.INSTAGRAM_URL) },
                modifier = Modifier.fillMaxWidth()
            )
            NeoBrutalistButton(
                text = "YouTube · NEXT//NOW",
                icon = Icons.Rounded.PlayCircle,
                bgColor = TetaPalette.Coral,
                contentColor = TetaPalette.Ink,
                onClick = { openUrl(JarvisIdentity.YOUTUBE_URL) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Architecture Credits
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(1.5.dp, TetaPalette.border().copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                .padding(14.dp)
        ) {
            Text(
                text = "Built on SQLite Memory Vault · CloudZen-inspired Graph Architecture · Native Android PdfDocument · Streamable HTTP MCP Client · Compose Canvas Charts · 12 Offline Kotlin Game Engines.",
                fontFamily = SpaceMonoLabelFamily,
                fontSize = 10.5.sp,
                lineHeight = 16.sp,
                color = TetaPalette.muted()
            )
        }
    }
}
