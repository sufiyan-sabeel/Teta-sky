package ai.skydive.agent

import ai.skydive.agent.control.ActionOrigin
import ai.skydive.agent.control.ExecutionGuardian
import ai.skydive.agent.control.GuardianRisk
import ai.skydive.agent.control.GuardianVerdict
import ai.skydive.agent.control.ProviderRegistry
import ai.skydive.agent.focus.CrimsonFocusController
import ai.skydive.agent.focus.CrimsonFocusVoice
import ai.skydive.agent.focus.CrimsonReasoningState
import ai.skydive.agent.planning.DayPlannerEngine
import ai.skydive.agent.planning.PlannerTask
import ai.skydive.agent.planning.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Integration & regression tests for DeepX Jarvis / teta(∅)-sky × ITACHI integration:
 * Crimson Focus voice recognition, real reasoning state transitions, Day Planner arithmetic,
 * Execution Guardian safety enforcement, emergency stop, and provider registry.
 */
class ItachiIntegrationTest {

    @Test
    fun crimsonFocusRecognizesEnglishHindiHinglishAndAsrMisses() {
        assertEquals(true, CrimsonFocusVoice.asked("Sharingan mode on"))
        assertEquals(true, CrimsonFocusVoice.asked("Shining on mode on"))
        assertEquals(true, CrimsonFocusVoice.asked("Shall I gun mode on"))
        assertEquals(true, CrimsonFocusVoice.asked("Activate Mangekyo mode"))
        assertEquals(true, CrimsonFocusVoice.asked("deep focus mode on"))
        assertEquals(true, CrimsonFocusVoice.asked("शारिंगन ऑन"))
        assertEquals(true, CrimsonFocusVoice.asked("डीप फोकस चालू"))

        assertEquals(false, CrimsonFocusVoice.asked("turn off sharingan mode"))
        assertEquals(false, CrimsonFocusVoice.asked("normal mode"))
        assertEquals(false, CrimsonFocusVoice.asked("deep focus band karo"))
        assertEquals(false, CrimsonFocusVoice.asked("शारिंगन बंद"))
    }

    @Test
    fun crimsonFocusRejectsInformationalQuestions() {
        assertNull(CrimsonFocusVoice.asked("what is sharingan"))
        assertNull(CrimsonFocusVoice.asked("explain deep focus mode"))
        assertNull(CrimsonFocusVoice.asked("how does mangekyo work"))
        assertNull(CrimsonFocusVoice.asked("शारिंगन क्या होता है"))
    }

    @Test
    fun crimsonFocusTracksRealReasoningStatesWithoutFalseThinking() {
        CrimsonFocusController.onReasoningStateChanged(CrimsonReasoningState.IDLE)
        assertEquals(0, CrimsonFocusController.state.value.transformationStage)
        CrimsonFocusController.onReasoningStateChanged(CrimsonReasoningState.LISTENING)
        assertEquals(1, CrimsonFocusController.state.value.transformationStage)
        CrimsonFocusController.onReasoningStateChanged(CrimsonReasoningState.THINKING)
        assertEquals(2, CrimsonFocusController.state.value.transformationStage)
        CrimsonFocusController.onReasoningStateChanged(CrimsonReasoningState.DEEP_REASONING)
        assertEquals(3, CrimsonFocusController.state.value.transformationStage)
        CrimsonFocusController.onReasoningStateChanged(CrimsonReasoningState.COMPLETED)
        assertEquals(0, CrimsonFocusController.state.value.transformationStage)
    }

    @Test
    fun dayPlannerOrdersOverdueAndTodayDeterministically() {
        val now = 1_700_000_000_000L
        val tasks = listOf(
            PlannerTask(1, "Low backlog", TaskPriority.LOW, dueEpochMs = now + 86_400_000L * 5),
            PlannerTask(2, "Overdue release", TaskPriority.HIGH, dueEpochMs = now - 3_600_000L),
            PlannerTask(3, "Due today build", TaskPriority.MEDIUM, dueEpochMs = now + 1_800_000L),
            PlannerTask(4, "Done overdue", TaskPriority.HIGH, dueEpochMs = now - 3_600_000L, completed = true)
        )
        val urgent = DayPlannerEngine.needsToday(tasks, now)
        assertEquals(2L, urgent.first().id)
        assertTrue(urgent.none { it.id == 4L })
        val briefing = DayPlannerEngine.buildDailyBriefing(tasks, now)
        assertTrue(briefing.contains("1 overdue"))
    }

    @Test
    fun guardianEnforcesApprovalTaintAndEmergencyStop() {
        ExecutionGuardian.resumeByOwner(ActionOrigin.OWNER)
        assertEquals(
            GuardianVerdict.DENY,
            ExecutionGuardian.evaluate("send_sms", GuardianRisk.CONSEQUENTIAL, ActionOrigin.EXTERNAL_UNTRUSTED).verdict
        )
        assertEquals(
            GuardianVerdict.ASK_OWNER,
            ExecutionGuardian.evaluate("delete_file", GuardianRisk.IRREVERSIBLE, ActionOrigin.MODEL).verdict
        )
        assertEquals(
            GuardianVerdict.ASK_OWNER,
            ExecutionGuardian.evaluate("tap_button", GuardianRisk.CONSEQUENTIAL, ActionOrigin.MODEL, taintedByExternalData = true).verdict
        )

        ExecutionGuardian.emergencyStop(reason = "Unit test stop")
        assertTrue(ExecutionGuardian.isHalted)
        assertEquals(
            GuardianVerdict.DENY,
            ExecutionGuardian.evaluate("open_app", GuardianRisk.REVERSIBLE, ActionOrigin.OWNER).verdict
        )
        assertFalse(ExecutionGuardian.resumeByOwner(ActionOrigin.MODEL))
        assertTrue(ExecutionGuardian.resumeByOwner(ActionOrigin.OWNER))
        assertFalse(ExecutionGuardian.isHalted)
    }

    @Test
    fun providerRegistryRedactsSecretsAndListsAllAdapters() {
        val redacted = ExecutionGuardian.redactSecrets("key=AIzaSyA123456789012345678901234567 bearer mySecretTok")
        assertFalse(redacted.contains("AIzaSyA"))
        assertFalse(redacted.contains("mySecretTok"))
        assertTrue(ProviderRegistry.ADAPTERS.size >= 6)
    }
}
