package ai.skydive.agent.core

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class TetaDocType(val label: String, val templateHint: String) {
    RESUME("Resume / CV", "Structured career summary, skills, experience, education"),
    COVER_LETTER("Cover Letter", "Persuasive application letter tailored to a role"),
    BUSINESS_EMAIL("Business Letter", "Formal email or letter with greeting and sign-off"),
    REPORT("Report / Proposal", "Executive summary, objectives, findings, next steps"),
    MEETING_NOTES("Meeting Notes", "Agenda, key decisions, action items and owners"),
    INVOICE("Invoice / Quote", "Line items, quantities, subtotal, payment terms"),
    STUDY_NOTES("Study Notes", "Structured concepts, formulas, examples, summary"),
    CUSTOM("Custom Document", "Free-form structured document from instructions")
}

enum class TetaPdfTemplate(val label: String, val accentHex: String, val fontFamily: Typeface) {
    EXECUTIVE("Executive Clean", "#131816", Typeface.SANS_SERIF),
    MODERN("Modern Studio", "#0F766E", Typeface.SANS_SERIF),
    EDITORIAL("Neo Editorial", "#1E293B", Typeface.SERIF),
    MONO_TECH("Tech Spec", "#131816", Typeface.MONOSPACE)
}

data class TetaPdfDocumentRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val type: TetaDocType,
    val template: TetaPdfTemplate = TetaPdfTemplate.EXECUTIVE,
    val bodyMarkdown: String,
    val headerText: String = "",
    val footerText: String = "Generated with teta(∅)-sky PDF Studio",
    val signatureName: String = "",
    val showPageNumbers: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Real multi-page PDF generator powered by Android's native [PdfDocument] API.
 * Produces genuine selectable-text PDF files — zero screenshots or fake previews.
 */
object TetaPdfStudio {
    private const val STORE_FILE = "teta_pdf_documents.json"
    private const val PAGE_WIDTH = 595   // A4 points (72 dpi)
    private const val PAGE_HEIGHT = 842  // A4 points
    private const val MARGIN_H = 48f
    private const val MARGIN_TOP = 64f
    private const val MARGIN_BOTTOM = 60f

    private fun storeFile(context: Context): File = File(context.filesDir, STORE_FILE)
    private fun exportDir(context: Context): File = File(context.filesDir, "pdf_exports").apply { mkdirs() }

    fun loadDocuments(context: Context): List<TetaPdfDocumentRecord> = runCatching {
        val f = storeFile(context)
        if (!f.exists()) return emptyList()
        val arr = JSONArray(f.readText())
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            TetaPdfDocumentRecord(
                id = o.optString("id", UUID.randomUUID().toString()),
                title = o.optString("title", "Untitled"),
                type = runCatching { TetaDocType.valueOf(o.optString("type")) }.getOrDefault(TetaDocType.CUSTOM),
                template = runCatching { TetaPdfTemplate.valueOf(o.optString("template")) }.getOrDefault(TetaPdfTemplate.EXECUTIVE),
                bodyMarkdown = o.optString("bodyMarkdown", ""),
                headerText = o.optString("headerText", ""),
                footerText = o.optString("footerText", ""),
                signatureName = o.optString("signatureName", ""),
                showPageNumbers = o.optBoolean("showPageNumbers", true),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        }.sortedByDescending { it.updatedAt }
    }.getOrDefault(emptyList())

    fun saveDocument(context: Context, doc: TetaPdfDocumentRecord): List<TetaPdfDocumentRecord> {
        val updated = (loadDocuments(context).filterNot { it.id == doc.id } + doc.copy(updatedAt = System.currentTimeMillis()))
            .sortedByDescending { it.updatedAt }
        persist(context, updated)
        return updated
    }

    fun duplicateDocument(context: Context, id: String): List<TetaPdfDocumentRecord> {
        val current = loadDocuments(context)
        val src = current.firstOrNull { it.id == id } ?: return current
        val copy = src.copy(id = UUID.randomUUID().toString(), title = "${src.title} (Copy)", updatedAt = System.currentTimeMillis())
        val updated = (current + copy).sortedByDescending { it.updatedAt }
        persist(context, updated)
        return updated
    }

