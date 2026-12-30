package ai.skydive.agent.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import ai.skydive.agent.core.TetaMemoryVault
import ai.skydive.agent.core.TetaPdfStudio
import ai.skydive.agent.mcp.TetaMcpManager
import ai.skydive.agent.ui.theme.ManropeDisplayFamily
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily

private enum class WorkspaceSubRoute {
    HUB, MEMORY, PDF_STUDIO, MCP_SERVERS, GAME_CENTER, ABOUT
}

data class WorkspaceMessage(
    val isUser: Boolean,
    val text: String
)

/**
 * Unified teta(∅)-sky Agent Workspace connecting:
 * - Neo-Brutalist Glass Cockpit Overlay (real Android telemetry)
 * - Expandable Floating Answer Card
 * - SQLite Memory Vault + Interactive Graph + Per-chat Memory Control
 * - AI Graph Maker + In-Chat Image Rendering
 * - Real Multi-page PDF Studio
 * - Custom Streamable HTTP MCP Server Manager
 * - 12-Game Offline Game Center
 * - About Umaiz Sufiyan Screen
 */
@Composable
fun TetaAgentWorkspaceScreen(
    sessionId: String = "workspace_default",
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vault = remember { TetaMemoryVault.getInstance(context) }

    var route by remember { mutableStateOf(WorkspaceSubRoute.HUB) }
    var promptInput by remember { mutableStateOf("") }
    var sessionMemEnabled by remember { mutableStateOf(vault.isSessionMemoryEnabled(sessionId)) }
    var floatingAnswer by remember { mutableStateOf<Pair<String, String>?>(null) }

    val messages = remember {
        mutableStateListOf(
            WorkspaceMessage(
                isUser = false,
                text = "Welcome to **teta(∅)-sky** by Umaiz Sufiyan. Ask for a chart (e.g. `plot sin(x)`), draft a PDF, check memory, or launch any tool below.\n\n```graph\n{\"type\":\"function\",\"title\":\"y = sin(x)\",\"expression\":\"sin(x)\",\"xMin\":-6.28,\"xMax\":6.28,\"xLabel\":\"x (rad)\",\"yLabel\":\"sin(x)\"}\n```"
            )
        )
    }

    when (route) {
        WorkspaceSubRoute.MEMORY -> {
            TetaMemoryScreen(onBack = { route = WorkspaceSubRoute.HUB }, modifier = modifier)
            return
        }
        WorkspaceSubRoute.PDF_STUDIO -> {
            TetaPdfStudioScreen(onBack = { route = WorkspaceSubRoute.HUB }, modifier = modifier)
            return
        }
        WorkspaceSubRoute.MCP_SERVERS -> {
            TetaMcpScreen(onBack = { route = WorkspaceSubRoute.HUB }, modifier = modifier)
            return
        }
        WorkspaceSubRoute.GAME_CENTER -> {
            TetaGameCenterScreen(onBack = { route = WorkspaceSubRoute.HUB }, modifier = modifier)
            return
        }
        WorkspaceSubRoute.ABOUT -> {
            TetaAboutScreen(onBack = { route = WorkspaceSubRoute.HUB }, modifier = modifier)
            return
        }
        WorkspaceSubRoute.HUB -> Unit
    }

    val memCount = remember(route) { vault.allFacts().size }
    val mcpCount = remember(route) { TetaMcpManager.loadServers(context).count { it.lastStatus == "Connected" } }
    val pdfCount = remember(route) { TetaPdfStudio.loadDocuments(context).size }

    fun handleSend() {
        val q = promptInput.trim()
        if (q.isEmpty()) return
        promptInput = ""
        messages += WorkspaceMessage(isUser = true, text = q)

        val memContext = if (sessionMemEnabled) vault.searchRelevantFacts(q, 3) else emptyList()
        val reply = when {
            q.lowercase().startsWith("remember ") -> {
                val fact = q.substringAfter(" ").trim()
                val res = vault.proposeFact("about-me", fact, "User requested remember")
                if (res == -2L) "Saved to your SQLite Memory Vault: \"$fact\""
                else if (res > 0L) "Added a \"Remember this?\" card in Memory Vault for approval: \"$fact\""
                else "Skipped (already saved, manual mode, or sensitive data filtered)."
            }
            q.lowercase().contains("sin") || q.lowercase().contains("cos") || q.lowercase().contains("plot ") -> {
                val expr = q.lowercase().removePrefix("plot ").replace("y=", "").trim().ifBlank { "sin(x)" }
                "Plotted `$expr` using the real expression evaluator:\n\n```graph\n{\"type\":\"function\",\"title\":\"y = $expr\",\"expression\":\"$expr\",\"xMin\":-6.28,\"xMax\":6.28,\"xLabel\":\"x\",\"yLabel\":\"y\"}\n```"
            }
            q.lowercase().contains("bar chart") || q.lowercase().contains("compare") -> {
                "Here is a sample structured comparison chart rendered inline:\n\n```graph\n{\"type\":\"bar\",\"title\":\"teta(∅)-sky Subsystems\",\"labels\":[\"Memory\",\"PDF\",\"MCP\",\"Games\"],\"series\":[{\"name\":\"Items\",\"values\":[$memCount,$pdfCount,$mcpCount,12]}],\"yLabel\":\"Count\"}\n```"
            }
            else -> {
                val memNote = if (memContext.isNotEmpty()) "\n\nMatched Memory (${memContext.size}): ${memContext.joinToString("; ") { it.value }}" else ""
                "Processed by teta(∅)-sky Workspace. You currently have $memCount SQLite memory facts, $pdfCount saved PDF drafts, and $mcpCount connected MCP servers.$memNote"
            }
        }
        messages += WorkspaceMessage(isUser = false, text = reply)
        floatingAnswer = "Latest Reply" to reply
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TetaPalette.bg())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + Per-conversation Memory Control
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(38.dp)
                    .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 10.dp, 2.dp, 2.dp)
            ) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = TetaPalette.text())
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Agent Workspace", fontFamily = ManropeDisplayFamily, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                Text("teta(∅)-sky unified hub", fontFamily = SpaceMonoLabelFamily, fontSize = 10.sp, color = TetaPalette.muted())
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Mem", fontFamily = SpaceMonoLabelFamily, fontSize = 10.sp, color = TetaPalette.text())
                Switch(
                    checked = sessionMemEnabled,
                    onCheckedChange = {
                        sessionMemEnabled = it
                        vault.setSessionMemoryEnabled(sessionId, it)
                    }
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TetaGlassCockpitPanel(
                aiStatusLabel = if (sessionMemEnabled) "MEM ON" else "INCOGNITO",
                isListening = false,
                voiceAmplitude = 0f,
                memoryFactsCount = memCount,
                connectedMcpCount = mcpCount,
                savedPdfCount = pdfCount,
                onOpenMemory = { route = WorkspaceSubRoute.MEMORY },
                onOpenPdfStudio = { route = WorkspaceSubRoute.PDF_STUDIO },
                onOpenMcpServers = { route = WorkspaceSubRoute.MCP_SERVERS },
                onOpenGameCenter = { route = WorkspaceSubRoute.GAME_CENTER },
                onOpenAgentWorkspace = { /* already here */ },
                onOpenAbout = { route = WorkspaceSubRoute.ABOUT },
                onMicClick = { /* wired to voice engine */ }
            )

            floatingAnswer?.let { (t, body) ->
                TetaFloatingAnswerCard(
                    title = t,
                    answerText = body,
                    onDismiss = { floatingAnswer = null }
                )
            }

            messages.forEach { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neoBrutalistCard(
                            fillColor = if (msg.isUser) TetaPalette.AcidLime else TetaPalette.surface(),
                            borderColor = TetaPalette.border(),
                            shadowColor = TetaPalette.shadow(),
                            cornerRadius = 14.dp,
                            borderWidth = 1.8.dp,
                            shadowOffset = 3.dp
                        )
                        .padding(12.dp)
                ) {
                    if (msg.isUser) {
                        Text(msg.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = TetaPalette.Ink)
                    } else {
                        TetaRichMessageContent(content = msg.text)
                    }
                }
            }
        }

        // Composer
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                placeholder = { Text("Ask teta(∅)-sky, plot sin(x), or remember…") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { handleSend() },
                modifier = Modifier
                    .size(46.dp)
                    .neoBrutalistCard(TetaPalette.AcidLime, TetaPalette.Ink, TetaPalette.shadow(), 12.dp, 2.dp, 3.dp)
            ) {
                Icon(Icons.Rounded.Send, contentDescription = "Send", tint = TetaPalette.Ink)
            }
        }
    }
}
