package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiActionIntent
import com.example.ai.LocalPlaceholderAiOrchestrator
import com.example.core.bus.PetRockFace
import com.example.core.bus.PetRockMood
import com.example.core.bus.SystemEventBus
import com.example.core.helper.AuditSeverity
import com.example.core.helper.DynaHelperAgent
import com.example.core.settings.AnimationTier
import com.example.core.settings.DynaPalettePreset
import com.example.core.settings.DynaPreferencesStore
import com.example.core.snapshot.NatSnapshotEngine
import com.example.core.vector.TinyVectorIndex
import com.example.data.local.DocEntity
import com.example.data.local.NatSnapshotEntity
import com.example.system.AcousticRingTrigger
import com.example.system.ClipboardBridge
import com.example.system.RingTriggerKind
import com.example.ui.components.computeSwarmPulseTelemetry
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.math.sin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Automated JVM/Robolectric unit tests verifying Dyna's lightweight core engines:
 * - [TinyVectorIndex] sub-millisecond similarity ranking & 512B binary BLOB round-trip
 * - [DynaHelperAgent] pre-flight secret/rclone blocks, post-sync SHA-256 parity checks,
 *   expression sensing, and Angry Reviewer audit
 * - [NatSnapshotEngine] serialization, diff computation, and NL rollback matching
 * - [SystemEventBus] bounded ring buffer & mood reactivity
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DynaCoreEnginesTest {

    @Test
    fun `vector index retrieves relevant doc and round-trips 512-byte binary blobs`() {
        val index = TinyVectorIndex()
        val entry = index.upsert("ROADMAP.md", "DOC", "ROADMAP.md", "Rclone bisync multi-device swarm and Mikey dependencies")
        index.upsert("rumors.md", "SQUAWK", "rumors.md", "Cartographer walkie talkie squawk box telemetry")

        val hits = index.search("rclone swarm mikey")
        assertTrue(hits.isNotEmpty())
        assertEquals("ROADMAP.md", hits.first().id)

        val encoded = TinyVectorIndex.encodeVectorToBytes(entry.vector)
        assertEquals(TinyVectorIndex.DIMENSIONS * 4, encoded.size)
        val decoded = TinyVectorIndex.decodeBytesToVector(encoded)
        assertArrayEquals(entry.vector, decoded, 1e-6f)
    }

    @Test
    fun `helper blocks secret leaks and destructive rclone commands`() {
        val helper = DynaHelperAgent(TinyVectorIndex())

        val secretCheck = helper.verifyDocMutation(
            docName = "QRD.md",
            previousContent = "# QRD",
            proposedContent = "key=AIzaSyDummySecretValue12345678901234567"
        )
        assertFalse(secretCheck.approved)
        assertTrue(secretCheck.findings.any { it.severity == AuditSeverity.BLOCK })

        val rcloneCheck = helper.verifyRclonePlan("rclone purge gdrive:ModMind")
        assertFalse(rcloneCheck.approved)
    }

    @Test
    fun `helper post-sync double check passes on parity and blocks hash drift or missing file`() {
        val tempDir = createTempDirectory("dyna_sync_test").toFile()
        try {
            val helper = DynaHelperAgent(TinyVectorIndex())
            val docs = listOf(
                DocEntity("ROADMAP.md", "CORE", "# Roadmap\n- Mikey Handoff ready", helper.shortHash("# Roadmap\n- Mikey Handoff ready"), 1, false),
                DocEntity("QRD.md", "HANDOFF", "# QRD\n- Mikey deps intact", helper.shortHash("# QRD\n- Mikey deps intact"), 1, false)
            )
            docs.forEach { File(tempDir, it.docName).writeText(it.content, Charsets.UTF_8) }

            val passReport = helper.verifyPostSyncIntegrity(docs, tempDir, vectorChunkCount = 2)
            assertTrue(passReport.approved)
            assertTrue(passReport.findings.any { it.code == "POST_SYNC_VERIFIED" })

            // Corrupt disk mirror copy -> must fail SHA-256 post-sync parity check
            File(tempDir, "QRD.md").writeText("# QRD\n- CORRUPTED WRITE", Charsets.UTF_8)
            val driftReport = helper.verifyPostSyncIntegrity(docs, tempDir, vectorChunkCount = 2)
            assertFalse(driftReport.approved)
            assertTrue(driftReport.findings.any { it.code == "POST_SYNC_HASH_MISMATCH" })

            // Delete file -> must fail missing file check
            File(tempDir, "ROADMAP.md").delete()
            val missingReport = helper.verifyPostSyncIntegrity(docs, tempDir, vectorChunkCount = 2)
            assertFalse(missingReport.approved)
            assertTrue(missingReport.findings.any { it.code == "POST_SYNC_MISSING_FILE" })
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `helper senses operator mood expressions and angry reviewer catches TODOs`() {
        val helper = DynaHelperAgent(TinyVectorIndex())

        assertEquals(PetRockFace.DROOPY_POOPY_PANTS, helper.detectUserExpression("wtf why is sync broken", currentHourOfDay = 14))
        assertEquals(PetRockFace.TIRED_UNKEMPT, helper.detectUserExpression("im exhausted man", currentHourOfDay = 14))
        assertEquals(PetRockFace.SMILEY_LOCKED_IN, helper.detectUserExpression("booyah nailed the sync", currentHourOfDay = 14))
        assertEquals(PetRockFace.POKER_CALM, helper.detectUserExpression("status check", currentHourOfDay = 14))

        val dirtyTodoDocs = listOf(
            DocEntity("MRD.txt", "HANDOFF", "TODO finish section", "h1", 1, isDirty = true)
        )
        val review = helper.runAngryReviewerAudit(dirtyTodoDocs)
        assertTrue(review.findings.any { it.code == "REVIEWER_NO_TODOS" })
        assertTrue(review.findings.any { it.code == "REVIEWER_DIRTY" })
    }

    @Test
    fun `nat snapshot engine serializes diffs and resolves rollback intent`() {
        val index = TinyVectorIndex()
        val engine = NatSnapshotEngine(index)
        val baselineDocs = listOf(
            DocEntity("ROADMAP.md", "CORE", "# Roadmap\n- Step 1", "h1", 1, false)
        )
        val bundle = engine.serializeBundle(baselineDocs)
        val snap = NatSnapshotEntity(
            id = "nat-01",
            intentTag = "Clean baseline before rclone refactor",
            authorAgent = "mikey",
            docCount = 1,
            payloadJson = bundle
        )
        index.upsert(snap.id, "SNAPSHOT", snap.intentTag, snap.intentTag)

        val mutatedDocs = listOf(
            DocEntity("ROADMAP.md", "CORE", "# Roadmap\n- Step 1\n- Step 2", "h2", 2, true)
        )
        val diff = engine.computeDiff(snap, mutatedDocs)
        assertEquals(1, diff.addedLines)
        assertTrue(diff.changedFiles.contains("ROADMAP.md"))

        val candidate = engine.resolveIntentRollback("rollback to before rclone refactor", listOf(snap))
        assertNotNull(candidate)
        assertEquals("nat-01", candidate?.snapshot?.id)
    }

    @Test
    fun `system event bus caps ring buffer and updates pet mood`() {
        val bus = SystemEventBus()
        repeat(65) { i ->
            bus.emit("doc.sync", "dyna", "Event $i", moodHint = PetRockMood.SYNCING)
        }
        assertEquals(50, bus.recentEvents.value.size)
        assertEquals(PetRockMood.SYNCING, bus.petMood.value)
        bus.settleMood()
        assertEquals(PetRockMood.CALM, bus.petMood.value)
    }

    @Test
    fun `preferences store saves worksite palette, animation tier, and last-known ring spot`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = DynaPreferencesStore(ctx)
        store.setPalette(DynaPalettePreset.WORKSITE_TIMBER)
        store.setAnimationTier(AnimationTier.LOW_RESOURCE)
        store.setPoofSpeed(1.9f)
        store.saveRingPosition(0.31f, 0.44f)

        val reloaded = DynaPreferencesStore(ctx).settings.value
        assertEquals(DynaPalettePreset.WORKSITE_TIMBER, reloaded.palettePreset)
        assertEquals(AnimationTier.LOW_RESOURCE, reloaded.animationTier)
        assertEquals(1.9f, reloaded.poofSpeedMultiplier, 0.01f)
        assertEquals(0.31f, reloaded.ringLastXFraction, 0.01f)
        assertEquals(0.44f, reloaded.ringLastYFraction, 0.01f)
    }

    @Test
    fun `acoustic detector distinguishes clap impulse, whistle tone, and quiet room`() {
        // 1. Quiet ambient noise should not trigger
        val quiet = ShortArray(512) { ((it % 7) * 20).toShort() }
        val (quietHit, _) = AcousticRingTrigger.analyzePcmFrame(quiet, noiseFloorRms = 180.0, consecutiveWhistleFrames = 0)
        assertEquals(null, quietHit)

        // 2. Sharp clap/snap impulse with high crest factor
        val clap = ShortArray(512) { idx -> if (idx in 20..30) 14000.toShort() else 60.toShort() }
        val (clapHit, _) = AcousticRingTrigger.analyzePcmFrame(clap, noiseFloorRms = 180.0, consecutiveWhistleFrames = 0)
        assertEquals(RingTriggerKind.CLAP_OR_SNAP, clapHit)

        // 3. Sustained ~2kHz whistle tone across 3 consecutive frames
        val whistleFrame = ShortArray(512) { idx ->
            (3200.0 * sin(2.0 * Math.PI * 2000.0 * idx / 8000.0)).toInt().toShort()
        }
        val (f1, s1) = AcousticRingTrigger.analyzePcmFrame(whistleFrame, noiseFloorRms = 180.0, consecutiveWhistleFrames = 0)
        assertEquals(null, f1)
        val (f2, s2) = AcousticRingTrigger.analyzePcmFrame(whistleFrame, noiseFloorRms = 180.0, consecutiveWhistleFrames = s1)
        assertEquals(null, f2)
        val (f3, _) = AcousticRingTrigger.analyzePcmFrame(whistleFrame, noiseFloorRms = 180.0, consecutiveWhistleFrames = s2)
        assertEquals(RingTriggerKind.WHISTLE, f3)
    }

    @Test
    fun `swarm pulse telemetry computes higher bpm and lower health under alerts`() {
        val nominal = computeSwarmPulseTelemetry(4, 4, 0, 5, helperApproved = true, isOnline = true)
        val stressed = computeSwarmPulseTelemetry(1, 4, 4, 24, helperApproved = false, isOnline = false)
        assertTrue(nominal.healthPercent > stressed.healthPercent)
        assertTrue(stressed.bpm > nominal.bpm)
        assertEquals("NOMINAL", nominal.healthLabel)
        assertEquals("ALERT", stressed.healthLabel)
    }

    @Test
    fun `autoCalmOnFrustration and calm default speed persist in preferences store`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val freshPrefs = ctx.getSharedPreferences("dyna_visual_prefs", Context.MODE_PRIVATE)
        freshPrefs.edit().clear().commit()

        val store = DynaPreferencesStore(ctx)
        assertEquals(0.78f, store.settings.value.poofSpeedMultiplier, 0.01f)
        assertTrue(store.settings.value.autoCalmOnFrustration)

        store.setAutoCalmOnFrustration(false)
        assertFalse(DynaPreferencesStore(ctx).settings.value.autoCalmOnFrustration)
    }

    @Test
    fun `ai orchestrator routes reply and draft prompts to DraftMessage intent`() = runBlocking {
        val index = TinyVectorIndex()
        val helper = DynaHelperAgent(index)
        val ai = LocalPlaceholderAiOrchestrator(index, helper)
        val resp = ai.interpretNaturalCommand("draft a reply saying I will be there in 10 min", emptyList(), emptyList())
        assertTrue(resp.recommendedAction is AiActionIntent.DraftMessage)
        assertTrue(resp.isPlaceholderSample)
    }

    @Test
    fun `system event bus removes individual events by id and clipboard bridge reads pasted text`() {
        val bus = SystemEventBus()
        val e1 = bus.emit("t1", "node1", "First event")
        val e2 = bus.emit("t2", "node2", "Second event")
        assertEquals(2, bus.recentEvents.value.size)

        bus.removeEvent(e1.id)
        assertEquals(1, bus.recentEvents.value.size)
        assertEquals(e2.id, bus.recentEvents.value.first().id)

        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val cb = ClipboardBridge(ctx)
        cb.copyText("test-label", "Copied payload line")
        val read = cb.readDetailed()
        assertEquals("Copied payload line", read.text)
        assertFalse(read.isEmpty)
    }

    @Test
    fun `preferences store defaults to MEBOARD Tan and persists Aether and Aethra personas`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val freshPrefs = ctx.getSharedPreferences("dyna_visual_prefs", Context.MODE_PRIVATE)
        freshPrefs.edit().clear().commit()

        val store = DynaPreferencesStore(ctx)
        assertEquals(DynaPalettePreset.MEBOARD_TAN, store.settings.value.palettePreset)
        assertEquals(com.example.core.settings.VoicePersona.AETHER, store.settings.value.voicePersona)

        store.setVoicePersona(com.example.core.settings.VoicePersona.AETHRA)
        assertEquals(com.example.core.settings.VoicePersona.AETHRA, DynaPreferencesStore(ctx).settings.value.voicePersona)
    }

    @Test
    fun `hidefiles policy strictly respects character casing and non-destructive overwrite check`() {
        val samplePolicyText = """
            |# /.hidefiles policy
            |hide: crypt
            |privilege: crypt -> SEALED
            |privilege: MRD.txt -> READ_ONLY
            |wormhole: Crypt -> mega:MEBOARD_Crypt
        """.trimMargin()

        val policy = com.example.core.helper.HidefilesPolicyEngine.parse(samplePolicyText)
        assertTrue(policy.isHidden("crypt"))
        assertFalse(policy.isHidden("Crypt"))
        assertFalse(policy.isHidden("CRYPT"))

        assertEquals(com.example.core.helper.HidePrivilege.SEALED, policy.privilegeFor("crypt"))
        assertEquals(com.example.core.helper.HidePrivilege.OPERATOR, policy.privilegeFor("Crypt"))
        assertEquals(com.example.core.helper.HidePrivilege.READ_ONLY, policy.privilegeFor("MRD.txt"))
        assertEquals("mega:MEBOARD_Crypt", policy.wormholes["Crypt"])

        // Non-destructive overwrite confirmation gate
        assertTrue(
            com.example.core.helper.HidefilesPolicyEngine.requiresOverwriteConfirmation(
                existingContent = "Existing local text",
                incomingContent = "New incoming text from remote",
                explicitPermissionGranted = false
            )
        )
        assertFalse(
            com.example.core.helper.HidefilesPolicyEngine.requiresOverwriteConfirmation(
                existingContent = "Identical text",
                incomingContent = "Identical text",
                explicitPermissionGranted = false
            )
        )
        assertFalse(
            com.example.core.helper.HidefilesPolicyEngine.requiresOverwriteConfirmation(
                existingContent = "Existing text",
                incomingContent = "New incoming text",
                explicitPermissionGranted = true
            )
        )
    }

    @Test
    fun `stegocodec encodes decodes and strips benign unicode watermarks`() {
        val visibleMarkdown = "# Mission Log\nEverything is operational."
        val secretTag = "AR-ANCHOR:lat=37.422,lng=-122.084;auth=mikey"

        val stamped = com.example.core.helper.StegoCodec.encodeWatermark(visibleMarkdown, secretTag)
        assertTrue(stamped.startsWith(visibleMarkdown))
        assertTrue(stamped.length > visibleMarkdown.length)

        val extracted = com.example.core.helper.StegoCodec.decodeWatermark(stamped)
        assertEquals(secretTag, extracted)

        val stripped = com.example.core.helper.StegoCodec.stripWatermark(stamped)
        assertEquals(visibleMarkdown, stripped)
        assertFalse(com.example.core.helper.StegoCodec.hasWatermark(stripped))
    }

    @Test
    fun `safety pin evaluation detects normal match and reversed duress with palindrome guard`() {
        val config = com.example.core.settings.DuressPinConfig(
            enabled = true,
            pin = "4826",
            recipient = "ops@example.com",
            alertMessage = "URGENT TEST"
        )
        assertEquals(com.example.core.settings.PinMatchResult.NORMAL_MATCH, DynaPreferencesStore.evaluatePinEntry(config, "4826"))
        assertEquals(com.example.core.settings.PinMatchResult.REVERSED_DURESS, DynaPreferencesStore.evaluatePinEntry(config, "6284"))
        assertEquals(com.example.core.settings.PinMatchResult.MISMATCH, DynaPreferencesStore.evaluatePinEntry(config, "1234"))

        // Palindrome guard: "1221" reversed is "1221" -> must return NORMAL_MATCH, not REVERSED_DURESS
        val palindromeConfig = config.copy(pin = "1221")
        assertEquals(com.example.core.settings.PinMatchResult.NORMAL_MATCH, DynaPreferencesStore.evaluatePinEntry(palindromeConfig, "1221"))

        // Disarmed guard
        val disarmed = config.copy(enabled = false)
        assertEquals(com.example.core.settings.PinMatchResult.NOT_ARMED, DynaPreferencesStore.evaluatePinEntry(disarmed, "6284"))
    }

    @Test
    fun `drive bridge parses rest json and wayback bridge parses snapshot availability`() {
        val driveJson = """
            {
              "files": [
                {
                  "id": "file-123",
                  "name": "MRD.txt",
                  "mimeType": "text/plain",
                  "modifiedTime": "2026-11-28T12:00:00Z",
                  "size": "4096"
                }
              ]
            }
        """.trimIndent()
        val parsedFiles = com.example.system.DriveBridge.parseFilesJson(driveJson)
        assertEquals(1, parsedFiles.size)
        assertEquals("MRD.txt", parsedFiles[0].name)
        assertEquals(4096L, parsedFiles[0].sizeBytes)

        val waybackJson = """
            {
              "archived_snapshots": {
                "closest": {
                  "available": true,
                  "url": "https://web.archive.org/web/20261128/https://example.com",
                  "timestamp": "20261128120000"
                }
              }
            }
        """.trimIndent()
        val waybackRes = com.example.system.WaybackBridge.parseAvailabilityJson("https://example.com", waybackJson)
        assertTrue(waybackRes.ok)
        assertEquals("20261128120000", waybackRes.timestamp)
    }

    @Test
    fun `whorl engine compiles polyglot snippets and evaluates seven thinking hats`() {
        val whorl = com.example.core.whorl.WhorlEngine()
        val res = whorl.compileAndTranslate("sync swarm nodes", "python")
        assertEquals("python", res.targetLang)
        assertTrue(res.compiledSnippet.contains("Python", ignoreCase = true))

        val hats = whorl.evaluateSevenThinkingHats("test context")
        assertEquals(7, hats.size)
        assertTrue(hats.any { it.hatColor == "White" })
        assertTrue(hats.any { it.hatColor == "Black" })
    }
}
