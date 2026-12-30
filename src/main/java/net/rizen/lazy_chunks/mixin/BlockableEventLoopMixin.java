package net.rizen.lazy_chunks.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.util.thread.BlockableEventLoop;
import net.rizen.lazy_chunks.mixin.accessor.IBlockableEventLoopAccessor;
import net.rizen.lazy_chunks.LazyChunkLoading;
import net.rizen.lazy_chunks.TeleportDetector;
import net.rizen.lazy_chunks.config.LazyChunksConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockableEventLoop.class)
public abstract class BlockableEventLoopMixin {

    private static long lastFrameStartTime = 0;

    @Inject(method = "runAllTasks", at = @At("HEAD"), cancellable = true)
    private void lazychunks$throttleChunkLoading(CallbackInfo ci) {
        BlockableEventLoop<?> self = (BlockableEventLoop<?>) (Object) this;

        if (self != Minecraft.getInstance()) {
            return;
        }

        long currentTime = System.nanoTime();
        if (lastFrameStartTime > 0) {
            double frameTimeMs = (currentTime - lastFrameStartTime) / 1_000_000.0;
            LazyChunkLoading.recordFrameTime(frameTimeMs);
        }
        lastFrameStartTime = currentTime;

        TeleportDetector.tick();

        // OFF means the original vanilla implementation, not just unlimited weight.
        if (!LazyChunksConfig.getInstance().lazyChunkLoadingEnabled) {
            LazyChunkLoading.resetDiagnostics();
            return;
        }

        int taskLimit = LazyChunkLoading.getTaskCount(
                ((IBlockableEventLoopAccessor) this).lazychunks$getPendingRunnables()
        );

        // Mixed queues and high-FPS/low-load bypass must not retain our time cap.
        if (!LazyChunkLoading.wasThrottled() || taskLimit <= 0) return;

        long maxTimeNanos = LazyChunkLoading.getMaxProcessingTimeNanos();
        long startTime = System.nanoTime();

        int processed = 0;
        while (taskLimit > 0) {
            Runnable next = ((IBlockableEventLoopAccessor) self).lazychunks$getPendingRunnables().peek();
            // A concurrent arrival of unrelated work is handled by vanilla.
            if (next != null && !LazyChunkLoading.isChunkTask(next)) return;
            if (!((IBlockableEventLoopAccessor) self).lazychunks$pollTask()) break;
            processed++;
            --taskLimit;

            if (taskLimit <= 0) {
                break;
            }

            if (System.nanoTime() - startTime > maxTimeNanos) {
                break;
            }
        }

        double processingTimeMs = (System.nanoTime() - startTime) / 1_000_000.0;
        LazyChunkLoading.recordProcessingTime(processingTimeMs);
        LazyChunkLoading.recordProcessed(processed);

        ci.cancel();
    }
}
