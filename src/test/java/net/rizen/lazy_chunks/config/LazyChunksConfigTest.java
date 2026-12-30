package net.rizen.lazy_chunks.config;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LazyChunksConfigTest {
    @Test
    void invalidNumbersAreClampedWithoutLaunchingFabric() {
        LazyChunksConfig config = new LazyChunksConfig();
        config.targetFps = 0;
        config.fpsThreshold = -10;
        config.baseWeightPerFrame = Double.NaN;
        config.maxFrameTimePercent = Double.POSITIVE_INFINITY;
        config.minimumBudget = -5;
        config.validate();
        assertEquals(1, config.targetFps);
        assertEquals(1, config.fpsThreshold);
        assertEquals(3, config.baseWeightPerFrame);
        assertEquals(12, config.maxFrameTimePercent);
        assertEquals(0.05, config.minimumBudget);
    }

    @Test
    void partialJsonRetainsDefaultsAndValidSettingsRoundTrip() {
        Gson gson = new Gson();
        LazyChunksConfig config = gson.fromJson("{\"targetFps\":120}", LazyChunksConfig.class);
        config.validate();
        assertEquals(120, config.targetFps);
        assertEquals(3, config.minimumBudget);
        config.lazyChunkLoadingEnabled = false;
        LazyChunksConfig restored = gson.fromJson(gson.toJson(config), LazyChunksConfig.class);
        restored.validate();
        assertFalse(restored.lazyChunkLoadingEnabled);
        assertEquals(120, restored.targetFps);
    }
}
