package com.example.tradefavorites.favorites;

import com.example.tradefavorites.TradeFavoritesMod;
import com.example.tradefavorites.config.ConfigManager;
import com.example.tradefavorites.config.ModConfig;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Global trade favorites, stored in config/tradefavorites/global_favorites.json:
 * <pre>
 *   { "version": 1, "entries": [ { "outputKey": "...", "strictKey": "...", "label": "...", "detail": "..." } ] }
 * </pre>
 * A favorite applies to every villager / wandering trader, on every world and server, that offers a
 * matching trade. Entries keep BOTH keys, so switching the match mode in the config never loses favorites.
 */
public final class FavoriteManager {

    private static final class Entry {
        String outputKey;
        String strictKey;
        String label;
        String detail;
    }

    private static final class FavoritesFile {
        int version = 1;
        List<Entry> entries = new ArrayList<>();
    }

    private static final FavoriteManager INSTANCE = new FavoriteManager();

    public static FavoriteManager get() {
        return INSTANCE;
    }

    private FavoritesFile file = new FavoritesFile();
    private final Set<String> outputKeys = new HashSet<>();
    private final Set<String> strictKeys = new HashSet<>();
    private int version = 0;

    private FavoriteManager() {
    }

    /** Bumps on every change; the trade screen uses it to know when to re-sort / re-badge. */
    public int version() {
        return version;
    }

    public int count() {
        return file.entries.size();
    }

    public boolean isFavorite(TradeKey key) {
        return ConfigManager.get().globalMatchMode == ModConfig.GlobalMatchMode.EXACT_TRADE
                ? strictKeys.contains(key.strictKey())
                : outputKeys.contains(key.outputKey());
    }

    /** @return true if the trade is now a favorite, false if it was removed. */
    public boolean toggle(TradeKey key) {
        ModConfig.GlobalMatchMode mode = ConfigManager.get().globalMatchMode;
        boolean was = isFavorite(key);
        if (was) {
            file.entries.removeIf(e -> mode == ModConfig.GlobalMatchMode.EXACT_TRADE
                    ? Objects.equals(e.strictKey, key.strictKey())
                    : Objects.equals(e.outputKey, key.outputKey()));
        } else {
            Entry entry = new Entry();
            entry.outputKey = key.outputKey();
            entry.strictKey = key.strictKey();
            entry.label = key.label();
            entry.detail = key.detail();
            file.entries.add(entry);
        }
        rebuildIndex();
        version++;
        save();
        return !was;
    }

    public void clearAll() {
        file.entries.clear();
        rebuildIndex();
        version++;
        save();
    }

    // ------------------------------------------------------------------ persistence

    public static Path favoritesFile() {
        return ConfigManager.directory().resolve("global_favorites.json");
    }

    public void load() {
        FavoritesFile loaded = null;
        Path path = favoritesFile();
        if (Files.isRegularFile(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                loaded = ConfigManager.gson().fromJson(reader, FavoritesFile.class);
            } catch (Exception e) {
                TradeFavoritesMod.LOGGER.error("Could not read {} - starting empty", path, e);
            }
        }
        file = loaded != null ? loaded : new FavoritesFile();
        if (file.entries == null) {
            file.entries = new ArrayList<>();
        }
        file.entries.removeIf(e -> e == null || e.outputKey == null || e.strictKey == null);
        rebuildIndex();
        version++;
        save();
    }

    private void save() {
        ConfigManager.writeJsonAtomically(favoritesFile(), file);
    }

    private void rebuildIndex() {
        outputKeys.clear();
        strictKeys.clear();
        for (Entry e : file.entries) {
            outputKeys.add(e.outputKey);
            strictKeys.add(e.strictKey);
        }
    }
}
