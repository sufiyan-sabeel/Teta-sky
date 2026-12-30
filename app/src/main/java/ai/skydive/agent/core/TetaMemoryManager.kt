package ai.skydive.agent.core

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * All 10 structured memory categories for teta(∅)-sky v2.0.
 */
enum class TetaMemoryCategory(val id: String, val label: String) {
    PREFERENCE("preference", "User Preferences"),
    INSTRUCTION("instruction", "Personal Instructions"),
    PROJECT("project", "Projects"),
    CONVERSATION("conversation", "Important Conversations"),
    TECHNICAL("technical", "Technical Configs"),
    COMMAND("command", "Frequent Commands"),
    WEBSITE_APP("website_app", "Websites & Apps"),
    IDEA("idea", "Ideas"),
    WORKFLOW("workflow", "Skills & Workflows"),
    DECISION("decision", "Important Decisions");

    companion object {
        fun fromId(id: String?): TetaMemoryCategory =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: CONVERSATION
    }
}

/**
 * Structured persistent memory record stored in SQLite (`teta_memory_v2.db`).
 */
data class TetaMemoryRecord(
    val id: Long,
    val category: TetaMemoryCategory,
    val content: String,
    val sourceRef: String,
    val tags: String,
    val createdAt: String,
    val updatedAt: String,
    val importance: Int = 1 // 1..5
)

/**
 * Result of attempting to save a memory (supports privacy guard for sensitive data).
 */
sealed class MemorySaveResult {
    data class Saved(val record: TetaMemoryRecord) : MemorySaveResult()
    data class DuplicateSkipped(val existing: TetaMemoryRecord) : MemorySaveResult()
    data class NeedsConfirmation(val reason: String, val proposedContent: String) : MemorySaveResult()
    data class Error(val message: String) : MemorySaveResult()
}

/**
 * Real persistent SQLite-backed long-term memory system for teta(∅)-sky v2.0.
 * Survives app restarts, device restarts, and conversation changes.
 * Supports CRUD, duplicate detection, hybrid keyword + TF-IDF ranking, JSON backup export/import,
 * and a sensitive-data privacy guard (never silently saves credentials/keys/IDs).
 */
class TetaMemoryDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "teta_memory_v2.db"
        private const val DB_VERSION = 1
        private const val TABLE = "memories"

        @Volatile
        private var instance: TetaMemoryDatabase? = null

        fun get(context: Context): TetaMemoryDatabase =
            instance ?: synchronized(this) {
                instance ?: TetaMemoryDatabase(context.applicationContext).also { instance = it }
            }

        private val sensitivePatterns = listOf(
            Regex("""(?i)\b(?:api[_ -]?key|secret[_ -]?key|password|passcode|otp|pin\s+code|bearer\s+token)\s*[:=]\s*\S+"""),
            Regex("""(?i)\b(?:sk-[a-zA-Z0-9_-]{12,}|AIza[0-9A-Za-z_-]{20,}|ghp_[A-Za-z0-9]{20,})"""),
            Regex("""(?i)\b(?:aadhaar|pan\s+card|passport\s+number|cvv|credit\s+card\s+number)\b""")
        )

        fun detectSensitiveData(text: String): String? {
            return if (sensitivePatterns.any { it.containsMatchIn(text) }) {
                "Possible credential, API key, or sensitive personal ID detected. Please confirm before saving locally."
            } else {
                null
            }
        }

        fun normalizeForDedup(text: String): String =
            text.lowercase(Locale.ROOT).replace(Regex("""[^a-z0-9]+"""), " ").trim()

        fun nowIso(): String =
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

        /**
         * Pure-Kotlin hybrid keyword + TF-IDF cosine relevance scorer (works in JVM unit tests too).
         */
        fun rankRecords(
            records: List<TetaMemoryRecord>,
            query: String,
            limit: Int = 10
        ): List<TetaMemoryRecord> {
            if (records.isEmpty()) return emptyList()
            val qTokens = tokenize(query)
            if (qTokens.isEmpty()) {
                return records.sortedWith(
                    compareByDescending<TetaMemoryRecord> { it.importance }
                        .thenByDescending { it.id }
                ).take(limit)
            }

            val docFreq = mutableMapOf<String, Int>()
            val docTokens = records.map { r ->
                val toks = tokenize("${r.content} ${r.tags} ${r.category.label}")
                toks.toSet().forEach { t -> docFreq[t] = (docFreq[t] ?: 0) + 1 }
                toks
            }
            val n = records.size.toDouble()
            val qVec = tfIdfVector(qTokens, docFreq, n)

            return records.mapIndexed { idx, rec ->
                val dVec = tfIdfVector(docTokens[idx], docFreq, n)
                val cos = cosineSimilarity(qVec, dVec)
                val exactBoost = if (rec.content.lowercase(Locale.ROOT).contains(query.lowercase(Locale.ROOT))) 0.35 else 0.0
                val importanceBoost = rec.importance * 0.06
                rec to (cos + exactBoost + importanceBoost)
            }
                .sortedByDescending { it.second }
                .take(limit)
                .map { it.first }
        }

        private fun tokenize(text: String): List<String> =
            text.lowercase(Locale.ROOT)
                .split(Regex("""[^a-z0-9]+"""))
                .filter { it.length >= 2 }

        private fun tfIdfVector(tokens: List<String>, df: Map<String, Int>, n: Double): Map<String, Double> {
            val counts = tokens.groupingBy { it }.eachCount()
            return counts.mapValues { (tok, c) ->
                val idf = ln((n + 1.0) / ((df[tok] ?: 0) + 1.0)) + 1.0
                c * idf
            }
        }

        private fun cosineSimilarity(a: Map<String, Double>, b: Map<String, Double>): Double {
            if (a.isEmpty() || b.isEmpty()) return 0.0
            var dot = 0.0
            var magA = 0.0
            var magB = 0.0
            for ((k, v) in a) {
                magA += v * v
                val bv = b[k]
                if (bv != null) dot += v * bv
            }
            for ((_, v) in b) magB += v * v
            return if (magA == 0.0 || magB == 0.0) 0.0 else dot / (sqrt(magA) * sqrt(magB))
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                category TEXT NOT NULL,
                content TEXT NOT NULL,
                norm_key TEXT NOT NULL,
                source_ref TEXT NOT NULL,
                tags TEXT NOT NULL,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL,
                importance INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_teta_mem_norm ON $TABLE(norm_key)")
        db.execSQL("CREATE INDEX idx_teta_mem_cat ON $TABLE(category)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < newVersion) {
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_teta_mem_norm ON $TABLE(norm_key)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_teta_mem_cat ON $TABLE(category)")
        }
    }

    fun saveMemory(
        content: String,
        category: TetaMemoryCategory = TetaMemoryCategory.CONVERSATION,
        sourceRef: String = "chat",
        tags: String = "",
        importance: Int = 2,
        allowSensitive: Boolean = false
    ): MemorySaveResult {
        val clean = content.trim()
        if (clean.length < 3) return MemorySaveResult.Error("Memory content is too short.")

        if (!allowSensitive) {
            val warning = detectSensitiveData(clean)
            if (warning != null) return MemorySaveResult.NeedsConfirmation(warning, clean)
        }

        val norm = normalizeForDedup(clean)
        val existing = findByNormalized(norm)
        if (existing != null) {
            return MemorySaveResult.DuplicateSkipped(existing)
        }

        val ts = nowIso()
        val cv = ContentValues().apply {
            put("category", category.id)
            put("content", clean)
            put("norm_key", norm)
            put("source_ref", sourceRef.take(64))
            put("tags", tags.take(120))
            put("created_at", ts)
            put("updated_at", ts)
            put("importance", importance.coerceIn(1, 5))
        }
        return runCatching {
            val id = writableDatabase.insertOrThrow(TABLE, null, cv)
            MemorySaveResult.Saved(
                TetaMemoryRecord(
                    id = id,
                    category = category,
                    content = clean,
                    sourceRef = sourceRef,
                    tags = tags,
                    createdAt = ts,
                    updatedAt = ts,
                    importance = importance.coerceIn(1, 5)
                )
            )
        }.getOrElse { MemorySaveResult.Error(it.message ?: "Failed to save memory.") }
    }

    fun updateMemory(
        id: Long,
        newContent: String,
        newCategory: TetaMemoryCategory? = null,
        newTags: String? = null,
        newImportance: Int? = null
    ): Boolean {
        val clean = newContent.trim()
        if (clean.length < 3) return false
        val cv = ContentValues().apply {
            put("content", clean)
            put("norm_key", normalizeForDedup(clean))
            put("updated_at", nowIso())
            if (newCategory != null) put("category", newCategory.id)
            if (newTags != null) put("tags", newTags.take(120))
            if (newImportance != null) put("importance", newImportance.coerceIn(1, 5))
        }
        return writableDatabase.update(TABLE, cv, "id = ?", arrayOf(id.toString())) > 0
    }

    fun deleteMemory(id: Long): Boolean =
        writableDatabase.delete(TABLE, "id = ?", arrayOf(id.toString())) > 0

    fun clearAll(): Int = writableDatabase.delete(TABLE, null, null)

    fun count(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun listAll(category: TetaMemoryCategory? = null): List<TetaMemoryRecord> {
        val sql = if (category == null) {
            "SELECT * FROM $TABLE ORDER BY importance DESC, id DESC"
        } else {
            "SELECT * FROM $TABLE WHERE category = ? ORDER BY importance DESC, id DESC"
        }
        val args = if (category == null) null else arrayOf(category.id)
        val out = mutableListOf<TetaMemoryRecord>()
        readableDatabase.rawQuery(sql, args).use { cur ->
            while (cur.moveToNext()) out.add(readCursor(cur))
        }
        return out
    }

    fun search(query: String, limit: Int = 10): List<TetaMemoryRecord> =
        rankRecords(listAll(), query, limit)

    fun deduplicate(): Int {
        val all = listAll()
        val seen = mutableSetOf<String>()
        var removed = 0
        for (rec in all) {
            val key = normalizeForDedup(rec.content)
            if (!seen.add(key)) {
                if (deleteMemory(rec.id)) removed++
            }
        }
        return removed
    }

    fun exportJson(): String {
        val arr = JSONArray()
        for (r in listAll()) {
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("category", r.category.id)
                    .put("content", r.content)
                    .put("sourceRef", r.sourceRef)
                    .put("tags", r.tags)
                    .put("createdAt", r.createdAt)
                    .put("updatedAt", r.updatedAt)
                    .put("importance", r.importance)
            )
        }
        return JSONObject()
            .put("app", "teta(∅)-sky")
            .put("creator", "Umaiz Sufiyan")
            .put("version", 2)
            .put("exportedAt", nowIso())
            .put("memories", arr)
            .toString(2)
    }

    fun importJson(rawJson: String): Int {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("memories") ?: return 0
        var imported = 0
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val content = o.optString("content", "").trim()
            if (content.length < 3) continue
            val res = saveMemory(
                content = content,
                category = TetaMemoryCategory.fromId(o.optString("category")),
                sourceRef = o.optString("sourceRef", "import"),
                tags = o.optString("tags", ""),
                importance = o.optInt("importance", 2),
                allowSensitive = false
            )
            if (res is MemorySaveResult.Saved) imported++
        }
        return imported
    }

    private fun findByNormalized(norm: String): TetaMemoryRecord? {
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE WHERE norm_key = ? LIMIT 1",
            arrayOf(norm)
        ).use { c ->
            return if (c.moveToFirst()) readCursor(c) else null
        }
    }

    private fun readCursor(cur: android.database.Cursor): TetaMemoryRecord =
        TetaMemoryRecord(
            id = cur.getLong(cur.getColumnIndexOrThrow("id")),
            category = TetaMemoryCategory.fromId(cur.getString(cur.getColumnIndexOrThrow("category"))),
            content = cur.getString(cur.getColumnIndexOrThrow("content")),
            sourceRef = cur.getString(cur.getColumnIndexOrThrow("source_ref")),
            tags = cur.getString(cur.getColumnIndexOrThrow("tags")),
            createdAt = cur.getString(cur.getColumnIndexOrThrow("created_at")),
            updatedAt = cur.getString(cur.getColumnIndexOrThrow("updated_at")),
            importance = cur.getInt(cur.getColumnIndexOrThrow("importance"))
        )
}
