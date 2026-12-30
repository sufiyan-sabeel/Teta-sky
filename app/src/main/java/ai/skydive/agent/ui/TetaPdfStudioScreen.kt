package ai.skydive.agent.ui

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import ai.skydive.agent.core.TetaDocType
import ai.skydive.agent.core.TetaPdfDocumentRecord
import ai.skydive.agent.core.TetaPdfStudio
import ai.skydive.agent.core.TetaPdfTemplate
import ai.skydive.agent.ui.theme.ManropeDisplayFamily
import ai.skydive.agent.ui.theme.SpaceMonoLabelFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TetaPdfStudioScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var docs by remember { mutableStateOf(TetaPdfStudio.loadDocuments(context)) }
    var editing by remember { mutableStateOf<TetaPdfDocumentRecord?>(null) }
    var previewMode by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun sharePdf(doc: TetaPdfDocumentRecord) {
        runCatching {
            val file = TetaPdfStudio.exportToPdf(context, doc)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share PDF: ${doc.title}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            statusMessage = "Exported real PDF: ${file.name} (${file.length() / 1024} KB)"
        }.onFailure {
            statusMessage = "PDF export error: ${it.message}"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TetaPalette.bg())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
                onClick = { if (editing != null) editing = null else onBack() },
                modifier = Modifier
                    .size(38.dp)
                    .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 10.dp, 2.dp, 2.dp)
            ) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = TetaPalette.text())
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (editing != null) "PDF Editor" else "PDF Studio",
                    fontFamily = ManropeDisplayFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TetaPalette.text()
                )
                Text(
                    text = "Real A4 selectable-text PDFs",
                    fontFamily = SpaceMonoLabelFamily,
                    fontSize = 10.sp,
                    color = TetaPalette.muted()
                )
            }
            if (editing != null) {
                NeoBrutalistButton(
                    text = if (previewMode) "Edit" else "Preview",
                    onClick = { previewMode = !previewMode },
                    bgColor = TetaPalette.Mint
                )
            }
        }

        if (statusMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(TetaPalette.AcidLime)
                    .border(1.5.dp, TetaPalette.Ink, RoundedCornerShape(10.dp))
                    .clickable { statusMessage = null }
                    .padding(10.dp)
            ) {
                Text(statusMessage!!, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TetaPalette.Ink)
            }
        }

        val current = editing
        if (current == null) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Create New Document", fontFamily = ManropeDisplayFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TetaDocType.entries.forEach { t ->
                        NeoBrutalistButton(
                            text = t.label,
                            icon = Icons.Rounded.Add,
                            bgColor = TetaPalette.surface(),
                            contentColor = TetaPalette.text(),
                            onClick = {
                                val draft = TetaPdfStudio.createTemplateDraft(t, t.label)
                                editing = draft
                                previewMode = false
                            }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Saved Documents (${docs.size})", fontFamily = ManropeDisplayFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TetaPalette.text())
                if (docs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 14.dp, 2.dp, 3.dp)
                            .padding(20.dp)
                    ) {
                        Text("Pick a document type above to create your first real PDF.", color = TetaPalette.muted(), fontSize = 13.sp)
                    }
                } else {
                    docs.forEach { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .neoBrutalistCard(TetaPalette.surface(), TetaPalette.border(), TetaPalette.shadow(), 14.dp, 2.dp, 3.dp)
                                .clickable { editing = d; previewMode = false }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = TetaPalette.Coral)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(d.title, fontFamily = ManropeDisplayFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TetaPalette.text())
                                Text("${d.type.label} · ${d.template.label}", fontFamily = SpaceMonoLabelFamily, fontSize = 10.sp, color = TetaPalette.muted())
                            }
                            IconButton(onClick = { docs = TetaPdfStudio.duplicateDocument(context, d.id) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", tint = TetaPalette.text(), modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { sharePdf(d) }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Export PDF", tint = TetaPalette.text(), modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { docs = TetaPdfStudio.deleteDocument(context, d.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = TetaPalette.Coral, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TetaPdfTemplate.entries.forEach { tpl ->
                        val active = current.template == tpl
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) TetaPalette.AcidLime else TetaPalette.surface())
                                .border(1.5.dp, TetaPalette.border(), RoundedCornerShape(8.dp))
                                .clickable { editing = current.copy(template = tpl) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(tpl.label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (active) TetaPalette.Ink else TetaPalette.text())
                        }
                    }
                }

                if (previewMode) {
                    // Live A4 Paper Preview
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neoBrutalistCard(Color.White, TetaPalette.Ink, TetaPalette.shadow(), 10.dp, 2.dp, 4.dp)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(current.headerText, fontFamily = SpaceMonoLabelFamily, fontSize = 9.sp, color = Color.Gray)
                        Text(current.title, fontFamily = ManropeDisplayFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TetaPalette.Ink)
                        Text(current.bodyMarkdown, fontSize = 12.sp, lineHeight = 18.sp, color = Color(0xFF1E2421))
                        if (current.signatureName.isNotBlank()) {
                            Spacer(Modifier.height(16.dp))
                            Text("______________________", color = TetaPalette.Ink)
                            Text(current.signatureName, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TetaPalette.Ink)
                        }
                        Text(current.footerText, fontFamily = SpaceMonoLabelFamily, fontSize = 8.5.sp, color = Color.Gray)
                    }
                } else {
                    OutlinedTextField(
                        value = current.title,
                        onValueChange = { editing = current.copy(title = it) },
                        label = { Text("Document Title") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = current.bodyMarkdown,
                        onValueChange = { editing = current.copy(bodyMarkdown = it) },
                        label = { Text("Content (use # Heading, ## Subheading, - Bullet, ---page--- for break)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 10
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = current.signatureName,
                            onValueChange = { editing = current.copy(signatureName = it) },
                            label = { Text("Signature") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = current.headerText,
                            onValueChange = { editing = current.copy(headerText = it) },
                            label = { Text("Header") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NeoBrutalistButton(
                    text = "Save Draft",
                    icon = Icons.Rounded.Save,
                    bgColor = TetaPalette.Mint,
                    onClick = {
                        docs = TetaPdfStudio.saveDocument(context, current)
                        statusMessage = "Saved \"${current.title}\""
                    },
                    modifier = Modifier.weight(1f)
                )
                NeoBrutalistButton(
                    text = "Export PDF",
                    icon = Icons.Rounded.PictureAsPdf,
                    bgColor = TetaPalette.AcidLime,
                    onClick = {
                        docs = TetaPdfStudio.saveDocument(context, current)
                        sharePdf(current)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
