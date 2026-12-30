# LazyChunks — Minecraft 26.3 Fabric Port

Unofficial port of [rizen211/lazychunks-fabric](https://github.com/rizen211/lazychunks-fabric) to **Minecraft 26.3 (Fabric, Java 25)**.

Reduces stutters by spreading chunk loading across multiple frames with an adaptive, FPS-based processing budget.

## 3.0.2 correctness fixes

- Disabling `lazyChunkLoadingEnabled` now runs vanilla task processing, without a hidden time limit.
- High-FPS, low-load, empty, and mixed queues also use vanilla processing. Chunk budgets are used only for snapshots containing exclusively recognized chunk tasks. Unrelated work is never deliberately reordered to jump a chunk backlog; this safety tradeoff reduces throttling effectiveness when queues are mixed. Concurrent arrivals are rechecked at the head, but work behind already deferred chunks may still wait until the next drain.
- Teleport recovery is applied **after** the normal minimum budget, so default settings no longer cancel the recovery reduction. At least one task is allowed even if it is heavier than the budget; the time cap is cooperative, not a hard bound on one expensive packet.
- Malformed JSON falls back to defaults without replacing the malformed file. Numeric settings are validated, including non-finite numbers and zero/negative FPS targets.
- Frame-time statistics no longer include unfilled history entries as zero-duration frames. Teleport cooldown resets when leaving a world. Processed-task diagnostics count completed tasks, not planned tasks.

**Limitations:** packet scheduling still uses the port's event-loop redirection. These changes do not prove equivalence to vanilla packet batching, connection transitions, or all other task-drain paths. The so-called per-frame limits are per `runAllTasks` invocation; teleport cooldown is likewise counted in invocations, not guaranteed rendered frames. Build/unit-test success is not an in-game or performance guarantee. No phone build/game test is performed.

## What changed for 26.3

- **Toolchain:** Minecraft 26.3 ships unobfuscated, so Loom runs without mappings/remapping; Java 25, Gradle 9.7.1, Fabric Loader 0.19.5, Mixin compatibility level `JAVA_25`.
- **Packet scheduling:** `PacketUtils.ensureRunningOnSameThread` no longer posts runnables to `BlockableEventLoop`; in 26.3 packets are queued in `PacketProcessor.packetsToBeHandled`. `PacketProcessorMixin` redirects client packet scheduling back onto Minecraft's event loop as `PacketRunnable`, preserving the original weighted chunk throttling.
- **F3 debug overlay:** `DebugScreenOverlay.getSystemInformation` was replaced by 26.3's modular debug entries. `LazyChunksDebugEntry` is registered through `DebugScreenEntries` and enabled by default via `DebugScreenEntryList`.
- **Dimension key:** `Level.dimension()` now returns `ResourceKey<Level>`; `identifier()` is used for teleport detection.

## Build

Everything builds on GitHub Actions (JDK 25 + Gradle wrapper):

```bash
./gradlew build
```

Artifacts: `build/libs/lazy_chunks-*.jar` (also available from the Actions run and GitHub Releases).

For this update use the latest successful Actions artifact, then install `lazy_chunks-3.0.2+mc26.3.jar`, not the sources JAR. Older releases may not contain these fixes. GitHub runs unit tests for budget/queue policy and configuration validation; these do not launch Minecraft or verify runtime mixin application.

## Config

Generated at `config/lazy_chunks.json` with the same options as the original mod (`lazyChunkLoadingEnabled`, `targetFps`, `fpsThreshold`, `baseWeightPerFrame`, `maxFrameTimePercent`, `proactiveThrottling`, `teleportProtection`, `minimumBudget`).

## Credits & License

- Original mod by **rizen211** — https://github.com/rizen211/lazychunks-fabric
- Licensed under **LGPL-3.0** (see [LICENSE](LICENSE)).
