# LazyChunks — Minecraft 26.3 Fabric Port

Unofficial port of [rizen211/lazychunks-fabric](https://github.com/rizen211/lazychunks-fabric) to **Minecraft 26.3 (Fabric, Java 25)**.

Reduces stutters by spreading chunk loading across multiple frames with an adaptive, FPS-based processing budget.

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

## Config

Generated at `config/lazy_chunks.json` with the same options as the original mod (`lazyChunkLoadingEnabled`, `targetFps`, `fpsThreshold`, `baseWeightPerFrame`, `maxFrameTimePercent`, `proactiveThrottling`, `teleportProtection`, `minimumBudget`).

## Credits & License

- Original mod by **rizen211** — https://github.com/rizen211/lazychunks-fabric
- Licensed under **LGPL-3.0** (see [LICENSE](LICENSE)).
