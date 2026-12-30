package ai.skydive.agent.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Available custom cursor designs for teta(∅)-sky.
 */
enum class TetaCursorStyle(val id: String, val label: String, val accentHex: String) {
    NEO_LIME("neo_lime", "Neo Lime", "#C7F750"),
    SHARINGAN("sharingan", "Sharingan Eye", "#DC2626"),
    KUNAI("kunai", "Anime Kunai", "#7AE5C8"),
    MECHA_CROSS("mecha_cross", "Mecha Cross", "#C4B5FD"),
    VOID_HALO("void_halo", "Void-∅ Halo", "#F2EEE7"),
    AMBER_ORBIT("amber_orbit", "Amber Orbit", "#FBB964");

    companion object {
        fun fromId(id: String?): TetaCursorStyle =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: NEO_LIME
    }
}

/**
 * Live connection status displayed before teta(∅)-sky answers.
 */
data class TetaConnectionState(
    val agentConnected: Boolean = true,
    val activeSkillName: String = "Voice & Memory Recall",
    val activeSkillId: String = "voice_memory",
    val memoryCount: Int = 0,
    val sharinganLevel: Int = 0, // 0 = Off, 1 = 3-Tomoe Sharingan, 2 = Mangekyo Sharingan
    val orbHidden: Boolean = false,
    val wakeDetected: Boolean = false,
    val lastBanner: String = "Connected: Agent • Skill • Memory"
)

/**
 * Persistent memory item captured automatically whenever the user talks to teta(∅)-sky.
 */
data class TetaMemoryEntry(
    val id: Long,
    val kind: String, // "fact", "preference", "goal", "conversation"
    val content: String,
    val timestamp: String
)

/**
 * Built-in skill definition for teta(∅)-sky's modular Skill Engine.
 */
data class TetaSkill(
    val id: String,
    val name: String,
    val shortLabel: String,
    val keywords: List<String>,
    val description: String
)

/**
 * Unified Agent + Wake Word ("teta") + Memory + Skill Hub for teta(∅)-sky (by Umaiz Sufiyan).
 */
object TetaAgentHub {

    private val _state = MutableStateFlow(TetaConnectionState())
    val state: StateFlow<TetaConnectionState> = _state.asStateFlow()

    val currentCursorStyle = MutableStateFlow(TetaCursorStyle.NEO_LIME)

    private val wakeRegex = Regex(
        """(?i)\b(?:hey\s+|hi\s+|hello\s+|yo\s+|ok\s+|okay\s+)?(?:teta(?:\s*[-∅]?\s*sky)?|theta|टेटा|हे\s+टेटा)\b"""
    )

    private val sharinganOnRegex = Regex(
        """(?i)\b(?:sharingan\s*(?:mode|on|eye|activate)?|activate\s+sharingan|naruto\s+eye|eye\s+orb|शारिंगन)\b"""
    )
    private val mangekyoRegex = Regex(
        """(?i)\b(?:mangekyo|mangekyou|ultimate\s+sharingan|मंगेक्यो)\b"""
    )
    private val sharinganOffRegex = Regex(
        """(?i)\b(?:sharingan\s+off|normal\s+orb|robot\s+orb|deactivate\s+sharingan|stop\s+sharingan)\b"""
    )
    private val hideOrbRegex = Regex(
        """(?i)\b(?:hide\s+(?:the\s+)?(?:orb|robot|buddy|eye)|orb\s+band\s+karo|chhup\s+jao|teta\s+hide)\b"""
    )
    private val showOrbRegex = Regex(
        """(?i)\b(?:show\s+(?:the\s+)?(?:orb|robot|buddy|eye)|orb\s+dikhao|aa\s+jao|teta\s+show)\b"""
    )

