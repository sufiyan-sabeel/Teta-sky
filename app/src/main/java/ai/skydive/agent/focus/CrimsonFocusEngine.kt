package ai.skydive.agent.focus

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.Normalizer

/**
 * Genuine AI reasoning / execution visual states for Crimson Focus Mode.
 * Never claims THINKING or DEEP_REASONING while the assistant is IDLE.
 */
enum class CrimsonReasoningState(val label: String) {
    IDLE("Normal"),
    LISTENING("Listening"),
    THINKING("Thinking"),
    DEEP_REASONING("Deep Reasoning"),
    SPEAKING("Speaking"),
    COMPLETED("Completed")
}

/**
 * Persisted configuration for Crimson Focus Mode (original mechanical iris).
 */
data class CrimsonFocusSettings(
    val enabled: Boolean = true,
    val manualFocusActive: Boolean = false,
    val autoReasoningIndication: Boolean = true,
    val animationIntensity: Float = 1.0f,       // 0.25f .. 1.5f
    val crimsonIllumination: Float = 0.85f,     // 0.20f .. 1.0f
    val soundEnabled: Boolean = false,
    val reducedMotion: Boolean = false
)

/**
 * Complete observable state driving the mechanical iris and Glass Cockpit.
 */
data class CrimsonFocusState(
    val settings: CrimsonFocusSettings = CrimsonFocusSettings(),
    val reasoningState: CrimsonReasoningState = CrimsonReasoningState.IDLE,
    val transformationStage: Int = 0, // 0 = Resting, 1 = Outer rings open, 2 = Inner segments revealed, 3 = Full Crimson Focus
    val previewPlaying: Boolean = false
)

/**
 * Robust English / Hindi / Hinglish / near-miss ASR voice intent recognizer inspired by ITACHI's Sight.cs.
 * Rejects informational questions ("what is sharingan?", "कैसे काम करता है") to prevent false positives.
 */
object CrimsonFocusVoice {
    private val eyeRegex = Regex(
        """(?i)(?<!\w)(?:sh?[aeh]+r+[iey]+n+ ?g+[aeou]+n+\w*|sharing(?: ?gun| ?gan| on)(?=\s+mode)?|sh[ai]+ning? on(?=\s+mode)?|shall\s+i\s+gun(?:\s+mode)?|crimson\s+focus|deep\s+focus|(?:शा?|श्या|सा)रि?ी?[ंनँ]+्?ग[ाे]?न?\w*|शे?यरिंग ?ग[नण]|डीप\s+फोकस|क्रिमसन\s+फोकस)(?!\w)"""
    )
    private val wheelRegex = Regex(
        """(?i)(?<!\w)(?:m[aeu]+n+g[aeiy]* ?k+[yeio]+[aou]*\w*|magic ?(?:q|cue|kyo)\w*|म[ाैे]?[ंँन]?्?ग[ेीि]?ं? ?(?:क्?यू?ो?ों?|क्यु|की|को))(?!\w)"""
    )
    private val offRegex = Regex(
        """(?i)(?<!\w)(?:off|deactivate\w*|disable\w*|stop|close|end|normal|band|bandh|hata\w*|बंद|बन्द|ऑफ|ऑफ़|हटा\w*|नॉर्मल|रोक\w*)(?!\w)"""
    )
    private val onRegex = Regex(
        """(?i)(?<!\w)(?:on|activate\w*|enable\w*|start|turn|switch|use|show|mode|chalu|chaalu|dikha\w*|khol\w*|laga\w*|ऑन|ओन|आन|चालू|एक्टिवेट|मोड|शुरू|दिखा\w*|लगा\w*|खोल\w*|जगा\w*)(?!\w)"""
    )
    private val questionRegex = Regex(
        """(?i)(?<!\w)(?:what|who|why|how|when|which|tell\s+me|explain|about|video|episode|search|remind|jab|agar|kya|kaise|kyon|क्या|कैसे|क्यों|कौन|जब|अगर|बताओ|वीडियो|सर्च)(?!\w)"""
    )

