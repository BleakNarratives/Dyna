package com.example.ui

import android.app.Application
import android.net.Uri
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
import com.example.core.helper.HelperVerificationReport
import com.example.core.settings.AnimationTier
import com.example.core.settings.DynaPalettePreset
import com.example.core.settings.DynaPreferencesStore
import com.example.core.settings.DynaVisualSettings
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
import com.example.system.HardwareProximityMonitor
import com.example.system.NotificationBridge
import com.example.system.PetRockWidgetProvider
import com.example.system.ShareSheetBridge
import com.example.system.VoiceWalkieController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Local UI state bundle for the Dyna & Pet Rock 2027 console.
 */
data class PetRockUiState(
    val isInitialized: Boolean = false,
    val isOnline: Boolean = false,
    val petMood: PetRockMood = PetRockMood.CALM,
    val petMode: PetRockMode = PetRockMode.SHERPA,
    val petFace: PetRockFace = PetRockFace.POKER_CALM,
    val rockStatusLine: String = "Standing watch • 0% idle bloat",
    val rockTapCount: Int = 0,
    val whoopieSquishPulse: Int = 0,
    val commandInput: String = "",
    val lastAiResponse: AiOrchestrationResponse? = null,
    val lastHelperReport: HelperVerificationReport? = null,
    val docs: List<DocEntity> = emptyList(),
    val selectedDocName: String = "ROADMAP.md",
    val vectorQuery: String = "",
    val vectorHits: List<VectorSearchHit> = emptyList(),
    val persistedVectorCount: Int = 0,
    val syncAudits: List<SyncAuditEntity> = emptyList(),
    val snapshots: List<NatSnapshotEntity> = emptyList(),
    val activeDiff: SnapshotDiffReport? = null,
    val pendingRollbackCandidate: NatRollbackCandidate? = null,
    val squawks: List<SquawkMessageEntity> = emptyList(),
    val activeChannel: String = "CARTOGRAPHER",
    val rcloneRemotes: List<RcloneRemoteEntity> = emptyList(),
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
    val isRingVisible: Boolean = true,
    val isRingExpanded: Boolean = false,
    val isHardwareNear: Boolean = false,
    val isAcousticListening: Boolean = false,
    val frustrationThrottled: Boolean = false
)