    fun refreshFromPrefs(context: Context) {
        val level = AgentPrefs.getSharinganLevel(context)
        val hidden = AgentPrefs.isOrbHidden(context)
        val cursor = TetaCursorStyle.fromId(AgentPrefs.getCursorStyle(context))
        currentCursorStyle.value = cursor
        val memCount = TetaMemoryEngine.count(context)
        _state.value = _state.value.copy(
            memoryCount = memCount,
            sharinganLevel = level,
            orbHidden = hidden,
            lastBanner = formatBanner(_state.value.activeSkillName, memCount)
        )
    }

    fun isWakeWordHeard(transcript: String): Boolean = wakeRegex.containsMatchIn(transcript.trim())

    /**
     * Checks voice text for instant orb / Sharingan / wake controls and updates live state.
     * Returns a short spoken feedback message if handled immediately, or null to proceed to AI.
     */
    fun handleInstantVoiceDirective(context: Context, rawText: String): String? {
        val text = rawText.trim()
        if (text.isEmpty()) return null

        val wake = isWakeWordHeard(text)
        if (wake) {
            _state.value = _state.value.copy(wakeDetected = true)
        }

        // Guarded: a bad voice-pattern must never crash the voice/chat reply path.
        runCatching { ai.skydive.agent.focus.CrimsonFocusVoice.asked(text) }.getOrNull()?.let { enable ->
            ai.skydive.agent.focus.CrimsonFocusController.setManualActive(context, enable)
            setSharinganLevel(context, if (enable) 1 else 0)
            if (enable) setOrbHidden(context, false)
            return if (enable) {
                "Crimson Focus mode activated."
            } else {
                "Crimson Focus deactivated. Returning to normal mode."
            }
        }
        return when {
            mangekyoRegex.containsMatchIn(text) -> {
                setSharinganLevel(context, 2)
                setOrbHidden(context, false)
                "Connected to Agent, Skill (Sharingan Eye Mode), and Memory. Mangekyo Sharingan activated."
            }
            sharinganOnRegex.containsMatchIn(text) -> {
                setSharinganLevel(context, 1)
                setOrbHidden(context, false)
                "Connected to Agent, Skill (Sharingan Eye Mode), and Memory. Naruto Sharingan mode active."
            }
            sharinganOffRegex.containsMatchIn(text) -> {
                setSharinganLevel(context, 0)
                "Connected to Agent, Skill, and Memory. Returning to 3D robot orb."
            }
            hideOrbRegex.containsMatchIn(text) -> {
                setOrbHidden(context, true)
                "Orb hidden. Say show orb anytime to bring teta(∅)-sky back."
            }
            showOrbRegex.containsMatchIn(text) -> {
                setOrbHidden(context, false)
                "teta(∅)-sky orb is visible and ready."
            }
            else -> null
        }
    }

    fun setSharinganLevel(context: Context, level: Int) {
        val clamped = level.coerceIn(0, 2)
        AgentPrefs.setSharinganLevel(context, clamped)
        _state.value = _state.value.copy(
            sharinganLevel = clamped,
            activeSkillId = if (clamped > 0) "sharingan_focus" else _state.value.activeSkillId,
            activeSkillName = if (clamped > 0) "Sharingan Eye Mode" else _state.value.activeSkillName
        )
    }

    fun cycleSharinganMode(context: Context): Int {
        val next = (_state.value.sharinganLevel + 1) % 3
        setSharinganLevel(context, next)
        return next
    }

    fun setOrbHidden(context: Context, hidden: Boolean) {
        AgentPrefs.setOrbHidden(context, hidden)
        _state.value = _state.value.copy(orbHidden = hidden)
    }

    fun setCursorStyle(context: Context, style: TetaCursorStyle) {
        AgentPrefs.setCursorStyle(context, style.id)
        currentCursorStyle.value = style
    }

