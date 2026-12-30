package ai.skydive.agent

import ai.skydive.agent.core.TetaAgentHub
import ai.skydive.agent.core.TetaCursorStyle
import ai.skydive.agent.core.TetaMemoryCategory
import ai.skydive.agent.core.TetaMemoryDatabase
import ai.skydive.agent.core.TetaMemoryRecord
import ai.skydive.agent.core.TetaSkillsCenter
import ai.skydive.agent.core.TetaVoiceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Core regression & v2.0 feature tests for teta(∅)-sky by Umaiz Sufiyan.
 */
class TetaV2CoreTest {

    @Test
    fun wakeWordDetectsTetaVariants() {
        assertTrue(TetaAgentHub.isWakeWordHeard("Teta"))
        assertTrue(TetaAgentHub.isWakeWordHeard("hey teta open YouTube"))
        assertTrue(TetaAgentHub.isWakeWordHeard("hi teta sky activate sharingan"))
        assertTrue(TetaAgentHub.isWakeWordHeard("टेटा सुनो"))
        assertFalse(TetaAgentHub.isWakeWordHeard("what is the weather today"))
    }

    @Test
    fun allEightVoiceStatesExist() {
        val names = TetaVoiceState.entries.map { it.name }.toSet()
        val required = setOf(
            "IDLE", "WAKE_DETECTED", "LISTENING", "PROCESSING",
            "THINKING", "SPEAKING", "INTERRUPTED", "ERROR"
        )
        assertEquals(required, names)
    }

    @Test
    fun cursorStylesIncludeAllSixCustomDesigns() {
        assertEquals(6, TetaCursorStyle.entries.size)
        assertEquals(TetaCursorStyle.SHARINGAN, TetaCursorStyle.fromId("sharingan"))
        assertEquals(TetaCursorStyle.KUNAI, TetaCursorStyle.fromId("kunai"))
        assertEquals(TetaCursorStyle.NEO_LIME, TetaCursorStyle.fromId("unknown_id"))
    }

    @Test
    fun skillsCenterMathParserEvaluatesAccurately() {
        assertEquals(112.0, TetaSkillsCenter.evalSimpleMath("25*4+12")!!, 0.0001)
        assertEquals(144.0, TetaSkillsCenter.evalSimpleMath("(10+2)^2")!!, 0.0001)
        assertEquals(256.0, TetaSkillsCenter.evalSimpleMath("2^8")!!, 0.0001)
        assertNull(TetaSkillsCenter.evalSimpleMath("not math"))
    }

    @Test
    fun skillsCenterRoutesRealRequests() {
        assertEquals("memory_search", TetaSkillsCenter.routeSkill("What did we discuss about my keyboard project?").id)
        assertEquals("sharingan_focus", TetaSkillsCenter.routeSkill("activate naruto sharingan eye orb").id)
        assertEquals("web_research", TetaSkillsCenter.routeSkill("search the latest Android news").id)
        assertEquals("math_assistant", TetaSkillsCenter.routeSkill("calculate 25 * 4").id)
        assertTrue(TetaSkillsCenter.REGISTRY.size >= 13)
    }

    @Test
    fun memoryPrivacyGuardBlocksSecretsAndRanksRelevance() {
        assertNotNull(TetaMemoryDatabase.detectSensitiveData("my api_key=sk-1234567890abcdef"))
        assertNotNull(TetaMemoryDatabase.detectSensitiveData("password: supersecretvalue"))
        assertNull(TetaMemoryDatabase.detectSensitiveData("My project is teta(∅)-sky Android app"))

        val sample = listOf(
            TetaMemoryRecord(1, TetaMemoryCategory.PROJECT, "Building genZ keyboard app with VoiceFlow", "chat", "android", "2026-12-29", "2026-12-29", 4),
            TetaMemoryRecord(2, TetaMemoryCategory.PREFERENCE, "Prefers Neo-Brutalist warm cream UI with Acid Lime", "chat", "ui", "2026-12-29", "2026-12-29", 3),
            TetaMemoryRecord(3, TetaMemoryCategory.IDEA, "Add Sharingan rotating eye orb mode", "chat", "anime", "2026-12-29", "2026-12-29", 5)
        )
        val ranked = TetaMemoryDatabase.rankRecords(sample, "keyboard project VoiceFlow", limit = 2)
        assertEquals(1L, ranked.first().id)

        val dedupA = TetaMemoryDatabase.normalizeForDedup("Hello, teta(∅)-sky!")
        val dedupB = TetaMemoryDatabase.normalizeForDedup("hello teta sky")
        assertEquals(dedupA, dedupB)
    }
}
