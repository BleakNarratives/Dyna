package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DynaAppGraph
import com.example.ai.AiActionIntent
import com.example.ai.AiOrchestrationResponse
import com.example.core.bus.EventSeverity
import com.example.core.bus.PetRockFace
import com.example.core.bus.PetRockMode
import com.example.core.bus.PetRockMood
import com.example.core.bus.SystemEvent
import com.example.core.helper.DynaHelperAgent
import com.example.core.helper.HelperVerificationReport
import com.example.core.helper.HidefilesPolicy
import com.example.core.helper.HidefilesPolicyEngine
import com.example.core.helper.StegoCodec
import com.example.core.settings.AnimationTier
import com.example.core.settings.BacksplashMode
import com.example.core.settings.DuressPinConfig
import com.example.core.settings.DynaPalettePreset
import com.example.core.settings.DynaPreferencesStore
import com.example.core.settings.DynaVisualSettings
import com.example.core.settings.OpenSourceSpeechConfig
import com.example.core.settings.PinMatchResult
import com.example.core.settings.RcloneCliOptions
import com.example.core.settings.VoicePersona
import com.example.core.snapshot.NatRollbackCandidate
import com.example.core.snapshot.SnapshotDiffReport
import com.example.core.vector.VectorSearchHit
import com.example.data.local.CiPipelineEntity
import com.example.data.local.DocEntity
import com.example.data.local.NatSnapshotEntity
import com.example.data.local.RcloneRemoteEntity
import com.example.data.local.SkillEntity
import com.example.data.local.SquawkMessageEntity
import com.example.data.local.SwarmNodeEntity
import com.example.data.local.SyncAuditEntity
import com.example.system.AcousticRingTrigger
import com.example.system.ClipboardBridge
import com.example.system.ConnectivityObserver
import com.example.system.CredentialManagerAuthBridge
import com.example.system.DriveBridge
import com.example.system.DriveFileItem
import com.example.system.GeoTagAnchorEngine
import com.example.system.HardwareProximityMonitor
import com.example.system.NotificationBridge
import com.example.system.OpenSourceSpeechClient
import com.example.system.PetRockWidgetProvider
import com.example.system.ShareSheetBridge
import com.example.system.SpatialGeoSnapshot
import com.example.system.SpeechEndpointProbeResult
import com.example.system.VoiceWalkieController
import com.example.system.WaybackBridge
import com.example.system.WaybackSnapshotResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class PendingOverwriteRequest(
    val docName: String,
    val incomingContent: String,
    val sourceProvider: String,
    val detail: String
)

/**
 * Local UI state bundle for the MEBOARD Aether / Aethra console.
 */
data class PetRockUiState(
    val isInitialized: Boolean = false,
    val isOnline: Boolean = false,
    val petMood: PetRockMood = PetRockMood.CALM,
    val petMode: PetRockMode = PetRockMode.SHERPA,
    val petFace: PetRockFace = PetRockFace.POKER_CALM,
    val rockStatusLine: String = "MEBOARD standing watch • 0% idle bloat",
    val rockTapCount: Int = 0,
    val whoopieSquishPulse: Int = 0,
    val commandInput: String = "",
    val lastAiResponse: AiOrchestrationResponse? = null,
    val lastHelperReport: HelperVerificationReport? = null,
    val docs: List<DocEntity> = emptyList(),
    val visibleDocs: List<DocEntity> = emptyList(),
    val hidefilesPolicy: HidefilesPolicy = HidefilesPolicy(),
    val revealHiddenFiles: Boolean = false,
    val selectedDocName: String = "ROADMAP.md",
    val vectorQuery: String = "",
    val vectorHits: List<VectorSearchHit> = emptyList(),
    val persistedVectorCount: Int = 0,
    val syncAudits: List<SyncAuditEntity> = emptyList(),
    val snapshots: List<NatSnapshotEntity> = emptyList(),
    val activeDiff: SnapshotDiffReport? = null,
    val pendingRollbackCandidate: NatRollbackCandidate? = null,
    val pendingOverwrite: PendingOverwriteRequest? = null,
    val squawks: List<SquawkMessageEntity> = emptyList(),
    val activeChannel: String = "CARTOGRAPHER",
    val rcloneRemotes: List<RcloneRemoteEntity> = emptyList(),
    val rcloneTranscript: String = "",
    val driveConnected: Boolean = false,
    val driveAccessTokenPreview: String = "",
    val driveStatusNote: String = "Google Drive OAuth scopes ready (drive.readonly + drive.file). Tap Authorize to connect.",
    val driveFiles: List<DriveFileItem> = emptyList(),
    val waybackResult: WaybackSnapshotResult? = null,
    val lastSpatialAnchor: SpatialGeoSnapshot? = null,
    val liveAzimuthDeg: Int = 0,
    val livePitchDeg: Int = 0,
    val hasLocationPermission: Boolean = false,
    val skills: List<SkillEntity> = emptyList(),
    val pipelines: List<CiPipelineEntity> = emptyList(),
    val swarmNodes: List<SwarmNodeEntity> = emptyList(),
    val recentEvents: List<SystemEvent> = emptyList(),
    val isListeningVoice: Boolean = false,
    val voiceError: String? = null,
    val rogerBeepEnabled: Boolean = true,
    val ttsEnabled: Boolean = false,
    val osAudioProfile: String = "NORMAL",
    val notificationGranted: Boolean = false,
    val clipboardPreview: String? = null,
    val toastBanner: String? = null,
    val visualSettings: DynaVisualSettings = DynaVisualSettings(),
    val speechProbes: List<SpeechEndpointProbeResult> = emptyList(),
    val optionsDialogVisible: Boolean = false,
    val lastPinCheckNote: String? = null,
    val isRingVisible: Boolean = true,
    val isRingExpanded: Boolean = false,
    val isHardwareNear: Boolean = false,
    val isAcousticListening: Boolean = false,
    val frustrationThrottled: Boolean = false
)

/**
 * Primary MVVM ViewModel wiring Room offline persistence, persistent SQLite vector DB,
 * Aether/Aethra dual persona voice + open-source speech endpoints, Google Drive OAuth + Wayback
 * Archive + Geo-Anchor spatial caching, `/.hidefiles` case-sensitive policy & non-overwrite guard.
 */
class PetRockViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = DynaAppGraph.getRepository(application)
    private val prefsStore = DynaPreferencesStore(application)
    private val proximityMonitor = HardwareProximityMonitor(application)
    val acousticRingTrigger = AcousticRingTrigger(application)
    private val clipboardBridge = ClipboardBridge(application)
    private val notificationBridge = NotificationBridge(application)
    private val connectivityObserver = ConnectivityObserver(application)
    val voiceController = VoiceWalkieController(application)
    private val speechClient = OpenSourceSpeechClient()
    private val driveBridge = DriveBridge()
    private val credentialAuthBridge = CredentialManagerAuthBridge(application)
    private val waybackBridge = WaybackBridge()
    val geoEngine = GeoTagAnchorEngine(application)

    private val transientState = MutableStateFlow(TransientUiState())
    private var driveTokenInMemory: String = ""
    private var lastTapTimestampMs = 0L
    private var rapidPokeStreak = 0

    private data class TransientUiState(
        val isInitialized: Boolean = false,
        val rockStatusLine: String = "MEBOARD Aether standing watch • .whr runtime nominal",
        val rockTapCount: Int = 0,
        val whoopieSquishPulse: Int = 0,
        val commandInput: String = "",
        val lastAiResponse: AiOrchestrationResponse? = null,
        val lastHelperReport: HelperVerificationReport? = null,
        val revealHiddenFiles: Boolean = false,
        val selectedDocName: String = "ROADMAP.md",
        val vectorQuery: String = "",
        val vectorHits: List<VectorSearchHit> = emptyList(),
        val activeDiff: SnapshotDiffReport? = null,
        val pendingRollbackCandidate: NatRollbackCandidate? = null,
        val pendingOverwrite: PendingOverwriteRequest? = null,
        val activeChannel: String = "CARTOGRAPHER",
        val rcloneTranscript: String = "",
        val driveConnected: Boolean = false,
        val driveAccessTokenPreview: String = "",
        val driveStatusNote: String = "Google Drive OAuth scopes ready (drive.readonly + drive.file).",
        val driveFiles: List<DriveFileItem> = emptyList(),
        val waybackResult: WaybackSnapshotResult? = null,
        val lastSpatialAnchor: SpatialGeoSnapshot? = null,
        val hasLocationPermission: Boolean = false,
        val rogerBeepEnabled: Boolean = true,
        val ttsEnabled: Boolean = false,
        val osAudioProfile: String = "NORMAL",
        val notificationGranted: Boolean = false,
        val clipboardPreview: String? = null,
        val toastBanner: String? = null,
        val speechProbes: List<SpeechEndpointProbeResult> = emptyList(),
        val optionsDialogVisible: Boolean = false,
        val lastPinCheckNote: String? = null,
        val isRingVisible: Boolean = true,
        val isRingExpanded: Boolean = false,
        val frustrationThrottled: Boolean = false
    )

    private val busStateFlow = combine(
        repo.eventBus.recentEvents,
        repo.eventBus.petMood,
        repo.eventBus.petMode,
        repo.eventBus.petFace
    ) { events, mood, mode, face ->
        Quad(events, mood, mode, face)
    }

    private val dataStateFlow = combine(
        repo.docs,
        repo.snapshots,
        repo.squawks,
        repo.rcloneRemotes,
        repo.skills,
        repo.pipelines,
        repo.swarmNodes,
        repo.syncAudits,
        repo.vectorChunkCount
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        DataBundle(
            docs = arr[0] as List<DocEntity>,
            snaps = arr[1] as List<NatSnapshotEntity>,
            squawks = arr[2] as List<SquawkMessageEntity>,
            remotes = arr[3] as List<RcloneRemoteEntity>,
            skills = arr[4] as List<SkillEntity>,
            pipelines = arr[5] as List<CiPipelineEntity>,
            nodes = arr[6] as List<SwarmNodeEntity>,
            audits = arr[7] as List<SyncAuditEntity>,
            vectorCount = arr[8] as Int
        )
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
    private data class DataBundle(
        val docs: List<DocEntity>,
        val snaps: List<NatSnapshotEntity>,
        val squawks: List<SquawkMessageEntity>,
        val remotes: List<RcloneRemoteEntity>,
        val skills: List<SkillEntity>,
        val pipelines: List<CiPipelineEntity>,
        val nodes: List<SwarmNodeEntity>,
        val audits: List<SyncAuditEntity>,
        val vectorCount: Int
    )

    private data class SensorAndVisualBundle(
        val settings: DynaVisualSettings,
        val hardwareNear: Boolean,
        val acousticListening: Boolean,
        val azimuthDeg: Int,
        val pitchDeg: Int
    )

    private val sensorAndVisualFlow = combine(
        prefsStore.settings,
        proximityMonitor.isNear,
        acousticRingTrigger.isListening,
        geoEngine.azimuthDeg,
        geoEngine.pitchDeg
    ) { settings, hwNear, acoustic, az, pitch ->
        SensorAndVisualBundle(settings, hwNear, acoustic, az, pitch)
    }

    val uiState: StateFlow<PetRockUiState> = combine(
        transientState,
        busStateFlow,
        dataStateFlow,
        connectivityObserver.isOnline,
        voiceController.isListening,
        voiceController.voiceError,
        sensorAndVisualFlow
    ) { arr ->
        val t = arr[0] as TransientUiState
        @Suppress("UNCHECKED_CAST")
        val bus = arr[1] as Quad<List<SystemEvent>, PetRockMood, PetRockMode, PetRockFace>
        val d = arr[2] as DataBundle
        val online = arr[3] as Boolean
        val listening = arr[4] as Boolean
        val voiceErr = arr[5] as String?
        val sv = arr[6] as SensorAndVisualBundle

        val policy = repo.activeHidefilesPolicy(d.docs)
        val filteredDocs = if (t.revealHiddenFiles) {
            d.docs
        } else {
            d.docs.filterNot { policy.isHidden(it.docName) }
        }

        PetRockUiState(
            isInitialized = t.isInitialized,
            isOnline = online,
            petMood = bus.b,
            petMode = bus.c,
            petFace = bus.d,
            rockStatusLine = t.rockStatusLine,
            rockTapCount = t.rockTapCount,
            whoopieSquishPulse = t.whoopieSquishPulse,
            commandInput = t.commandInput,
            lastAiResponse = t.lastAiResponse,
            lastHelperReport = t.lastHelperReport,
            docs = d.docs,
            visibleDocs = filteredDocs,
            hidefilesPolicy = policy,
            revealHiddenFiles = t.revealHiddenFiles,
            selectedDocName = t.selectedDocName,
            vectorQuery = t.vectorQuery,
            vectorHits = t.vectorHits,
            persistedVectorCount = d.vectorCount,
            syncAudits = d.audits,
            snapshots = d.snaps,
            activeDiff = t.activeDiff,
            pendingRollbackCandidate = t.pendingRollbackCandidate,
            pendingOverwrite = t.pendingOverwrite,
            squawks = d.squawks,
            activeChannel = t.activeChannel,
            rcloneRemotes = d.remotes,
            rcloneTranscript = t.rcloneTranscript,
            driveConnected = t.driveConnected,
            driveAccessTokenPreview = t.driveAccessTokenPreview,
            driveStatusNote = t.driveStatusNote,
            driveFiles = t.driveFiles,
            waybackResult = t.waybackResult,
            lastSpatialAnchor = t.lastSpatialAnchor,
            liveAzimuthDeg = sv.azimuthDeg,
            livePitchDeg = sv.pitchDeg,
            hasLocationPermission = t.hasLocationPermission,
            skills = d.skills,
            pipelines = d.pipelines,
            swarmNodes = d.nodes,
            recentEvents = bus.a,
            isListeningVoice = listening,
            voiceError = voiceErr,
            rogerBeepEnabled = t.rogerBeepEnabled,
            ttsEnabled = t.ttsEnabled,
            osAudioProfile = t.osAudioProfile,
            notificationGranted = t.notificationGranted,
            clipboardPreview = t.clipboardPreview,
            toastBanner = t.toastBanner,
            visualSettings = sv.settings,
            speechProbes = t.speechProbes,
            optionsDialogVisible = t.optionsDialogVisible,
            lastPinCheckNote = t.lastPinCheckNote,
            isRingVisible = t.isRingVisible,
            isRingExpanded = t.isRingExpanded,
            isHardwareNear = sv.hardwareNear,
            isAcousticListening = sv.acousticListening,
            frustrationThrottled = sv.settings.autoCalmOnFrustration &&
                (bus.d == PetRockFace.DROOPY_POOPY_PANTS || t.frustrationThrottled)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PetRockUiState()
    )

    init {
        proximityMonitor.start()
        geoEngine.startOrientationSensors()
        if (prefsStore.settings.value.handsFreeRingArmed && acousticRingTrigger.hasRecordPermission()) {
            acousticRingTrigger.start()
        }
        viewModelScope.launch {
            acousticRingTrigger.triggers.collect { kind ->
                summonForgedRing("Acoustic ${kind.label}")
            }
        }
        viewModelScope.launch {
            repo.ensureInitialized()
            val docs = uiState.value.docs
            val audit = repo.helper.runHousekeepingAudit(docs)
            val clip = clipboardBridge.readDetailed()
            transientState.update {
                it.copy(
                    isInitialized = true,
                    lastHelperReport = audit,
                    osAudioProfile = voiceController.getOsAudioProfileLabel(),
                    notificationGranted = notificationBridge.hasPermission(),
                    hasLocationPermission = geoEngine.hasLocationPermission(),
                    clipboardPreview = clip.text?.take(120)
                )
            }
            PetRockWidgetProvider.pushStatus(
                getApplication(),
                "${prefsStore.settings.value.voicePersona.displayName} ready • ${repo.vectorIndex.size()} vectors"
            )
        }
    }

    fun updateCommandInput(text: String) {
        transientState.update { it.copy(commandInput = text) }
    }

    fun clearToast() {
        transientState.update { it.copy(toastBanner = null) }
    }

    fun setOptionsDialogVisible(visible: Boolean) {
        transientState.update { it.copy(optionsDialogVisible = visible, lastPinCheckNote = null) }
    }

    fun setVoicePersona(persona: VoicePersona) {
        prefsStore.setVoicePersona(persona)
        transientState.update {
            it.copy(
                rockStatusLine = "Active voice persona -> ${persona.displayName} (${persona.roleTag})",
                toastBanner = "Switched to ${persona.displayName} (${persona.roleTag})"
            )
        }
        repo.eventBus.emit(
            topic = "voice.persona",
            sourceNode = "meboard-voice",
            summary = "Conversational persona set to ${persona.displayName} (${persona.roleTag})"
        )
        PetRockWidgetProvider.pushStatus(getApplication(), "MEBOARD ${persona.displayName} standing watch")
    }

    fun saveSpeechConfig(config: OpenSourceSpeechConfig) {
        prefsStore.saveSpeechConfig(config)
        transientState.update { it.copy(toastBanner = "Saved open-source speech endpoints") }
        repo.eventBus.emit("voice.endpoints", "meboard-options", "Updated STT/TTS/S2S endpoint configuration")
    }

    fun probeSpeechEndpoints() {
        viewModelScope.launch {
            val results = speechClient.probeEndpoints(prefsStore.settings.value.speechConfig)
            val liveCount = results.count { it.reachable }
            transientState.update {
                it.copy(
                    speechProbes = results,
                    toastBanner = "Probed ${results.size} speech endpoints ($liveCount reachable)"
                )
            }
        }
    }

    fun testPersonaVoice() {
        val persona = prefsStore.settings.value.voicePersona
        val speechCfg = prefsStore.settings.value.speechConfig
        viewModelScope.launch {
            val sample = "${persona.displayName} online. ${persona.roleTag} telemetry and rclone queue nominal."
            if (speechCfg.ttsEndpointUrl.isNotBlank()) {
                val res = speechClient.requestTtsAudio(speechCfg, sample, persona)
                transientState.update { it.copy(toastBanner = res.detail) }
                if (!res.succeeded) {
                    voiceController.speakIfAllowed(sample, true, persona)
                }
            } else {
                voiceController.speakIfAllowed(sample, true, persona)
                transientState.update { it.copy(toastBanner = "Spoke sample via native ${persona.displayName} TTS") }
            }
        }
    }

    fun saveDuressPinConfig(config: DuressPinConfig) {
        prefsStore.saveDuressPinConfig(config)
        transientState.update {
            it.copy(
                lastPinCheckNote = if (config.pin.length >= 4 && config.enabled) {
                    "Safety PIN armed (${config.pin.length} digits). Entering it backwards triggers alert draft."
                } else {
                    "Safety PIN disabled or < 4 digits."
                },
                toastBanner = "Safety PIN settings updated"
            )
        }
    }

    fun verifyPinEntry(enteredPin: String) {
        val cfg = prefsStore.settings.value.duressPinConfig
        when (DynaPreferencesStore.evaluatePinEntry(cfg, enteredPin)) {
            PinMatchResult.NOT_ARMED -> {
                transientState.update { it.copy(lastPinCheckNote = "Safety PIN is not armed yet.") }
            }
            PinMatchResult.NORMAL_MATCH -> {
                transientState.update { it.copy(lastPinCheckNote = "PIN Verified — Normal Operator Mode") }
            }
            PinMatchResult.REVERSED_DURESS -> {
                repo.eventBus.emit(
                    topic = "safety.pin_reversed",
                    sourceNode = "meboard-options",
                    summary = "Reversed safety PIN entered — opening urgent check-in draft",
                    severity = EventSeverity.WARN,
                    moodHint = PetRockMood.ALERT
                )
                val dispatched = ShareSheetBridge.dispatchDuressDraft(
                    getApplication(),
                    cfg.recipient,
                    cfg.alertMessage
                )
                transientState.update {
                    it.copy(
                        lastPinCheckNote = if (dispatched) {
                            "Reversed PIN detected — Urgent check-in draft opened"
                        } else {
                            "Reversed PIN detected — alert logged on System Event Bus"
                        },
                        toastBanner = "Reversed PIN alert triggered"
                    )
                }
            }
            PinMatchResult.MISMATCH -> {
                transientState.update { it.copy(lastPinCheckNote = "PIN did not match configured PIN or reverse.") }
            }
        }
    }

    fun toggleRevealHiddenFiles() {
        val next = !transientState.value.revealHiddenFiles
        transientState.update {
            it.copy(
                revealHiddenFiles = next,
                toastBanner = if (next) "/.hidefiles unlocked — hidden entries visible" else "/.hidefiles hidden rules enforced"
            )
        }
    }

    fun tapPetRock() {
        val now = System.currentTimeMillis()
        if (now - lastTapTimestampMs < 650L) rapidPokeStreak++ else rapidPokeStreak = 1
        lastTapTimestampMs = now

        if (rapidPokeStreak >= 3) {
            transientState.update { it.copy(frustrationThrottled = true) }
        }
        if (rapidPokeStreak >= 5) {
            rapidPokeStreak = 0
            triggerWhoopieCushion("Rapid poke pressure release")
            return
        }

        voiceController.triggerSubtleHaptic()
        viewModelScope.launch {
            val (nextMode, report) = repo.cycleAndRunPetRockMode()
            val nextCount = transientState.value.rockTapCount + 1
            transientState.update {
                it.copy(
                    rockTapCount = nextCount,
                    lastHelperReport = report,
                    rockStatusLine = "${nextMode.label} • ${report.summary}"
                )
            }
            delay(1400)
            transientState.update { it.copy(frustrationThrottled = false) }
            repo.eventBus.settleMood()
        }
    }

    fun triggerWhoopieCushion(reason: String = "Digital Whoopie Cushion activated") {
        voiceController.playWhoopieCushion()
        transientState.update {
            it.copy(
                whoopieSquishPulse = it.whoopieSquishPulse + 1,
                frustrationThrottled = false,
                rockStatusLine = "*pfffrrrt* — $reason",
                toastBanner = "Whoopie Cushion vented! Breathe easy, operator."
            )
        }
        repo.eventBus.setPetFace(PetRockFace.SMILEY_LOCKED_IN)
        repo.eventBus.emit(
            topic = "petrock.whoopie",
            sourceNode = "pet-rock-2027",
            summary = "*pfffrrrt* ($reason)",
            severity = EventSeverity.TRACE,
            moodHint = PetRockMood.SQUAWKING,
            faceHint = PetRockFace.SMILEY_LOCKED_IN
        )
    }

    fun cycleFacePreview() {
        val faces = PetRockFace.entries
        val next = faces[(uiState.value.petFace.ordinal + 1) % faces.size]
        repo.eventBus.setPetFace(next)
        transientState.update { it.copy(rockStatusLine = "Face -> ${next.name}") }
    }

    fun scanSherpaLocalVault() {
        viewModelScope.launch {
            val msg = repo.scanSherpaLocalVault()
            transientState.update { it.copy(rockStatusLine = msg, toastBanner = msg) }
            delay(1200)
            repo.eventBus.settleMood()
        }
    }

    fun scanSherpaExternalSaf(treeUri: Uri?) {
        viewModelScope.launch {
            val msg = repo.scanSherpaExternalSafTree(treeUri)
            transientState.update { it.copy(rockStatusLine = msg, toastBanner = msg) }
            delay(1200)
            repo.eventBus.settleMood()
        }
    }

    fun submitNaturalCommand(explicitInput: String? = null) {
        val raw = (explicitInput ?: transientState.value.commandInput).trim()
        if (raw.isEmpty()) return

        viewModelScope.launch {
            val persona = prefsStore.settings.value.voicePersona
            val response = repo.runAiCommand(raw, persona)
            val detectedFace = repo.eventBus.petFace.value
            if (detectedFace == PetRockFace.DROOPY_POOPY_PANTS && raw.lowercase().contains("fart")) {
                triggerWhoopieCushion("Operator requested pressure relief")
            } else {
                voiceController.playRogerBeep(transientState.value.rogerBeepEnabled)
            }

            transientState.update {
                it.copy(
                    commandInput = if (explicitInput == null) "" else it.commandInput,
                    lastAiResponse = response,
                    rockStatusLine = response.headline
                )
            }

            when (val action = response.recommendedAction) {
                is AiActionIntent.SyncAllDocs -> {
                    val report = repo.dynamicSyncAllDocs(uiState.value.isOnline)
                    transientState.update { it.copy(lastHelperReport = report) }
                    notifyAndUpdateWidget("MEBOARD Sync", report.summary)
                }
                is AiActionIntent.CreateSnapshot -> {
                    val snap = repo.createNatSnapshot(action.intentTag, persona.displayName.lowercase())
                    transientState.update { it.copy(toastBanner = "Saved NAT snapshot: ${snap.intentTag}") }
                }
                is AiActionIntent.RollbackSnapshot -> {
                    val candidate = repo.resolveRollbackCandidate(action.query)
                    transientState.update {
                        it.copy(
                            pendingRollbackCandidate = candidate,
                            toastBanner = candidate?.let { c -> "Rollback candidate ready: ${c.snapshot.intentTag}" }
                                ?: "No matching NAT snapshot found."
                        )
                    }
                }
                is AiActionIntent.SquawkBroadcast -> {
                    repo.sendSquawk(action.channel, persona.displayName.uppercase(), action.message, appendToRumors = true)
                    voiceController.speakIfAllowed(action.message, transientState.value.ttsEnabled, persona)
                    notifyAndUpdateWidget("${persona.displayName} Squawk", "[${action.channel}] ${action.message}")
                }
                is AiActionIntent.DraftMessage -> {
                    transientState.update {
                        it.copy(toastBanner = "Message reply drafted by ${persona.displayName} — hold card to Copy/Share")
                    }
                }
                is AiActionIntent.RunHelperAudit -> {
                    val audit = repo.helper.runHousekeepingAudit(uiState.value.docs)
                    transientState.update { it.copy(lastHelperReport = audit) }
                }
                is AiActionIntent.RunCiPipeline -> {
                    val stages = repo.runAllCiChecks()
                    val passed = stages.count { it.status == "PASS" }
                    transientState.update { it.copy(toastBanner = "CI Suite: $passed/${stages.size} passed") }
                }
                is AiActionIntent.VectorLookup -> {
                    val hits = repo.searchVectors(action.query)
                    transientState.update { it.copy(vectorQuery = action.query, vectorHits = hits) }
                }
                AiActionIntent.None -> Unit
            }

            delay(1600)
            repo.eventBus.settleMood()
        }
    }

    fun startVoiceCommand() {
        voiceController.playRogerBeep(transientState.value.rogerBeepEnabled)
        voiceController.startListening { transcript ->
            transientState.update { it.copy(commandInput = transcript) }
            submitNaturalCommand(transcript)
        }
    }

    fun stopVoiceCommand() {
        voiceController.stopListening()
    }

    fun selectDoc(docName: String) {
        transientState.update { it.copy(selectedDocName = docName) }
    }

    /**
     * Enforces `/.hidefiles` privilege tier and explicit non-overwrite confirmation before modifying docs.
     */
    fun saveDocEdits(docName: String, content: String, createSnapshotFirst: Boolean, allowOverwrite: Boolean = true) {
        val policy = uiState.value.hidefilesPolicy
        val priv = policy.privilegeFor(docName)
        if (priv.name == "SEALED") {
            transientState.update {
                it.copy(toastBanner = "BLOCKED by /.hidefiles: '$docName' is SEALED (case-sensitive).")
            }
            return
        }
        val existing = uiState.value.docs.firstOrNull { it.docName == docName }?.content
        if (priv.name == "READ_ONLY" && HidefilesPolicyEngine.requiresOverwriteConfirmation(existing, content, allowOverwrite)) {
            transientState.update {
                it.copy(
                    pendingOverwrite = PendingOverwriteRequest(
                        docName = docName,
                        incomingContent = content,
                        sourceProvider = "local-editor",
                        detail = "'$docName' is READ_ONLY in /.hidefiles. Confirm overwrite or save a separate copy."
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            val report = repo.saveDocWithHelperGate(
                docName = docName,
                newContent = content,
                createSnapshotIntent = if (createSnapshotFirst) "Manual edit checkpoint ($docName)" else null
            )
            transientState.update { it.copy(lastHelperReport = report, toastBanner = report.summary) }
        }
    }

    fun approvePendingOverwrite(saveAsNonDestructiveCopy: Boolean) {
        val req = transientState.value.pendingOverwrite ?: return
        transientState.update { it.copy(pendingOverwrite = null) }
        viewModelScope.launch {
            val targetName = if (saveAsNonDestructiveCopy) {
                "${req.docName}.copy_${System.currentTimeMillis() % 10000}"
            } else {
                req.docName
            }
            val outcome = repo.importExternalDocNonDestructive(
                docName = targetName,
                content = req.incomingContent,
                sourceProvider = req.sourceProvider,
                allowOverwrite = !saveAsNonDestructiveCopy
            )
            transientState.update { it.copy(toastBanner = outcome.detail) }
        }
    }

    fun dismissPendingOverwrite() {
        transientState.update {
            it.copy(
                pendingOverwrite = null,
                toastBanner = "Overwrite cancelled — original document left untouched."
            )
        }
    }

    fun triggerDynamicSyncAll() {
        viewModelScope.launch {
            val report = repo.dynamicSyncAllDocs(uiState.value.isOnline)
            transientState.update { it.copy(lastHelperReport = report, toastBanner = report.summary) }
            notifyAndUpdateWidget("MEBOARD Sync", report.summary)
            delay(1400)
            repo.eventBus.settleMood()
        }
    }

    fun updateVectorSearch(query: String) {
        val policy = uiState.value.hidefilesPolicy
        val rawHits = if (query.isBlank()) emptyList() else repo.searchVectors(query)
        val filtered = if (transientState.value.revealHiddenFiles) {
            rawHits
        } else {
            rawHits.filterNot { policy.isHidden(it.title) }
        }
        transientState.update { it.copy(vectorQuery = query, vectorHits = filtered) }
    }

    fun createManualSnapshot(intentTag: String) {
        if (intentTag.isBlank()) return
        viewModelScope.launch {
            val snap = repo.createNatSnapshot(intentTag.trim(), "mikey-operator")
            transientState.update { it.copy(toastBanner = "Committed '${snap.intentTag}'") }
        }
    }

    fun inspectSnapshotDiff(snapshot: NatSnapshotEntity) {
        viewModelScope.launch {
            val diff = repo.computeDiffForSnapshot(snapshot)
            transientState.update { it.copy(activeDiff = diff) }
        }
    }

    fun confirmRollback(snapshot: NatSnapshotEntity) {
        viewModelScope.launch {
            val count = repo.rollbackToSnapshot(snapshot)
            transientState.update {
                it.copy(
                    pendingRollbackCandidate = null,
                    activeDiff = null,
                    toastBanner = "Rolled back $count docs to '${snapshot.intentTag}'"
                )
            }
            delay(1400)
            repo.eventBus.settleMood()
        }
    }

    fun dismissRollbackCandidate() {
        transientState.update { it.copy(pendingRollbackCandidate = null) }
    }

    fun setActiveChannel(channel: String) {
        transientState.update { it.copy(activeChannel = channel) }
    }

    fun sendSquawkMessage(message: String, appendToRumors: Boolean) {
        viewModelScope.launch {
            val persona = prefsStore.settings.value.voicePersona
            voiceController.playRogerBeep(transientState.value.rogerBeepEnabled)
            repo.sendSquawk(transientState.value.activeChannel, persona.displayName.uppercase(), message, appendToRumors)
            voiceController.speakIfAllowed(message, transientState.value.ttsEnabled, persona)
            notifyAndUpdateWidget("${persona.displayName} [${transientState.value.activeChannel}]", message)
            delay(1200)
            repo.eventBus.settleMood()
        }
    }

    // --- Verbose Rclone Command Builder & Multi-Provider Remotes ---

    fun saveRcloneOptions(opts: RcloneCliOptions) {
        prefsStore.saveRcloneOptions(opts)
    }

    fun buildVerboseRcloneCommand(remote: RcloneRemoteEntity, opts: RcloneCliOptions = prefsStore.settings.value.rcloneOptions): String {
        val parts = mutableListOf("rclone", remote.syncMode, repo.diskMirrorDir.absolutePath, remote.remotePath)
        if (opts.verbose) parts += "--verbose"
        if (opts.dryRun) parts += "--dry-run"
        if (opts.resilient && remote.syncMode == "bisync") parts += "--resilient"
        if (opts.checkFirst) parts += "--check-first"
        if (opts.checksum) parts += "--checksum"
        parts += "--transfers=${opts.transfers}"
        return parts.joinToString(" ")
    }

    fun verifyAndStageRclonePlan(remote: RcloneRemoteEntity) {
        val cmd = buildVerboseRcloneCommand(remote)
        val check = repo.helper.verifyRclonePlan(cmd)
        val transcript = buildString {
            appendLine("$ $cmd")
            appendLine("Provider: ${remote.providerType} | Target: ${remote.remotePath}")
            appendLine("Helper Sentinel: ${if (check.approved) "APPROVED" else "BLOCKED"} — ${check.summary}")
            check.findings.forEach { appendLine("  [${it.severity}] ${it.title}: ${it.detail}") }
        }
        transientState.update {
            it.copy(
                lastHelperReport = check,
                rcloneTranscript = transcript,
                toastBanner = check.summary
            )
        }
        repo.eventBus.emit("rclone.verify", remote.remoteName, "$cmd -> ${check.summary}")
    }

    fun copyRclonePlan(remote: RcloneRemoteEntity) {
        val cmd = buildVerboseRcloneCommand(remote)
        val check = repo.helper.verifyRclonePlan(cmd)
        clipboardBridge.copyText("rclone-${remote.remoteName}", cmd)
        transientState.update {
            it.copy(
                lastHelperReport = check,
                rcloneTranscript = "$ $cmd\n(Copied to OS clipboard)",
                clipboardPreview = cmd,
                toastBanner = "Copied verbose rclone CLI (${remote.remoteName})"
            )
        }
        repo.eventBus.emit("rclone.clipboard", "rclone-bridge", "Copied $cmd")
    }

    fun addCustomRcloneRemote(name: String, provider: String, path: String, syncMode: String) {
        viewModelScope.launch {
            repo.upsertCustomRcloneRemote(name, provider, path, syncMode)
            transientState.update { it.copy(toastBanner = "Saved remote '$name' ($provider)") }
        }
    }

    fun deleteRcloneRemote(name: String) {
        viewModelScope.launch {
            repo.deleteRcloneRemote(name)
            transientState.update { it.copy(toastBanner = "Removed remote '$name'") }
        }
    }

    fun registerSwarmNode(nodeId: String, platform: String, role: String) {
        if (nodeId.isBlank()) return
        viewModelScope.launch {
            repo.registerSwarmNode(nodeId, platform, role)
            transientState.update { it.copy(toastBanner = "Registered swarm node '$nodeId'") }
        }
    }

    fun removeSwarmNode(nodeId: String) {
        viewModelScope.launch {
            repo.removeSwarmNode(nodeId)
            transientState.update { it.copy(toastBanner = "Removed swarm node '$nodeId'") }
        }
    }

    // --- Google Drive OAuth & Credential Manager 1-Tap Sign-In ---

    fun signInWithCredentialManager() {
        viewModelScope.launch {
            val res = credentialAuthBridge.requestGoogleSignIn()
            if (res.isSuccess) {
                val cred = res.getOrThrow()
                transientState.update {
                    it.copy(
                        driveConnected = true,
                        driveStatusNote = "Google Account Authenticated: ${cred.email} (${cred.displayName}) via Credential Manager 1-Tap",
                        toastBanner = "Authenticated as ${cred.displayName}"
                    )
                }
            } else {
                val err = res.exceptionOrNull()
                transientState.update {
                    it.copy(
                        driveStatusNote = "Credential Manager 1-Tap note: ${err?.localizedMessage ?: "No saved Google credentials detected"}",
                        toastBanner = "Credential Manager sign-in standby"
                    )
                }
            }
        }
    }

    fun authorizeGoogleDrive(onResolutionNeeded: (IntentSenderRequest) -> Unit) {
        driveBridge.requestAuthorization(
            context = getApplication(),
            onAccessToken = { token ->
                onDriveTokenAcquired(token)
            },
            onResolutionNeeded = onResolutionNeeded,
            onError = { err ->
                transientState.update {
                    it.copy(
                        driveStatusNote = "Drive Auth note: $err (You can also paste a temporary OAuth Bearer token below)",
                        toastBanner = "Drive auth unavailable on this host — see Connections card"
                    )
                }
            }
        )
    }

    fun handleGoogleDriveResolutionResult(intentData: Intent?) {
        val result = driveBridge.extractTokenFromIntent(getApplication(), intentData)
        result.onSuccess { token ->
            onDriveTokenAcquired(token)
        }.onFailure { err ->
            transientState.update {
                it.copy(
                    driveStatusNote = "Google Drive consent canceled/failed: ${err.localizedMessage}",
                    toastBanner = "Google Drive authorization canceled"
                )
            }
        }
    }

    fun setManualDriveToken(token: String) {
        val clean = token.trim()
        if (clean.isBlank()) {
            driveTokenInMemory = ""
            transientState.update {
                it.copy(
                    driveConnected = false,
                    driveAccessTokenPreview = "",
                    driveStatusNote = "Cleared Drive OAuth token"
                )
            }
        } else {
            onDriveTokenAcquired(clean)
        }
    }

    private fun onDriveTokenAcquired(token: String) {
        driveTokenInMemory = token
        val masked = if (token.length > 10) "${token.take(5)}…${token.takeLast(4)}" else "active"
        transientState.update {
            it.copy(
                driveConnected = true,
                driveAccessTokenPreview = masked,
                driveStatusNote = "Google Drive OAuth active ($masked). Ready to list, pull (non-overwrite), or push.",
                toastBanner = "Google Drive connected"
            )
        }
        repo.eventBus.emit("drive.oauth", "google-drive", "Authorized Drive OAuth scopes (drive.readonly + drive.file)")
        listDriveFiles("")
    }

    fun listDriveFiles(query: String) {
        viewModelScope.launch {
            val res = driveBridge.listFiles(driveTokenInMemory, query)
            transientState.update {
                it.copy(
                    driveFiles = res.data ?: emptyList(),
                    driveStatusNote = res.detail,
                    toastBanner = if (!res.ok) res.detail else null
                )
            }
        }
    }

    fun pullDriveFileToVault(file: DriveFileItem) {
        viewModelScope.launch {
            val dl = driveBridge.downloadFileText(driveTokenInMemory, file)
            if (!dl.ok || dl.data == null) {
                transientState.update { it.copy(driveStatusNote = dl.detail, toastBanner = dl.detail) }
                return@launch
            }
            val outcome = repo.importExternalDocNonDestructive(
                docName = file.name,
                content = dl.data,
                sourceProvider = "google-drive",
                allowOverwrite = false
            )
            if (outcome.requiresOverwriteConfirmation) {
                transientState.update {
                    it.copy(
                        pendingOverwrite = PendingOverwriteRequest(
                            docName = file.name,
                            incomingContent = dl.data,
                            sourceProvider = "google-drive",
                            detail = "Local '${file.name}' already exists with different content. Overwrite requires your permission."
                        )
                    )
                }
            } else {
                transientState.update { it.copy(driveStatusNote = outcome.detail, toastBanner = outcome.detail) }
            }
        }
    }

    fun pushSelectedDocToDrive() {
        val doc = uiState.value.docs.firstOrNull { it.docName == uiState.value.selectedDocName } ?: return
        viewModelScope.launch {
            // Non-destructive upload: create timestamped Drive copy so existing Drive files are never clobbered
            val safeRemoteName = "${doc.docName}.meboard_${System.currentTimeMillis() % 100000}"
            val res = driveBridge.uploadDocText(driveTokenInMemory, safeRemoteName, doc.content)
            transientState.update {
                it.copy(driveStatusNote = res.detail, toastBanner = res.detail)
            }
            if (res.ok) {
                repo.eventBus.emit("drive.push", "google-drive", "Uploaded non-destructive copy $safeRemoteName")
            }
        }
    }

    // --- Archive.org Wayback Machine ---

    fun checkWayback(url: String) {
        viewModelScope.launch {
            val res = waybackBridge.checkAvailability(url)
            transientState.update { it.copy(waybackResult = res, toastBanner = res.detail) }
        }
    }

    fun archiveToWayback(url: String) {
        viewModelScope.launch {
            val res = waybackBridge.triggerSavePageNow(url)
            transientState.update { it.copy(waybackResult = res, toastBanner = res.detail) }
            if (res.ok) {
                repo.eventBus.emit("archive.wayback", "wayback-machine", "Archived ${res.targetUrl} -> ${res.archivedUrl}")
            }
        }
    }

    // --- Geo-Tagging, Spatial Cache & AR Graffiti Anchor + Steganography ---

    fun refreshLocationPermissionState() {
        transientState.update { it.copy(hasLocationPermission = geoEngine.hasLocationPermission()) }
    }

    fun captureGeoTagAnchor(label: String, logToRumors: Boolean = true) {
        val snap = geoEngine.captureCurrentSpatialAnchor()
        val tagSummary = "[AR-ANCHOR] ${label.ifBlank { "Field Tag" }} -> ${snap.formatCoordTag()}"
        transientState.update {
            it.copy(
                lastSpatialAnchor = snap,
                hasLocationPermission = geoEngine.hasLocationPermission(),
                toastBanner = "Spatial anchor cached: ${snap.formatCoordTag()}"
            )
        }
        viewModelScope.launch {
            if (logToRumors) {
                repo.sendSquawk("CARTOGRAPHER", "GEO-ANCHOR", tagSummary, appendToRumors = true)
            }
            val entry = repo.vectorIndex.upsert(
                "geo-${snap.capturedAtMs}",
                "GEO_ANCHOR",
                label.ifBlank { "Spatial Anchor" },
                tagSummary
            )
            repo.eventBus.emit("geo.anchor", "spatial-cache", tagSummary)
        }
    }

    fun openLastAnchorInGoogleMaps() {
        val anchor = transientState.value.lastSpatialAnchor ?: return
        val lat = anchor.latitude
        val lng = anchor.longitude
        if (lat == null || lng == null) {
            transientState.update { it.copy(toastBanner = "Grant Location permission & fix GPS to open Maps pin") }
            return
        }
        val opened = geoEngine.openInGoogleMaps(lat, lng, "MEBOARD Field Anchor")
        if (!opened) {
            transientState.update { it.copy(toastBanner = "No Maps app installed to handle geo: URI") }
        }
    }

    fun applyStegoWatermarkToSelectedDoc(hiddenPayload: String) {
        if (hiddenPayload.isBlank()) return
        val doc = uiState.value.docs.firstOrNull { it.docName == uiState.value.selectedDocName } ?: return
        val stamped = StegoCodec.encodeWatermark(doc.content, hiddenPayload.trim())
        saveDocEdits(doc.docName, stamped, createSnapshotFirst = true, allowOverwrite = true)
    }

    fun inspectSelectedDocStego() {
        val doc = uiState.value.docs.firstOrNull { it.docName == uiState.value.selectedDocName } ?: return
        val decoded = StegoCodec.decodeWatermark(doc.content)
        transientState.update {
            it.copy(
                toastBanner = if (decoded != null) {
                    "Stego tag in ${doc.docName}: $decoded"
                } else {
                    "No zero-width steganography tag present in ${doc.docName}"
                }
            )
        }
    }

    fun stripSelectedDocStego() {
        val doc = uiState.value.docs.firstOrNull { it.docName == uiState.value.selectedDocName } ?: return
        val stripped = StegoCodec.stripWatermark(doc.content)
        saveDocEdits(doc.docName, stripped, createSnapshotFirst = true, allowOverwrite = true)
    }

    // --- Skills, CI, Clipboard, Audio, Ring ---

    fun createCustomSkill(name: String, trigger: String, scope: String, instructions: String) {
        if (name.isBlank() || instructions.isBlank()) return
        viewModelScope.launch {
            repo.saveCustomSkill(
                name = name,
                trigger = trigger.ifBlank { name.lowercase() },
                scope = scope,
                instructions = instructions
            )
            transientState.update { it.copy(toastBanner = "Skill '$name' saved & vector-indexed") }
        }
    }

    fun toggleSkill(skill: SkillEntity) {
        viewModelScope.launch { repo.toggleSkill(skill) }
    }

    fun runCiSuite() {
        viewModelScope.launch {
            val stages = repo.runAllCiChecks()
            val passed = stages.count { it.status == "PASS" }
            transientState.update { it.copy(toastBanner = "Automated CI: $passed/${stages.size} stages PASSED") }
            notifyAndUpdateWidget("MEBOARD CI Pipeline", "$passed/${stages.size} verification gates passed")
        }
    }

    fun copyCiWorkflowToClipboard() {
        val yaml = """
            |name: meboard-aether-ci
            |on: [push, workflow_dispatch]
            |jobs:
            |  verify-and-sync:
            |    runs-on: ubuntu-latest
            |    steps:
            |      - uses: actions/checkout@v4
            |      - name: Run Unit & Robolectric Tests
            |        run: gradle :app:testDebugUnitTest
            |      - name: Rclone Non-Destructive Dry Run
            |        run: rclone bisync ./dyna_sync gdrive:/ --dry-run --verbose
        """.trimMargin()
        clipboardBridge.copyText("meboard-ci-yaml", yaml)
        transientState.update {
            it.copy(
                clipboardPreview = yaml.take(120),
                toastBanner = "Copied GitHub Actions CI/CD workflow to clipboard"
            )
        }
    }

    fun ingestFromClipboard() {
        val result = clipboardBridge.readDetailed()
        val text = result.text
        if (text.isNullOrBlank()) {
            transientState.update { it.copy(clipboardPreview = result.note, toastBanner = result.note) }
            return
        }
        transientState.update {
            it.copy(
                clipboardPreview = text.take(120),
                commandInput = text.take(280),
                toastBanner = "Loaded ${text.length} chars from OS clipboard into switchboard"
            )
        }
        repo.eventBus.emit("os.clipboard_in", "clipboard-bridge", "Ingested ${text.length} chars")
    }

    fun handleSharedIncomingText(sharedText: String) {
        if (sharedText.isBlank()) return
        transientState.update {
            it.copy(
                commandInput = sharedText.take(400),
                toastBanner = "Received shared payload from Android Share Sheet"
            )
        }
        repo.eventBus.emit("os.share_in", "share-sheet", "Received ${sharedText.length} chars via ACTION_SEND")
    }

    fun copyDocToClipboard(doc: DocEntity) {
        copyBlock(doc.docName, doc.content)
    }

    fun copyBlock(label: String, body: String) {
        clipboardBridge.copyText(label, body)
        transientState.update {
            it.copy(clipboardPreview = body.take(120), toastBanner = "Copied '$label' to OS clipboard")
        }
    }

    fun shareBlock(subject: String, body: String) {
        val launched = ShareSheetBridge.shareText(getApplication(), subject, body)
        if (!launched) {
            copyBlock(subject, body)
            transientState.update { it.copy(toastBanner = "No share target available — copied '$subject' to clipboard") }
        }
    }

    fun deleteSnapshot(id: String) {
        viewModelScope.launch {
            repo.deleteSnapshot(id)
            transientState.update { it.copy(activeDiff = null, toastBanner = "Deleted NAT snapshot $id") }
        }
    }

    fun deleteSquawk(id: Long) {
        viewModelScope.launch {
            repo.deleteSquawk(id)
            transientState.update { it.copy(toastBanner = "Deleted squawk message") }
        }
    }

    fun deleteSkill(skillId: String) {
        viewModelScope.launch {
            repo.deleteSkill(skillId)
            transientState.update { it.copy(toastBanner = "Deleted skill '$skillId'") }
        }
    }

    fun deleteDoc(docName: String) {
        if (docName == HidefilesPolicyEngine.CANONICAL_FILENAME) {
            transientState.update { it.copy(toastBanner = "/.hidefiles policy cannot be deleted directly.") }
            return
        }
        viewModelScope.launch {
            repo.deleteDoc(docName)
            val fallbackDoc = uiState.value.docs.firstOrNull { it.docName != docName }?.docName ?: "ROADMAP.md"
            transientState.update {
                it.copy(
                    selectedDocName = if (it.selectedDocName == docName) fallbackDoc else it.selectedDocName,
                    toastBanner = "Deleted $docName from vault & vector index"
                )
            }
        }
    }

    fun deleteEvent(eventId: String) {
        repo.eventBus.removeEvent(eventId)
        transientState.update { it.copy(toastBanner = "Removed event card") }
    }

    fun dismissAiResponse() {
        transientState.update { it.copy(lastAiResponse = null) }
    }

    fun stopAllAudio() {
        voiceController.stopAllAudio()
        transientState.update { it.copy(toastBanner = "All audio stopped cleanly") }
    }

    fun toggleRogerBeep() {
        val next = !transientState.value.rogerBeepEnabled
        transientState.update { it.copy(rogerBeepEnabled = next) }
        if (next) voiceController.playRogerBeep(true)
    }

    fun toggleTts() {
        val next = !transientState.value.ttsEnabled
        if (!next) voiceController.stopAllAudio()
        transientState.update { it.copy(ttsEnabled = next) }
    }

    fun refreshOsTelemetry() {
        val clip = clipboardBridge.readDetailed()
        transientState.update {
            it.copy(
                osAudioProfile = voiceController.getOsAudioProfileLabel(),
                notificationGranted = notificationBridge.hasPermission(),
                hasLocationPermission = geoEngine.hasLocationPermission(),
                clipboardPreview = clip.text?.take(120) ?: it.clipboardPreview
            )
        }
    }

    fun sendTestNotification() {
        val persona = prefsStore.settings.value.voicePersona
        notificationBridge.postSquawkOrSyncNotification(
            "MEBOARD ${persona.displayName} • Shelf Alert",
            "System Event Bus active • ${uiState.value.docs.size} docs indexed (${repo.vectorIndex.size()} vectors)."
        )
        transientState.update { it.copy(toastBanner = "Dispatched OS Notification") }
    }

    fun setPalette(preset: DynaPalettePreset) {
        prefsStore.setPalette(preset)
        repo.eventBus.emit("ui.palette", "theme-engine", "Switched field palette to ${preset.label}")
    }

    fun setBacksplashMode(mode: BacksplashMode) {
        prefsStore.setBacksplash(mode)
        transientState.update { it.copy(toastBanner = "Backsplash -> ${mode.label}") }
        repo.eventBus.emit("ui.backsplash", "theme-engine", "Switched backsplash to ${mode.label}")
    }

    fun importCustomBacksplash(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val dest = File(getApplication<Application>().filesDir, "custom_backsplash.img")
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (dest.exists() && dest.length() > 0L) dest.absolutePath else ""
                }.getOrDefault("")
            }
            if (savedPath.isNotBlank()) {
                prefsStore.setBacksplash(BacksplashMode.CUSTOM_PHOTO, savedPath)
                transientState.update { it.copy(toastBanner = "Loaded custom mobile backsplash") }
                repo.eventBus.emit("ui.backsplash", "photo-picker", "Updated custom operator backsplash")
            } else {
                transientState.update { it.copy(toastBanner = "Could not read selected backsplash image") }
            }
        }
    }

    fun clearCustomBacksplash() {
        runCatching { File(getApplication<Application>().filesDir, "custom_backsplash.img").delete() }
        prefsStore.setBacksplash(BacksplashMode.LIVE_TELEMETRY, "")
        transientState.update { it.copy(toastBanner = "Reset backsplash to Live Telemetry") }
    }

    fun setAnimationTier(tier: AnimationTier) {
        prefsStore.setAnimationTier(tier)
        transientState.update { it.copy(toastBanner = "Animation tier: ${tier.label}") }
    }

    fun setPoofSpeed(multiplier: Float) {
        prefsStore.setPoofSpeed(multiplier)
    }

    fun setAutoCalmOnFrustration(enabled: Boolean) {
        prefsStore.setAutoCalmOnFrustration(enabled)
        transientState.update {
            it.copy(
                toastBanner = if (enabled) {
                    "Auto-Calm enabled: animations dial back under stress or fast flicks"
                } else {
                    "Auto-Calm disabled"
                }
            )
        }
    }

    fun saveRingPosition(xFraction: Float, yFraction: Float) {
        prefsStore.saveRingPosition(xFraction, yFraction)
    }

    fun setRingExpanded(expanded: Boolean) {
        transientState.update { it.copy(isRingExpanded = expanded) }
    }

    fun dismissForgedRing() {
        transientState.update {
            it.copy(
                isRingVisible = false,
                isRingExpanded = false,
                toastBanner = "Ring stowed. Clap/whistle (when armed) or tap RING to recall at last spot."
            )
        }
    }

    fun summonForgedRing(reason: String = "Recalled at last position") {
        voiceController.triggerSubtleHaptic()
        transientState.update {
            it.copy(
                isRingVisible = true,
                isRingExpanded = true,
                toastBanner = "Forged Ring: $reason"
            )
        }
        repo.eventBus.emit("ring.summon", "forged-ring", reason, moodHint = PetRockMood.THINKING)
    }

    fun setHandsFreeRingArmed(armed: Boolean) {
        prefsStore.setHandsFreeArmed(armed)
        if (armed) {
            if (acousticRingTrigger.hasRecordPermission()) {
                acousticRingTrigger.start()
                transientState.update { it.copy(toastBanner = "Hands-free Clap / Whistle / Snap listener ARMED") }
            } else {
                transientState.update { it.copy(toastBanner = "Grant Microphone permission to arm hands-free trigger") }
            }
        } else {
            acousticRingTrigger.stop()
            transientState.update { it.copy(toastBanner = "Hands-free acoustic trigger disarmed") }
        }
    }

    private fun notifyAndUpdateWidget(title: String, body: String) {
        notificationBridge.postSquawkOrSyncNotification(title, body)
        PetRockWidgetProvider.pushStatus(getApplication(), "$title: $body")
    }

    override fun onCleared() {
        super.onCleared()
        proximityMonitor.stop()
        geoEngine.stopOrientationSensors()
        acousticRingTrigger.stop()
        connectivityObserver.unregister()
        voiceController.shutdown()
    }
}
