package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DocDao {
    @Query("SELECT * FROM docs ORDER BY updatedAtMs DESC")
    fun observeAllDocs(): Flow<List<DocEntity>>

    @Query("SELECT * FROM docs")
    suspend fun getAllDocsOnce(): List<DocEntity>

    @Query("SELECT * FROM docs WHERE docName = :docName LIMIT 1")
    suspend fun getDoc(docName: String): DocEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDoc(doc: DocEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(docs: List<DocEntity>)

    @Query("DELETE FROM docs WHERE docName = :docName")
    suspend fun deleteDoc(docName: String)
}

@Dao
interface VectorChunkDao {
    @Query("SELECT * FROM vector_chunks")
    suspend fun getAllChunksOnce(): List<VectorChunkEntity>

    @Query("SELECT COUNT(*) FROM vector_chunks")
    fun observeChunkCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChunk(chunk: VectorChunkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(chunks: List<VectorChunkEntity>)

    @Query("DELETE FROM vector_chunks WHERE kind = :kind")
    suspend fun deleteByKind(kind: String)

    @Query("DELETE FROM vector_chunks WHERE chunkKey = :chunkKey")
    suspend fun deleteByKey(chunkKey: String)

    @Query("DELETE FROM vector_chunks")
    suspend fun clearAll()
}

@Dao
interface SyncAuditDao {
    @Query("SELECT * FROM sync_audits ORDER BY createdAtMs DESC LIMIT 25")
    fun observeAudits(): Flow<List<SyncAuditEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudit(audit: SyncAuditEntity)
}

@Dao
interface NatSnapshotDao {
    @Query("SELECT * FROM nat_snapshots ORDER BY createdAtMs DESC")
    fun observeSnapshots(): Flow<List<NatSnapshotEntity>>

    @Query("SELECT * FROM nat_snapshots ORDER BY createdAtMs DESC")
    suspend fun getSnapshotsOnce(): List<NatSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: NatSnapshotEntity)

    @Query("DELETE FROM nat_snapshots WHERE id = :id")
    suspend fun deleteSnapshot(id: String)
}

@Dao
interface SquawkDao {
    @Query("SELECT * FROM squawk_messages ORDER BY createdAtMs DESC LIMIT 100")
    fun observeSquawks(): Flow<List<SquawkMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSquawk(msg: SquawkMessageEntity)

    @Query("DELETE FROM squawk_messages WHERE id = :id")
    suspend fun deleteSquawk(id: Long)

    @Query("DELETE FROM squawk_messages WHERE id NOT IN (SELECT id FROM squawk_messages ORDER BY createdAtMs DESC LIMIT 100)")
    suspend fun trimOldSquawks()
}

@Dao
interface RcloneDao {
    @Query("SELECT * FROM rclone_remotes ORDER BY remoteName ASC")
    fun observeRemotes(): Flow<List<RcloneRemoteEntity>>

    @Query("SELECT * FROM rclone_remotes")
    suspend fun getRemotesOnce(): List<RcloneRemoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRemote(remote: RcloneRemoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(remotes: List<RcloneRemoteEntity>)

    @Query("DELETE FROM rclone_remotes WHERE remoteName = :remoteName")
    suspend fun deleteRemote(remoteName: String)
}

@Dao
interface SkillDao {
    @Query("SELECT * FROM skills ORDER BY name ASC")
    fun observeSkills(): Flow<List<SkillEntity>>

    @Query("SELECT * FROM skills")
    suspend fun getSkillsOnce(): List<SkillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSkill(skill: SkillEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(skills: List<SkillEntity>)

    @Query("DELETE FROM skills WHERE skillId = :skillId")
    suspend fun deleteSkill(skillId: String)
}

@Dao
interface CiPipelineDao {
    @Query("SELECT * FROM ci_pipelines ORDER BY stageId ASC")
    fun observePipelines(): Flow<List<CiPipelineEntity>>

    @Query("SELECT * FROM ci_pipelines ORDER BY stageId ASC")
    suspend fun getPipelinesOnce(): List<CiPipelineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPipeline(stage: CiPipelineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(stages: List<CiPipelineEntity>)
}

@Dao
interface SwarmNodeDao {
    @Query("SELECT * FROM swarm_nodes ORDER BY nodeId ASC")
    fun observeNodes(): Flow<List<SwarmNodeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNode(node: SwarmNodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(nodes: List<SwarmNodeEntity>)

    @Query("DELETE FROM swarm_nodes WHERE nodeId = :nodeId")
    suspend fun deleteNode(nodeId: String)
}
