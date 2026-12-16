package com.example.tradefavorites.config;

import org.lwjgl.glfw.GLFW;

import java.util.Objects;

/**
 * A raw GLFW keyboard key or mouse button (plus optional required Shift/Ctrl/Alt/Super modifiers).
 * Deliberately NOT a vanilla KeyBinding, so nothing shows up in Options -> Controls.
 *
 * Gson serializes the public fields directly into config.json.
 */
public final class InputBinding {

    public enum Type { NONE, KEY, MOUSE }

    /** All modifier bits we care about (GLFW_MOD_*). Caps/Num lock are ignored. */
    public static final int MOD_MASK =
            GLFW.GLFW_MOD_SHIFT | GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SUPER;

    public Type type = Type.NONE;
    public int code = -1;
    /** Extra modifiers that must be held for this binding to match (bitmask of GLFW_MOD_*). */
    public int modifiers = 0;

    public InputBinding() {
    }

    public InputBinding(Type type, int code, int modifiers) {
        this.type = type;
        this.code = code;
        this.modifiers = modifiers & MOD_MASK;
    }

    public static InputBinding none() {
        return new InputBinding(Type.NONE, -1, 0);
    }

    public static InputBinding key(int keyCode) {
        return new InputBinding(Type.KEY, keyCode, 0);
    }

    public static InputBinding key(int keyCode, int modifiers) {
        return new InputBinding(Type.KEY, keyCode, modifiers);
    }

    public static InputBinding mouse(int button, int modifiers) {
        return new InputBinding(Type.MOUSE, button, modifiers);
    }

    public InputBinding copy() {
        return new InputBinding(type, code, modifiers);
    }

    public boolean isBound() {
        return type != null && type != Type.NONE && code >= 0;
    }

    /** Event match for a key press. Extra held modifiers beyond the required ones are tolerated. */
    public boolean matchesKey(int key, int heldModifiers) {
        return isBound() && type == Type.KEY && code == key
                && ((heldModifiers & MOD_MASK) & modifiers) == modifiers;
    }

    /** Event match for a mouse button press. Extra held modifiers beyond the required ones are tolerated. */
    public boolean matchesMouse(int button, int heldModifiers) {
        return isBound() && type == Type.MOUSE && code == button
                && ((heldModifiers & MOD_MASK) & modifiers) == modifiers;
    }

    public static boolean isModifierKeyCode(int key) {
        return key >= GLFW.GLFW_KEY_LEFT_SHIFT && key <= GLFW.GLFW_KEY_RIGHT_SUPER;
    }

    public String displayName() {
        if (!isBound()) {
            return "Not bound";
        }
        StringBuilder sb = new StringBuilder();
        if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0) sb.append("Ctrl + ");
        if ((modifiers & GLFW.GLFW_MOD_ALT) != 0) sb.append("Alt + ");
        if ((modifiers & GLFW.GLFW_MOD_SHIFT) != 0) sb.append("Shift + ");
        if ((modifiers & GLFW.GLFW_MOD_SUPER) != 0) sb.append("Super + ");
        sb.append(type == Type.KEY ? keyName(code) : mouseName(code));
        return sb.toString();
    }

    private static String mouseName(int button) {
        return switch (button) {
            case GLFW.GLFW_MOUSE_BUTTON_LEFT -> "Left Click";
            case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> "Right Click";
            case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> "Middle Click";
            default -> "Mouse " + (button + 1);
        };
    }

    private static String keyName(int key) {
        switch (key) {
            case GLFW.GLFW_KEY_SPACE: return "Space";
            case GLFW.GLFW_KEY_ESCAPE: return "Escape";
            case GLFW.GLFW_KEY_ENTER: return "Enter";
            case GLFW.GLFW_KEY_TAB: return "Tab";
            case GLFW.GLFW_KEY_BACKSPACE: return "Backspace";
            case GLFW.GLFW_KEY_INSERT: return "Insert";
            case GLFW.GLFW_KEY_DELETE: return "Delete";
            case GLFW.GLFW_KEY_RIGHT: return "Right Arrow";
            case GLFW.GLFW_KEY_LEFT: return "Left Arrow";
            case GLFW.GLFW_KEY_DOWN: return "Down Arrow";
            case GLFW.GLFW_KEY_UP: return "Up Arrow";
            case GLFW.GLFW_KEY_PAGE_UP: return "Page Up";
            case GLFW.GLFW_KEY_PAGE_DOWN: return "Page Down";
            case GLFW.GLFW_KEY_HOME: return "Home";
            case GLFW.GLFW_KEY_END: return "End";
            case GLFW.GLFW_KEY_CAPS_LOCK: return "Caps Lock";
            case GLFW.GLFW_KEY_SCROLL_LOCK: return "Scroll Lock";
            case GLFW.GLFW_KEY_NUM_LOCK: return "Num Lock";
            case GLFW.GLFW_KEY_PRINT_SCREEN: return "Print Screen";
            case GLFW.GLFW_KEY_PAUSE: return "Pause";
            case GLFW.GLFW_KEY_LEFT_SHIFT: return "Left Shift";
            case GLFW.GLFW_KEY_RIGHT_SHIFT: return "Right Shift";
            case GLFW.GLFW_KEY_LEFT_CONTROL: return "Left Ctrl";
            case GLFW.GLFW_KEY_RIGHT_CONTROL: return "Right Ctrl";
            case GLFW.GLFW_KEY_LEFT_ALT: return "Left Alt";
            case GLFW.GLFW_KEY_RIGHT_ALT: return "Right Alt";
            case GLFW.GLFW_KEY_LEFT_SUPER: return "Left Super";
            case GLFW.GLFW_KEY_RIGHT_SUPER: return "Right Super";
            case GLFW.GLFW_KEY_MENU: return "Menu";
            case GLFW.GLFW_KEY_KP_DECIMAL: return "Keypad .";
            case GLFW.GLFW_KEY_KP_DIVIDE: return "Keypad /";
            case GLFW.GLFW_KEY_KP_MULTIPLY: return "Keypad *";
            case GLFW.GLFW_KEY_KP_SUBTRACT: return "Keypad -";
            case GLFW.GLFW_KEY_KP_ADD: return "Keypad +";
            case GLFW.GLFW_KEY_KP_ENTER: return "Keypad Enter";
            case GLFW.GLFW_KEY_KP_EQUAL: return "Keypad =";
            default: break;
        }
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) {
            return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
        }
        if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) {
            return "Keypad " + (key - GLFW.GLFW_KEY_KP_0);
        }
        String printable = null;
        try {
            printable = GLFW.glfwGetKeyName(key, 0);
        } catch (Throwable ignored) {
            // GLFW not initialised - fall through to numeric name
        }
        if (printable != null && !printable.isEmpty()) {
            return printable.toUpperCase(java.util.Locale.ROOT);
        }
        return "Key " + key;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof InputBinding other)) return false;
        return type == other.type && code == other.code && modifiers == other.modifiers;
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, code, modifiers);
    }

    @Override
    public String toString() {
        return "InputBinding[" + displayName() + "]";
    }
}
