# ROADMAP.md — Dyna & Pet Rock 2027

## Completed
- [x] Event-driven `SystemEventBus` (bounded 50-event ring buffer, zero wake-locks)
- [x] Room offline cache + `TinyVectorIndex` (128-dim signed hashing, zero ML binary bloat)
- [x] `DynaHelperAgent` pre-flight verification (empty wipe, secret scan, destructive rclone guard)
- [x] NAT Intent Snapshots, diffs, and natural-language rollback
- [x] Cartographer Squawk Box, `rumors.md` logger, Custom Skill Forge, and CI/CD test suite
- [x] OS Surface hooks: Quick Settings Tile, Home Widget, Share Sheet, Clipboard, Notifications, Voice PTT

## Next / Mikey Dependencies
- [ ] Optional: Enable Firebase in AI Studio to swap `LocalPlaceholderAiOrchestrator` for live `gemini-3.8-flash` via Firebase AI Logic and multi-device Firestore sync
- [ ] Termux `rclone bisync` daemon pairing on Moto device (`termux-moto` remote)
