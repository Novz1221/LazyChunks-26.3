package net.rizen.lazy_chunks.mixin;

import net.minecraft.ReportedException;
import net.minecraft.client.Minecraft;
import net.minecraft.network.PacketProcessor;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketUtils;
import net.rizen.lazy_chunks.LazyChunksMod;
import net.rizen.lazy_chunks.util.PacketRunnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Queue;

/**
 * In Minecraft 26.3, PacketUtils.scheduleIfPossible queues ListenerAndPacket records
 * in a separate PacketProcessor queue instead of posting runnables to the client's
 * BlockableEventLoop. Redirect the enqueue to the event loop as a PacketRunnable so
 * LazyChunkLoading can weigh and throttle incoming chunk packets across frames.
 */
@Mixin(PacketProcessor.class)
public abstract class PacketProcessorMixin {

    @Redirect(
            method = "scheduleIfPossible",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/Queue;add(Ljava/lang/Object;)Z"
            )
    )
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static boolean lazychunks$scheduleOnEventLoop(
            Queue queue,
            Object entry,
            PacketProcessor processor,
            PacketListener listener,
            Packet<?> packet
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && processor == mc.packetProcessor()) {
            mc.executeIfPossible(new PacketRunnable(packet, () -> lazychunks$handlePacket(listener, packet)));
            return true;
        }
        return queue.add(entry);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void lazychunks$handlePacket(PacketListener listener, Packet packet) {
        if (!listener.shouldHandleMessage(packet)) {
            LazyChunksMod.LOGGER.debug("Ignoring packet due to disconnection: {}", packet);
            return;
        }

        try {
            packet.handle(listener);
        } catch (Exception e) {
            if (e instanceof ReportedException reported && reported.getCause() instanceof OutOfMemoryError) {
                throw PacketUtils.makeReportedException(e, packet, listener);
            }
            listener.onPacketError(packet, e);
        }
    }
}
