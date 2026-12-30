package ai.skydive.agent.ui

import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import ai.skydive.agent.core.TetaMemorySaveMode
import ai.skydive.agent.core.TetaMemoryShelf
import ai.skydive.agent.core.TetaMemoryVault
import ai.skydive.agent.ui.theme.ManropeDisplayFamily
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Full CloudZen-style Memory Vault screen backed by Teta(∅)-Sky's SQLite database.
 * Includes interactive Memory Graph, "Remember this?" approval cards, topic shelves,
 * individual fact management, saving modes, custom rules, project notes, import/export,
 * and exact AI prompt preview.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TetaMemoryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vault = remember { TetaMemoryVault.getInstance(context) }
    val scope = rememberCoroutineScope()

    var rev by remember { mutableIntStateOf(0) }
    var showGraph by remember { mutableStateOf(true) }
    var selectedNode by remember { mutableStateOf<TetaMemNode?>(null) }
    var openShelf by remember { mutableStateOf<TetaMemoryShelf?>(null) }
    var showPromptPreview by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    var enabled by remember { mutableStateOf(vault.memoryEnabled) }
    var mode by remember { mutableStateOf(vault.saveMode) }
    var customRules by remember { mutableStateOf(vault.customRules) }
    var allowedTopics by remember { mutableStateOf(vault.allowedTopics) }
    var quickNote by remember { mutableStateOf("") }
    var newProjectTitle by remember { mutableStateOf("") }
    var newProjectContent by remember { mutableStateOf("") }

    val grouped = remember(rev) { vault.factsGroupedByShelf() }
    val totalFacts = remember(rev) { grouped.values.sumOf { it.size } }
    val proposals = remember(rev) { vault.pendingProposals() }
    val projectNotes = remember(rev) { vault.allProjectNotes() }
    val totalBytes = remember(rev) { vault.totalByteSize() }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val count = withContext(Dispatchers.IO) {
                    runCatching {
                        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        } ?: "import.json"
                        context.contentResolver.openInputStream(uri)?.use { vault.importFromStream(it, name) } ?: 0
                    }.getOrDefault(-1)
                }
                toastMsg = if (count >= 0) "Imported $count items into SQLite vault" else "Import failed"
                rev++
            }
        }
    }

    fun exportAndShare(asZip: Boolean) {
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
                    val file = if (asZip) {
                        File(outDir, "teta-sky-memory.zip").apply { writeBytes(vault.exportMarkdownZipBytes()) }
                    } else {
                        File(outDir, "teta-sky-memory.json").apply { writeText(vault.exportJson()) }
                    }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = if (asZip) "application/zip" else "application/json"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(Intent.createChooser(intent, "Export teta(∅)-sky Memory").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TetaPalette.bg())
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(38.dp)
                    .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 10.dp, 1.8.dp, 2.dp)
            ) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = TetaPalette.text())
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Memory Vault",
                    fontFamily = ManropeDisplayFamily,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = TetaPalette.text()
                )
                Text(
                    text = "$totalFacts facts · SQLite · ${if (totalBytes < 1024) "$totalBytes B" else "%.1f KB".format(totalBytes / 1024f)}",
                    fontFamily = SpaceMonoLabelFamily,
                    fontSize = 10.sp,
                    color = TetaPalette.muted()
                )
            }
            IconButton(onClick = { importer.launch(arrayOf("application/json", "application/zip", "text/*")) }) {
                Icon(Icons.Rounded.Upload, contentDescription = "Import", tint = TetaPalette.text())
            }
            IconButton(onClick = { exportAndShare(asZip = false) }) {
                Icon(Icons.Rounded.Download, contentDescription = "Export JSON", tint = TetaPalette.text())
            }
            NeoBrutalistButton(
                text = if (showGraph) "Vault" else "Graph",
                icon = if (showGraph) Icons.Rounded.Tune else Icons.Rounded.Hub,
                onClick = { showGraph = !showGraph },
                bgColor = TetaPalette.AcidLime
            )
        }

        if (toastMsg != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TetaPalette.Mint)
                    .border(1.5.dp, TetaPalette.Ink, RoundedCornerShape(10.dp))
                    .clickable { toastMsg = null }
                    .padding(10.dp)
            ) {
                Text(toastMsg!!, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TetaPalette.Ink)
            }
        }

        // "Remember this?" pending approval cards
        if (proposals.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                proposals.take(2).forEach { prop ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neoBrutalistCard(TetaPalette.Amber, TetaPalette.Ink, TetaPalette.shadow(), 14.dp, 2.dp, 3.dp)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Remember this?", fontFamily = SpaceMonoLabelFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TetaPalette.Ink)
                            Text(prop.factText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TetaPalette.Ink, maxLines = 2)
                        }
                        IconButton(onClick = { vault.approveProposal(prop.id); rev++ }) {
                            Icon(Icons.Rounded.Check, contentDescription = "Approve", tint = TetaPalette.Ink)
                        }
                        IconButton(onClick = { vault.dismissProposal(prop.id); rev++ }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = TetaPalette.Ink)
                        }
                    }
                }
            }
        }

        if (showGraph) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                TetaMemoryGraphView(
                    groupedFacts = grouped,
                    rev = rev,
                    onSelect = { selectedNode = it }
                )
                selectedNode?.let { node ->
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(14.dp)
                            .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 16.dp, 2.dp, 4.dp)
                            .clickable {
                                val shelf = TetaMemoryVault.DEFAULT_SHELVES.firstOrNull { it.id == node.shelfId }
                                if (shelf != null) openShelf = shelf
                            }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        NeoBrutalistBadge(
                            text = when (node.kind) { 0 -> "YOU"; 1 -> "SHELF"; else -> node.shelfId ?: "FACT" },
                            bgColor = if (node.kind == 1) TetaPalette.Mint else TetaPalette.AcidLime
                        )
                        Text(node.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TetaPalette.text(), maxLines = 4)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Global Toggle & Mode
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 16.dp, 2.dp, 4.dp)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use Memory Vault", fontFamily = ManropeDisplayFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                            Text("Injects relevant SQLite facts into AI requests", fontSize = 12.sp, color = TetaPalette.muted())
                        }
                        Switch(checked = enabled, onCheckedChange = {
                            enabled = it; vault.memoryEnabled = it
                        })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        TetaMemorySaveMode.entries.forEach { m ->
                            val active = mode == m
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) TetaPalette.AcidLime else TetaPalette.bg())
                                    .border(1.5.dp, if (active) TetaPalette.Ink else TetaPalette.border().copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                    .clickable { mode = m; vault.saveMode = m }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(m.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) TetaPalette.Ink else TetaPalette.text())
                            }
                        }
                    }
                    Text(mode.hint, fontSize = 12.sp, color = TetaPalette.muted())
                }

                // Topic Filter Chips
                Text("Allowed Topics", fontFamily = ManropeDisplayFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TetaMemoryVault.DEFAULT_SHELVES.forEach { shelf ->
                        val on = shelf.id in allowedTopics
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (on) TetaPalette.Mint else TetaPalette.surface())
                                .border(1.5.dp, TetaPalette.border(), RoundedCornerShape(999.dp))
                                .clickable {
                                    allowedTopics = if (on) allowedTopics - shelf.id else allowedTopics + shelf.id
                                    vault.allowedTopics = allowedTopics
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(shelf.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) TetaPalette.Ink else TetaPalette.text())
                        }
                    }
                }

                // Shelves Grid
                Text("Topic Shelves", fontFamily = ManropeDisplayFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                grouped.entries.toList().chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { (shelf, facts) ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 14.dp, 2.dp, 3.dp)
                                    .clickable { openShelf = shelf }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NeoBrutalistBadge(text = "${facts.size}", bgColor = TetaPalette.AcidLime)
                                    Spacer(Modifier.weight(1f))
                                    Text(shelf.id, fontFamily = SpaceMonoLabelFamily, fontSize = 9.sp, color = TetaPalette.muted())
                                }
                                Text(shelf.title, fontFamily = ManropeDisplayFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text(), maxLines = 1)
                                Text(facts.firstOrNull()?.value ?: shelf.description, fontSize = 11.5.sp, color = TetaPalette.muted(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }

                // Quick Add Fact
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 16.dp, 2.dp, 3.dp)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Quick Remember", fontFamily = ManropeDisplayFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                    OutlinedTextField(
                        value = quickNote,
                        onValueChange = { quickNote = it },
                        placeholder = { Text("I prefer concise Neo-Brutalist layouts") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    NeoBrutalistButton(
                        text = "Save to Vault",
                        icon = Icons.Rounded.Add,
                        enabled = quickNote.isNotBlank(),
                        onClick = {
                            if (vault.addFact("about-me", quickNote)) {
                                quickNote = ""; toastMsg = "Saved to SQLite Memory Vault"; rev++
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Project Notes
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 16.dp, 2.dp, 3.dp)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Project Notes (${projectNotes.size})", fontFamily = ManropeDisplayFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                    projectNotes.forEach { n ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(TetaPalette.bg())
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(n.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TetaPalette.text())
                                Text(n.content, fontSize = 11.5.sp, color = TetaPalette.muted(), maxLines = 2)
                            }
                            IconButton(onClick = { vault.deleteProjectNote(n.id); rev++ }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = TetaPalette.Coral)
                            }
                        }
                    }
                    OutlinedTextField(value = newProjectTitle, onValueChange = { newProjectTitle = it }, label = { Text("Project title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newProjectContent, onValueChange = { newProjectContent = it }, label = { Text("Notes / architecture") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    NeoBrutalistButton(
                        text = "Save Project Note",
                        enabled = newProjectTitle.isNotBlank() && newProjectContent.isNotBlank(),
                        onClick = {
                            vault.saveProjectNote(newProjectTitle, newProjectContent)
                            newProjectTitle = ""; newProjectContent = ""; rev++
                        },
                        bgColor = TetaPalette.Mint
                    )
                }

                // Custom Rules & Prompt Preview
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 16.dp, 2.dp, 3.dp)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Custom Memory Rules", fontFamily = ManropeDisplayFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                    OutlinedTextField(
                        value = customRules,
                        onValueChange = { customRules = it },
                        placeholder = { Text("e.g. Never store exact addresses; keep facts concise.") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeoBrutalistButton(
                            text = "Save Rules",
                            onClick = { vault.customRules = customRules; toastMsg = "Rules saved" },
                            bgColor = TetaPalette.AcidLime
                        )
                        NeoBrutalistButton(
                            text = "Preview AI Prompt",
                            icon = Icons.Rounded.Visibility,
                            onClick = { showPromptPreview = true },
                            bgColor = TetaPalette.Mint
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    NeoBrutalistButton(
                        text = "Export MD ZIP",
                        icon = Icons.Rounded.Download,
                        onClick = { exportAndShare(asZip = true) },
                        bgColor = TetaPalette.Amber,
                        modifier = Modifier.weight(1f)
                    )
                    NeoBrutalistButton(
                        text = "Clear Vault",
                        icon = Icons.Rounded.Delete,
                        onClick = { confirmClear = true },
                        bgColor = TetaPalette.Coral,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Shelf detail dialog
    openShelf?.let { shelf ->
        var newFact by remember(shelf.id) { mutableStateOf("") }
        val facts = remember(rev, shelf.id) { grouped[shelf].orEmpty() }
        AlertDialog(
            onDismissRequest = { openShelf = null },
            title = { Text(shelf.title, fontFamily = ManropeDisplayFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    facts.forEach { f ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(TetaPalette.bg()).padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(TetaPalette.AcidLime))
                            Spacer(Modifier.width(8.dp))
                            Text(f.value, modifier = Modifier.weight(1f), fontSize = 13.sp, color = TetaPalette.text())
                            IconButton(onClick = { vault.deleteFact(f.id); rev++ }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Delete", tint = TetaPalette.Coral, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    if (facts.isEmpty()) Text("No facts on this shelf yet.", fontSize = 13.sp, color = TetaPalette.muted())
                    OutlinedTextField(value = newFact, onValueChange = { newFact = it }, placeholder = { Text("Add fact to ${shelf.title}...") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newFact.isNotBlank()) { vault.addFact(shelf.id, newFact); newFact = ""; rev++ }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { openShelf = null }) { Text("Close") } }
        )
    }

    if (showPromptPreview) {
        AlertDialog(
            onDismissRequest = { showPromptPreview = false },
            title = { Text("What teta(∅)-sky sees", fontFamily = ManropeDisplayFamily, fontWeight = FontWeight.Bold) },
            text = {
                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(vault.previewPromptForAi(), fontFamily = SpaceMonoLabelFamily, fontSize = 11.sp, lineHeight = 16.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showPromptPreview = false }) { Text("Done") } }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear SQLite Memory Vault?") },
            text = { Text("This deletes all saved facts, pending proposals, and project notes. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { vault.clearAllFacts(); confirmClear = false; rev++ }) {
                    Text("Clear All", color = TetaPalette.Coral)
                }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}