/**
 * Primary MVVM ViewModel wiring Room offline persistence, persistent SQLite vector DB,
 * [SystemEventBus], Pre+Post Sync Double-Check [DynaHelperAgent], [NatSnapshotEngine],
 * Sherpa SAF folder scouting, and Whoopie Cushion pressure-venting easter egg.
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

    private val transientState = MutableStateFlow(TransientUiState())
    private var lastTapTimestampMs = 0L
    private var rapidPokeStreak = 0

    private data class TransientUiState(
        val isInitialized: Boolean = false,
        val rockStatusLine: String = "Pet Rock 2027 awake • .whr runtime nominal",
        val rockTapCount: Int = 0,
        val whoopieSquishPulse: Int = 0,
        val commandInput: String = "",
        val lastAiResponse: AiOrchestrationResponse? = null,
        val lastHelperReport: HelperVerificationReport? = null,
        val selectedDocName: String = "ROADMAP.md",
        val vectorQuery: String = "",
        val vectorHits: List<VectorSearchHit> = emptyList(),
        val activeDiff: SnapshotDiffReport? = null,
        val pendingRollbackCandidate: NatRollbackCandidate? = null,
        val activeChannel: String = "CARTOGRAPHER",
        val rogerBeepEnabled: Boolean = true,
        val ttsEnabled: Boolean = false,
        val osAudioProfile: String = "NORMAL",
        val notificationGranted: Boolean = false,
        val clipboardPreview: String? = null,
        val toastBanner: String? = null,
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
        val acousticListening: Boolean
    )

    private val sensorAndVisualFlow = combine(
        prefsStore.settings,
        proximityMonitor.isNear,
        acousticRingTrigger.isListening
    ) { settings, hwNear, acoustic ->
        SensorAndVisualBundle(settings, hwNear, acoustic)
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
            selectedDocName = t.selectedDocName,
            vectorQuery = t.vectorQuery,
            vectorHits = t.vectorHits,
            persistedVectorCount = d.vectorCount,
            syncAudits = d.audits,
            snapshots = d.snaps,
            activeDiff = t.activeDiff,
            pendingRollbackCandidate = t.pendingRollbackCandidate,
            squawks = d.squawks,
            activeChannel = t.activeChannel,
            rcloneRemotes = d.remotes,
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
                    clipboardPreview = clip.text?.take(120)
                )
            }
            PetRockWidgetProvider.pushStatus(getApplication(), "Pet Rock ready • ${repo.vectorIndex.size()} vectors")
        }
    }

    fun updateCommandInput(text: String) {
        transientState.update { it.copy(commandInput = text) }
    }

    fun clearToast() {
        transientState.update { it.copy(toastBanner = null) }
    }

    /**
     * Poking Pet Rock cycles `Sherpa` -> `Angry Reviewer` -> `Doctor` -> `Onboard`,
     * and if poked rapidly 5+ times in frustration, automatically pops the Whoopie Cushion!
     */
    fun tapPetRock() {
        val now = System.currentTimeMillis()
        if (now - lastTapTimestampMs < 650L) {
            rapidPokeStreak++
        } else {
            rapidPokeStreak = 1
        }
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

    /**
     * Digital Whoopie Cushion easter egg: vents tension for tired or frustrated operators
     * with a synthesized low-frequency PCM sputter + squish animation + event bus ping.
     */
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

    /**
     * Cycles Pet Rock facial posture manually (`POKER_CALM` -> `SMILEY` -> `DROOPY` -> `TIRED`)
     * so the operator can inspect or tease the Sharpie rock directly.
     */
    fun cycleFacePreview() {
        val faces = PetRockFace.entries
        val next = faces[(uiState.value.petFace.ordinal + 1) % faces.size]
        repo.eventBus.setPetFace(next)
        transientState.update { it.copy(rockStatusLine = "Face -> ${next.name}") }
    }

    /**
     * Directly scouts the real on-device `filesDir/dyna_sync` vault without opening a file picker.
     */
    fun scanSherpaLocalVault() {
        viewModelScope.launch {
            val msg = repo.scanSherpaLocalVault()
            transientState.update {
                it.copy(
                    rockStatusLine = msg,
                    toastBanner = msg
                )
            }
            delay(1200)
            repo.eventBus.settleMood()
        }
    }

    /**
     * Opt-in external Android folder scouting via Storage Access Framework (`OpenDocumentTree`).
     */
    fun scanSherpaExternalSaf(treeUri: Uri?) {
        viewModelScope.launch {
            val msg = repo.scanSherpaExternalSafTree(treeUri)
            transientState.update {
                it.copy(
                    rockStatusLine = msg,
                    toastBanner = msg
                )
            }
            delay(1200)
            repo.eventBus.settleMood()
        }
    }

    /**
     * Executes a natural-language command through [AiOrchestrator], senses frustration/fatigue,
     * applies Helper verification, and triggers the resolved Dyna / NAT / Cartographer / CI action.
     */
    fun submitNaturalCommand(explicitInput: String? = null) {
        val raw = (explicitInput ?: transientState.value.commandInput).trim()
        if (raw.isEmpty()) return

        viewModelScope.launch {
            val response = repo.runAiCommand(raw)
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
                    notifyAndUpdateWidget("Dyna Doc Sync", report.summary)
                }
                is AiActionIntent.CreateSnapshot -> {
                    val snap = repo.createNatSnapshot(action.intentTag, "pet-rock-nl")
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
                    repo.sendSquawk(action.channel, "PET-ROCK-2027", action.message, appendToRumors = true)
                    voiceController.speakIfAllowed(action.message, transientState.value.ttsEnabled)
                    notifyAndUpdateWidget("Cartographer Squawk", "[${action.channel}] ${action.message}")
                }
                is AiActionIntent.DraftMessage -> {
                    transientState.update {
                        it.copy(toastBanner = "Message reply drafted — tap Share or hold card to Copy/Share")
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
                    transientState.update {
                        it.copy(
                            vectorQuery = action.query,
                            vectorHits = hits
                        )
                    }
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

    fun saveDocEdits(docName: String, content: String, createSnapshotFirst: Boolean) {
        viewModelScope.launch {
            val report = repo.saveDocWithHelperGate(
                docName = docName,
                newContent = content,
                createSnapshotIntent = if (createSnapshotFirst) "Manual edit checkpoint ($docName)" else null
            )
            transientState.update {
                it.copy(
                    lastHelperReport = report,
                    toastBanner = report.summary
                )
            }
        }
    }

    fun triggerDynamicSyncAll() {
        viewModelScope.launch {
            val report = repo.dynamicSyncAllDocs(uiState.value.isOnline)
            transientState.update {
                it.copy(
                    lastHelperReport = report,
                    toastBanner = report.summary
                )
            }
            notifyAndUpdateWidget("Dyna Sync", report.summary)
            delay(1400)
            repo.eventBus.settleMood()
        }
    }

    fun updateVectorSearch(query: String) {
        val hits = if (query.isBlank()) emptyList() else repo.searchVectors(query)
        transientState.update { it.copy(vectorQuery = query, vectorHits = hits) }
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
            voiceController.playRogerBeep(transientState.value.rogerBeepEnabled)
            repo.sendSquawk(transientState.value.activeChannel, "MIKEY-HANDHELD", message, appendToRumors)
            voiceController.speakIfAllowed(message, transientState.value.ttsEnabled)
            notifyAndUpdateWidget("Squawk [${transientState.value.activeChannel}]", message)
            delay(1200)
            repo.eventBus.settleMood()
        }
    }

    fun copyRclonePlan(remote: RcloneRemoteEntity) {
        val cmd = "rclone ${remote.syncMode} ${repo.diskMirrorDir.absolutePath} ${remote.remotePath} --resilient --verbose"
        val check = repo.helper.verifyRclonePlan(cmd)
        clipboardBridge.copyText("rclone-${remote.remoteName}", cmd)
        transientState.update {
            it.copy(
                lastHelperReport = check,
                clipboardPreview = cmd,
                toastBanner = "Copied rclone command (${remote.remoteName}) to OS clipboard"
            )
        }
        repo.eventBus.emit("rclone.clipboard", "rclone-bridge", "Copied $cmd")
    }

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
            transientState.update {
                it.copy(toastBanner = "Automated CI: $passed/${stages.size} stages PASSED")
            }
            notifyAndUpdateWidget("Dyna CI Pipeline", "$passed/${stages.size} verification gates passed")
        }
    }

    fun copyCiWorkflowToClipboard() {
        val yaml = """
            |name: dyna-pet-rock-ci
            |on: [push, workflow_dispatch]
            |jobs:
            |  verify-and-sync:
            |    runs-on: ubuntu-latest
            |    steps:
            |      - uses: actions/checkout@v4
            |      - name: Run Unit & Robolectric Tests
            |        run: gradle :app:testDebugUnitTest
            |      - name: Rclone Non-Destructive Dry Run
            |        run: rclone bisync ./docs gdrive:ModMind/DynaDocs --dry-run
        """.trimMargin()
        clipboardBridge.copyText("dyna-ci-yaml", yaml)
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
            transientState.update {
                it.copy(
                    clipboardPreview = result.note,
                    toastBanner = result.note
                )
            }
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
            it.copy(
                clipboardPreview = body.take(120),
                toastBanner = "Copied '$label' to OS clipboard"
            )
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
                clipboardPreview = clip.text?.take(120) ?: it.clipboardPreview
            )
        }
    }

    fun sendTestNotification() {
        notificationBridge.postSquawkOrSyncNotification(
            "Pet Rock 2027 • Shelf Alert",
            "System Event Bus active • ${uiState.value.docs.size} docs indexed (${repo.vectorIndex.size()} vectors)."
        )
        transientState.update { it.copy(toastBanner = "Dispatched OS Notification") }
    }

    fun setPalette(preset: DynaPalettePreset) {
        prefsStore.setPalette(preset)
        repo.eventBus.emit("ui.palette", "theme-engine", "Switched field palette to ${preset.label}")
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
        acousticRingTrigger.stop()
        connectivityObserver.unregister()
        voiceController.shutdown()
    }
}
