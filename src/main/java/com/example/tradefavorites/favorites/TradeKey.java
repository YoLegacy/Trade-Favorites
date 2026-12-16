package com.example.tradefavorites.favorites;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryOps;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.village.TradeOffer;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Stable identity of a trade, independent of the per-player discount / demand price.
 *
 * <ul>
 *   <li>{@code outputKey}: output item with ALL of its data components (enchantments, stored
 *       enchantments, potion contents, ...), count ignored. A Mending book never matches a
 *       Bane of Arthropods book.</li>
 *   <li>{@code strictKey}: base first input + second input + output, each with every component
 *       and count. "Original" (undiscounted) first input is used so reputation / demand
 *       changes don't break matching.</li>
 * </ul>
 * Both are SHA-1 hashes of a canonical (key-sorted) JSON encoding produced by the game's own
 * ItemStack codec, so any component the game knows about is automatically part of the key.
 */
public record TradeKey(String strictKey, String outputKey, String label, String detail) {

    public static TradeKey of(TradeOffer offer) {
        RegistryWrapper.WrapperLookup lookup = lookup();
        ItemStack first = offer.getOriginalFirstBuyItem();
        ItemStack second = offer.getDisplayedSecondBuyItem();
        ItemStack sell = offer.getSellItem();

        String sellFull = describe(sell, true, lookup);
        String strict = sha1("S|" + describe(first, true, lookup) + "|" + describe(second, true, lookup) + "|" + sellFull);
        String output = sha1("O|" + describe(sell, false, lookup));
        String label = sell.getCount() + "x " + Registries.ITEM.getId(sell.getItem());
        String detail = sellFull.length() > 160 ? sellFull.substring(0, 160) + "..." : sellFull;
        return new TradeKey(strict, output, label, detail);
    }

    private static RegistryWrapper.WrapperLookup lookup() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.world != null ? mc.world.getRegistryManager() : null;
    }

    private static String describe(ItemStack stack, boolean withCount, RegistryWrapper.WrapperLookup lookup) {
        if (stack.isEmpty()) {
            return "-";
        }
        ItemStack s = withCount ? stack : stack.copyWithCount(1);
        if (lookup != null) {
            try {
                RegistryOps<JsonElement> ops = RegistryOps.of(JsonOps.INSTANCE, lookup);
                Optional<JsonElement> json = ItemStack.CODEC.encodeStart(ops, s).result();
                if (json.isPresent()) {
                    return canonicalize(json.get()).toString();
                }
            } catch (RuntimeException ignored) {
                // fall through to the coarse description below
            }
        }
        return Registries.ITEM.getId(s.getItem()) + (withCount ? "x" + s.getCount() : "") + "#" + s.getComponentChanges();
    }

    /** Recursively sorts object keys so equal data always produces the same string. */
    private static JsonElement canonicalize(JsonElement element) {
        if (element.isJsonObject()) {
            TreeMap<String, JsonElement> sorted = new TreeMap<>();
            for (Map.Entry<String, JsonElement> e : element.getAsJsonObject().entrySet()) {
                sorted.put(e.getKey(), canonicalize(e.getValue()));
            }
            JsonObject out = new JsonObject();
            sorted.forEach(out::add);
            return out;
        }
        if (element.isJsonArray()) {
            JsonArray out = new JsonArray();
            for (JsonElement e : element.getAsJsonArray()) {
                out.add(canonicalize(e));
            }
            return out;
        }
        return element;
    }

    private static String sha1(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            return HexFormat.of().formatHex(md.digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(s.hashCode());
        }
    }
}
