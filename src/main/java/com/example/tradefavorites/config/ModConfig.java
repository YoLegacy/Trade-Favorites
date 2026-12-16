package com.example.tradefavorites.config;

import org.lwjgl.glfw.GLFW;

/** Everything saved to config/tradefavorites/config.json. Public fields are (de)serialized by Gson. */
public final class ModConfig {

    public enum GlobalMatchMode {
        /** Output item + all of its data components (e.g. enchantments), ignoring inputs and prices. */
        OUTPUT_AND_ENCHANTMENTS("Output + Enchantments"),
        /** Exact recipe: inputs, output and every component (base price, not the per-player discount). */
        EXACT_TRADE("Exact Trade");

        private final String label;

        GlobalMatchMode(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public GlobalMatchMode next() {
            GlobalMatchMode[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    public int configVersion = 2;

    // ---- keybinds (raw GLFW, not vanilla KeyBindings) ----
    /** Hover a trade and press this to add / remove it from the global favorites. */
    public InputBinding modifierToggleVillagerGlobalFavorite = defaultGlobalFavorite();
    public InputBinding tradeAllFavorites = defaultTradeAllFavorites();
    public InputBinding openConfigScreen = defaultOpenConfigScreen();

    // ---- options ----
    public boolean pinFavoritesToTop = true;
    public GlobalMatchMode globalMatchMode = GlobalMatchMode.OUTPUT_AND_ENCHANTMENTS;
    /**
     * Packet budget for "trade all favorites": the most packets (trade selections + result clicks) sent in
     * ONE client tick. 0 = unlimited, i.e. the whole batch runs instantly in a single tick.
     * Lower it if the server kicks you for sending too many packets.
     */
    public int packetsPerTick = 0;
    /** Client ticks to pause after a burst that used up the packet budget (20 ticks = 1 second). */
    public int burstDelayTicks = 0;

    private static final int[] PACKET_PRESETS = {0, 32, 16, 8, 4, 2, 1};
    private static final int[] DELAY_PRESETS = {0, 1, 2, 5, 10, 20};

    public void cyclePacketsPerTick() {
        packetsPerTick = nextPreset(PACKET_PRESETS, packetsPerTick);
    }

    public void cycleBurstDelay() {
        burstDelayTicks = nextPreset(DELAY_PRESETS, burstDelayTicks);
    }

    public String packetsPerTickLabel() {
        if (packetsPerTick <= 0) return "Instant (unlimited)";
        return packetsPerTick + (packetsPerTick == 1 ? " packet / tick" : " packets / tick");
    }

    public String burstDelayLabel() {
        if (burstDelayTicks <= 0) return "None";
        return burstDelayTicks + (burstDelayTicks == 1 ? " tick" : " ticks");
    }

    private static int nextPreset(int[] presets, int current) {
        for (int i = 0; i < presets.length; i++) {
            if (presets[i] == current) {
                return presets[(i + 1) % presets.length];
            }
        }
        return presets[0]; // a hand-edited value that isn't a preset: restart the cycle
    }

    public static InputBinding defaultGlobalFavorite() {
        return InputBinding.key(GLFW.GLFW_KEY_LEFT_CONTROL);
    }

    public static InputBinding defaultTradeAllFavorites() {
        return InputBinding.key(GLFW.GLFW_KEY_R);
    }

    public static InputBinding defaultOpenConfigScreen() {
        return InputBinding.key(GLFW.GLFW_KEY_K);
    }

    /** Repairs null / out-of-range values after loading a hand-edited or older file. */
    public void sanitize() {
        configVersion = 2;
        if (modifierToggleVillagerGlobalFavorite == null) modifierToggleVillagerGlobalFavorite = defaultGlobalFavorite();
        if (tradeAllFavorites == null) tradeAllFavorites = defaultTradeAllFavorites();
        if (openConfigScreen == null) openConfigScreen = defaultOpenConfigScreen();
        if (globalMatchMode == null) globalMatchMode = GlobalMatchMode.OUTPUT_AND_ENCHANTMENTS;
        if (packetsPerTick < 0) packetsPerTick = 0;
        if (packetsPerTick > 1000) packetsPerTick = 1000;
        if (burstDelayTicks < 0) burstDelayTicks = 0;
        if (burstDelayTicks > 200) burstDelayTicks = 200;
    }
}
