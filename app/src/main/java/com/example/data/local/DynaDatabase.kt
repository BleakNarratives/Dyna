package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Single-file SQLite database via Room for Dyna & Pet Rock 2027.
 * Includes persistent 512-byte vector BLOB chunks ([VectorChunkEntity]) and
 * Pre/Post sync validation ledgers ([SyncAuditEntity]).
 */
@Database(
    entities = [
        DocEntity::class,
        VectorChunkEntity::class,
        SyncAuditEntity::class,
        NatSnapshotEntity::class,
        SquawkMessageEntity::class,
        RcloneRemoteEntity::class,
        SkillEntity::class,
        CiPipelineEntity::class,
        SwarmNodeEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class DynaDatabase : RoomDatabase() {
    abstract fun docDao(): DocDao
    abstract fun vectorChunkDao(): VectorChunkDao
    abstract fun syncAuditDao(): SyncAuditDao
    abstract fun natSnapshotDao(): NatSnapshotDao
    abstract fun squawkDao(): SquawkDao
    abstract fun rcloneDao(): RcloneDao
    abstract fun skillDao(): SkillDao
    abstract fun ciPipelineDao(): CiPipelineDao
    abstract fun swarmNodeDao(): SwarmNodeDao

    companion object {
        @Volatile
        private var INSTANCE: DynaDatabase? = null

        fun getInstance(context: Context): DynaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DynaDatabase::class.java,
                    "dyna_pet_rock.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
