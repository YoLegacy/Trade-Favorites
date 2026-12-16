package com.example.tradefavorites.trade;

import net.minecraft.client.gui.DrawContext;

/**
 * Implemented by MerchantScreenMixin so non-mixin code (HandledScreenMixin, TradeExecutor) can
 * talk to the merchant screen. Lives outside the mixin package on purpose: plain classes inside
 * a mixin package can't be loaded directly.
 */
public interface TradeScreenAccess {

    /**
     * Selects the trade at the given DISPLAY index (what the player sees, after optional pinning)
     * exactly like clicking it: updates the highlight, auto-fills the ingredients and tells the
     * server the REAL index.
     */
    void tf$selectTrade(int displayIndex);

    /** Called at the start of HandledScreen.render: remembers the mouse and keeps the display order current. */
    void tf$renderHead(DrawContext context, int mouseX, int mouseY);

    /** Called at the end of HandledScreen.render: favorite borders / stars. */
    void tf$renderTail(DrawContext context, int mouseX, int mouseY);

    /** @return true if the key press was consumed (vanilla handling is then skipped). */
    boolean tf$handleKey(int key, int modifiers);

    /** @return true if the mouse press was consumed (vanilla handling is then skipped). */
    boolean tf$handleMouse(int button, int modifiers, double mouseX, double mouseY);
}
