package com.example.tradefavorites.compat;

import com.example.tradefavorites.config.InputBinding;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

/**
 * Everything version-sensitive about input lives here (and in the few signatures that take
 * Click / KeyInput). Minecraft 1.21.9 replaced the (int key, int scancode, int mods) and
 * (double x, double y, int button) arguments with the {@link KeyInput} / {@link Click} records;
 * to back-port to 1.21.0-1.21.8 only these adapters and those signatures change.
 */
public final class InputCompat {

    private InputCompat() {
    }

    // ---- 1.21.9+ event adapters ----

    public static int keyCode(KeyInput input) {
        return input.getKeycode();
    }

    public static int keyModifiers(KeyInput input) {
        return input.modifiers();
    }

    public static int mouseButton(Click click) {
        return click.button();
    }

    public static int clickModifiers(Click click) {
        return click.modifiers();
    }

    // ---- raw GLFW polling (stable across versions) ----

    public static long windowHandle() {
        return MinecraftClient.getInstance().getWindow().getHandle();
    }

    public static boolean isKeyDown(long window, int key) {
        if (key < 0 || key > GLFW.GLFW_KEY_LAST) {
            return false;
        }
        return GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
    }

    public static boolean isMouseDown(long window, int button) {
        if (button < 0 || button > GLFW.GLFW_MOUSE_BUTTON_LAST) {
            return false;
        }
        return GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS;
    }

    /** Currently held Shift/Ctrl/Alt/Super as a GLFW_MOD_* bitmask. */
    public static int heldModifiers(long window) {
        int mods = 0;
        if (isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT) || isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT)) mods |= GLFW.GLFW_MOD_SHIFT;
        if (isKeyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL) || isKeyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL)) mods |= GLFW.GLFW_MOD_CONTROL;
        if (isKeyDown(window, GLFW.GLFW_KEY_LEFT_ALT) || isKeyDown(window, GLFW.GLFW_KEY_RIGHT_ALT)) mods |= GLFW.GLFW_MOD_ALT;
        if (isKeyDown(window, GLFW.GLFW_KEY_LEFT_SUPER) || isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SUPER)) mods |= GLFW.GLFW_MOD_SUPER;
        return mods;
    }

    /** True while the bound key / button (and its required modifiers) is physically held. */
    public static boolean isDown(long window, InputBinding binding) {
        if (binding == null || !binding.isBound()) {
            return false;
        }
        boolean down = binding.type == InputBinding.Type.KEY
                ? isKeyDown(window, binding.code)
                : isMouseDown(window, binding.code);
        if (!down) {
            return false;
        }
        return (heldModifiers(window) & binding.modifiers) == binding.modifiers;
    }
}
