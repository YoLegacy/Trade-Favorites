package com.example.tradefavorites.mixin;

import com.example.tradefavorites.compat.InputCompat;
import com.example.tradefavorites.compat.RenderCompat;
import com.example.tradefavorites.config.ConfigManager;
import com.example.tradefavorites.config.ModConfig;
import com.example.tradefavorites.favorites.FavoriteManager;
import com.example.tradefavorites.favorites.TradeKey;
import com.example.tradefavorites.gui.ConfigScreen;
import com.example.tradefavorites.trade.TradeExecutor;
import com.example.tradefavorites.trade.TradeScreenAccess;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.MerchantScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.network.packet.c2s.play.SelectMerchantTradeC2SPacket;
import net.minecraft.screen.MerchantScreenHandler;
import net.minecraft.text.Text;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The trading-screen feature set. HandledScreenMixin forwards render / key / mouse events here
 * (this class implements {@link TradeScreenAccess}); the only injection of its own is
 * syncRecipeIndex, which translates the DISPLAY index back to the server's REAL trade index.
 *
 * Pinning works by reordering the client's own TradeOfferList in place (the vanilla list code,
 * hover boxes, tooltips and auto-fill then all agree on the displayed order) while remembering
 * displayToReal[]; the only place the index leaves the client is SelectMerchantTradeC2SPacket,
 * where it is mapped back. The server never sees the reordering.
 *
 * Nothing is ever written over the trade screen except the favorite border / star on trades.
 */
@Mixin(MerchantScreen.class)
public abstract class MerchantScreenMixin extends HandledScreen<MerchantScreenHandler> implements TradeScreenAccess {

    // vanilla geometry of the trade list (see MerchantScreen#init): 7 buttons, 88x20, 20px apart
    @Unique private static final int TF_ROW_X = 5;
    @Unique private static final int TF_ROW_Y = 17;
    @Unique private static final int TF_ROW_W = 88;
    @Unique private static final int TF_ROW_H = 20;
    @Unique private static final int TF_ROWS = 7;

    @Unique private static final int TF_AQUA = 0xFF55FFFF;

    @Shadow private int selectedIndex;
    @Shadow private int indexStartOffset;

    @Shadow
    protected abstract void syncRecipeIndex();

    @Unique private TradeOfferList tf$lastList;
    @Unique private List<TradeOffer> tf$serverOrder = new ArrayList<>();
    @Unique private int[] tf$displayToReal = new int[0];
    @Unique private int tf$stamp = Integer.MIN_VALUE;
    @Unique private final Map<TradeOffer, TradeKey> tf$keyCache = new IdentityHashMap<>();
    @Unique private int tf$mouseX;
    @Unique private int tf$mouseY;
    /** Keyboard key that already fired an action and hasn't been released yet (ignores OS auto-repeat). */
    @Unique private int tf$firedKey = -1;

    protected MerchantScreenMixin(MerchantScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
    }

    // ================================================================== injection

    /** Vanilla sends the on-screen index; when the list is reordered the server needs the real one. */
    @Inject(method = "syncRecipeIndex", at = @At("HEAD"), cancellable = true)
    private void tradefavorites$syncRecipeIndex(CallbackInfo ci) {
        if (tf$isIdentityMapping()) {
            return; // nothing reordered: run vanilla
        }
        int display = this.selectedIndex;
        this.handler.setRecipeIndex(display);
        this.handler.switchTo(display);
        if (this.client != null && this.client.getNetworkHandler() != null) {
            this.client.getNetworkHandler().sendPacket(new SelectMerchantTradeC2SPacket(tf$realIndex(display)));
        }
        ci.cancel();
    }

    // ================================================================== TradeScreenAccess

    @Override
    public void tf$renderHead(DrawContext context, int mouseX, int mouseY) {
        tf$mouseX = mouseX;
        tf$mouseY = mouseY;
        if (tf$firedKey >= 0 && !InputCompat.isKeyDown(InputCompat.windowHandle(), tf$firedKey)) {
            tf$firedKey = -1;
        }
        tf$ensureOrder();
    }

