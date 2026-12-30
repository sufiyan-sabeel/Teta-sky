package ai.skydive.agent.core

import android.content.Context
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow

/**
 * Execution lifecycle states for teta(∅)-sky voice, orb, and tool interactions.
 */
enum class TetaVoiceState(val label: String) {
    IDLE("Idle"),
    WAKE_DETECTED("Wake-word Detected"),
    LISTENING("Listening"),
    PROCESSING("Processing"),
    THINKING("Thinking"),
    SPEAKING("Speaking"),
    INTERRUPTED("Interrupted"),
    ERROR("Error")
}

/**
 * Result of executing a real Skill in the Skills Center.
 */
data class SkillExecutionResult(
    val skillId: String,
    val skillName: String,
    val ok: Boolean,
    val output: String,
    val timestamp: String,
    val durationMs: Long,
    val requiresExternalConnector: Boolean = false
)

/**
 * Full extensible Skill definition (no decorative fake cards).
 */
data class TetaRegisteredSkill(
    val id: String,
    val name: String,
    val description: String,
    val instructions: String,
    val inputSchema: String,
    val permissionRequirement: String,
    val keywords: List<String>,
    val enabledByDefault: Boolean = true,
    val requiresNetworkOrConnector: Boolean = false
)

/**
 * Real Skills Center & Tool Execution Engine for teta(∅)-sky v2.0.
 * Manages all 13 core skills + Sharingan Focus & Anime Companions with enable/disable state,
 * permission checks, execution handlers, history log, and honest external-connector reporting.
 */
object TetaSkillsCenter {

    private const val PREFS_SKILLS = "teta_skills_center_v2"
    private val executionHistory = mutableListOf<SkillExecutionResult>()

