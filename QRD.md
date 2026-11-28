# QRD.md — Quick Rundown (Model & Operator Handoff)

## Codebase Map
- `core/bus/SystemEventBus.kt` — Bounded `MutableSharedFlow` + `PetRockMood`, `PetRockMode`, `PetRockFace` state
- `core/vector/TinyVectorIndex.kt` — 128-dim signed feature hashing + 512B BLOB serialization (`VectorChunkEntity`)
- `core/helper/DynaHelperAgent.kt` — Pre-sync gate, Post-sync SHA-256 disk parity double-check, Reviewer/Doctor audits, expression sensing
- `core/snapshot/NatSnapshotEngine.kt` — Intent-based JSON bundle snapshots, diffs, NL rollback
- `ai/AiOrchestrator.kt` — Single AI seam (`LocalPlaceholderAiOrchestrator` active while Firebase disabled)
- `data/local/*` & `data/DynaRepository.kt` — Room SQLite offline cache (`DynaDatabase` v2), disk mirror (`filesDir/dyna_sync`), SAF mirror, & sync audit ledger
- `system/*` — Quick Settings `DynaTileService`, `PetRockWidgetProvider`, `SafDirectoryBridge`, `WhoopieCushionSynth`, `ClipboardBridge`, `NotificationBridge`, `VoiceWalkieController`
- `ui/*` — `PetRockViewModel` + `SwitchboardScreen`, `DocsNatScreen`, `SquawkSwarmScreen`, `ForgeScreen`

## Meatsuit / Mikey Handoff Notes
- Keep `AiOrchestrator` as the sole entry point for AI calls so swapping in Firebase AI Logic later takes one class.
- Never add `READ_EXTERNAL_STORAGE`, `SYSTEM_ALERT_WINDOW`, or `BIND_NOTIFICATION_LISTENER_SERVICE` to keep Play Creator Program eligibility clean.
