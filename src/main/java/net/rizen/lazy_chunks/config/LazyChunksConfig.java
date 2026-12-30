package net.rizen.lazy_chunks.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.rizen.lazy_chunks.LazyChunksMod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class LazyChunksConfig {
    private static LazyChunksConfig INSTANCE;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final class ConfigPath {
        private static final Path VALUE = FabricLoader.getInstance().getConfigDir().resolve("lazy_chunks.json");
    }

    /**
     * Enable or disable the Lazy Chunk Loading feature.
     * When enabled, terrain loading is spread across multiple frames to reduce stutters.
     */
    public boolean lazyChunkLoadingEnabled = true;

    /**
     * The baseline FPS for budget calculation.
     * At this FPS, the game processes exactly 'baseWeightPerFrame' worth of chunks per frame.
     * Lower FPS = slower chunk loading, Higher FPS = faster chunk loading.
     */
    public int targetFps = 60;

    /**
     * FPS threshold above which throttling is disabled.
     * When your FPS is above this value, chunks load instantly (vanilla behavior).
     * When below, gradual loading kicks in to prevent stutters.
     */
    public int fpsThreshold = 80;

    /**
     * How much chunk "weight" to process per frame at targetFps.
     * Higher values = faster terrain loading but more stutters.
     * Lower values = slower terrain loading but smoother gameplay.
     * (Chunk weights: full chunk = 1.0, light update = 0.2, unload = 2.6)
     */
    public double baseWeightPerFrame = 3.0;

    /**
     * Maximum percentage of frame time to spend on chunk processing (1-20).
     * Lower values = smoother gameplay but slower chunk loading.
     * Default 12% means at 60 FPS (~16.7ms frame), max ~2ms for chunk processing.
     */
    public double maxFrameTimePercent = 12.0;

    /**
     * Enable proactive throttling based on frame time stability.
     * When enabled, reduces chunk loading when frame times are unstable
     * to prevent stutters before they happen.
     */
    public boolean proactiveThrottling = true;

    /**
     * Enable teleport protection.
     * When enabled, applies extra conservative throttling after teleporting
     * or changing dimensions to handle the chunk loading spike smoothly.
     */
    public boolean teleportProtection = true;

    /**
     * Normal minimum weight budget, before teleport recovery is applied.
     * The scheduler always allows one task even when it exceeds the budget.
     */
    public double minimumBudget = 3.0;

    public static LazyChunksConfig getInstance() {
        if (INSTANCE == null) {
            INSTANCE = load();
        }
        return INSTANCE;
    }

    public static LazyChunksConfig load() {
        if (Files.exists(ConfigPath.VALUE)) {
            try {
                String json = Files.readString(ConfigPath.VALUE);
                LazyChunksConfig config = GSON.fromJson(json, LazyChunksConfig.class);
                if (config != null) {
                    config.validate();
                    LazyChunksMod.LOGGER.info("Loaded config from {}", ConfigPath.VALUE);
                    return config;
                }
            } catch (IOException | RuntimeException e) {
                LazyChunksMod.LOGGER.error("Failed to load config", e);
                // Preserve malformed user data rather than silently replacing it.
                return new LazyChunksConfig();
            }
        }

        LazyChunksConfig config = new LazyChunksConfig();
        config.save();
        return config;
    }

    public void save() {
        validate();
        try {
            Files.createDirectories(ConfigPath.VALUE.getParent());
            Files.writeString(ConfigPath.VALUE, GSON.toJson(this));
            LazyChunksMod.LOGGER.info("Saved config to {}", ConfigPath.VALUE);
        } catch (IOException e) {
            LazyChunksMod.LOGGER.error("Failed to save config", e);
        }
    }

    public static void reload() {
        INSTANCE = load();
        LazyChunksMod.LOGGER.info("Config reloaded");
    }

    public void validate() {
        targetFps = Math.max(1, Math.min(1000, targetFps));
        fpsThreshold = Math.max(1, Math.min(1000, fpsThreshold));
        baseWeightPerFrame = clamp(baseWeightPerFrame, 0.05, 1000, 3);
        maxFrameTimePercent = clamp(maxFrameTimePercent, 1, 20, 12);
        minimumBudget = clamp(minimumBudget, 0.05, 1000, 3);
    }

    private static double clamp(double value, double min, double max, double fallback) {
        return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : fallback;
    }
}
