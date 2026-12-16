package com.example.tradefavorites.config;

import com.example.tradefavorites.TradeFavoritesMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Loads / saves config/tradefavorites/config.json and owns the in-memory {@link ModConfig}. */
public final class ConfigManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ModConfig config = new ModConfig();

    private ConfigManager() {
    }

    public static ModConfig get() {
        return config;
    }

    /** config/tradefavorites/ */
    public static Path directory() {
        return FabricLoader.getInstance().getConfigDir().resolve(TradeFavoritesMod.MOD_ID);
    }

    public static Path file() {
        return directory().resolve("config.json");
    }

    public static void load() {
        Path path = file();
        if (Files.isRegularFile(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                ModConfig loaded = GSON.fromJson(reader, ModConfig.class);
                config = loaded != null ? loaded : new ModConfig();
            } catch (Exception e) {
                TradeFavoritesMod.LOGGER.error("Could not read {} - using defaults", path, e);
                config = new ModConfig();
            }
        } else {
            config = new ModConfig();
        }
        config.sanitize();
        save();
    }

    public static void save() {
        writeJsonAtomically(file(), config);
    }

    /** Shared by all three JSON files: write to a temp file, then move over the target. */
    public static void writeJsonAtomically(Path target, Object data) {
        try {
            Files.createDirectories(target.getParent());
            Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(data, writer);
            }
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            TradeFavoritesMod.LOGGER.error("Could not write {}", target, e);
        }
    }

    public static Gson gson() {
        return GSON;
    }
}
