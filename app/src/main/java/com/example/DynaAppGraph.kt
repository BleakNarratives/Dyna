package com.example

import android.content.Context
import com.example.ai.AiOrchestrator
import com.example.ai.LocalPlaceholderAiOrchestrator
import com.example.core.bus.SystemEventBus
import com.example.core.helper.DynaHelperAgent
import com.example.core.snapshot.NatSnapshotEngine
import com.example.core.vector.TinyVectorIndex
import com.example.data.DynaRepository
import com.example.data.local.DynaDatabase

/**
 * Lightweight, zero-overhead service locator ("code judo" DI).
 * Avoids heavy reflection or Hilt codegen so cold-start latency and APK size stay tiny
 * on low-resource Android hardware.
 */
object DynaAppGraph {
    @Volatile
    private var repository: DynaRepository? = null

    fun getRepository(context: Context): DynaRepository {
        return repository ?: synchronized(this) {
            repository ?: buildRepository(context.applicationContext).also { repository = it }
        }
    }

    private fun buildRepository(appContext: Context): DynaRepository {
        val db = DynaDatabase.getInstance(appContext)
        val bus = SystemEventBus()
        val vectorIndex = TinyVectorIndex()
        val helper = DynaHelperAgent(vectorIndex)
        val snapshotEngine = NatSnapshotEngine(vectorIndex)
        val ai: AiOrchestrator = LocalPlaceholderAiOrchestrator(vectorIndex, helper)
        return DynaRepository(
            appContext = appContext,
            db = db,
            eventBus = bus,
            vectorIndex = vectorIndex,
            helper = helper,
            snapshotEngine = snapshotEngine,
            aiOrchestrator = ai
        )
    }
}