    @Override
    public void tf$renderTail(DrawContext context, int mouseX, int mouseY) {
        tf$drawBadges(context);
    }

    @Override
    public void tf$selectTrade(int displayIndex) {
        this.selectedIndex = displayIndex;
        this.syncRecipeIndex();
    }

    @Override
    public boolean tf$handleKey(int key, int modifiers) {
        ModConfig cfg = ConfigManager.get();
        boolean open = cfg.openConfigScreen.matchesKey(key, modifiers);
        boolean tradeAll = cfg.tradeAllFavorites.matchesKey(key, modifiers);
        int hovered = tf$hoveredIndex(tf$mouseX, tf$mouseY);
        boolean toggle = hovered >= 0 && cfg.modifierToggleVillagerGlobalFavorite.matchesKey(key, modifiers);
        if (!open && !tradeAll && !toggle) {
            return false;
        }
        if (key == tf$firedKey) {
            return true; // OS auto-repeat of a key that already fired: swallow it
        }
        tf$firedKey = key;
        if (open) {
            tf$openConfig();
        } else if (tradeAll) {
            tf$tradeAllFavorites();
        } else {
            tf$toggleFavorite(hovered);
        }
        return true;
    }

    @Override
    public boolean tf$handleMouse(int button, int modifiers, double mouseX, double mouseY) {
        ModConfig cfg = ConfigManager.get();
        if (cfg.openConfigScreen.matchesMouse(button, modifiers)) {
            tf$openConfig();
            return true;
        }
        if (cfg.tradeAllFavorites.matchesMouse(button, modifiers)) {
            tf$tradeAllFavorites();
            return true;
        }
        int hovered = tf$hoveredIndex(mouseX, mouseY);
        if (hovered >= 0 && cfg.modifierToggleVillagerGlobalFavorite.matchesMouse(button, modifiers)) {
            tf$toggleFavorite(hovered);
            return true;
        }
        return false;
    }

    // ================================================================== actions

    @Unique
    private void tf$openConfig() {
        if (this.client != null) {
            this.client.setScreen(new ConfigScreen(this));
        }
    }

    /** Adds / removes the hovered trade from the global favorites (the next render re-sorts / re-badges). */
    @Unique
    private void tf$toggleFavorite(int displayIndex) {
        TradeOfferList list = this.handler.getRecipes();
        if (displayIndex >= 0 && displayIndex < list.size()) {
            FavoriteManager.get().toggle(tf$keyOf(list.get(displayIndex)));
        }
    }

