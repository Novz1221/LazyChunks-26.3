package net.rizen.lazy_chunks;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.rizen.lazy_chunks.config.LazyChunksConfig;
import net.rizen.lazy_chunks.util.PacketRunnable;
import net.rizen.lazy_chunks.util.BudgetPolicy;

import java.util.Queue;

public class LazyChunkLoading {

    private static final double MIN_WEIGHT_THRESHOLD = 5.0;
    private static final double WEIGHT_CHUNK_WITH_LIGHT = 1.0;
    private static final double WEIGHT_LIGHT_UPDATE = 0.2;
    private static final double WEIGHT_FORGET_CHUNK = 2.6;
    private static final double FPS_SMOOTHING_FACTOR = 0.1;
    private static double smoothedFps = 60.0;
    private static final int FRAME_TIME_HISTORY_SIZE = 30;
    private static final double[] frameTimeHistory = new double[FRAME_TIME_HISTORY_SIZE];
    private static int frameTimeHistoryIndex = 0;
    private static int frameTimeSamples = 0;
    private static double averageFrameTime = 16.67;
    private static double frameTimeVariance = 0.0;
    private static int previousQueueDepth = 0;
    private static double queueGrowthRate = 0.0;
    private static double lastProcessingTimeMs = 0.0;
    private static int lastPendingTasks = 0;
    private static double lastWeight = 0;
    private static int lastFps = 0;
    private static double lastBudget = 0;
    private static int lastProcessed = 0;
    private static boolean lastThrottled = false;

    public static int getLastPendingTasks() { return lastPendingTasks; }
    public static double getLastWeight() { return lastWeight; }
    public static int getLastFps() { return lastFps; }
    public static double getLastBudget() { return lastBudget; }
    public static int getLastProcessed() { return lastProcessed; }
    public static boolean wasThrottled() { return lastThrottled; }
    public static double getSmoothedFps() { return smoothedFps; }
    public static double getFrameTimeVariance() { return frameTimeVariance; }
    public static double getQueueGrowthRate() { return queueGrowthRate; }
    public static double getLastProcessingTimeMs() { return lastProcessingTimeMs; }

    private static double updateAndGetSmoothedFps() {
        int instantFps = Math.max(Minecraft.getInstance().getFps(), 1);
        smoothedFps = smoothedFps * (1.0 - FPS_SMOOTHING_FACTOR) + instantFps * FPS_SMOOTHING_FACTOR;
        return smoothedFps;
    }

    public static void recordFrameTime(double frameTimeMs) {
        if (!Double.isFinite(frameTimeMs) || frameTimeMs < 0) return;
        frameTimeHistory[frameTimeHistoryIndex] = frameTimeMs;
        frameTimeHistoryIndex = (frameTimeHistoryIndex + 1) % FRAME_TIME_HISTORY_SIZE;
        frameTimeSamples = Math.min(FRAME_TIME_HISTORY_SIZE, frameTimeSamples + 1);

        double sum = 0;
        double sumSq = 0;
        for (double t : frameTimeHistory) {
            sum += t;
            sumSq += t * t;
        }
        averageFrameTime = sum / frameTimeSamples;
        frameTimeVariance = Math.max(0, (sumSq / frameTimeSamples) - (averageFrameTime * averageFrameTime));
    }

    public static void recordProcessingTime(double timeMs) {
        lastProcessingTimeMs = timeMs;
    }

    public static void recordProcessed(int count) { lastProcessed = count; }

    public static void resetDiagnostics() {
        lastPendingTasks = 0;
        lastWeight = 0;
        lastBudget = 0;
        lastProcessed = 0;
        lastProcessingTimeMs = 0;
        lastThrottled = false;
    }

    private static void updateQueueMetrics(int currentDepth) {
        queueGrowthRate = queueGrowthRate * 0.8 + (currentDepth - previousQueueDepth) * 0.2;
        previousQueueDepth = currentDepth;
    }

