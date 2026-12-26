package net.rizen.lazy_chunks.mixin;

import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.resources.Identifier;
import net.rizen.lazy_chunks.debug.LazyChunksDebugEntry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(DebugScreenEntries.class)
public class DebugScreenEntriesMixin {

    @Shadow
    @Final
    private static Map<Identifier, DebugScreenEntry> ENTRIES_BY_ID;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void lazychunks$registerDebugEntry(CallbackInfo ci) {
        ENTRIES_BY_ID.put(LazyChunksDebugEntry.ID, new LazyChunksDebugEntry());
    }
}
