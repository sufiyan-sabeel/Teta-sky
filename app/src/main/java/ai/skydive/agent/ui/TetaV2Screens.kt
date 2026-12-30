package ai.skydive.agent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.skydive.agent.core.MemorySaveResult
import ai.skydive.agent.core.SkillExecutionResult
import ai.skydive.agent.core.TetaAgentHub
import ai.skydive.agent.core.TetaMemoryCategory
import ai.skydive.agent.core.TetaMemoryDatabase
import ai.skydive.agent.core.TetaSkillsCenter
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily

/**
 * Interactive Skills Center panel integrated into teta(∅)-sky v2.0.
 * Displays all 14 real skills with enable/disable toggles, permission info,
 * live execution test trigger, and execution history.
 */
@Composable
fun TetaSkillsCenterPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var lastResult by remember { mutableStateOf<SkillExecutionResult?>(null) }
    var refreshTick by remember { mutableStateOf(0) }
    val ink = Color(0xFF131816)

    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SKILLS CENTER (${TetaSkillsCenter.REGISTRY.size})",
                    fontFamily = SpaceMonoLabelFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFC7F750),
                    border = BorderStroke(1.5.dp, ink)
                ) {
                    Text(
                        text = "REAL HANDLERS",
                        fontFamily = SpaceMonoLabelFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = ink,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Test input (e.g. 25*4+12 or device specs)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            lastResult?.let { res ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (res.ok) Color(0xFF7AE5C8) else Color(0xFFFBB964),
                    border = BorderStroke(1.5.dp, ink),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "${res.skillName} • ${res.durationMs}ms",
                            fontFamily = SpaceMonoLabelFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = ink
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(text = res.output, fontSize = 12.sp, color = ink)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TetaSkillsCenter.REGISTRY, key = { it.id }) { skill ->
                    val enabled = remember(refreshTick, skill.id) {
                        TetaSkillsCenter.isEnabled(context, skill.id)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF2EEE7),
                        border = BorderStroke(1.5.dp, ink)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(skill.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ink)
                                    Text("Perm: ${skill.permissionRequirement}", fontSize = 10.sp, color = Color(0xFF38423D))
                                }
                                Switch(
                                    checked = enabled,
                                    onCheckedChange = {
                                        TetaSkillsCenter.setEnabled(context, skill.id, it)
                                        refreshTick++
                                    }
                                )
                            }
                            Text(skill.description, fontSize = 11.sp, color = Color(0xFF38423D))
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = {
                                    lastResult = TetaSkillsCenter.execute(context, skill.id, query.ifBlank { "status" })
                                    TetaAgentHub.refreshFromPrefs(context)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC7F750), contentColor = ink),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.5.dp, ink)
                            ) {
                                Text("Run Skill", fontFamily = SpaceMonoLabelFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive persistent Memory Vault panel backed by SQLite (`TetaMemoryDatabase`).
 */
@Composable
fun TetaMemoryVaultPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val db = remember { TetaMemoryDatabase.get(context) }
    var search by remember { mutableStateOf("") }
    var newMemoryText by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf(TetaMemoryCategory.PROJECT) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableStateOf(0) }
    val ink = Color(0xFF131816)

    val items = remember(search, refreshTick) {
        if (search.isBlank()) db.listAll() else db.search(search, limit = 25)
    }

    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MEMORY VAULT (${items.size})",
                    fontFamily = SpaceMonoLabelFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFC4B5FD),
                        border = BorderStroke(1.5.dp, ink),
                        modifier = Modifier.clickable {
                            val removed = db.deduplicate()
                            statusMsg = "Removed $removed duplicate(s)."
                            refreshTick++
                        }
                    ) {
                        Text("Dedupe", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ink, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF87171),
                        border = BorderStroke(1.5.dp, ink),
                        modifier = Modifier.clickable {
                            db.clearAll()
                            statusMsg = "All memories cleared."
                            refreshTick++
                            TetaAgentHub.refreshFromPrefs(context)
                        }
                    ) {
                        Text("Reset", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ink, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search memories (TF-IDF + keyword)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = newMemoryText,
                onValueChange = { newMemoryText = it },
                label = { Text("Save a new fact, idea, or project note") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (cat in TetaMemoryCategory.entries) {
                    val active = cat == selectedCat
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) Color(0xFFC7F750) else Color(0xFFF2EEE7),
                        border = BorderStroke(1.5.dp, ink),
                        modifier = Modifier.clickable { selectedCat = cat }
                    ) {
                        Text(cat.label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ink, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }

            Button(
                onClick = {
                    val res = db.saveMemory(newMemoryText, selectedCat, sourceRef = "ui_vault")
                    statusMsg = when (res) {
                        is MemorySaveResult.Saved -> {
                            newMemoryText = ""
                            "Saved to ${res.record.category.label}."
                        }
                        is MemorySaveResult.DuplicateSkipped -> "Already saved (duplicate skipped)."
                        is MemorySaveResult.NeedsConfirmation -> res.reason
                        is MemorySaveResult.Error -> res.message
                    }
                    refreshTick++
                    TetaAgentHub.refreshFromPrefs(context)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC7F750), contentColor = ink),
                border = BorderStroke(2.dp, ink),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Memory", fontFamily = SpaceMonoLabelFamily, fontWeight = FontWeight.Bold)
            }

            statusMsg?.let { msg ->
                Text(msg, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(items, key = { it.id }) { rec ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF2EEE7),
                        border = BorderStroke(1.5.dp, ink)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.category.label.uppercase(), fontFamily = SpaceMonoLabelFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = ink)
                                Text(rec.content, fontSize = 12.sp, color = ink)
                                Text("${rec.createdAt} • ${rec.sourceRef}", fontSize = 9.sp, color = Color(0xFF5A6560))
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFF87171),
                                border = BorderStroke(1.dp, ink),
                                modifier = Modifier.clickable {
                                    db.deleteMemory(rec.id)
                                    refreshTick++
                                    TetaAgentHub.refreshFromPrefs(context)
                                }
                            ) {
                                Text("Del", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ink, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