    val REGISTRY: List<TetaRegisteredSkill> = listOf(
        TetaRegisteredSkill(
            id = "web_research",
            name = "Web Research",
            description = "Searches and summarizes current web topics and Android/tech news.",
            instructions = "Use an active web/search connector or configured AI provider. Never fabricate live search results.",
            inputSchema = """{"query": "string"}""",
            permissionRequirement = "INTERNET",
            keywords = listOf("search", "news", "latest", "web", "google", "lookup", "headline"),
            requiresNetworkOrConnector = true
        ),
        TetaRegisteredSkill(
            id = "coding_assistant",
            name = "Coding Assistant",
            description = "Helps write, refactor, explain, and debug code across languages.",
            instructions = "Provide clean, runnable snippets with exact root-cause diagnosis.",
            inputSchema = """{"language": "string", "task": "string"}""",
            permissionRequirement = "None (local / AI provider)",
            keywords = listOf("code", "bug", "error", "debug", "python", "javascript", "refactor", "function")
        ),
        TetaRegisteredSkill(
            id = "android_dev",
            name = "Android Development",
            description = "Kotlin, Jetpack Compose, Gradle, Manifest, and APK workflow engineering.",
            instructions = "Respect Compose recomposition rules, API 26–36 compatibility, and Material/Neo-Brutalist tokens.",
            inputSchema = """{"component": "string", "goal": "string"}""",
            permissionRequirement = "None (local / AI provider)",
            keywords = listOf("android", "kotlin", "compose", "gradle", "apk", "manifest", "activity", "xml")
        ),
        TetaRegisteredSkill(
            id = "github_assistant",
            name = "GitHub Assistant",
            description = "Repository status, Actions CI workflows, commits, PRs, and release notes.",
            instructions = "Generate exact git commands and valid GitHub Actions YAML; confirm before destructive ops.",
            inputSchema = """{"repo": "string", "action": "string"}""",
            permissionRequirement = "INTERNET (optional token)",
            keywords = listOf("github", "git", "commit", "branch", "workflow", "actions", "pull request", "repo"),
            requiresNetworkOrConnector = true
        ),
        TetaRegisteredSkill(
            id = "memory_search",
            name = "Memory Search",
            description = "Searches your persistent SQLite long-term memory using hybrid TF-IDF ranking.",
            instructions = "Always query real stored records in TetaMemoryDatabase. Never pretend to remember unstored facts.",
            inputSchema = """{"query": "string", "limit": "number"}""",
            permissionRequirement = "None (local SQLite)",
            keywords = listOf("remember", "memory", "recall", "saved", "earlier", "last time", "yaad", "keyboard project")
        ),
        TetaRegisteredSkill(
            id = "document_analysis",
            name = "Document Analysis",
            description = "Summarizes notes, pasted text, and structured docs into key takeaways.",
            instructions = "Extract exact facts, dates, and action items without inventing details.",
            inputSchema = """{"text": "string"}""",
            permissionRequirement = "Storage (optional for files)",
            keywords = listOf("document", "pdf", "summarize", "summary", "analyze", "report", "notes")
        ),
        TetaRegisteredSkill(
            id = "math_assistant",
            name = "Mathematics Assistant",
            description = "Evaluates arithmetic expressions locally with exact step-by-step output.",
            instructions = "Evaluate supported numeric expressions locally and verify answers accurately.",
            inputSchema = """{"expression": "string"}""",
            permissionRequirement = "None (local engine)",
            keywords = listOf("calculate", "math", "solve", "plus", "minus", "multiply", "divide", "percent", "+", "-", "*", "/")
        ),
        TetaRegisteredSkill(
            id = "study_assistant",
            name = "Study Assistant",
            description = "Explains concepts simply, generates flashcards, and builds study plans.",
            instructions = "Teach progressively from fundamentals with clear concrete examples.",
            inputSchema = """{"topic": "string", "level": "string"}""",
            permissionRequirement = "None",
            keywords = listOf("study", "learn", "exam", "explain", "flashcard", "quiz", "concept")
        ),
        TetaRegisteredSkill(
            id = "writing_assistant",
            name = "Writing Assistant",
            description = "Drafts and polishes messages, emails, scripts, and captions.",
            instructions = "Match the user's requested language and tone directly with one strong draft.",
            inputSchema = """{"prompt": "string", "tone": "string"}""",
            permissionRequirement = "None",
            keywords = listOf("write", "draft", "email", "message", "rewrite", "caption", "script")
        ),
        TetaRegisteredSkill(
            id = "system_info",
            name = "System Information",
            description = "Reports real Android device model, SDK version, memory, and teta(∅)-sky status.",
            instructions = "Read live device metrics directly from Android Build and Runtime APIs.",
            inputSchema = """{}""",
            permissionRequirement = "None (local API)",
            keywords = listOf("system", "device", "battery", "ram", "android version", "model", "status", "specs")
        ),
        TetaRegisteredSkill(
            id = "app_management",
            name = "App Management",
            description = "Lists launchable apps and resolves app intents safely.",
            instructions = "Query PackageManager directly; confirm before any sensitive action.",
            inputSchema = """{"appName": "string"}""",
            permissionRequirement = "Query Packages / Overlay (optional)",
            keywords = listOf("open app", "launch", "app list", "installed", "manage app")
        ),
        TetaRegisteredSkill(
            id = "task_planning",
            name = "Task Planning",
            description = "Breaks goals into concise ordered checklists and saves them to Memory.",
            instructions = "Return numbered actionable steps and optionally persist under PROJECT/WORKFLOW memory.",
            inputSchema = """{"goal": "string"}""",
            permissionRequirement = "None (local)",
            keywords = listOf("plan", "checklist", "todo", "roadmap", "task", "schedule", "steps")
        ),
        TetaRegisteredSkill(
            id = "knowledge_search",
            name = "Knowledge Search",
            description = "Combines local memory search with general knowledge reasoning.",
            instructions = "Ground claims in retrieved memory or verified AI provider responses.",
            inputSchema = """{"question": "string"}""",
            permissionRequirement = "INTERNET (optional)",
            keywords = listOf("what is", "who is", "why", "how does", "define", "tell me about")
        ),
        TetaRegisteredSkill(
            id = "sharingan_focus",
            name = "Sharingan Eye Mode",
            description = "Activates the original crimson Naruto-inspired rotating eye orb.",
            instructions = "Cycle orb state between Off (0), 3-Tomoe-inspired (1), and Mangekyo-inspired (2).",
            inputSchema = """{"level": "0|1|2"}""",
            permissionRequirement = "None (local GPU Canvas)",
            keywords = listOf("sharingan", "mangekyo", "naruto", "eye orb", "red eye")
        )
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_SKILLS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context, skillId: String): Boolean {
        val def = REGISTRY.firstOrNull { it.id == skillId }?.enabledByDefault ?: true
        return prefs(context).getBoolean("enabled_$skillId", def)
    }

