package ai.skydive.agent.core

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Saving mode ported from CloudZen's memory architecture.
 */
enum class TetaMemorySaveMode(val id: String, val label: String, val hint: String) {
    ASK("ask", "Ask", "Offers lasting facts as \"Remember this?\" approval cards."),
    AUTO("auto", "On its own", "Automatically saves lasting facts into SQLite shelves."),
    MANUAL("off", "When asked", "Saves only when you explicitly say \"remember…\".");

    companion object {
        fun fromId(id: String?): TetaMemorySaveMode =
            entries.firstOrNull { it.id == id } ?: ASK
    }
}

data class TetaMemoryShelf(
    val id: String,
    val title: String,
    val description: String,
    val categoryKey: String
)

data class TetaMemoryProposal(
    val id: Long,
    val shelfId: String,
    val factText: String,
    val reason: String,
    val status: String, // "PENDING" | "APPROVED" | "DISMISSED"
    val createdAt: Long
)

data class TetaProjectNote(
    val id: Long,
    val slug: String,
    val title: String,
    val content: String,
    val updatedAt: Long
)

/**
 * Extended SQLite Memory Vault layered on top of Teta(∅)-Sky's existing SQLite database
 * (`jarvis_brain.db` via [JarvisBrainMemoryDb]). Does NOT replace SQLite with Markdown files.
 *
 * Ports CloudZen's UX and memory architecture concepts:
 * - Topic-based shelves mapped to SQLite categories
 * - "Remember this?" approval cards persisted in SQLite
 * - Auto / Ask / Manual saving modes
 * - Per-conversation memory enable/disable toggles
 * - Custom user memory rules
 * - Detailed project notes kept separate from base prompt
 * - Compact map fallback when total memory exceeds MAP_LIMIT
 * - JSON & Markdown/ZIP import/export
 * - Exact AI prompt preview
 */
