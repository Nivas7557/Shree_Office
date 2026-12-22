package shree.office.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiChatContextTest {

    @Test
    fun buildContextualFollowUpPromptPacksRecentTurnsAndLimitsHistory() {
        val history = listOf(
            AiChatMessage(role = AiChatRole.USER, text = "turn 1"),
            AiChatMessage(role = AiChatRole.ASSISTANT, text = "reply 1"),
            AiChatMessage(role = AiChatRole.USER, text = "Summarize Q4"),
            AiChatMessage(role = AiChatRole.ASSISTANT, text = "Revenue grew 18%."),
            AiChatMessage(role = AiChatRole.USER, text = "Focus on risks")
        )
        val packed = buildContextualFollowUpPrompt("Make it shorter", history, maxTurns = 3)
        assertFalse(packed.contains("turn 1"))
        assertTrue(packed.contains("Summarize Q4"))
        assertTrue(packed.contains("Revenue grew 18%."))
        assertTrue(packed.contains("Follow-up request: Make it shorter"))
    }

    @Test
    fun resolveLocalFollowUpHandlesConciseBulletsAndFormulaExplanation() {
        val history = listOf(
            AiChatMessage(role = AiChatRole.USER, text = "Summarize"),
            AiChatMessage(
                role = AiChatRole.ASSISTANT,
                text = "Sales rose strongly in Q3. Operating costs dropped 12%. Net profit hit a record high.",
                suggestedFormula = "=SUM(B2:B10)"
            )
        )
        val concise = resolveLocalFollowUp("shorter", history)
        assertNotNull(concise)
        assertEquals("Sales rose strongly in Q3. Operating costs dropped 12%.", concise)

        val bullets = resolveLocalFollowUp("bullets", history)
        assertNotNull(bullets)
        assertTrue(bullets!!.contains("• Sales rose strongly in Q3."))

        val explain = resolveLocalFollowUp("explain", history)
        assertNotNull(explain)
        assertTrue(explain!!.contains("=SUM(B2:B10)"))

        assertNull(resolveLocalFollowUp("random unrelated question", history))
    }

    @Test
    fun resolveChatEngineRouteRespectsOfflineHybridGeminiAndPrivateApiPreferences() {
        // Offline Only always stays local even when online & Gemini Cloud tier is picked
        val offlineCfg = AiConfig(executionMode = AiExecutionMode.OFFLINE_FIRST, activeTier = AiTier.GEMINI_CLOUD)
        assertEquals(
            AiRouteTarget.OFFLINE_LOCAL,
            resolveChatEngineRoute(offlineCfg, isConnected = true, hasCustomRemote = true, isComplex = true)
        )

        // Smart Hybrid routes simple commands locally and complex queries to Built-in Gemini
        val hybridGemini = AiConfig(executionMode = AiExecutionMode.HYBRID_AUTO, activeTier = AiTier.GEMINI_CLOUD)
        assertEquals(
            AiRouteTarget.OFFLINE_LOCAL,
            resolveChatEngineRoute(hybridGemini, isConnected = true, hasCustomRemote = false, isComplex = false)
        )
        assertEquals(
            AiRouteTarget.BUILTIN_GEMINI,
            resolveChatEngineRoute(hybridGemini, isConnected = true, hasCustomRemote = false, isComplex = true)
        )

        // Cloud First with Built-in Gemini uses Direct Gemini REST API (no Firebase), and falls back offline if disconnected
        val cloudGemini = AiConfig(executionMode = AiExecutionMode.CLOUD_FIRST, activeTier = AiTier.GEMINI_CLOUD)
        assertEquals(
            AiRouteTarget.BUILTIN_GEMINI,
            resolveChatEngineRoute(cloudGemini, isConnected = true, hasCustomRemote = false, isComplex = false)
        )
        assertEquals(
            AiRouteTarget.OFFLINE_LOCAL,
            resolveChatEngineRoute(cloudGemini, isConnected = false, hasCustomRemote = false, isComplex = true)
        )

        // Private API key preference is strictly honored when user picks CUSTOM_API
        val customApi = AiConfig(executionMode = AiExecutionMode.CLOUD_FIRST, activeTier = AiTier.CUSTOM_API)
        assertEquals(
            AiRouteTarget.CUSTOM_PRIVATE_API,
            resolveChatEngineRoute(customApi, isConnected = true, hasCustomRemote = true, isComplex = true)
        )
    }
}