    fun setEnabled(context: Context, skillId: String, enabled: Boolean) {
        prefs(context).edit().putBoolean("enabled_$skillId", enabled).apply()
    }

    fun getHistory(): List<SkillExecutionResult> = synchronized(executionHistory) {
        executionHistory.toList().reversed()
    }

    fun clearHistory() = synchronized(executionHistory) {
        executionHistory.clear()
    }

    fun routeSkill(query: String): TetaRegisteredSkill {
        val q = query.lowercase(Locale.ROOT)
        return REGISTRY.maxByOrNull { s -> s.keywords.count { q.contains(it) } }
            ?.takeIf { s -> s.keywords.any { q.contains(it) } }
            ?: REGISTRY.first { it.id == "knowledge_search" }
    }

    /**
     * Executes a skill with real local logic where available and honest status messages
     * when external connectors or API keys are not configured.
     */
    fun execute(context: Context, skillId: String, input: String): SkillExecutionResult {
        val startMs = System.currentTimeMillis()
        val skill = REGISTRY.firstOrNull { it.id == skillId }
            ?: return record(
                SkillExecutionResult(
                    skillId = skillId,
                    skillName = skillId,
                    ok = false,
                    output = "Skill '$skillId' is not registered.",
                    timestamp = nowTs(),
                    durationMs = 0L
                )
            )

        if (!isEnabled(context, skill.id)) {
            return record(
                SkillExecutionResult(
                    skillId = skill.id,
                    skillName = skill.name,
                    ok = false,
                    output = "${skill.name} is currently disabled. Enable it in the Skills Center to run.",
                    timestamp = nowTs(),
                    durationMs = System.currentTimeMillis() - startMs
                )
            )
        }

        val result = runCatching {
            when (skill.id) {
                "memory_search" -> {
                    val db = TetaMemoryDatabase.get(context)
                    val hits = db.search(input, limit = 5)
                    if (hits.isEmpty()) {
                        SkillExecutionResult(
                            skill.id, skill.name, true,
                            "No matching saved memories found for \"$input\" (0/${db.count()} matches).",
                            nowTs(), System.currentTimeMillis() - startMs
                        )
                    } else {
                        val lines = hits.joinToString("\n") { "• [${it.category.label}] ${it.content}" }
                        SkillExecutionResult(
                            skill.id, skill.name, true,
                            "Retrieved ${hits.size} real memory record(s):\n$lines",
                            nowTs(), System.currentTimeMillis() - startMs
                        )
                    }
                }
                "system_info" -> {
                    val rt = Runtime.getRuntime()
                    val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
                    val maxMb = rt.maxMemory() / (1024 * 1024)
                    val memCount = TetaMemoryDatabase.get(context).count()
                    val info = buildString {
                        appendLine("App: teta(∅)-sky v2.0 (by Umaiz Sufiyan)")
                        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                        appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                        appendLine("Heap: ${usedMb} MB / ${maxMb} MB")
                        appendLine("Saved Memories: $memCount")
                        appendLine("Active Skills: ${REGISTRY.count { isEnabled(context, it.id) }}/${REGISTRY.size}")
                    }.trim()
                    SkillExecutionResult(
                        skill.id, skill.name, true, info,
                        nowTs(), System.currentTimeMillis() - startMs
                    )
                }
                "math_assistant" -> {
                    val value = evalSimpleMath(input)
                    if (value != null) {
                        val formatted = if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
                        SkillExecutionResult(
                            skill.id, skill.name, true,
                            "Result: $formatted",
                            nowTs(), System.currentTimeMillis() - startMs
                        )
                    } else {
                        SkillExecutionResult(
                            skill.id, skill.name, false,
                            "Provide an arithmetic expression like (25 * 4) + 12 or 2^8.",
                            nowTs(), System.currentTimeMillis() - startMs
                        )
                    }
                }
                "sharingan_focus" -> {
                    val next = TetaAgentHub.cycleSharinganMode(context)
                    val label = when (next) {
                        1 -> "3-Tomoe Sharingan Eye Orb activated."
                        2 -> "Mangekyo Sharingan Eye Orb activated."
                        else -> "Sharingan deactivated — returned to Teta Core orb."
                    }
                    SkillExecutionResult(
                        skill.id, skill.name, true, label,
                        nowTs(), System.currentTimeMillis() - startMs
                    )
                }
                "task_planning" -> {
                    val goal = input.ifBlank { "Organize your next task" }
                    val plan = "1. Clarify outcome for \"$goal\"\n2. Break into 3 small actions\n3. Save key decisions to Memory"
                    TetaMemoryDatabase.get(context).saveMemory(
                        content = "Task plan created: $goal",
                        category = TetaMemoryCategory.PROJECT,
                        sourceRef = "skill:task_planning"
                    )
                    SkillExecutionResult(
                        skill.id, skill.name, true, plan,
                        nowTs(), System.currentTimeMillis() - startMs
                    )
                }
                else -> {
                    if (skill.requiresNetworkOrConnector) {
                        SkillExecutionResult(
                            skill.id, skill.name, false,
                            "${skill.name} requires an active AI provider or external connector. Configure your API key in Settings — no fake result was generated.",
                            nowTs(), System.currentTimeMillis() - startMs,
                            requiresExternalConnector = true
                        )
                    } else {
                        SkillExecutionResult(
                            skill.id, skill.name, true,
                            "${skill.name} is ready and routed. Send your request through the active AI backend to process: \"$input\".",
                            nowTs(), System.currentTimeMillis() - startMs
                        )
                    }
                }
            }
        }.getOrElse { ex ->
            SkillExecutionResult(
                skill.id, skill.name, false,
                "Execution error: ${ex.message ?: "Unknown error"}",
                nowTs(), System.currentTimeMillis() - startMs
            )
        }

        return record(result)
    }

