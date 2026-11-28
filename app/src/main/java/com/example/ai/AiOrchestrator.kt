package com.example.ai

import com.example.core.helper.DynaHelperAgent
import com.example.core.vector.TinyVectorIndex
import com.example.core.vector.VectorSearchHit
import com.example.data.local.DocEntity
import com.example.data.local.SkillEntity

/**
 * Structured output returned by any [AiOrchestrator] implementation.
 * [isPlaceholderSample] MUST remain true whenever Firebase AI Logic is disabled.
 */
data class AiOrchestrationResponse(
    val headline: String,
    val body: String,
    val recommendedAction: AiActionIntent,
    val vectorContext: List<VectorSearchHit> = emptyList(),
    val isPlaceholderSample: Boolean = true
)

/**
 * Deterministic action intents parsed from natural-language or voice input.
 */
sealed class AiActionIntent {
    data object SyncAllDocs : AiActionIntent()
    data class CreateSnapshot(val intentTag: String) : AiActionIntent()
    data class RollbackSnapshot(val query: String) : AiActionIntent()
    data class SquawkBroadcast(val channel: String, val message: String) : AiActionIntent()
    data class DraftMessage(val draftText: String) : AiActionIntent()
    data object RunHelperAudit : AiActionIntent()
    data object RunCiPipeline : AiActionIntent()
    data class VectorLookup(val query: String) : AiActionIntent()
    data object None : AiActionIntent()
}

/**
 * Single interface through which all Dyna & Pet Rock 2027 AI calls are routed.
 *
 * Architecture Note:
 * - Because Firebase setup was declined in this session, [LocalPlaceholderAiOrchestrator]
 *   implements this contract using deterministic local vector search + Helper verification
 *   and clearly labels every generative output as an offline sample response.
 * - Enabling Firebase AI Logic later requires swapping in a `FirebaseAiOrchestrator`
 *   implementation of this single interface with zero UI refactoring.
 */
interface AiOrchestrator {
    suspend fun interpretNaturalCommand(
        input: String,
        docs: List<DocEntity>,
        skills: List<SkillEntity>
    ): AiOrchestrationResponse

    suspend fun synthesizeDocRefresh(
        docName: String,
        currentDocs: List<DocEntity>,
        recentRumors: List<String>
    ): AiOrchestrationResponse
}

/**
 * Lightweight, zero-network offline sample implementation of [AiOrchestrator].
 * Uses real local [TinyVectorIndex] retrieval and [DynaHelperAgent] checks to ground
 * responses in actual Room data while clearly flagging sample/placeholder AI text.
 */
class LocalPlaceholderAiOrchestrator(
    private val vectorIndex: TinyVectorIndex,
    private val helper: DynaHelperAgent
) : AiOrchestrator {

    override suspend fun interpretNaturalCommand(
        input: String,
        docs: List<DocEntity>,
        skills: List<SkillEntity>
    ): AiOrchestrationResponse {
        val clean = input.trim()
        val lower = clean.lowercase()
        val vectorHits = vectorIndex.search(clean, limit = 4)
        val matchedSkill = skills.firstOrNull {
            it.enabled && (lower.contains(it.triggerPhrase.lowercase()) || lower.contains(it.name.lowercase()))
        }

        val action = when {
            lower.contains("rollback") || lower.contains("restore") || lower.contains("undo") ->
                AiActionIntent.RollbackSnapshot(clean)
            lower.contains("snapshot") || lower.contains("checkpoint") || lower.contains("save state") ->
                AiActionIntent.CreateSnapshot("NL Checkpoint: ${clean.take(48)}")
            lower.contains("sync") || lower.contains("rclone") || lower.contains("refresh docs") ->
                AiActionIntent.SyncAllDocs
            lower.contains("squawk") || lower.contains("rumor") || lower.contains("radio") || lower.contains("broadcast") ->
                AiActionIntent.SquawkBroadcast(
                    channel = if (lower.contains("rumor")) "RUMORS" else "CARTOGRAPHER",
                    message = clean
                )
            lower.contains("reply") || lower.contains("respond") || lower.contains("draft") ||
                lower.contains("text ") || lower.contains("message") || lower.contains("email") ->
                AiActionIntent.DraftMessage(clean)
            lower.contains("test") || lower.contains("ci") || lower.contains("deploy") || lower.contains("pipeline") ->
                AiActionIntent.RunCiPipeline
            lower.contains("audit") || lower.contains("check") || lower.contains("helper") || lower.contains("lint") ->
                AiActionIntent.RunHelperAudit
            else -> AiActionIntent.VectorLookup(clean)
        }

        val skillTag = matchedSkill?.let { " | Skill: ${it.name}" } ?: ""
        val hitSummary = if (vectorHits.isEmpty()) {
            "No vector matches above threshold."
        } else {
            vectorHits.joinToString("\n") { hit ->
                "- [${hit.kind}] ${hit.title} (${(hit.score * 100).toInt()}%): ${hit.snippet}"
            }
        }

        val auditSummary = helper.runHousekeepingAudit(docs).summary
        val bodyText = if (action is AiActionIntent.DraftMessage) {
            """
                |[Offline Sample Draft — Long-press this card to Copy or Share to Contacts/SMS]:
                |Hey — saw your message ("${clean.take(120)}"). Locking this in now and will follow up cleanly once synced.
                |
                |• Context hits: ${vectorHits.size} | Helper: $auditSummary
            """.trimMargin()
        } else {
            buildString {
                appendLine("Local Vector & Helper Router (Firebase AI disabled — wire Firebase AI Logic for cloud synthesis):")
                appendLine("• Input: \"$clean\"")
                appendLine("• Helper Check: $auditSummary")
                appendLine("• Top Vector Context (${vectorHits.size}):")
                append(hitSummary)
            }
        }

        return AiOrchestrationResponse(
            headline = "[Offline Sample Mode] Routed -> ${action::class.simpleName}$skillTag",
            body = bodyText,
            recommendedAction = action,
            vectorContext = vectorHits,
            isPlaceholderSample = true
        )
    }

    override suspend fun synthesizeDocRefresh(
        docName: String,
        currentDocs: List<DocEntity>,
        recentRumors: List<String>
    ): AiOrchestrationResponse {
        val rumorsBlock = if (recentRumors.isEmpty()) {
            "- No unlogged field rumors."
        } else {
            recentRumors.take(4).joinToString("\n") { "- $it" }
        }

        val sampleContent = """
            |# $docName — Dyna Sample Refresh
            |> [Offline Sample Mode]: Generated deterministically on-device. Enable Firebase AI Logic for live Gemini doc synthesis.
            |
            |## Active Runtime Context (.whr)
            |- Tracked Documents: ${currentDocs.size}
            |- Dirty Pending Sync: ${currentDocs.count { it.isDirty }}
            |- Vector Index Chunks: ${vectorIndex.size()}
            |
            |## Recent Cartographer / Rumors Signal
            |$rumorsBlock
            |
            |## Model Handoff & Mikey Dependencies
            |- Operator: Michael Talbert (Mikey) — Termux / Moto / Multi-Device Swarm
            |- Guardrail: Dyna Helper pre-flight check active prior to rclone bisync
        """.trimMargin()

        return AiOrchestrationResponse(
            headline = "[Offline Sample Mode] Drafted refresh for $docName",
            body = sampleContent,
            recommendedAction = AiActionIntent.SyncAllDocs,
            vectorContext = vectorIndex.search(docName, kindFilter = "DOC", limit = 3),
            isPlaceholderSample = true
        )
    }
}
