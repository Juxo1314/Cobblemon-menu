package com.cobbleversemenu.ui;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/** Sprites de objetos y naturalezas (mentas) tomados de los items de Cobblemon instalados. */
public final class ItemSprites {
    private static final Map<String, ItemStack> CACHE = new HashMap<>();
    /** Nombres en ingles de las 25 naturalezas, en el orden de CalcData.NATURE. */
    public static final String[] NATURE_EN = {"hardy", "lonely", "brave", "adamant", "naughty", "bold", "docile", "relaxed", "impish",
            "lax", "timid", "hasty", "serious", "jolly", "naive", "modest", "mild", "quiet", "bashful", "rash", "calm", "gentle",
            "sassy", "careful", "quirky"};

    private ItemSprites() {}

    /** Item de Cobblemon por id (acepta guiones); ItemStack.EMPTY si no existe. */
    public static ItemStack item(String id) {
        if (id == null || id.isEmpty()) return ItemStack.EMPTY;
        return CACHE.computeIfAbsent(id, k -> {
            String base = k.replace('-', '_');
            String[] cands = base.equals("charcoal") ? new String[]{"charcoal_stick", "charcoal"} : new String[]{base};
            for (String s : cands) {
                for (String ns : new String[]{"cobblemon", "minecraft"}) {
                    var opt = Registries.ITEM.getOrEmpty(Identifier.of(ns, s));
                    if (opt.isPresent()) return new ItemStack(opt.get());
                }
            }
            return ItemStack.EMPTY;
        });
    }

    public static ItemStack nature(int i) {
        return item(NATURE_EN[Math.max(0, Math.min(24, i))] + "_mint");
    }
}
