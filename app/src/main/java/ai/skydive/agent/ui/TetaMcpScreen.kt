package ai.skydive.agent.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.skydive.agent.mcp.TetaMcpManager
import ai.skydive.agent.mcp.TetaMcpServerConfig
import ai.skydive.agent.mcp.TetaMcpTransport
import ai.skydive.agent.ui.theme.ManropeDisplayFamily
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily
import kotlinx.coroutines.launch

@Composable
fun TetaMcpScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var servers by remember { mutableStateOf(TetaMcpManager.loadServers(context)) }
    var showAdd by remember { mutableStateOf(false) }
    var busyId by remember { mutableStateOf<String?>(null) }

    fun update(updated: List<TetaMcpServerConfig>) {
        servers = updated
        TetaMcpManager.saveServers(context, updated)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TetaPalette.bg())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                Text("MCP Servers", fontFamily = ManropeDisplayFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                Text("${servers.count { it.lastStatus == "Connected" }} connected · ${servers.size} configured", fontFamily = SpaceMonoLabelFamily, fontSize = 10.sp, color = TetaPalette.muted())
            }
            NeoBrutalistButton(text = "Add", icon = Icons.Rounded.Add, onClick = { showAdd = true }, bgColor = TetaPalette.AcidLime)
        }

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (servers.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 16.dp, 2.dp, 3.dp)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("No custom MCP servers yet", fontFamily = ManropeDisplayFamily, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                    Text("Add any Streamable HTTP MCP server endpoint. Bearer tokens are stored securely in Android Keystore and never logged.", fontSize = 12.5.sp, color = TetaPalette.muted())
                }
            }
            servers.forEach { s ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 16.dp, 2.dp, 4.dp)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeoBrutalistBadge(
                            text = if (busyId == s.id) "SYNCING" else s.lastStatus,
                            bgColor = when (s.lastStatus) {
                                "Connected" -> TetaPalette.AcidLime
                                "Error", "Invalid URL" -> TetaPalette.Coral
                                else -> TetaPalette.Amber
                            }
                        )
                        Text(s.name, fontFamily = ManropeDisplayFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TetaPalette.text(), modifier = Modifier.weight(1f))
                        Switch(
                            checked = s.enabled,
                            onCheckedChange = { on ->
                                update(servers.map { if (it.id == s.id) it.copy(enabled = on) else it })
                            }
                        )
                    }
                    Text(s.endpointUrl, fontFamily = SpaceMonoLabelFamily, fontSize = 10.5.sp, color = TetaPalette.muted())
                    if (s.lastError != null) {
                        Text("Error: ${s.lastError}", fontSize = 11.5.sp, color = TetaPalette.Coral)
                    }
                    if (s.tools.isNotEmpty()) {
                        Text("Discovered Tools (${s.tools.size}):", fontFamily = SpaceMonoLabelFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                        s.tools.forEach { tool ->
                            Text("• ${tool.name} — ${tool.description}", fontSize = 11.5.sp, color = TetaPalette.muted())
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeoBrutalistButton(
                            text = if (busyId == s.id) "Testing…" else "Connect / Test",
                            icon = if (busyId == s.id) Icons.Rounded.Refresh else Icons.Rounded.Link,
                            enabled = s.enabled && busyId == null,
                            bgColor = TetaPalette.Mint,
                            onClick = {
                                scope.launch {
                                    busyId = s.id
                                    val result = TetaMcpManager.connectAndDiscover(context, s)
                                    update(servers.map { if (it.id == s.id) result else it })
                                    busyId = null
                                }
                            }
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { update(servers.filterNot { it.id == s.id }) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove server", tint = TetaPalette.Coral)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("https://") }
        var token by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add MCP Server", fontFamily = ManropeDisplayFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Server Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Endpoint URL") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text("Bearer Token (optional, encrypted)") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank() && TetaMcpManager.validateEndpoint(url),
                    onClick = {
                        val cfg = TetaMcpServerConfig(
                            name = name.trim(),
                            endpointUrl = url.trim(),
                            transport = TetaMcpTransport.STREAMABLE_HTTP,
                            hasAuthToken = token.isNotBlank()
                        )
                        if (token.isNotBlank()) TetaMcpManager.saveServerToken(context, cfg.id, token)
                        update(servers + cfg)
                        showAdd = false
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}
