package com.example.core.snapshot

import com.example.core.vector.TinyVectorIndex
import com.example.data.local.DocEntity
import com.example.data.local.NatSnapshotEntity
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight line-level diff summary between two document states or snapshots.
 */
data class SnapshotDiffReport(
    val snapshotId: String,
    val intentTag: String,
    val addedLines: Int,
    val removedLines: Int,
    val changedFiles: List<String>,
    val previewLines: List<String>
)

/**
 * Natural-language rollback candidate resolved by intent matching.
 */
data class NatRollbackCandidate(
    val snapshot: NatSnapshotEntity,
    val confidence: Float,
    val reason: String
)

/**
 * NAT Snapshot Engine: Natural-Language / Intent-Based Version Control & Rollback.
 *
 * Instead of requiring Git CLI binaries on constrained Android devices, NAT Snapshots
 * serialize the tracked workspace documents into compact JSON bundles inside Room,
 * index each snapshot's intent tag in [TinyVectorIndex], and allow instant semantic
 * rollback (e.g. "rollback to before rclone sync" or "restore initial roadmap").
 */
class NatSnapshotEngine(
    private val vectorIndex: TinyVectorIndex
) {
    /**
     * Serializes a list of [DocEntity] items into a compact JSON array string for snapshot storage.
     */
    fun serializeBundle(docs: List<DocEntity>): String {
        val arr = JSONArray()
        docs.sortedBy { it.docName }.forEach { doc ->
            arr.put(
                JSONObject().apply {
                    put("docName", doc.docName)
                    put("category", doc.category)
                    put("content", doc.content)
                    put("hash", doc.contentHash)
                    put("version", doc.version)
                }
            )
        }
        return arr.toString()
    }

    /**
     * Deserializes a stored snapshot bundle back into `(docName -> content)` pairs.
     */
    fun deserializeBundle(bundleJson: String): Map<String, Pair<String, String>> {
        val map = linkedMapOf<String, Pair<String, String>>()
        val arr = JSONArray(bundleJson)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val name = obj.getString("docName")
            val category = obj.optString("category", "CORE")
            val content = obj.getString("content")
            map[name] = category to content
        }
        return map
    }

    /**
     * Computes a compact deterministic diff between a snapshot and current live docs.
     */
    fun computeDiff(snapshot: NatSnapshotEntity, currentDocs: List<DocEntity>): SnapshotDiffReport {
        val snapMap = deserializeBundle(snapshot.payloadJson)
        val currentMap = currentDocs.associate { it.docName to it.content }
        val allNames = (snapMap.keys + currentMap.keys).toSortedSet()

        var added = 0
        var removed = 0
        val changedFiles = mutableListOf<String>()
        val preview = mutableListOf<String>()

        for (name in allNames) {
            val oldLines = snapMap[name]?.second?.lines().orEmpty()
            val newLines = currentMap[name]?.lines().orEmpty()
            if (oldLines != newLines) {
                changedFiles += name
                val oldSet = oldLines.toSet()
                val newSet = newLines.toSet()
                val fileAdded = newLines.filter { it !in oldSet }
                val fileRemoved = oldLines.filter { it !in newSet }
                added += fileAdded.size
                removed += fileRemoved.size
                if (preview.size < 8) {
                    preview += "~ $name (+${fileAdded.size}/-${fileRemoved.size})"
                    fileAdded.take(2).forEach { line -> preview += "+ ${line.take(64)}" }
                    fileRemoved.take(2).forEach { line -> preview += "- ${line.take(64)}" }
                }
            }
        }

        return SnapshotDiffReport(
            snapshotId = snapshot.id,
            intentTag = snapshot.intentTag,
            addedLines = added,
            removedLines = removed,
            changedFiles = changedFiles,
            previewLines = if (preview.isEmpty()) listOf("No drift against current docs.") else preview
        )
    }

    /**
     * Finds the best NAT snapshot matching a natural-language rollback query
     * (e.g. "undo last change", "rollback to clean baseline", "restore before rumors").
     */
    fun resolveIntentRollback(
        naturalQuery: String,
        snapshots: List<NatSnapshotEntity>
    ): NatRollbackCandidate? {
        if (snapshots.isEmpty()) return null
        val sorted = snapshots.sortedByDescending { it.createdAtMs }
        val lower = naturalQuery.lowercase()

        // Direct positional intents ("last", "previous", "latest", "undo")
        if (lower.contains("last") || lower.contains("previous") || lower.trim() == "undo") {
            val target = if (sorted.size >= 2) sorted[1] else sorted.first()
            return NatRollbackCandidate(
                snapshot = target,
                confidence = 0.94f,
                reason = "Matched positional intent to '${target.intentTag}'"
            )
        }

        if (lower.contains("initial") || lower.contains("baseline") || lower.contains("genesis")) {
            val oldest = sorted.last()
            return NatRollbackCandidate(
                snapshot = oldest,
                confidence = 0.92f,
                reason = "Matched baseline intent to '${oldest.intentTag}'"
            )
        }

        // Vector similarity search across indexed snapshot intents
        val vectorHit = vectorIndex.search(naturalQuery, kindFilter = "SNAPSHOT", limit = 1).firstOrNull()
        val matched = vectorHit?.let { hit -> sorted.firstOrNull { it.id == hit.id } }
        if (matched != null && vectorHit.score >= 0.2f) {
            return NatRollbackCandidate(
                snapshot = matched,
                confidence = vectorHit.score,
                reason = "Vector-matched intent (${(vectorHit.score * 100).toInt()}%) to '${matched.intentTag}'"
            )
        }

        // Fallback to most recent safe checkpoint
        val fallback = sorted.first()
        return NatRollbackCandidate(
            snapshot = fallback,
            confidence = 0.5f,
            reason = "Fallback to latest checkpoint '${fallback.intentTag}'"
        )
    }
}