    private static double getStabilityMultiplier() {
        if (averageFrameTime <= 0) return 1.0;
        double stabilityFactor = 1.0 / (1.0 + Math.sqrt(Math.max(0, frameTimeVariance)) / averageFrameTime);
        return Math.max(0.5, Math.min(1.0, stabilityFactor));
    }

    private static double getQueueGrowthMultiplier() {
        if (queueGrowthRate > 10) {
            return 0.5;
        } else if (queueGrowthRate > 5) {
            return 0.7;
        } else if (queueGrowthRate < -5) {
            return 1.2;
        }
        return 1.0;
    }

    public static long getMaxProcessingTimeNanos() {
        LazyChunksConfig config = LazyChunksConfig.getInstance();
        double targetFrameTimeMs = 1000.0 / Math.max(config.targetFps, 1);
        double maxTimeMs = targetFrameTimeMs * (config.maxFrameTimePercent / 100.0);
        return (long) (maxTimeMs * 1_000_000);
    }

    public static int getTaskCount(Queue<? extends Runnable> pendingTasks) {
        LazyChunksConfig config = LazyChunksConfig.getInstance();
        resetDiagnostics();

        if (!config.lazyChunkLoadingEnabled) {
            lastThrottled = false;
            return Integer.MAX_VALUE;
        }

        if (pendingTasks.isEmpty()) {
            lastPendingTasks = 0;
            lastWeight = 0;
            lastThrottled = false;
            return 0;
        }

        Runnable[] tasks = pendingTasks.toArray(new Runnable[0]);
        double[] weights = new double[tasks.length];
        for (int i = 0; i < tasks.length; i++) weights[i] = getChunkUpdateWeight(tasks[i]);
        if (!BudgetPolicy.chunkOnly(weights)) {
            // Never reorder packets or apply a chunk time cap to unrelated work.
            lastPendingTasks = tasks.length;
            return Integer.MAX_VALUE;
        }
        double totalWeight = getTotalChunkWeight(tasks);
        int taskCount = tasks.length;

        double fps = updateAndGetSmoothedFps();
        int instantFps = Minecraft.getInstance().getFps();

        updateQueueMetrics(taskCount);

        lastPendingTasks = taskCount;
        lastWeight = totalWeight;
        lastFps = instantFps;

        if (totalWeight < MIN_WEIGHT_THRESHOLD) {
            lastThrottled = false;
            lastBudget = totalWeight;
            return Integer.MAX_VALUE;
        }

        if (fps >= config.fpsThreshold) {
            lastThrottled = false;
            lastBudget = totalWeight;
            return Integer.MAX_VALUE;
        }

        double maxWeight = BudgetPolicy.budget(config.baseWeightPerFrame, fps, config.targetFps,
                config.minimumBudget,
                config.proactiveThrottling ? getStabilityMultiplier() : 1,
                config.proactiveThrottling ? getQueueGrowthMultiplier() : 1,
                config.teleportProtection ? TeleportDetector.getBudgetMultiplier() : 1);

        int limit = BudgetPolicy.count(weights, maxWeight);

        lastThrottled = true;
        lastBudget = maxWeight;

        return limit;
    }

    public static boolean isChunkTask(Runnable task) {
        return getChunkUpdateWeight(task) > 0;
    }

    private static double getTotalChunkWeight(Runnable[] tasks) {
        double weight = 0.0;

        for (Runnable task : tasks) {
            weight += getChunkUpdateWeight(task);
        }

        return weight;
    }

    private static double getChunkUpdateWeight(Runnable task) {
        if (task instanceof PacketRunnable packetRunnable) {
            Packet<?> packet = packetRunnable.getPacket();

            if (packet instanceof ClientboundLevelChunkWithLightPacket) {
                return WEIGHT_CHUNK_WITH_LIGHT;
            }

            if (packet instanceof ClientboundLightUpdatePacket) {
                return WEIGHT_LIGHT_UPDATE;
            }

            if (packet instanceof ClientboundForgetLevelChunkPacket) {
                return WEIGHT_FORGET_CHUNK;
            }
        }

        return 0.0;
    }
}
