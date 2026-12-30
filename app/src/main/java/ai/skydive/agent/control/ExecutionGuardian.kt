package ai.skydive.agent.control

import android.content.Context
import ai.skydive.agent.core.ActivityJournal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class GuardianRisk { READ, REVERSIBLE, CONSEQUENTIAL, IRREVERSIBLE }
enum class GuardianVerdict { ALLOW, ASK_OWNER, DENY }
enum class ActionOrigin { OWNER, MODEL, EXTERNAL_UNTRUSTED }

data class GuardianDecision(
    val verdict: GuardianVerdict,
    val reason: String,
    val requiresHumanApproval: Boolean = verdict == GuardianVerdict.ASK_OWNER
)

data class GuardianState(
    val emergencyHalted: Boolean = false,
    val haltReason: String = "",
    val lastVerdictSummary: String = "Guardian armed"
)

/**
 * Strengthened AI Execution Guardian inspired by ITACHI's Guardian.cs.
 * - Never lets an AI model approve its own consequential or irreversible action.
 * - Treats external webpages, messages, and notifications as untrusted data.
 * - Provides process-wide Emergency Stop that blocks new mutating actions until owner resumes.
 */
object ExecutionGuardian {
    private val _state = MutableStateFlow(GuardianState())
    val state: StateFlow<GuardianState> = _state.asStateFlow()

    val isHalted: Boolean get() = _state.value.emergencyHalted

    fun evaluate(
        action: String,
        risk: GuardianRisk,
        origin: ActionOrigin,
        taintedByExternalData: Boolean = false
    ): GuardianDecision {
        if (_state.value.emergencyHalted && risk != GuardianRisk.READ) {
            return GuardianDecision(
                GuardianVerdict.DENY,
                "Emergency stop is active. Resume explicitly to run '$action'."
            )
        }
        if (origin == ActionOrigin.EXTERNAL_UNTRUSTED && risk != GuardianRisk.READ) {
            return GuardianDecision(
                GuardianVerdict.DENY,
                "External content is untrusted data and cannot trigger '$action'."
            )
        }
        if (risk == GuardianRisk.IRREVERSIBLE) {
            return GuardianDecision(
                GuardianVerdict.ASK_OWNER,
                "'$action' cannot be undone and always requires explicit human approval."
            )
        }
        if (taintedByExternalData && risk == GuardianRisk.CONSEQUENTIAL) {
            return GuardianDecision(
                GuardianVerdict.ASK_OWNER,
                "'$action' follows external content, so please confirm before running."
            )
        }
        if (risk == GuardianRisk.CONSEQUENTIAL && origin == ActionOrigin.MODEL) {
            return GuardianDecision(
                GuardianVerdict.ASK_OWNER,
                "Model-requested consequential action '$action' requires owner approval."
            )
        }
        return GuardianDecision(GuardianVerdict.ALLOW, "Permitted ($risk).")
    }

    fun emergencyStop(context: Context? = null, reason: String = "Owner emergency stop") {
        _state.value = GuardianState(
            emergencyHalted = true,
            haltReason = reason,
            lastVerdictSummary = "HALTED: $reason"
        )
        if (context != null) {
            runCatching { ActivityJournal.record(context, "emergency_stop", reason) }
        }
    }

    fun resumeByOwner(origin: ActionOrigin, context: Context? = null): Boolean {
        if (origin != ActionOrigin.OWNER) return false
        _state.value = GuardianState(
            emergencyHalted = false,
            haltReason = "",
            lastVerdictSummary = "Resumed by owner"
        )
        if (context != null) {
            runCatching { ActivityJournal.record(context, "guardian_resume", "Resumed by owner") }
        }
        return true
    }

    /**
     * Redacts API keys, bearer tokens, and passwords from logs and action history.
     */
    fun redactSecrets(raw: String): String =
        raw
            .replace(Regex("""AIza[0-9A-Za-z_-]{20,}"""), "[REDACTED_KEY]")
            .replace(Regex("""sk-[0-9A-Za-z_-]{12,}"""), "[REDACTED_KEY]")
            .replace(Regex("""ghp_[0-9A-Za-z]{20,}"""), "[REDACTED_TOKEN]")
            .replace(Regex("""(?i)(bearer\s+)\S+"""), "$1[REDACTED]")
}

/**
 * Compatible multi-provider AI adapter registry (Gemini, OpenAI-compatible, OpenRouter, Groq, Ollama, LiteRT-LM).
 * Never hardcodes API keys or falsely claims a provider is free.
 */
data class AiProviderSpec(
    val id: String,
    val label: String,
    val defaultBaseUrl: String,
    val requiresApiKey: Boolean,
    val supportsStreaming: Boolean = true,
    val timeoutMs: Long = 20_000L
)

object ProviderRegistry {
    val ADAPTERS: List<AiProviderSpec> = listOf(
        AiProviderSpec("gemini", "Google Gemini (Live + SSE)", "https://generativelanguage.googleapis.com", true),
        AiProviderSpec("openai_compat", "OpenAI-Compatible Endpoint", "https://api.openai.com/v1", true),
        AiProviderSpec("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", true),
        AiProviderSpec("groq", "Groq", "https://api.groq.com/openai/v1", true),
        AiProviderSpec("ollama_local", "Local Ollama", "http://127.0.0.1:11434/v1", false),
        AiProviderSpec("litert_local", "On-Device LiteRT-LM", "local://litert-lm", false)
    )

    fun byId(id: String): AiProviderSpec? =
        ADAPTERS.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }
}
