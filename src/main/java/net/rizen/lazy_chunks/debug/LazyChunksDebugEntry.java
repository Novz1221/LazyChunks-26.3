package net.rizen.lazy_chunks.debug;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.rizen.lazy_chunks.LazyChunksMod;
import net.rizen.lazy_chunks.LazyChunkLoading;
import net.rizen.lazy_chunks.TeleportDetector;
import net.rizen.lazy_chunks.config.LazyChunksConfig;

/**
 * F3 debug entry for Minecraft 26.3's modular debug screen.
 */
public class LazyChunksDebugEntry implements DebugScreenEntry {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(LazyChunksMod.MOD_ID, "stats");

    private static final long UPDATE_INTERVAL_MS = 100;
    private static long lastUpdateTime = 0;
    private static int cachedPending = 0;
    private static double cachedWeight = 0;
    private static double cachedBudget = 0;
    private static double cachedSmoothedFps = 0;
    private static double cachedVariance = 0;
    private static double cachedProcessingTime = 0;
    private static double cachedQueueGrowth = 0;
    private static boolean cachedTeleportRecovery = false;

    @Override
    public void display(DebugScreenDisplayer displayer, Level level, LevelChunk clientChunk, LevelChunk serverChunk) {
        LazyChunksConfig config = LazyChunksConfig.getInstance();

        long now = System.currentTimeMillis();
        if (now - lastUpdateTime > UPDATE_INTERVAL_MS) {
            lastUpdateTime = now;
            cachedPending = LazyChunkLoading.getLastPendingTasks();
            cachedWeight = LazyChunkLoading.getLastWeight();
            cachedBudget = LazyChunkLoading.getLastBudget();
            cachedSmoothedFps = LazyChunkLoading.getSmoothedFps();
            cachedVariance = LazyChunkLoading.getFrameTimeVariance();
            cachedProcessingTime = LazyChunkLoading.getLastProcessingTimeMs();
            cachedQueueGrowth = LazyChunkLoading.getQueueGrowthRate();
            cachedTeleportRecovery = TeleportDetector.isTeleportRecovery();
        }

        displayer.addLine(ChatFormatting.YELLOW.toString() + ChatFormatting.BOLD + "LazyChunks " + LazyChunksMod.VERSION);

        if (config.lazyChunkLoadingEnabled) {
            displayer.addLine(String.format("Pending: %d | Weight: %.1f | Budget: %.1f",
                    cachedPending, cachedWeight, cachedBudget));

            displayer.addLine(String.format("Smoothed FPS: %.0f | Process: %.2fms | Var: %.1f",
                    cachedSmoothedFps, cachedProcessingTime, cachedVariance));

            StringBuilder status = new StringBuilder();
            if (LazyChunkLoading.wasThrottled()) {
                status.append(ChatFormatting.GREEN).append("Throttling");
            } else {
                status.append(ChatFormatting.GRAY).append("Idle");
            }

            if (cachedQueueGrowth > 5) {
                status.append(ChatFormatting.GOLD).append(" [Queue+]");
            }

            if (cachedTeleportRecovery) {
                status.append(ChatFormatting.RED).append(" [Teleport]");
            }

            displayer.addLine(status.toString());
        } else {
            displayer.addLine(ChatFormatting.GRAY + "Disabled");
        }
    }

    @Override
    public boolean isAllowed(boolean reduced) {
        return true;
    }
}