    /**
     * Call before answering any prompt to route the matching Skill, query Memory,
     * and publish the live "Connected: Agent • Skill • Memory" banner.
     */
    fun prepareForAnswer(context: Context, userQuery: String): String {
        val skill = TetaSkillEngine.matchBestSkill(userQuery)
        val memCount = TetaMemoryEngine.count(context)
        val banner = formatBanner(skill.name, memCount)
        _state.value = _state.value.copy(
            agentConnected = true,
            activeSkillId = skill.id,
            activeSkillName = skill.name,
            memoryCount = memCount,
            wakeDetected = false,
            lastBanner = banner
        )
        return banner
    }

    fun formatBanner(skillName: String, memoryCount: Int): String =
        "Connected: Agent • Skill ($skillName) • Memory ($memoryCount saved)"
}

/**
 * Modular Skill registry & automatic router for teta(∅)-sky.
 */
object TetaSkillEngine {
    val ALL_SKILLS: List<TetaSkill> = listOf(
        TetaSkill(
            id = "voice_memory",
            name = "Voice & Memory Recall",
            shortLabel = "MEMORY",
            keywords = listOf("remember", "memory", "yaad", "forgot", "my name", "earlier", "last time", "talked"),
            description = "Remembers everything you share across conversations and recalls it automatically."
        ),
        TetaSkill(
            id = "sharingan_focus",
            name = "Sharingan Eye Mode",
            shortLabel = "SHARINGAN",
            keywords = listOf("sharingan", "naruto", "mangekyo", "uchiha", "eye", "orb", "anime mode"),
            description = "Activates the spinning Naruto Sharingan & Mangekyo eye orb with focus energy."
        ),
        TetaSkill(
            id = "device_control",
            name = "Device & Screen Control",
            shortLabel = "CONTROL",
            keywords = listOf("open", "tap", "click", "scroll", "swipe", "volume", "brightness", "wifi", "bluetooth", "app"),
            description = "Controls apps, screen gestures, media playback, and system settings hands-free."
        ),
        TetaSkill(
            id = "code_dev",
            name = "Code & Dev Assistant",
            shortLabel = "DEV",
            keywords = listOf("code", "kotlin", "python", "android", "apk", "git", "bug", "error", "api", "script", "ui"),
            description = "Helps write, debug, and architect Android, web, and automation code."
        ),
        TetaSkill(
            id = "anime_companion",
            name = "Anime Robot Companions",
            shortLabel = "ANIME",
            keywords = listOf("anime", "kitsune", "ninja", "mecha", "chibi", "character", "cursor", "theme", "neo"),
            description = "Switches anime robot orbs, custom cursors, and Neo-Brutalist themes."
        ),
        TetaSkill(
            id = "research_web",
            name = "Research & Knowledge",
            shortLabel = "RESEARCH",
            keywords = listOf("search", "explain", "what is", "how does", "why", "compare", "who is", "latest"),
            description = "Researches topics deeply and gives clear, concise summaries."
        ),
        TetaSkill(
            id = "briefing_daily",
            name = "Daily Briefing & News",
            shortLabel = "BRIEFING",
            keywords = listOf("news", "briefing", "today", "headlines", "weather", "update"),
            description = "Delivers quick daily status updates and live headlines."
        ),
        TetaSkill(
            id = "notes_reminders",
            name = "Reminders & Notes",
            shortLabel = "NOTES",
            keywords = listOf("remind", "note", "todo", "task", "alarm", "schedule", "timer"),
            description = "Captures quick notes, reminders, and action items on the fly."
        )
    )

    fun matchBestSkill(query: String): TetaSkill {
        val q = query.lowercase(Locale.ROOT)
        return ALL_SKILLS.maxByOrNull { skill ->
            skill.keywords.count { kw -> q.contains(kw) }
        }?.takeIf { skill ->
            skill.keywords.any { kw -> q.contains(kw) }
        } ?: ALL_SKILLS.first()
    }
}

/**
 * Persistent conversation & fact memory engine so teta(∅)-sky remembers everything talked about.
 */
object TetaMemoryEngine {
    private const val PREFS_NAME = "teta_memory_vault"
    private const val KEY_ENTRIES = "entries_json"
    private const val MAX_ENTRIES = 250

