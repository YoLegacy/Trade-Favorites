package com.example.tradefavorites;

import com.example.tradefavorites.compat.InputCompat;
import com.example.tradefavorites.config.ConfigManager;
import com.example.tradefavorites.favorites.FavoriteManager;
import com.example.tradefavorites.gui.ConfigScreen;
import com.example.tradefavorites.trade.TradeExecutor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entrypoint. Note what is NOT here: no KeyBindingHelper / KeyBinding registration, so the
 * mod never appears in Options -> Controls. Hotkeys are raw GLFW state read by the mixins (inside
 * the trading screen) and by the tick poll below (open-config hotkey outside any screen).
 */
public class TradeFavoritesMod implements ClientModInitializer {

    public static final String MOD_ID = "tradefavorites";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static boolean openConfigWasDown;

    @Override
    public void onInitializeClient() {
        ConfigManager.load();
        FavoriteManager.get().load();
        ClientTickEvents.END_CLIENT_TICK.register(TradeFavoritesMod::onTick);
        LOGGER.info("Trade Favorites loaded (config dir: {})", ConfigManager.directory());
    }

    private static void onTick(MinecraftClient client) {
        TradeExecutor.get().tick(client);
        pollOpenConfigHotkey(client);
    }

    /**
     * The open-config fallback hotkey for players without Mod Menu. Only fires with no screen open
     * (inside the trading screen the MerchantScreen mixin handles it, and it never fires while
     * typing in chat or any other screen).
     */
    private static void pollOpenConfigHotkey(MinecraftClient client) {
        boolean down = client.player != null
                && client.currentScreen == null
                && InputCompat.isDown(client.getWindow().getHandle(), ConfigManager.get().openConfigScreen);
        if (down && !openConfigWasDown) {
            client.setScreen(new ConfigScreen(null));
        }
        openConfigWasDown = down;
    }
}