    fun deleteDocument(context: Context, id: String): List<TetaPdfDocumentRecord> {
        val updated = loadDocuments(context).filterNot { it.id == id }
        persist(context, updated)
        return updated
    }

    private fun persist(context: Context, docs: List<TetaPdfDocumentRecord>) {
        val arr = JSONArray()
        docs.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("title", d.title)
                put("type", d.type.name)
                put("template", d.template.name)
                put("bodyMarkdown", d.bodyMarkdown)
                put("headerText", d.headerText)
                put("footerText", d.footerText)
                put("signatureName", d.signatureName)
                put("showPageNumbers", d.showPageNumbers)
                put("updatedAt", d.updatedAt)
            })
        }
        storeFile(context).writeText(arr.toString(2))
    }

    fun createTemplateDraft(type: TetaDocType, title: String, authorName: String = "Umaiz Sufiyan"): TetaPdfDocumentRecord {
        val today = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
        val body = when (type) {
            TetaDocType.RESUME -> """
# $authorName
Student Developer · Chikkamagaluru, Karnataka, India

## Summary
Mobile-first developer building Android AI productivity applications, Kotlin/Compose interfaces, and open-source tools.

## Key Skills
- Kotlin, Jetpack Compose, Android SDK
- SQLite, REST APIs, MCP Protocol
- UI/UX Systems & Neo-Brutalist Design

## Projects
- teta(∅)-sky — Voice-first AI Cockpit & Productivity Suite
- CloudZen — Open-code Android runner & graph memory
- MovieZen — Terminal & Android media interface

## Education
- Class 11 / 1st PUC (Physics, Chemistry, Mathematics)
            """.trimIndent()
            TetaDocType.COVER_LETTER -> """
$today

Dear Hiring Team,

I am writing to express my interest in the role. I build practical Android applications and AI workflows focused on speed, clean architecture, and reliability.

## Why I Fit
- Hands-on experience designing end-to-end Kotlin + Jetpack Compose applications.
- Strong focus on offline capability, local persistence, and crisp UI ergonomics.

Sincerely,
$authorName
            """.trimIndent()
            TetaDocType.MEETING_NOTES -> """
# Meeting Notes — $title
Date: $today

## Agenda
- Project status review
- Technical blockers & architecture
- Action items & deadlines

## Decisions
- Document decisions here.

## Action Items
- [ ] Owner — Task — Due Date
            """.trimIndent()
            TetaDocType.INVOICE -> """
# INVOICE — $title
Date: $today
From: $authorName

## Line Items
| Item | Qty | Rate | Total |
| Software Development | 1 | 0.00 | 0.00 |

## Terms
Payment due within 14 days of invoice date.
            """.trimIndent()
            else -> """
# $title
Date: $today
Author: $authorName

## Overview
Write or generate your content using the AI assistant button above.

## Key Points
- Point one
- Point two
            """.trimIndent()
        }
        return TetaPdfDocumentRecord(
            title = title.ifBlank { type.label },
            type = type,
            bodyMarkdown = body,
            headerText = type.label.uppercase(),
            signatureName = authorName
        )
    }

    /**
     * Generates a real, multi-page, selectable-text A4 PDF file on disk.
     */
    fun exportToPdf(context: Context, doc: TetaPdfDocumentRecord): File {
        val pdf = PdfDocument()
        val accent = Color.parseColor(doc.template.accentHex)
        val contentWidth = PAGE_WIDTH - (MARGIN_H * 2)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 20f
            typeface = Typeface.create(doc.template.fontFamily, Typeface.BOLD)
        }
        val h1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 15.5f
            typeface = Typeface.create(doc.template.fontFamily, Typeface.BOLD)
        }
        val h2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 12.5f
            typeface = Typeface.create(doc.template.fontFamily, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1F1D")
            textSize = 10.5f
            typeface = Typeface.create(doc.template.fontFamily, Typeface.NORMAL)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A6560")
            textSize = 8.5f
            typeface = Typeface.create(doc.template.fontFamily, Typeface.NORMAL)
        }
        val linePaint = Paint().apply {
            color = accent
            strokeWidth = 1.4f
        }

        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas
        var y = MARGIN_TOP

        fun drawHeaderAndFooter(currentPageNum: Int) {
            if (doc.headerText.isNotBlank()) {
                canvas.drawText(doc.headerText, MARGIN_H, 32f, metaPaint)
            }
            canvas.drawLine(MARGIN_H, 39f, PAGE_WIDTH - MARGIN_H, 39f, Paint().apply { color = Color.parseColor("#D6D3CB"); strokeWidth = 0.8f })
            canvas.drawLine(MARGIN_H, PAGE_HEIGHT - 40f, PAGE_WIDTH - MARGIN_H, PAGE_HEIGHT - 40f, Paint().apply { color = Color.parseColor("#D6D3CB"); strokeWidth = 0.8f })
            if (doc.footerText.isNotBlank()) {
                canvas.drawText(doc.footerText, MARGIN_H, PAGE_HEIGHT - 24f, metaPaint)
            }
            if (doc.showPageNumbers) {
                val pText = "Page $currentPageNum"
                val pw = metaPaint.measureText(pText)
                canvas.drawText(pText, PAGE_WIDTH - MARGIN_H - pw, PAGE_HEIGHT - 24f, metaPaint)
            }
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - MARGIN_BOTTOM) {
                drawHeaderAndFooter(pageNum)
                pdf.finishPage(page)
                pageNum++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = MARGIN_TOP
            }
        }

        // Document title banner
        canvas.drawText(doc.title, MARGIN_H, y, titlePaint)
        y += 8f
        canvas.drawLine(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y, linePaint)
        y += 20f

        doc.bodyMarkdown.lines().forEach { rawLine ->
            val line = rawLine.trimEnd()
            when {
                line == "---page---" -> {
                    ensureSpace(PAGE_HEIGHT.toFloat())
                }
                line.isBlank() -> {
                    y += 8f
                }
                line.startsWith("# ") -> {
                    val text = line.removePrefix("# ").trim()
                    ensureSpace(24f)
                    canvas.drawText(text, MARGIN_H, y, h1Paint)
                    y += 20f
                }
                line.startsWith("## ") -> {
                    val text = line.removePrefix("## ").trim()
                    ensureSpace(20f)
                    y += 4f
                    canvas.drawText(text, MARGIN_H, y, h2Paint)
                    y += 16f
                }
                line.startsWith("- ") || line.startsWith("* ") -> {
                    val wrapped = wrapText("• " + line.drop(2).trim(), bodyPaint, contentWidth - 10f)
                    wrapped.forEach { wl ->
                        ensureSpace(15f)
                        canvas.drawText(wl, MARGIN_H + 8f, y, bodyPaint)
                        y += 14.5f
                    }
                }
                else -> {
                    val wrapped = wrapText(line, bodyPaint, contentWidth)
                    wrapped.forEach { wl ->
                        ensureSpace(15f)
                        canvas.drawText(wl, MARGIN_H, y, bodyPaint)
                        y += 14.5f
                    }
                }
            }
        }

        if (doc.signatureName.isNotBlank()) {
            ensureSpace(50f)
            y += 22f
            canvas.drawLine(MARGIN_H, y, MARGIN_H + 160f, y, linePaint)
            y += 14f
            canvas.drawText(doc.signatureName, MARGIN_H, y, h2Paint)
        }

        drawHeaderAndFooter(pageNum)
        pdf.finishPage(page)

        val safeName = doc.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "document" }
        val outFile = File(exportDir(context), "${safeName}_${System.currentTimeMillis()}.pdf")
        outFile.outputStream().use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = ""
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines += current
                current = w
            }
        }
        if (current.isNotEmpty()) lines += current
        return lines
    }
}
