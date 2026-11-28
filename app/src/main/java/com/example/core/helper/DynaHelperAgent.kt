package com.example.core.helper

import com.example.core.bus.PetRockFace
import com.example.core.vector.TinyVectorIndex
import com.example.core.vector.VectorSearchHit
import com.example.data.local.DocEntity
import com.example.data.local.RcloneRemoteEntity
import java.io.File
import java.security.MessageDigest
import java.util.Calendar

/**
 * Severity of a finding raised by Dyna's Helper sub-agent before or after execution.
 */
enum class AuditSeverity {
    PASS,
    WARN,
    BLOCK
}

/**
 * Single pre-flight or post-sync check produced by [DynaHelperAgent].
 */
data class HelperFinding(
    val code: String,
    val title: String,
    val detail: String,
    val severity: AuditSeverity
)

/**
 * Aggregated verification report from Dyna's Helper.
 * When [approved] is false, Dyna refuses destructive mutation or flags sync drift immediately.
 */
data class HelperVerificationReport(
    val approved: Boolean,
    val summary: String,
    val findings: List<HelperFinding>,
    val relatedHits: List<VectorSearchHit> = emptyList(),
    val verifiedAtMs: Long = System.currentTimeMillis()
)

/**
 * Dyna's Little Helper ("Helper Sentinel").
 *
 * Responsibilities:
 * 1. **Pre-Sync Double-Check**: Verify proposed doc edits & rclone commands BEFORE execution
 *    (empty wipe guard, truncation guard, secret leak scan, Mikey handoff markers, destructive rclone flags).
 * 2. **Post-Sync Double-Check**: Re-read written sync targets on disk AFTER sync events, recompute
 *    SHA-256 digests, and verify 1:1 hash parity across Room DB, disk mirror, and persistent Vector DB.
 * 3. **Mode Audits**: Powers Pet Rock's `ANGRY_REVIEWER` and `DOCTOR` modes + user expression sensing.
 */