    /**
     * @return `true` to activate Crimson Focus, `false` to deactivate/return to normal, `null` if unrelated or a question.
     */
    fun asked(raw: String): Boolean? {
        val t = Normalizer.normalize(raw, Normalizer.Form.NFC).trim()
        if (t.isEmpty() || t.length > 140) return null

        val hasWheel = wheelRegex.containsMatchIn(t)
        val rest = wheelRegex.replace(t, " ")
        val hasEye = eyeRegex.containsMatchIn(rest)
        if (!hasEye && !hasWheel) return null
        if (questionRegex.containsMatchIn(rest)) return null

        val wordCount = t.split(Regex("""[\s,.!?।]+""")).count { it.isNotEmpty() }
        if (wordCount > 14) return null

        if (offRegex.containsMatchIn(rest)) return false
        if (onRegex.containsMatchIn(eyeRegex.replace(rest, " "))) return true
        return if (hasEye && wordCount <= 5) true else null
    }
}

/**
 * Central state controller for the original Crimson Focus mechanical iris.
 * Independent manual activation and automatic AI reasoning state tracking.
 */
object CrimsonFocusController {
    private const val PREFS = "crimson_focus_prefs"
    private val _state = MutableStateFlow(CrimsonFocusState())
    val state: StateFlow<CrimsonFocusState> = _state.asStateFlow()

    fun load(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val s = CrimsonFocusSettings(
            enabled = p.getBoolean("enabled", true),
            manualFocusActive = p.getBoolean("manual_active", false),
            autoReasoningIndication = p.getBoolean("auto_reasoning", true),
            animationIntensity = p.getFloat("anim_intensity", 1.0f).coerceIn(0.25f, 1.5f),
            crimsonIllumination = p.getFloat("crimson_illum", 0.85f).coerceIn(0.20f, 1.0f),
            soundEnabled = p.getBoolean("sound_enabled", false),
            reducedMotion = p.getBoolean("reduced_motion", false)
        )
        _state.value = _state.value.copy(
            settings = s,
            transformationStage = if (s.enabled && s.manualFocusActive) 3 else 0
        )
    }

    private fun save(context: Context, s: CrimsonFocusSettings) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", s.enabled)
            .putBoolean("manual_active", s.manualFocusActive)
            .putBoolean("auto_reasoning", s.autoReasoningIndication)
            .putFloat("anim_intensity", s.animationIntensity)
            .putFloat("crimson_illum", s.crimsonIllumination)
            .putBoolean("sound_enabled", s.soundEnabled)
            .putBoolean("reduced_motion", s.reducedMotion)
            .apply()
    }

    fun updateSettings(context: Context, transform: (CrimsonFocusSettings) -> CrimsonFocusSettings) {
        val next = transform(_state.value.settings)
        save(context, next)
        _state.value = _state.value.copy(
            settings = next,
            transformationStage = if (next.enabled && next.manualFocusActive) 3 else computeStage(_state.value.reasoningState, next)
        )
    }

    fun setManualActive(context: Context, active: Boolean) {
        updateSettings(context) { it.copy(manualFocusActive = active) }
    }

    fun restoreDefaults(context: Context) {
        val def = CrimsonFocusSettings()
        save(context, def)
        _state.value = CrimsonFocusState(settings = def)
    }

    fun triggerPreview() {
        _state.value = _state.value.copy(previewPlaying = true, transformationStage = 3)
    }

    fun endPreview() {
        val s = _state.value.settings
        _state.value = _state.value.copy(
            previewPlaying = false,
            transformationStage = computeStage(_state.value.reasoningState, s)
        )
    }

    /**
     * Driven ONLY by real AI/voice events — never simulates thinking while idle.
     */
    fun onReasoningStateChanged(next: CrimsonReasoningState) {
        val s = _state.value.settings
        _state.value = _state.value.copy(
            reasoningState = next,
            transformationStage = computeStage(next, s)
        )
    }

    private fun computeStage(rs: CrimsonReasoningState, s: CrimsonFocusSettings): Int {
        if (!s.enabled) return 0
        if (s.manualFocusActive) return 3
        if (!s.autoReasoningIndication) return 0
        return when (rs) {
            CrimsonReasoningState.IDLE, CrimsonReasoningState.COMPLETED -> 0
            CrimsonReasoningState.LISTENING -> 1
            CrimsonReasoningState.THINKING, CrimsonReasoningState.SPEAKING -> 2
            CrimsonReasoningState.DEEP_REASONING -> 3
        }
    }
}
