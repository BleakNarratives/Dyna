package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Tracked dynamic documentation artifact managed by Dyna in `.whr` runtime
 * and synced via rclone remotes & local storage mirror.
 */
@Entity(tableName = "docs")
data class DocEntity(
    @PrimaryKey val docName: String,
    val category: String,       // "CORE", "HANDOFF", "SQUAWK", "RUNTIME"
    val content: String,
    val contentHash: String,
    val version: Int = 1,
    val isDirty: Boolean = false,
    val lastSyncedProvider: String = "local-cache",
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Persistent SQLite Vector Database row storing compact 512-byte 128-dim FloatArray BLOBs.
 * Eliminates expensive cold-start re-embedding on constrained hardware.
 */
@Entity(tableName = "vector_chunks")
data class VectorChunkEntity(
    @PrimaryKey val chunkKey: String,   // "$kind:$id"
    val id: String,
    val kind: String,                   // "DOC", "SKILL", "SNAPSHOT", "SHERPA_FILE"
    val title: String,
    val snippet: String,
    val vectorBlob: ByteArray,          // 128 floats * 4 bytes = 512 bytes
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VectorChunkEntity) return false
        return chunkKey == other.chunkKey && updatedAtMs == other.updatedAtMs
    }

    override fun hashCode(): Int {
        var result = chunkKey.hashCode()
        result = 31 * result + updatedAtMs.hashCode()
        return result
    }
}

/**
 * Persistent Pre-Sync + Post-Sync Double-Check audit ledger.
 */
@Entity(tableName = "sync_audits")
data class SyncAuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val providerTarget: String,
    val preCheckPassed: Boolean,
    val postCheckPassed: Boolean,
    val docsVerified: Int,
    val summary: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * NAT Snapshot: Intent-based natural-language version control checkpoint.
 */
@Entity(tableName = "nat_snapshots")
data class NatSnapshotEntity(
    @PrimaryKey val id: String,
    val intentTag: String,      // Natural language description of why checkpoint exists
    val authorAgent: String,    // "dyna", "helper", "mikey-operator"
    val docCount: Int,
    val payloadJson: String,    // Serialized document bundle
    val parentId: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Cartographer Walkie-Talkie Squawk Box & Swarm Comms packet.
 */
@Entity(tableName = "squawk_messages")
data class SquawkMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channel: String,        // "CARTOGRAPHER", "RUMORS", "SYNTAX-SCOUT", "OPERATOR"
    val callsign: String,       // e.g. "MOTO-TERMUX", "PET-ROCK-2027", "HELPER"
    val message: String,
    val isOutgoing: Boolean,
    val appendedToRumors: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Connected rclone remote provider & offline delta queue state.
 */
@Entity(tableName = "rclone_remotes")
data class RcloneRemoteEntity(
    @PrimaryKey val remoteName: String,
    val providerType: String,   // "drive", "s3", "sftp", "crypt", "local"
    val remotePath: String,
    val syncMode: String,       // "bisync", "copy", "sync"
    val pendingQueueCount: Int = 0,
    val lastStatus: String = "IDLE",
    val lastSyncMs: Long = 0L
)

/**
 * Modular custom Gemini / ModMind Skill (`SKILL.md` compatible) stored & editable in-app.
 */
@Entity(tableName = "skills")
data class SkillEntity(
    @PrimaryKey val skillId: String,
    val name: String,
    val triggerPhrase: String,
    val scope: String,          // "DOCS", "SWARM", "VOICE", "CICD", "SYNTAX"
    val instructionsMarkdown: String,
    val enabled: Boolean = true,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Automated Testing & Cloud Deployment CI/CD pipeline stage record.
 */
@Entity(tableName = "ci_pipelines")
data class CiPipelineEntity(
    @PrimaryKey val stageId: String,
    val stageName: String,
    val commandPreview: String,
    val status: String,         // "READY", "PASS", "FAIL", "QUEUED"
    val summary: String,
    val lastRunMs: Long = 0L
)

/**
 * Multi-device swarm hive mind node registered in local Room cache.
 */
@Entity(tableName = "swarm_nodes")
data class SwarmNodeEntity(
    @PrimaryKey val nodeId: String,
    val platform: String,       // "Android-Pocket", "Termux-Moto", "Crostini-Linux", "Cloud-Runner"
    val role: String,           // "Switchboard", "Scout", "Cartographer", "CI-Deploy"
    val status: String,         // "ONLINE", "CACHED_OFFLINE", "SYNCING"
    val memoryFootprintMb: Int,
    val lastHeartbeatMs: Long = System.currentTimeMillis()
)