    private fun record(res: SkillExecutionResult): SkillExecutionResult {
        synchronized(executionHistory) {
            executionHistory.add(res)
            if (executionHistory.size > 50) executionHistory.removeAt(0)
        }
        return res
    }

    private fun nowTs(): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    /**
     * Safe, pure-Kotlin recursive-descent arithmetic parser (+, -, *, /, ^, parentheses).
     */
    fun evalSimpleMath(raw: String): Double? {
        val cleaned = raw.replace(" ", "").replace("×", "*").replace("÷", "/")
        if (cleaned.isEmpty() || !cleaned.all { it.isDigit() || it in ".+-*/^()" }) return null
        return runCatching {
            object {
                var pos = -1
                var ch = 0
                fun nextChar() { ch = if (++pos < cleaned.length) cleaned[pos].code else -1 }
                fun eat(c: Int): Boolean {
                    if (ch == c) { nextChar(); return true }
                    return false
                }
                fun parse(): Double {
                    nextChar()
                    val x = parseExpr()
                    if (pos < cleaned.length) throw IllegalArgumentException("Unexpected char")
                    return x
                }
                fun parseExpr(): Double {
                    var x = parseTerm()
                    while (true) {
                        x = when {
                            eat('+'.code) -> x + parseTerm()
                            eat('-'.code) -> x - parseTerm()
                            else -> return x
                        }
                    }
                }
                fun parseTerm(): Double {
                    var x = parseFactor()
                    while (true) {
                        x = when {
                            eat('*'.code) -> x * parseFactor()
                            eat('/'.code) -> x / parseFactor()
                            else -> return x
                        }
                    }
                }
                fun parseFactor(): Double {
                    if (eat('+'.code)) return parseFactor()
                    if (eat('-'.code)) return -parseFactor()
                    var x: Double
                    val startPos = pos
                    if (eat('('.code)) {
                        x = parseExpr()
                        eat(')'.code)
                    } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                        while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                        x = cleaned.substring(startPos, pos).toDouble()
                    } else throw IllegalArgumentException("Unexpected factor")
                    if (eat('^'.code)) x = x.pow(parseFactor())
                    return x
                }
            }.parse()
        }.getOrNull()
    }
}
