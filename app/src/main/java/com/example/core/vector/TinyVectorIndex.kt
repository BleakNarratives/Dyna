package com.example.core.vector

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Indexed chunk stored in [TinyVectorIndex] and persisted to Room SQLite as a 512-byte BLOB.
 */
data class VectorEntry(
    val id: String,
    val kind: String,       // "DOC", "SKILL", "RUMOR", "SNAPSHOT", "SHERPA_FILE"
    val title: String,
    val snippet: String,
    val vector: FloatArray,
    val updatedAtMs: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VectorEntry) return false
        return id == other.id && kind == other.kind && updatedAtMs == other.updatedAtMs
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + kind.hashCode()
        result = 31 * result + updatedAtMs.hashCode()
        return result
    }
}

/**
 * Ranked similarity result returned by Helper's vector search.
 */
data class VectorSearchHit(
    val id: String,
    val kind: String,
    val title: String,
    val snippet: String,
    val score: Float
)

/**
 * Zero-dependency, ultra-low-RAM on-device vector search engine ("Dyna Helper Vector Core").
 *
 * Code Judo Design:
 * - Uses signed feature-hashing (128 dims) + character 3-gram cosine similarity.
 * - Serializes each 128-float vector into a compact 512-byte little-endian `ByteArray` BLOB
 *   for Room SQLite persistence so cold-starts hydrate instantly without re-embedding.
 */
class TinyVectorIndex {
    companion object {
        const val DIMENSIONS = 128
        private val TOKEN_REGEX = Regex("[a-z0-9_./-]+")

        fun encodeVectorToBytes(vector: FloatArray): ByteArray {
            val buf = ByteBuffer.allocate(vector.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (v in vector) buf.putFloat(v)
            return buf.array()
        }

        fun decodeBytesToVector(bytes: ByteArray): FloatArray {
            val count = bytes.size / 4
            val out = FloatArray(count)
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until count) {
                out[i] = buf.getFloat()
            }
            return out
        }
    }

    private val entries = LinkedHashMap<String, VectorEntry>()

    @Synchronized
    fun upsert(
        id: String,
        kind: String,
        title: String,
        body: String,
        updatedAtMs: Long = System.currentTimeMillis()
    ): VectorEntry {
        val combinedText = "$title $title $body" // Up-weight title tokens for crisp precision
        val vec = embed(combinedText)
        val preview = body
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() && !it.startsWith("---") }
            ?.take(140)
            ?: title
        val entry = VectorEntry(
            id = id,
            kind = kind,
            title = title,
            snippet = preview,
            vector = vec,
            updatedAtMs = updatedAtMs
        )
        entries["$kind:$id"] = entry
        return entry
    }

    /**
     * Hydrates the in-memory vector table directly from persisted Room SQLite BLOBs.
     */
    @Synchronized
    fun hydrateFromPersisted(persisted: List<VectorEntry>) {
        entries.clear()
        for (entry in persisted) {
            if (entry.vector.size == DIMENSIONS) {
                entries["${entry.kind}:${entry.id}"] = entry
            }
        }
    }

    @Synchronized
    fun remove(kind: String, id: String) {
        entries.remove("$kind:$id")
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    @Synchronized
    fun size(): Int = entries.size

    /**
     * Performs a cosine-similarity nearest-neighbor scan across all indexed vectors.
     * For <= 5,000 chunks on mobile, a contiguous FloatArray dot-product takes < 2ms.
     */
    @Synchronized
    fun search(query: String, kindFilter: String? = null, limit: Int = 8): List<VectorSearchHit> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || entries.isEmpty()) return emptyList()

        val queryVec = embed(trimmed)
        val queryTokens = tokenize(trimmed.lowercase()).toSet()

        return entries.values
            .asSequence()
            .filter { kindFilter == null || it.kind == kindFilter }
            .map { entry ->
                val cosine = dotProduct(queryVec, entry.vector)
                val titleLower = entry.title.lowercase()
                val lexicalBonus = if (queryTokens.any { it.length >= 3 && titleLower.contains(it) }) 0.14f else 0f
                val finalScore = (cosine + lexicalBonus).coerceIn(0f, 1f)
                VectorSearchHit(
                    id = entry.id,
                    kind = entry.kind,
                    title = entry.title,
                    snippet = entry.snippet,
                    score = finalScore
                )
            }
            .filter { it.score > 0.08f }
            .sortedByDescending { it.score }
            .take(limit)
            .toList()
    }

    /**
     * Projects arbitrary text into a deterministic L2-normalized 128-dimensional embedding vector.
     */
    fun embed(text: String): FloatArray {
        val vec = FloatArray(DIMENSIONS)
        val normalized = text.lowercase()
        val tokens = tokenize(normalized)

        for (token in tokens) {
            if (token.length < 2) continue
            addHashedFeature(vec, token, 2.0f)

            if (token.length >= 4) {
                for (i in 0..token.length - 3) {
                    val gram = token.substring(i, i + 3)
                    addHashedFeature(vec, gram, 0.65f)
                }
            }
        }

        var sumSq = 0f
        for (v in vec) sumSq += v * v
        if (sumSq > 1e-8f) {
            val invNorm = 1f / sqrt(sumSq)
            for (i in vec.indices) vec[i] *= invNorm
        }
        return vec
    }

    private fun tokenize(lowerText: String): List<String> =
        TOKEN_REGEX.findAll(lowerText).map { it.value }.toList()

    private fun addHashedFeature(vec: FloatArray, feature: String, weight: Float) {
        val h1 = fnv1a32(feature)
        val idx = (h1 ushr 1) % DIMENSIONS
        val sign = if ((h1 and 1) == 0) 1f else -1f
        vec[idx] += sign * weight
    }

    private fun dotProduct(a: FloatArray, b: FloatArray): Float {
        var acc = 0f
        for (i in a.indices) {
            acc += a[i] * b[i]
        }
        return acc
    }

    private fun fnv1a32(input: String): Int {
        var hash = 0x811c9dc5.toInt()
        for (ch in input) {
            hash = hash xor ch.code
            hash *= 0x01000193
        }
        return hash
    }
}
