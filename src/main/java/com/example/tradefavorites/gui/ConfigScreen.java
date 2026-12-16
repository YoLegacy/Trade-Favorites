package com.example.tradefavorites.gui;

import com.example.tradefavorites.compat.InputCompat;
import com.example.tradefavorites.compat.RenderCompat;
import com.example.tradefavorites.config.ConfigManager;
import com.example.tradefavorites.config.InputBinding;
import com.example.tradefavorites.config.ModConfig;
import com.example.tradefavorites.favorites.FavoriteManager;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Self-contained, vanilla-styled settings screen (no external config library).
 *
 * The list is drawn immediate-mode so it can scroll, and the keybind buttons capture RAW input:
 * click a keybind button, then press any keyboard key or mouse button (hold Ctrl/Shift/Alt first
 * to bind a combination; tap a modifier alone to bind just the modifier key). ESC unbinds.
 */
public class ConfigScreen extends Screen {

    private static final int LIST_W = 320;
    private static final int CTRL_X = 136;
    private static final int CTRL_W = 128;
    private static final int RESET_X = 268;
    private static final int RESET_W = 52;
    private static final int BTN_H = 20;
    private static final int ROW_H = 24;
    private static final int HEADER_H = 22;
    private static final int LIST_TOP = 32;

    private final Screen parent;
    private final ModConfig cfg = ConfigManager.get();
    private final List<Row> rows = new ArrayList<>();

    private double scroll;
    private KeybindRow listening;
    private int pendingModifierKey = -1;
    private boolean confirmClear;

    public ConfigScreen(Screen parent) {
        super(Text.literal("Trade Favorites"));
        this.parent = parent;
    }

    // ================================================================== lifecycle