    @Unique
    private void tf$tradeAllFavorites() {
        TradeOfferList list = this.handler.getRecipes();
        List<Integer> favorites = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            TradeOffer offer = list.get(i);
            if (!offer.isDisabled() && tf$isFavorite(offer)) {
                favorites.add(i);
            }
        }
        TradeExecutor.get().enqueue(favorites);
    }

    // ================================================================== ordering / index mapping

    @Unique
    private void tf$ensureOrder() {
        TradeOfferList list = this.handler.getRecipes();
        if (list == null || list.isEmpty()) {
            return;
        }
        ModConfig cfg = ConfigManager.get();
        FavoriteManager favorites = FavoriteManager.get();

        boolean fresh = list != tf$lastList || list.size() != tf$serverOrder.size();
        if (fresh) {
            // A new list arrived from the server (open, or villager levelled up): it is in server order.
            tf$lastList = list;
            tf$serverOrder = new ArrayList<>(list);
            tf$keyCache.clear();
            tf$displayToReal = new int[list.size()];
            for (int i = 0; i < tf$displayToReal.length; i++) {
                tf$displayToReal[i] = i;
            }
        }

        int stamp = favorites.version() * 31 + (cfg.pinFavoritesToTop ? 1 : 0) + cfg.globalMatchMode.ordinal() * 2;
        if (!fresh && stamp == tf$stamp) {
            return;
        }
        tf$stamp = stamp;

        TradeOffer selected = this.selectedIndex >= 0 && this.selectedIndex < list.size()
                ? list.get(this.selectedIndex) : null;

        List<TradeOffer> target = new ArrayList<>(tf$serverOrder.size());
        if (cfg.pinFavoritesToTop) {
            List<TradeOffer> rest = new ArrayList<>();
            for (TradeOffer offer : tf$serverOrder) {
                (tf$isFavorite(offer) ? target : rest).add(offer);
            }
            target.addAll(rest);
        } else {
            target.addAll(tf$serverOrder);
        }

        boolean differs = false;
        for (int i = 0; i < target.size(); i++) {
            if (list.get(i) != target.get(i)) {
                differs = true;
                break;
            }
        }
        if (differs) {
            list.clear();
            list.addAll(target);
        }

        IdentityHashMap<TradeOffer, Integer> realIndex = new IdentityHashMap<>();
        for (int i = 0; i < tf$serverOrder.size(); i++) {
            realIndex.put(tf$serverOrder.get(i), i);
        }
        tf$displayToReal = new int[target.size()];
        for (int i = 0; i < target.size(); i++) {
            tf$displayToReal[i] = realIndex.get(target.get(i));
        }

        if (selected != null && differs) {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i) == selected) {
                    this.selectedIndex = i;
                    this.handler.setRecipeIndex(i); // client-side only; the server still has the same real trade
                    break;
                }
            }
        }
        if (list.size() <= TF_ROWS) {
            this.indexStartOffset = 0;
        } else {
            this.indexStartOffset = Math.max(0, Math.min(this.indexStartOffset, list.size() - TF_ROWS));
        }
    }

    @Unique
    private boolean tf$isIdentityMapping() {
        for (int i = 0; i < tf$displayToReal.length; i++) {
            if (tf$displayToReal[i] != i) {
                return false;
            }
        }
        return true;
    }

    @Unique
    private int tf$realIndex(int display) {
        return display >= 0 && display < tf$displayToReal.length ? tf$displayToReal[display] : display;
    }

    // ================================================================== trade identity

    @Unique
    private TradeKey tf$keyOf(TradeOffer offer) {
        TradeKey key = tf$keyCache.get(offer);
        if (key == null) {
            key = TradeKey.of(offer);
            tf$keyCache.put(offer, key);
        }
        return key;
    }

    @Unique
    private boolean tf$isFavorite(TradeOffer offer) {
        return FavoriteManager.get().isFavorite(tf$keyOf(offer));
    }

    // ================================================================== hit-testing / drawing

    @Unique
    private int tf$hoveredIndex(double mouseX, double mouseY) {
        TradeOfferList list = this.handler.getRecipes();
        if (list == null || list.isEmpty()) {
            return -1;
        }
        double relX = mouseX - (this.x + TF_ROW_X);
        double relY = mouseY - (this.y + TF_ROW_Y);
        if (relX < 0 || relX >= TF_ROW_W || relY < 0) {
            return -1;
        }
        int row = (int) (relY / TF_ROW_H);
        if (row >= TF_ROWS) {
            return -1;
        }
        int index = this.indexStartOffset + row;
        return index < list.size() ? index : -1;
    }

    /** Aqua border + star on every favorite trade. This is the only thing drawn on the trade screen. */
    @Unique
    private void tf$drawBadges(DrawContext context) {
        TradeOfferList list = this.handler.getRecipes();
        if (list == null || list.isEmpty()) {
            return;
        }
        for (int row = 0; row < TF_ROWS; row++) {
            int index = this.indexStartOffset + row;
            if (index >= list.size()) {
                break;
            }
            if (!tf$isFavorite(list.get(index))) {
                continue;
            }
            int rx = this.x + TF_ROW_X;
            int ry = this.y + TF_ROW_Y + row * TF_ROW_H;
            RenderCompat.border(context, rx, ry, TF_ROW_W, TF_ROW_H, TF_AQUA);
            RenderCompat.text(context, this.textRenderer, "\u2605", rx + 24, ry + 6, TF_AQUA, true);
        }
    }
}
