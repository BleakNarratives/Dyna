package com.example.core.bus

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Mood states for the "Pet Rock 2027" frontend entity.
 * Driven purely by events flowing over [SystemEventBus] so UI renders
 * real-time swarm/sync health with zero polling loops.
 */
enum class PetRockMood {
    CALM,       // Idle, healthy, low CPU/RAM footprint
    THINKING,   // Running vector search, Helper check, or AI synthesis
    SYNCING,    // Flushing rclone or .whr runtime deltas
    SQUAWKING,  // Cartographer walkie-talkie TX/RX active
    ALERT,      // Helper caught a guardrail issue or offline queue growing
    ROLLBACK    // NAT snapshot rollback or recovery executed
}

/**
 * Interactive behavioral modes cycled when poking Pet Rock 2027.
 */
enum class PetRockMode(val label: String) {
    SHERPA("Sherpa Scout"),
    ANGRY_REVIEWER("Angry Reviewer"),
    DOCTOR("Doc & DB Doctor"),
    ONBOARD("QRD Onboarder")
}

/**
 * Expressive Sharpie-and-phosphor facial postures reacting to user state and system outcomes.
 */
enum class PetRockFace {
    POKER_CALM,         // Default minimalist watchfulness
    SMILEY_LOCKED_IN,   // Raised cheekbones + tight chin smile when user picks up momentum
    DROOPY_POOPY_PANTS, // Draggy/droopy eyes & frown when user is noticeably frustrated
    TIRED_UNKEMPT       // Unkempt spiky hair + heavy half-lids when user is tired or strained
}

/**
 * Severity levels for telemetry and OS notification routing.
 */
enum class EventSeverity {
    TRACE,
    INFO,
    WARN,
    CRITICAL
}

/**
 * Immutable event packet routed across Dyna's internal System Event Bus.
 * Keeps allocations tiny (flat primitive/String fields) to run smoothly on constrained devices.
 */
data class SystemEvent(
    val id: String = UUID.randomUUID().toString().take(8),
    val topic: String,          // e.g. "doc.sync", "helper.audit", "nat.rollback", "cartographer.squawk"
    val sourceNode: String,     // e.g. "dyna-core", "helper-sentinel", "pet-rock-ui", "rclone-bridge"
    val summary: String,
    val severity: EventSeverity = EventSeverity.INFO,
    val moodHint: PetRockMood = PetRockMood.CALM,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Lightweight, lock-free, bounded event-driven backbone for Dyna, Helper, Cartographer,
 * and Pet Rock 2027.
 *
 * Code Judo note:
 * - Uses [MutableSharedFlow] with `DROP_OLDEST` backpressure so slow consumers on low-RAM
 *   devices NEVER stall background doc/rclone workers.
 * - Maintains a fixed 50-item ring buffer in [recentEvents] to prevent unbounded heap growth.
 */
class SystemEventBus {
    companion object {
        private const val MAX_RING_BUFFER_SIZE = 50
    }

    private val _events = MutableSharedFlow<SystemEvent>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<SystemEvent> = _events.asSharedFlow()

    private val _recentEvents = MutableStateFlow<List<SystemEvent>>(emptyList())
    val recentEvents: StateFlow<List<SystemEvent>> = _recentEvents.asStateFlow()

    private val _petMood = MutableStateFlow(PetRockMood.CALM)
    val petMood: StateFlow<PetRockMood> = _petMood.asStateFlow()

    private val _petMode = MutableStateFlow(PetRockMode.SHERPA)
    val petMode: StateFlow<PetRockMode> = _petMode.asStateFlow()

    private val _petFace = MutableStateFlow(PetRockFace.POKER_CALM)
    val petFace: StateFlow<PetRockFace> = _petFace.asStateFlow()

    /**
     * Publishes an event onto the bus immediately without suspending.
     * Safe to invoke from any coroutine, BroadcastReceiver, TileService, or UI handler.
     */
    fun emit(
        topic: String,
        sourceNode: String,
        summary: String,
        severity: EventSeverity = EventSeverity.INFO,
        moodHint: PetRockMood = PetRockMood.CALM,
        faceHint: PetRockFace? = null
    ): SystemEvent {
        val event = SystemEvent(
            topic = topic,
            sourceNode = sourceNode,
            summary = summary,
            severity = severity,
            moodHint = moodHint
        )
        _events.tryEmit(event)
        _petMood.value = moodHint
        if (faceHint != null) {
            _petFace.value = faceHint
        }
        _recentEvents.update { current ->
            (listOf(event) + current).take(MAX_RING_BUFFER_SIZE)
        }
        return event
    }

    fun setPetMode(mode: PetRockMode) {
        _petMode.value = mode
    }

    fun setPetFace(face: PetRockFace) {
        _petFace.value = face
    }

    fun removeEvent(eventId: String) {
        _recentEvents.update { current -> current.filterNot { it.id == eventId } }
    }

    /**
     * Resets Pet Rock visual mood back to calm after transient action feedback finishes.
     */
    fun settleMood() {
        _petMood.value = PetRockMood.CALM
    }
}