    @Override
    protected void init() {
        buildRows();
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), button -> this.close())
                .dimensions(this.width / 2 - 100, this.height - 28, 200, BTN_H)
                .build());
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    @Override
    public void removed() {
        ConfigManager.save();
    }

    private void buildRows() {
        rows.clear();
        rows.add(new HeaderRow("Keybinds  (click, then press any key / mouse button - ESC unbinds)"));
        rows.add(new KeybindRow("Toggle Global Favorite",
                () -> cfg.modifierToggleVillagerGlobalFavorite, v -> cfg.modifierToggleVillagerGlobalFavorite = v,
                ModConfig.defaultGlobalFavorite()));
        rows.add(new KeybindRow("Trade All Favorites",
                () -> cfg.tradeAllFavorites, v -> cfg.tradeAllFavorites = v,
                ModConfig.defaultTradeAllFavorites()));
        rows.add(new KeybindRow("Open This Screen",
                () -> cfg.openConfigScreen, v -> cfg.openConfigScreen = v,
                ModConfig.defaultOpenConfigScreen()));

        rows.add(new HeaderRow("Options"));
        rows.add(new ButtonRow("Pin Favorites To Top",
                () -> cfg.pinFavoritesToTop ? "On" : "Off",
                () -> cfg.pinFavoritesToTop = !cfg.pinFavoritesToTop, 0xFFFFFFFF));
        rows.add(new ButtonRow("Global Match Mode",
                () -> cfg.globalMatchMode.label(),
                () -> cfg.globalMatchMode = cfg.globalMatchMode.next(), 0xFFFFFFFF));
        rows.add(new ButtonRow("Trade Packet Limit",
                cfg::packetsPerTickLabel, cfg::cyclePacketsPerTick, 0xFFFFFFFF));
        rows.add(new ButtonRow("Pause Between Bursts",
                cfg::burstDelayLabel, cfg::cycleBurstDelay, 0xFFFFFFFF));
        rows.add(new ButtonRow("Global Favorites",
                () -> "Clear all (" + FavoriteManager.get().count() + ")...",
                () -> confirmClear = true, 0xFFFF7777));
    }

    // ================================================================== layout helpers

    private int left() {
        return (this.width - LIST_W) / 2;
    }

    private int listBottom() {
        return this.height - 36;
    }

    private int contentHeight() {
        int total = 0;
        for (Row row : rows) {
            total += row.height();
        }
        return total;
    }

    private double maxScroll() {
        return Math.max(0, contentHeight() - (listBottom() - LIST_TOP));
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private boolean inList(double my) {
        return my >= LIST_TOP && my < listBottom();
    }

    // ================================================================== rendering

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta); // background + the Done button

        RenderCompat.centered(context, this.textRenderer, "Trade Favorites", this.width / 2, 12, 0xFFFFFFFF, true);

        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        boolean modal = confirmClear;

        context.enableScissor(0, LIST_TOP, this.width, listBottom());
        int y = LIST_TOP - (int) scroll;
        for (Row row : rows) {
            row.render(context, left(), y, modal ? -1 : mouseX, modal ? -1 : mouseY);
            y += row.height();
        }
        context.disableScissor();

        if (maxScroll() > 0) {
            renderScrollbar(context);
        }
        if (confirmClear) {
            renderConfirm(context, mouseX, mouseY);
        }
    }

    private void renderScrollbar(DrawContext context) {
        int trackTop = LIST_TOP;
        int trackH = listBottom() - LIST_TOP;
        int barH = Math.max(16, (int) (trackH * (trackH / (double) contentHeight())));
        int barY = trackTop + (int) ((trackH - barH) * (scroll / maxScroll()));
        int x = left() + LIST_W + 6;
        RenderCompat.fill(context, x, trackTop, x + 4, trackTop + trackH, 0xFF202020);
        RenderCompat.fill(context, x, barY, x + 4, barY + barH, 0xFF909090);
    }

    private void drawButton(DrawContext context, int x, int y, int w, String label, boolean hover,
                            boolean active, int border, int textColor) {
        RenderCompat.fill(context, x, y, x + w, y + BTN_H, border);
        int fill = !active ? 0xFF202020 : hover ? 0xFF4A4A4A : 0xFF303030;
        RenderCompat.fill(context, x + 1, y + 1, x + w - 1, y + BTN_H - 1, fill);
        int color = active ? textColor : 0xFF777777;
        RenderCompat.centered(context, this.textRenderer, clip(label, w - 6), x + w / 2, y + 6, color, true);
    }

    /** Shortens a label so it fits the given pixel width. */
    private String clip(String text, int maxWidth) {
        if (this.textRenderer.getWidth(text) <= maxWidth) {
            return text;
        }
        String s = text;
        while (s.length() > 1 && this.textRenderer.getWidth(s + "...") > maxWidth) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "...";
    }

    private int confirmX() {
        return this.width / 2 - 130;
    }

    private int confirmY() {
        return this.height / 2 - 45;
    }

    private void renderConfirm(DrawContext context, int mouseX, int mouseY) {
        RenderCompat.fill(context, 0, 0, this.width, this.height, 0xB0000000);
        int x = confirmX();
        int y = confirmY();
        RenderCompat.fill(context, x, y, x + 260, y + 90, 0xFFA0A0A0);
        RenderCompat.fill(context, x + 1, y + 1, x + 259, y + 89, 0xFF181818);
        RenderCompat.centered(context, this.textRenderer, "Clear ALL global favorites?", this.width / 2, y + 12, 0xFFFFFFFF, true);
        RenderCompat.centered(context, this.textRenderer,
                FavoriteManager.get().count() + " saved entries will be removed. This can't be undone.",
                this.width / 2, y + 28, 0xFFAAAAAA, false);
        drawButton(context, x + 20, y + 54, 100, "Yes, clear", inside(mouseX, mouseY, x + 20, y + 54, 100, BTN_H), true, 0xFFA0A0A0, 0xFFFF7777);
        drawButton(context, x + 140, y + 54, 100, "Cancel", inside(mouseX, mouseY, x + 140, y + 54, 100, BTN_H), true, 0xFFA0A0A0, 0xFFFFFFFF);
    }

    // ================================================================== input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int button = InputCompat.mouseButton(click);
        double mx = click.x();
        double my = click.y();

        if (confirmClear) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                int x = confirmX();
                int y = confirmY();
                if (inside(mx, my, x + 20, y + 54, 100, BTN_H)) {
                    FavoriteManager.get().clearAll();
                    confirmClear = false;
                } else if (inside(mx, my, x + 140, y + 54, 100, BTN_H)) {
                    confirmClear = false;
                }
            }
            return true;
        }

        if (listening != null) {
            // any mouse button (incl. extra side buttons) becomes the binding; held modifiers make a combo
            listening.set(InputBinding.mouse(button, InputCompat.clickModifiers(click) & InputBinding.MOD_MASK));
            stopListening();
            return true;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && inList(my)) {
            int y = LIST_TOP - (int) scroll;
            for (Row row : rows) {
                if (row.click(left(), y, mx, my)) {
                    return true;
                }
                y += row.height();
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = InputCompat.keyCode(input);

        if (confirmClear) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                confirmClear = false;
            }
            return true;
        }

        if (listening != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                listening.set(InputBinding.none());
                stopListening();
                return true;
            }
            if (InputBinding.isModifierKeyCode(key)) {
                // Might be the start of a combo (Ctrl + R) or a lone modifier binding: decide on release.
                pendingModifierKey = key;
                return true;
            }
            listening.set(InputBinding.key(key, InputCompat.keyModifiers(input) & InputBinding.MOD_MASK));
            stopListening();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean keyReleased(KeyInput input) {
        if (listening != null && pendingModifierKey >= 0 && InputCompat.keyCode(input) == pendingModifierKey) {
            listening.set(InputBinding.key(pendingModifierKey, 0));
            stopListening();
            return true;
        }
        return super.keyReleased(input);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (confirmClear || listening != null) {
            return true;
        }
        scroll = Math.max(0, Math.min(maxScroll(), scroll - verticalAmount * ROW_H));
        return true;
    }

    private void stopListening() {
        listening = null;
        pendingModifierKey = -1;
    }

    // ================================================================== rows

    private abstract class Row {
        abstract int height();

        abstract void render(DrawContext context, int x, int y, int mouseX, int mouseY);

        boolean click(int x, int y, double mx, double my) {
            return false;
        }
    }

    private final class HeaderRow extends Row {
        private final String title;

        HeaderRow(String title) {
            this.title = title;
        }

        @Override
        int height() {
            return HEADER_H;
        }

        @Override
        void render(DrawContext context, int x, int y, int mouseX, int mouseY) {
            RenderCompat.text(context, textRenderer, title, x, y + 9, 0xFFFFFF55, true);
        }
    }

    private final class KeybindRow extends Row {
        private final String label;
        private final Supplier<InputBinding> getter;
        private final Consumer<InputBinding> setter;
        private final InputBinding defaultValue;

        KeybindRow(String label, Supplier<InputBinding> getter, Consumer<InputBinding> setter, InputBinding defaultValue) {
            this.label = label;
            this.getter = getter;
            this.setter = setter;
            this.defaultValue = defaultValue;
        }

        void set(InputBinding binding) {
            setter.accept(binding);
        }

        @Override
        int height() {
            return ROW_H;
        }

        @Override
        void render(DrawContext context, int x, int y, int mouseX, int mouseY) {
            boolean visible = inList(mouseY);
            RenderCompat.text(context, textRenderer, label, x, y + 8, 0xFFFFFFFF, true);

            boolean isListening = listening == this;
            InputBinding binding = getter.get();
            String shown;
            if (isListening) {
                shown = pendingModifierKey >= 0 ? "> ... <" : "> Press any input <";
            } else {
                shown = binding.displayName();
            }
            boolean hoverCtrl = visible && inside(mouseX, mouseY, x + CTRL_X, y + 2, CTRL_W, BTN_H);
            int border = isListening ? 0xFFFFFF55 : hoverCtrl ? 0xFFFFFFFF : 0xFFA0A0A0;
            int textColor = isListening ? 0xFFFFFF55 : binding.isBound() ? 0xFFFFFFFF : 0xFF999999;
            drawButton(context, x + CTRL_X, y + 2, CTRL_W, shown, hoverCtrl, true, border, textColor);

            boolean canReset = !binding.equals(defaultValue);
            boolean hoverReset = visible && canReset && inside(mouseX, mouseY, x + RESET_X, y + 2, RESET_W, BTN_H);
            drawButton(context, x + RESET_X, y + 2, RESET_W, "Reset", hoverReset, canReset,
                    hoverReset ? 0xFFFFFFFF : 0xFF707070, 0xFFFFFFFF);
        }

        @Override
        boolean click(int x, int y, double mx, double my) {
            if (inside(mx, my, x + CTRL_X, y + 2, CTRL_W, BTN_H)) {
                listening = this;
                pendingModifierKey = -1;
                return true;
            }
            if (inside(mx, my, x + RESET_X, y + 2, RESET_W, BTN_H)) {
                setter.accept(defaultValue.copy());
                stopListening();
                return true;
            }
            return false;
        }
    }

    private final class ButtonRow extends Row {
        private final String label;
        private final Supplier<String> value;
        private final Runnable onClick;
        private final int textColor;

        ButtonRow(String label, Supplier<String> value, Runnable onClick, int textColor) {
            this.label = label;
            this.value = value;
            this.onClick = onClick;
            this.textColor = textColor;
        }

        private int width() {
            return RESET_X + RESET_W - CTRL_X;
        }

        @Override
        int height() {
            return ROW_H;
        }

        @Override
        void render(DrawContext context, int x, int y, int mouseX, int mouseY) {
            RenderCompat.text(context, textRenderer, label, x, y + 8, 0xFFFFFFFF, true);
            boolean hover = inList(mouseY) && inside(mouseX, mouseY, x + CTRL_X, y + 2, width(), BTN_H);
            drawButton(context, x + CTRL_X, y + 2, width(), value.get(), hover, true,
                    hover ? 0xFFFFFFFF : 0xFFA0A0A0, textColor);
        }

        @Override
        boolean click(int x, int y, double mx, double my) {
            if (inside(mx, my, x + CTRL_X, y + 2, width(), BTN_H)) {
                onClick.run();
                return true;
            }
            return false;
        }
    }
}