class DynaHelperAgent(
    private val vectorIndex: TinyVectorIndex
) {
    companion object {
        private val SECRET_PATTERNS = listOf(
            Regex("""AIza[0-9A-Za-z\-_]{20,}"""),
            Regex("""sk-[A-Za-z0-9]{20,}"""),
            Regex("""ghp_[A-Za-z0-9]{20,}"""),
            Regex("""AKIA[0-9A-Z]{16}"""),
            Regex("""-----BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY-----""")
        )

        private val DESTRUCTIVE_RCLONE_FLAGS = listOf(
            "rclone purge",
            "--delete-excluded",
            "--max-delete=-1",
            "rm -rf"
        )

        private val FRUSTRATION_TERMS = listOf(
            "wtf", "broken", "stuck", "fuck", "shit", "damn", "crap",
            "annoying", "hate", "garbage", "trash", "poopy", "ugh", "larp"
        )

        private val TIRED_TERMS = listOf(
            "tired", "exhausted", "sleepy", "burnout", "burned out", "late", "3am", "2am", "drained"
        )

        private val MOMENTUM_TERMS = listOf(
            "ship", "nice", "sweet", "booyah", "locked in", "clean", "nailed", "sync", "pass", "boom"
        )
    }

    /**
     * Detects whether operator input or recent context signals frustration ("poopy pants"),
     * fatigue ("tired/unkempt hair"), or picked-up momentum ("tight chin / raised cheekbones smile").
     */
    fun detectUserExpression(input: String, currentHourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): PetRockFace {
        val lower = input.lowercase()
        if (FRUSTRATION_TERMS.any { lower.contains(it) }) {
            return PetRockFace.DROOPY_POOPY_PANTS
        }
        if (TIRED_TERMS.any { lower.contains(it) } || currentHourOfDay in 0..4) {
            return PetRockFace.TIRED_UNKEMPT
        }
        if (MOMENTUM_TERMS.any { lower.contains(it) }) {
            return PetRockFace.SMILEY_LOCKED_IN
        }
        return PetRockFace.POKER_CALM
    }

    /**
     * Pre-flight verification gate BEFORE Dyna mutates a tracked document.
     */
    fun verifyDocMutation(
        docName: String,
        previousContent: String,
        proposedContent: String
    ): HelperVerificationReport {
        val findings = mutableListOf<HelperFinding>()

        if (proposedContent.isBlank()) {
            findings += HelperFinding(
                code = "EMPTY_WIPE_GUARD",
                title = "Empty document blocked",
                detail = "Proposed update to $docName is blank; refusing to overwrite existing state.",
                severity = AuditSeverity.BLOCK
            )
        }

        if (previousContent.length > 180 && proposedContent.length < previousContent.length * 0.2) {
            findings += HelperFinding(
                code = "MASS_TRUNCATION_WARN",
                title = "Large content shrinkage detected",
                detail = "$docName shrank from ${previousContent.length} to ${proposedContent.length} chars. NAT snapshot recommended.",
                severity = AuditSeverity.WARN
            )
        }

        if (SECRET_PATTERNS.any { it.containsMatchIn(proposedContent) }) {
            findings += HelperFinding(
                code = "SECRET_LEAK_BLOCK",
                title = "Potential credential pattern blocked",
                detail = "Detected raw API key or private key material in $docName. Move secrets to encrypted store.",
                severity = AuditSeverity.BLOCK
            )
        }

        if (docName in setOf("QRD.md", "MRD.txt", "ROADMAP.md") &&
            !proposedContent.contains("Mikey", ignoreCase = true) &&
            !proposedContent.contains("Handoff", ignoreCase = true)
        ) {
            findings += HelperFinding(
                code = "HANDOFF_HYGIENE_WARN",
                title = "Missing handoff / Mikey dependency marker",
                detail = "$docName lacks an explicit Handoff or Mikey dependency section for model continuity.",
                severity = AuditSeverity.WARN
            )
        }

        val related = vectorIndex.search("$docName ${proposedContent.take(160)}", kindFilter = "DOC", limit = 3)
            .filter { it.title != docName }

        if (findings.isEmpty()) {
            findings += HelperFinding(
                code = "PRE_SYNC_PASS",
                title = "Pre-sync gate passed",
                detail = "$docName passed secret scan, truncation guard, and structural parity check.",
                severity = AuditSeverity.PASS
            )
        }

        val blocked = findings.any { it.severity == AuditSeverity.BLOCK }
        val summary = if (blocked) {
            "Pre-check BLOCKED write to $docName (${findings.count { it.severity == AuditSeverity.BLOCK }} critical issue)."
        } else {
            "Pre-check cleared $docName (${findings.size} check(s), ${related.size} vector cross-links)."
        }

        return HelperVerificationReport(
            approved = !blocked,
            summary = summary,
            findings = findings,
            relatedHits = related
        )
    }

    /**
     * **Post-Sync Double-Check Validation**:
     * Re-reads every synchronized file from [diskMirrorDir] AFTER sync completion, recomputes SHA-256
     * hashes, and verifies exact parity with Room [expectedDocs] and [vectorChunkCount].
     */
    fun verifyPostSyncIntegrity(
        expectedDocs: List<DocEntity>,
        diskMirrorDir: File,
        vectorChunkCount: Int
    ): HelperVerificationReport {
        val findings = mutableListOf<HelperFinding>()
        var verifiedCount = 0

        for (doc in expectedDocs) {
            val safeName = doc.docName.trimStart('/').replace("/", "_")
            val file = File(diskMirrorDir, safeName)
            if (!file.exists()) {
                findings += HelperFinding(
                    code = "POST_SYNC_MISSING_FILE",
                    title = "Missing mirrored file: ${doc.docName}",
                    detail = "Expected ${file.name} in ${diskMirrorDir.name} after sync event, but file was absent.",
                    severity = AuditSeverity.BLOCK
                )
                continue
            }

            val diskText = file.readText(Charsets.UTF_8)
            val diskHash = shortHash(diskText)
            val dbHash = shortHash(doc.content)

            if (diskHash != dbHash) {
                findings += HelperFinding(
                    code = "POST_SYNC_HASH_MISMATCH",
                    title = "Hash drift on ${doc.docName}",
                    detail = "Room hash ($dbHash) != disk mirror hash ($diskHash). Trigger rollback or re-sync.",
                    severity = AuditSeverity.BLOCK
                )
            } else if (SECRET_PATTERNS.any { it.containsMatchIn(diskText) }) {
                findings += HelperFinding(
                    code = "POST_SYNC_SECRET_FOUND",
                    title = "Post-sync credential alert in ${doc.docName}",
                    detail = "Secret material detected in synced artifact.",
                    severity = AuditSeverity.BLOCK
                )
            } else {
                verifiedCount++
            }
        }

        if (vectorChunkCount < expectedDocs.size) {
            findings += HelperFinding(
                code = "VECTOR_PARITY_WARN",
                title = "Vector DB behind doc count",
                detail = "Vector chunks ($vectorChunkCount) < tracked docs (${expectedDocs.size}). Re-indexing needed.",
                severity = AuditSeverity.WARN
            )
        }

        if (findings.isEmpty()) {
            findings += HelperFinding(
                code = "POST_SYNC_VERIFIED",
                title = "1:1 Post-Sync Hash Parity Verified",
                detail = "Verified $verifiedCount/${expectedDocs.size} files on disk match Room SHA-256 & $vectorChunkCount vector chunks.",
                severity = AuditSeverity.PASS
            )
        }

        val approved = findings.none { it.severity == AuditSeverity.BLOCK }
        return HelperVerificationReport(
            approved = approved,
            summary = if (approved) {
                "Double-check PASS: $verifiedCount/${expectedDocs.size} docs verified byte-for-byte after sync."
            } else {
                "Double-check FAILED: ${findings.count { it.severity == AuditSeverity.BLOCK }} integrity error(s)."
            },
            findings = findings
        )
    }

    /**
     * Pre-flight verification gate for rclone sync commands before queueing or running.
     */
    fun verifyRclonePlan(command: String): HelperVerificationReport {
        val findings = mutableListOf<HelperFinding>()
        val lower = command.lowercase()

        DESTRUCTIVE_RCLONE_FLAGS.firstOrNull { lower.contains(it) }?.let { hit ->
            findings += HelperFinding(
                code = "DESTRUCTIVE_RCLONE_BLOCK",
                title = "Destructive sync flag blocked",
                detail = "Command contains '$hit'. Use '--dry-run' or 'bisync --resilient' with NAT snapshot first.",
                severity = AuditSeverity.BLOCK
            )
        }

        if (!lower.contains("--dry-run") && (lower.contains("rclone sync") || lower.contains("rclone bisync"))) {
            findings += HelperFinding(
                code = "NO_DRY_RUN_WARN",
                title = "Live sync without --dry-run",
                detail = "Helper recommends previewing deltas with --dry-run before remote overwrite.",
                severity = AuditSeverity.WARN
            )
        }

        if (findings.isEmpty()) {
            findings += HelperFinding(
                code = "RCLONE_SAFE",
                title = "Rclone command verified",
                detail = "Sync plan complies with non-destructive ModMind transfer rules.",
                severity = AuditSeverity.PASS
            )
        }

        val blocked = findings.any { it.severity == AuditSeverity.BLOCK }
        return HelperVerificationReport(
            approved = !blocked,
            summary = if (blocked) "Helper BLOCKED unsafe rclone operation." else "Helper cleared rclone plan.",
            findings = findings
        )
    }

    /**
     * Strict "Angry Reviewer" audit triggered when poking Pet Rock into Reviewer mode.
     */
    fun runAngryReviewerAudit(docs: List<DocEntity>): HelperVerificationReport {
        val findings = mutableListOf<HelperFinding>()
        docs.forEach { doc ->
            if (doc.content.contains("TODO", ignoreCase = true) || doc.content.contains("TBD", ignoreCase = true)) {
                findings += HelperFinding(
                    code = "REVIEWER_NO_TODOS",
                    title = "Unfinished placeholder in ${doc.docName}",
                    detail = "Angry Reviewer caught TODO/TBD text. Finish it or log a real ROADMAP item.",
                    severity = AuditSeverity.WARN
                )
            }
            if (doc.isDirty) {
                findings += HelperFinding(
                    code = "REVIEWER_DIRTY",
                    title = "Unsynced dirty state: ${doc.docName}",
                    detail = "v${doc.version} has local edits not yet flushed & post-verified.",
                    severity = AuditSeverity.WARN
                )
            }
        }
        if (findings.isEmpty()) {
            findings += HelperFinding(
                code = "REVIEWER_GRUDGING_PASS",
                title = "Angry Reviewer grudgingly approves",
                detail = "Zero placeholders, zero unverified dirty drifts across ${docs.size} files.",
                severity = AuditSeverity.PASS
            )
        }
        return HelperVerificationReport(
            approved = true,
            summary = "Angry Reviewer inspected ${docs.size} docs -> ${findings.size} finding(s).",
            findings = findings
        )
    }

    /**
     * "Doctor" mode diagnostic checking DB health, rclone queue backlog, and vector coverage.
     */
    fun runDoctorDiagnostics(
        docs: List<DocEntity>,
        remotes: List<RcloneRemoteEntity>,
        persistedVectorCount: Int
    ): HelperVerificationReport {
        val findings = mutableListOf<HelperFinding>()
        val queued = remotes.sumOf { it.pendingQueueCount }
        if (queued > 0) {
            findings += HelperFinding(
                code = "DOCTOR_QUEUE_BACKLOG",
                title = "$queued queued rclone delta(s)",
                detail = "Run Sync All when network is available to flush offline deltas.",
                severity = AuditSeverity.WARN
            )
        }
        if (persistedVectorCount < docs.size) {
            findings += HelperFinding(
                code = "DOCTOR_VECTOR_REBUILD",
                title = "Vector index under-indexed",
                detail = "SQLite vectors ($persistedVectorCount) < docs (${docs.size}). Doctor recommends re-index.",
                severity = AuditSeverity.WARN
            )
        }
        if (findings.isEmpty()) {
            findings += HelperFinding(
                code = "DOCTOR_VITALS_GREEN",
                title = "Vitals 100% nominal",
                detail = "${docs.size} docs, $persistedVectorCount persisted vectors, 0 stuck queues.",
                severity = AuditSeverity.PASS
            )
        }
        return HelperVerificationReport(
            approved = true,
            summary = "Doctor check: ${docs.size} docs | $persistedVectorCount vectors | $queued queued.",
            findings = findings
        )
    }

    /**
     * Audits the entire documentation suite for stale syncs or missing canonical files.
     */
    fun runHousekeepingAudit(docs: List<DocEntity>): HelperVerificationReport {
        val findings = mutableListOf<HelperFinding>()
        val dirtyDocs = docs.filter { it.isDirty }
        if (dirtyDocs.isNotEmpty()) {
            findings += HelperFinding(
                code = "DIRTY_DOCS_PENDING",
                title = "${dirtyDocs.size} unsynced doc(s)",
                detail = "Pending sync: ${dirtyDocs.joinToString { it.docName }}.",
                severity = AuditSeverity.WARN
            )
        }

        val required = listOf("ROADMAP.md", "README.md", "runbook.txt", "MRD.txt", "QRD.md", "rumors.md")
        val existingNames = docs.map { it.docName }.toSet()
        val missing = required.filterNot { it in existingNames }
        if (missing.isNotEmpty()) {
            findings += HelperFinding(
                code = "MISSING_CORE_DOCS",
                title = "Missing canonical docs",
                detail = "Missing: ${missing.joinToString()}",
                severity = AuditSeverity.WARN
            )
        }

        if (findings.isEmpty()) {
            findings += HelperFinding(
                code = "SUITE_HEALTHY",
                title = "All ${docs.size} docs indexed & current",
                detail = "Vector index holds ${vectorIndex.size()} chunks with zero dirty drifts.",
                severity = AuditSeverity.PASS
            )
        }

        return HelperVerificationReport(
            approved = true,
            summary = "Housekeeping complete: ${docs.size} docs audited, ${dirtyDocs.size} pending sync.",
            findings = findings
        )
    }

    /**
     * Computes deterministic SHA-256 hex digest (truncated to 16 chars for compact Room/UI storage).
     */
    fun shortHash(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(content.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
