package net.rizen.lazy_chunks.mixin.accessor;

import net.minecraft.util.thread.BlockableEventLoop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Queue;

@Mixin(BlockableEventLoop.class)
public interface IBlockableEventLoopAccessor {

    @Accessor("pendingRunnables")
    Queue<Runnable> lazychunks$getPendingRunnables();

    @Invoker("pollTask")
    boolean lazychunks$pollTask();
}