    private val factPatterns = listOf(
        Regex("""(?i)\b(?:my name is|i am called|call me)\s+([a-zA-Z0-9 _-]{2,40})"""),
        Regex("""(?i)\b(?:remember that|remember this|yaad rakhna|save this|note that)\s+(.{3,160})"""),
        Regex("""(?i)\b(?:i like|i love|my favorite|i prefer|i always use)\s+(.{3,120})"""),
        Regex("""(?i)\b(?:i am working on|my project is|i'm building)\s+(.{3,120})""")
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun allMemories(context: Context): List<TetaMemoryEntry> {
        val raw = prefs(context).getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        TetaMemoryEntry(
                            id = o.optLong("id", i.toLong()),
                            kind = o.optString("kind", "conversation"),
                            content = o.optString("content", ""),
                            timestamp = o.optString("timestamp", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun count(context: Context): Int = allMemories(context).size

    fun rememberTurn(context: Context, userText: String, assistantReply: String = "") {
        val cleanUser = userText.trim()
        if (cleanUser.length < 3) return
        val existing = allMemories(context).toMutableList()
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        var nextId = (existing.maxOfOrNull { it.id } ?: 0L) + 1L

        // Extract durable user facts / preferences automatically
        for (pattern in factPatterns) {
            val match = pattern.find(cleanUser)
            if (match != null) {
                val extracted = match.value.trim()
                if (existing.none { it.content.equals(extracted, ignoreCase = true) }) {
                    existing.add(
                        TetaMemoryEntry(
                            id = nextId++,
                            kind = "fact",
                            content = extracted,
                            timestamp = now
                        )
                    )
                }
            }
        }

        // Save compact conversation turn so teta(∅)-sky remembers what was talked about
        val snippet = if (assistantReply.isNotBlank()) {
            "User: ${cleanUser.take(160)} | teta(∅)-sky: ${assistantReply.trim().take(120)}"
        } else {
            "User: ${cleanUser.take(200)}"
        }
        existing.add(
            TetaMemoryEntry(
                id = nextId,
                kind = "conversation",
                content = snippet,
                timestamp = now
            )
        )

        val trimmed = if (existing.size > MAX_ENTRIES) existing.takeLast(MAX_ENTRIES) else existing
        val arr = JSONArray()
        for (item in trimmed) {
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("kind", item.kind)
                    .put("content", item.content)
                    .put("timestamp", item.timestamp)
            )
        }
        prefs(context).edit().putString(KEY_ENTRIES, arr.toString()).apply()
        TetaAgentHub.refreshFromPrefs(context)
    }

    fun recallRelevant(context: Context, query: String, limit: Int = 8): List<TetaMemoryEntry> {
        val entries = allMemories(context)
        if (entries.isEmpty()) return emptyList()
        val tokens = query.lowercase(Locale.ROOT)
            .split(Regex("""\W+"""))
            .filter { it.length >= 3 }
            .toSet()

        val scored = entries.map { entry ->
            val lower = entry.content.lowercase(Locale.ROOT)
            val hits = tokens.count { lower.contains(it) }
            val factBoost = if (entry.kind == "fact") 2 else 0
            entry to (hits * 3 + factBoost)
        }
        return scored
            .sortedWith(compareByDescending<Pair<TetaMemoryEntry, Int>> { it.second }.thenByDescending { it.first.id })
            .take(limit)
            .map { it.first }
    }

    fun memoryPromptBlock(context: Context, query: String): String {
        val recalled = recallRelevant(context, query, limit = 8)
        if (recalled.isEmpty()) return "Saved Memory: (none yet — start remembering everything the user shares)."
        val lines = recalled.joinToString("\n") { "- [${it.kind.uppercase(Locale.ROOT)}] ${it.content}" }
        return "Saved Memory (${count(context)} total entries; most relevant below):\n$lines"
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_ENTRIES).apply()
        TetaAgentHub.refreshFromPrefs(context)
    }
}