class TetaMemoryVault private constructor(private val appContext: Context) :
    SQLiteOpenHelper(appContext, VAULT_DB_NAME, null, VAULT_DB_VERSION) {

    private val prefs = appContext.getSharedPreferences("teta_memory_vault_prefs", Context.MODE_PRIVATE)
    private val brainDb: JarvisBrainMemoryDb get() = JarvisBrainMemoryDb.getInstance(appContext)

    companion object {
        const val VAULT_DB_NAME = "teta_memory_vault_meta.db"
        const val VAULT_DB_VERSION = 1
        const val MAP_LIMIT = 12_000
        const val INLINE_LIMIT = 24_000
        const val SHELF_LIMIT = 4_000

        val CORE_SHELVES = setOf("about-me", "preferences", "profile", "me")

        val DEFAULT_SHELVES: List<TetaMemoryShelf> = listOf(
            TetaMemoryShelf("about-me", "About Me", "name, city, language, how to talk to me", "PROFILE"),
            TetaMemoryShelf("preferences", "Preferences", "UI, tone, workflow and tool preferences", "PREFERENCE"),
            TetaMemoryShelf("projects", "Projects", "what I build and where each project stands", "PROJECT"),
            TetaMemoryShelf("people", "People", "family, friends, collaborators", "PEOPLE"),
            TetaMemoryShelf("routines", "Routines", "habits, daily schedules, recurring plans", "WORKFLOW"),
            TetaMemoryShelf("technical", "Technical", "stack, devices, commands, configs", "TECHNICAL"),
            TetaMemoryShelf("ideas", "Ideas", "plans, wishes, experiments to try", "IDEA"),
            TetaMemoryShelf("decisions", "Decisions", "architecture choices and conclusions", "DECISION"),
            TetaMemoryShelf("commands", "Commands", "shortcuts and frequent voice phrases", "COMMAND"),
            TetaMemoryShelf("instructions", "Instructions", "standing rules for Teta(∅)-Sky", "INSTRUCTION")
        )

        @Volatile
        private var instance: TetaMemoryVault? = null

        fun getInstance(context: Context): TetaMemoryVault =
            instance ?: synchronized(this) {
                instance ?: TetaMemoryVault(context.applicationContext).also { instance = it }
            }

        fun categoryForShelf(shelfId: String): String =
            DEFAULT_SHELVES.firstOrNull { it.id == shelfId }?.categoryKey
                ?: shelfId.uppercase().replace('-', '_')

        fun shelfForCategory(category: String): TetaMemoryShelf =
            DEFAULT_SHELVES.firstOrNull { it.categoryKey.equals(category, ignoreCase = true) || it.id.equals(category, ignoreCase = true) }
                ?: TetaMemoryShelf(
                    id = category.lowercase().replace('_', '-'),
                    title = category.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() },
                    description = "saved facts",
                    categoryKey = category.uppercase()
                )
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS memory_proposals (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                shelf_id TEXT NOT NULL,
                fact_text TEXT NOT NULL,
                reason TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'PENDING',
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS project_notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                slug TEXT NOT NULL UNIQUE,
                title TEXT NOT NULL,
                content TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    // --- Settings / Controls ---

    var memoryEnabled: Boolean
        get() = prefs.getBoolean("memory_enabled", true)
        set(value) { prefs.edit().putBoolean("memory_enabled", value).apply() }

    var saveMode: TetaMemorySaveMode
        get() = TetaMemorySaveMode.fromId(prefs.getString("memory_save_mode", TetaMemorySaveMode.ASK.id))
        set(value) { prefs.edit().putString("memory_save_mode", value.id).apply() }

    var customRules: String
        get() = prefs.getString("memory_custom_rules", "").orEmpty()
        set(value) { prefs.edit().putString("memory_custom_rules", value.trim()).apply() }

    var allowedTopics: Set<String>
        get() = prefs.getString("memory_allowed_topics", "").orEmpty()
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        set(value) { prefs.edit().putString("memory_allowed_topics", value.joinToString(",")).apply() }

    private fun disabledSessions(): MutableSet<String> =
        prefs.getString("memory_off_sessions", "").orEmpty()
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()

    fun isSessionMemoryEnabled(sessionId: String?): Boolean =
        memoryEnabled && (sessionId.isNullOrBlank() || sessionId !in disabledSessions())

    fun setSessionMemoryEnabled(sessionId: String, enabled: Boolean) {
        val set = disabledSessions()
        if (enabled) set.remove(sessionId) else set.add(sessionId)
        prefs.edit().putString("memory_off_sessions", set.joinToString(",")).apply()
    }

    // --- Facts CRUD backed by existing SQLite JarvisBrainMemoryDb ---

    fun allFacts(): List<JarvisMemoryFact> = runCatching {
        val db = brainDb.readableDatabase
        val out = mutableListOf<JarvisMemoryFact>()
        db.rawQuery(
            "SELECT id, category, mem_key, mem_value, importance, updated_at FROM user_memory ORDER BY updated_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out += JarvisMemoryFact(
                    id = c.getLong(0),
                    category = c.getString(1),
                    key = c.getString(2),
                    value = c.getString(3),
                    importance = c.getInt(4),
                    updatedAt = c.getLong(5)
                )
            }
        }
        out
    }.getOrDefault(emptyList())

    fun factsGroupedByShelf(): Map<TetaMemoryShelf, List<JarvisMemoryFact>> {
        val map = linkedMapOf<String, MutableList<JarvisMemoryFact>>()
        DEFAULT_SHELVES.forEach { map[it.id] = mutableListOf() }
        allFacts().forEach { fact ->
            val shelf = shelfForCategory(fact.category)
            map.getOrPut(shelf.id) { mutableListOf() }.add(fact)
        }
        return map.entries
            .filter { it.value.isNotEmpty() || it.key in setOf("about-me", "preferences", "projects", "ideas") }
            .associate { (id, list) ->
                val shelf = DEFAULT_SHELVES.firstOrNull { it.id == id } ?: shelfForCategory(id)
                shelf to list
            }
    }

    fun addFact(shelfId: String, factText: String, importance: Int = 3): Boolean {
        val clean = factText.trim().replace("\n", " ")
        if (clean.isBlank()) return false
        if (MemoryStore.containsBlockedSecret(clean)) return false
        val guarded = MemoryStore.redactSecrets(clean)
        val category = categoryForShelf(shelfId)
        val key = "${category.lowercase()}_${guarded.lowercase().hashCode().toUInt()}"
        val cv = ContentValues().apply {
            put("category", category)
            put("mem_key", key)
            put("mem_value", guarded)
            put("importance", importance.coerceIn(1, 5))
            put("updated_at", System.currentTimeMillis())
        }
        return runCatching {
            brainDb.writableDatabase.insertWithOnConflict("user_memory", null, cv, SQLiteDatabase.CONFLICT_REPLACE) > 0
        }.getOrDefault(false)
    }

    fun updateFact(id: Long, newValue: String): Boolean {
        val raw = newValue.trim()
        if (raw.isBlank() || MemoryStore.containsBlockedSecret(raw)) return false
        val guarded = MemoryStore.redactSecrets(raw)
        val cv = ContentValues().apply {
            put("mem_value", guarded)
            put("updated_at", System.currentTimeMillis())
        }
        return runCatching {
            brainDb.writableDatabase.update("user_memory", cv, "id = ?", arrayOf(id.toString())) > 0
        }.getOrDefault(false)
    }

    fun deleteFact(id: Long): Boolean = runCatching {
        brainDb.writableDatabase.delete("user_memory", "id = ?", arrayOf(id.toString())) > 0
    }.getOrDefault(false)

    fun clearAllFacts() {
        runCatching {
            brainDb.writableDatabase.delete("user_memory", null, null)
            writableDatabase.delete("memory_proposals", null, null)
            writableDatabase.delete("project_notes", null, null)
        }
    }

    // --- "Remember this?" Proposal Approval Cards ---

    fun pendingProposals(): List<TetaMemoryProposal> = runCatching {
        val out = mutableListOf<TetaMemoryProposal>()
        readableDatabase.rawQuery(
            "SELECT id, shelf_id, fact_text, reason, status, created_at FROM memory_proposals WHERE status = 'PENDING' ORDER BY created_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out += TetaMemoryProposal(
                    id = c.getLong(0),
                    shelfId = c.getString(1),
                    factText = c.getString(2),
                    reason = c.getString(3),
                    status = c.getString(4),
                    createdAt = c.getLong(5)
                )
            }
        }
        out
    }.getOrDefault(emptyList())

    fun proposeFact(shelfId: String, factText: String, reason: String = "Detected lasting detail"): Long {
        val raw = factText.trim()
        if (raw.isBlank() || MemoryStore.containsBlockedSecret(raw)) return -1L
        val guarded = MemoryStore.redactSecrets(raw)
        if (allFacts().any { it.value.equals(guarded, ignoreCase = true) }) return -1L
        if (pendingProposals().any { it.factText.equals(guarded, ignoreCase = true) }) return -1L

        return when (saveMode) {
            TetaMemorySaveMode.AUTO -> {
                addFact(shelfId, guarded)
                -2L
            }
            TetaMemorySaveMode.MANUAL -> -1L
            TetaMemorySaveMode.ASK -> {
                val cv = ContentValues().apply {
                    put("shelf_id", shelfId)
                    put("fact_text", guarded)
                    put("reason", reason)
                    put("status", "PENDING")
                    put("created_at", System.currentTimeMillis())
                }
                runCatching { writableDatabase.insert("memory_proposals", null, cv) }.getOrDefault(-1L)
            }
        }
    }

    fun approveProposal(proposalId: Long): Boolean {
        val prop = pendingProposals().firstOrNull { it.id == proposalId } ?: return false
        val added = addFact(prop.shelfId, prop.factText)
        val cv = ContentValues().apply { put("status", "APPROVED") }
        runCatching { writableDatabase.update("memory_proposals", cv, "id = ?", arrayOf(proposalId.toString())) }
        return added
    }

    fun dismissProposal(proposalId: Long) {
        val cv = ContentValues().apply { put("status", "DISMISSED") }
        runCatching { writableDatabase.update("memory_proposals", cv, "id = ?", arrayOf(proposalId.toString())) }
    }

    // --- Project Notes ---

    fun allProjectNotes(): List<TetaProjectNote> = runCatching {
        val out = mutableListOf<TetaProjectNote>()
        readableDatabase.rawQuery(
            "SELECT id, slug, title, content, updated_at FROM project_notes ORDER BY updated_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out += TetaProjectNote(
                    id = c.getLong(0),
                    slug = c.getString(1),
                    title = c.getString(2),
                    content = c.getString(3),
                    updatedAt = c.getLong(4)
                )
            }
        }
        out
    }.getOrDefault(emptyList())

    fun saveProjectNote(title: String, content: String): Boolean {
        val slug = title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "note-${System.currentTimeMillis()}" }
        val cv = ContentValues().apply {
            put("slug", slug)
            put("title", title.trim())
            put("content", content.trim())
            put("updated_at", System.currentTimeMillis())
        }
        return runCatching {
            writableDatabase.insertWithOnConflict("project_notes", null, cv, SQLiteDatabase.CONFLICT_REPLACE) > 0
        }.getOrDefault(false)
    }

    fun deleteProjectNote(id: Long): Boolean = runCatching {
        writableDatabase.delete("project_notes", "id = ?", arrayOf(id.toString())) > 0
    }.getOrDefault(false)

    // --- Hybrid Relevant Fact Retrieval ---

    fun searchRelevantFacts(query: String, limit: Int = 8): List<JarvisMemoryFact> {
        val all = allFacts()
        if (query.isBlank()) return all.take(limit)
        val tokens = tokenize(query)
        if (tokens.isEmpty()) return all.take(limit)
        return all.map { fact ->
            val fTokens = tokenize("${fact.category} ${fact.value}")
            val overlap = tokens.count { it in fTokens }
            val exactBonus = if (fact.value.lowercase().contains(query.lowercase())) 3 else 0
            val score = overlap * 2 + exactBonus + fact.importance * 0.25
            fact to score
        }.filter { it.second >= 1.5 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    private fun tokenize(text: String): Set<String> =
        Regex("[\\p{L}\\p{N}]{3,}").findAll(text.lowercase())
            .map { it.value }
            .filter { it !in setOf("the", "and", "for", "that", "this", "with", "have", "from", "what", "when", "your", "about") }
            .toSet()

    // --- Prompt Construction & Preview ---

    fun totalByteSize(): Long {
        val factsBytes = allFacts().sumOf { it.value.length.toLong() + it.category.length.toLong() + 8L }
        val notesBytes = allProjectNotes().sumOf { it.content.length.toLong() }
        return factsBytes + notesBytes
    }

    fun buildPromptRules(): String = buildString {
        append("# teta(∅)-sky Memory Vault (SQLite)\n")
        append("Use remembered facts naturally and silently without announcing lookups.\n")
        when (saveMode) {
            TetaMemorySaveMode.ASK -> append("- When the user mentions a lasting detail without asking to remember it, propose it as a \"Remember this?\" card instead of saving silently.\n")
            TetaMemorySaveMode.AUTO -> append("- Automatically save lasting preferences, projects, goals, decisions, and instructions.\n")
            TetaMemorySaveMode.MANUAL -> append("- Save to memory ONLY when the user explicitly asks you to remember something.\n")
        }
        val topics = allowedTopics
        if (topics.isNotEmpty()) {
            append("- Restrict saving to these topic shelves: ${topics.joinToString(", ")}.\n")
        }
        if (customRules.isNotBlank()) {
            append("\n## User Custom Memory Rules\n")
            append(customRules).append("\n")
        }
    }.trim()

    fun buildSnapshotOrMap(query: String = ""): String {
        val grouped = factsGroupedByShelf().filterValues { it.isNotEmpty() }
        val size = totalByteSize()
        return buildString {
            if (size > MAP_LIMIT) {
                append("## Memory Map (Compact Mode)\n")
                append("Memory exceeds ${MAP_LIMIT / 1024} KB; core shelves and query-matched facts are included.\n")
                grouped.forEach { (shelf, facts) ->
                    if (shelf.id in CORE_SHELVES) {
                        append("\n### ${shelf.title}\n")
                        facts.forEach { append("- ${it.value}\n") }
                    } else {
                        append("\n- ${shelf.title}: ${shelf.description} (${facts.size} facts)\n")
                    }
                }
                if (query.isNotBlank()) {
                    val relevant = searchRelevantFacts(query, 8)
                    if (relevant.isNotEmpty()) {
                        append("\n### Relevant to current prompt\n")
                        relevant.forEach { append("- [${it.category}] ${it.value}\n") }
                    }
                }
            } else {
                append("## What you remember\n")
                if (grouped.isEmpty()) append("(No saved facts yet.)\n")
                grouped.forEach { (shelf, facts) ->
                    append("\n### ${shelf.title}\n")
                    facts.forEach { append("- ${it.value}\n") }
                }
            }
            val notes = allProjectNotes()
            if (notes.isNotEmpty()) {
                append("\n### Project Notes Index (${notes.size})\n")
                notes.forEach { append("- ${it.title} (${it.slug})\n") }
            }
        }.trim()
    }

    fun buildSystemBlockForSession(sessionId: String?, query: String = ""): String? {
        if (!isSessionMemoryEnabled(sessionId)) return null
        return buildPromptRules() + "\n\n" + buildSnapshotOrMap(query)
    }

    fun previewPromptForAi(query: String = ""): String =
        if (!memoryEnabled) "Memory is currently turned OFF — teta(∅)-sky receives no memory block."
        else buildPromptRules() + "\n\n" + buildSnapshotOrMap(query)

    // --- Import / Export (JSON & Markdown/ZIP) ---

    fun exportJson(): String {
        val root = JSONObject()
        root.put("app", "teta(∅)-sky")
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("saveMode", saveMode.id)
        root.put("customRules", customRules)

        val factsArr = JSONArray()
        allFacts().forEach { f ->
            factsArr.put(JSONObject().apply {
                put("category", f.category)
                put("key", f.key)
                put("value", f.value)
                put("importance", f.importance)
                put("updatedAt", f.updatedAt)
            })
        }
        root.put("facts", factsArr)

        val notesArr = JSONArray()
        allProjectNotes().forEach { n ->
            notesArr.put(JSONObject().apply {
                put("slug", n.slug)
                put("title", n.title)
                put("content", n.content)
                put("updatedAt", n.updatedAt)
            })
        }
        root.put("projectNotes", notesArr)
        return root.toString(2)
    }

    fun importJson(jsonString: String): Int {
        val root = JSONObject(jsonString)
        var imported = 0
        val factsArr = root.optJSONArray("facts") ?: JSONArray()
        for (i in 0 until factsArr.length()) {
            val obj = factsArr.optJSONObject(i) ?: continue
            val cat = obj.optString("category", "PREFERENCE")
            val valText = obj.optString("value", "")
            val imp = obj.optInt("importance", 3)
            if (addFact(shelfForCategory(cat).id, valText, imp)) imported++
        }
        val notesArr = root.optJSONArray("projectNotes") ?: JSONArray()
        for (i in 0 until notesArr.length()) {
            val obj = notesArr.optJSONObject(i) ?: continue
            val title = obj.optString("title", "")
            val content = obj.optString("content", "")
            if (title.isNotBlank() && saveProjectNote(title, content)) imported++
        }
        return imported
    }

    fun exportMarkdownZipBytes(): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            val indexLines = mutableListOf("# teta(∅)-sky Memory Index\n")
            factsGroupedByShelf().filterValues { it.isNotEmpty() }.forEach { (shelf, facts) ->
                indexLines += "- [${shelf.title}](${shelf.id}.md) — ${facts.size} facts"
                val md = buildString {
                    append("# ${shelf.title}\n\n")
                    append("${shelf.description}\n\n")
                    facts.forEach { append("- ${it.value}\n") }
                }
                z.putNextEntry(ZipEntry("memory/${shelf.id}.md"))
                z.write(md.toByteArray(Charsets.UTF_8))
                z.closeEntry()
            }
            z.putNextEntry(ZipEntry("memory/MEMORY.md"))
            z.write(indexLines.joinToString("\n").toByteArray(Charsets.UTF_8))
            z.closeEntry()

            allProjectNotes().forEach { note ->
                z.putNextEntry(ZipEntry("memory/projects/${note.slug}.md"))
                z.write("# ${note.title}\n\n${note.content}\n".toByteArray(Charsets.UTF_8))
                z.closeEntry()
            }
        }
        return bos.toByteArray()
    }

    fun importFromStream(input: InputStream, fileName: String): Int {
        return when {
            fileName.lowercase().endsWith(".json") -> {
                importJson(input.bufferedReader().readText())
            }
            fileName.lowercase().endsWith(".zip") -> {
                var count = 0
                ZipInputStream(input).use { z ->
                    var entry = z.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name.endsWith(".md") && !entry.name.endsWith("MEMORY.md")) {
                            val text = z.bufferedReader().readText()
                            val shelfId = File(entry.name).nameWithoutExtension.lowercase()
                            text.lines().filter { it.trimStart().startsWith("- ") }.forEach { line ->
                                if (addFact(shelfId, line.trimStart().removePrefix("- "))) count++
                            }
                        }
                        entry = z.nextEntry
                    }
                }
                count
            }
            fileName.lowercase().endsWith(".md") -> {
                var count = 0
                val shelfId = File(fileName).nameWithoutExtension.lowercase()
                input.bufferedReader().readText().lines()
                    .filter { it.trimStart().startsWith("- ") || it.trimStart().startsWith("* ") }
                    .forEach { line ->
                        if (addFact(shelfId, line.trimStart().drop(2))) count++
                    }
                count
            }
            else -> 0
        }
    }
}
