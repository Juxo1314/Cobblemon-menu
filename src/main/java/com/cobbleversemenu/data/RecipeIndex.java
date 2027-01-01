package com.cobbleversemenu.data;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.RecipeManager;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.ShapedRecipe;
import net.minecraft.recipe.SmithingRecipe;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.Identifier;

/**
 * Indice de recetas del cliente (crafteo y herreria). Se reconstruye cuando cambia el RecipeManager del mundo.
 * Las recetas de otros tipos (hornos, ollas, etc.) no se muestran en esta version.
 */
public final class RecipeIndex {
    /** Receta lista para dibujar: w x h celdas (cada celda = lista de items alternativos). */
    public record View(boolean smithing, int w, int h, List<List<ItemStack>> cells, ItemStack result) {}

    private static RecipeManager cached;
    private static final Map<Item, List<RecipeEntry<?>>> BY = new HashMap<>();
    private static final Map<Item, Set<Item>> USED = new HashMap<>();
    private static final Map<Identifier, List<List<ItemStack>>> SMITH = new HashMap<>();
    private static final Set<Identifier> SELF = new HashSet<>();

    private RecipeIndex() {}

    private static RegistryWrapper.WrapperLookup lookup() {
        ClientWorld w = MinecraftClient.getInstance().world;
        return w == null ? null : w.getRegistryManager();
    }

    private static void ensure() {
        ClientWorld w = MinecraftClient.getInstance().world;
        if (w == null) {
            BY.clear();
            USED.clear();
            SMITH.clear();
            SELF.clear();
            cached = null;
            return;
        }
        RecipeManager rm = w.getRecipeManager();
        if (rm == cached) return;
        cached = rm;
        BY.clear();
        USED.clear();
        SMITH.clear();
        SELF.clear();
        RegistryWrapper.WrapperLookup lk = w.getRegistryManager();
        for (RecipeEntry<?> e : rm.values()) {
            try {
                Recipe<?> r = e.value();
                Object type = r.getType();
                boolean craft = type == RecipeType.CRAFTING;
                boolean smith = type == RecipeType.SMITHING;
                if (!craft && !smith) continue;
                ItemStack res = r.getResult(lk);
                if (res.isEmpty()) continue;
                BY.computeIfAbsent(res.getItem(), k -> new ArrayList<>()).add(e);
                if (selfRef(r, res.getItem(), smith)) SELF.add(e.id());
                if (craft) {
                    for (Ingredient ing : r.getIngredients()) {
                        for (ItemStack s : ing.getMatchingStacks()) {
                            USED.computeIfAbsent(s.getItem(), k -> new LinkedHashSet<>()).add(res.getItem());
                        }
                    }
                }
            } catch (Throwable ignored) {
                // una receta rara no debe romper el menu
            }
        }
        // las recetas que usan su propio resultado como ingrediente (p.ej. aplicar cebo a la PokeCaña) van al final
        for (List<RecipeEntry<?>> l : BY.values()) l.sort((a, b) -> Boolean.compare(SELF.contains(a.id()), SELF.contains(b.id())));
    }

    private static boolean selfRef(Recipe<?> r, Item out, boolean smith) {
        try {
            if (smith && r instanceof SmithingRecipe sr) return sr.testBase(new ItemStack(out));
            for (Ingredient ing : r.getIngredients()) {
                for (ItemStack s : ing.getMatchingStacks()) if (s.getItem() == out) return true;
            }
        } catch (Throwable ignored) {
            // sin datos suficientes: no es autorreferente
        }
        return false;
    }

    public static List<RecipeEntry<?>> recipes(Item item) {
        ensure();
        return BY.getOrDefault(item, List.of());
    }

    public static boolean has(Item item) {
        ensure();
        return BY.containsKey(item);
    }

    public static List<Item> usedIn(Item item) {
        ensure();
        return new ArrayList<>(USED.getOrDefault(item, Set.of()));
    }

    private static List<ItemStack> alts(Ingredient ing) {
        if (ing.isEmpty()) return List.of();
        return Arrays.asList(ing.getMatchingStacks());
    }

    public static View view(RecipeEntry<?> e) {
        Recipe<?> r = e.value();
        ItemStack res = r.getResult(lookup());
        if (r instanceof SmithingRecipe sr) {
            List<List<ItemStack>> cells = SMITH.computeIfAbsent(e.id(), k -> smithingParts(sr));
            return new View(true, 3, 1, cells, res);
        }
        int w = 3;
        int h = 3;
        List<Ingredient> ings = r.getIngredients();
        List<List<ItemStack>> cells = new ArrayList<>();
        if (r instanceof ShapedRecipe sh) {
            w = sh.getWidth();
            h = sh.getHeight();
        }
        for (Ingredient ing : ings) cells.add(alts(ing));
        while (cells.size() < w * h) cells.add(List.of());
        return new View(false, w, h, cells, res);
    }

    /** Herreria: busca en el registro que items aceptan molde, base y mejora (maximo 8 por casilla). */
    private static List<List<ItemStack>> smithingParts(SmithingRecipe sr) {
        List<ItemStack> t = new ArrayList<>();
        List<ItemStack> b = new ArrayList<>();
        List<ItemStack> a = new ArrayList<>();
        for (Item item : Registries.ITEM) {
            ItemStack s = new ItemStack(item);
            try {
                if (t.size() < 8 && sr.testTemplate(s)) t.add(s);
                if (b.size() < 8 && sr.testBase(s)) b.add(s);
                if (a.size() < 8 && sr.testAddition(s)) a.add(s);
            } catch (Throwable ignored) {
                // algunos tests pueden fallar con items especiales
            }
        }
        return List.of(t, b, a);
    }

    /** Vista previa para el tooltip: 9 celdas (3x3) con el primer item de cada ingrediente. */
    public static List<ItemStack> preview(Item item) {
        List<RecipeEntry<?>> recs = recipes(item);
        if (recs.isEmpty()) return null;
        View v = view(recs.get(0));
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < 9; i++) out.add(ItemStack.EMPTY);
        if (v.smithing()) {
            for (int i = 0; i < 3; i++) {
                List<ItemStack> c = v.cells().get(i);
                if (!c.isEmpty()) out.set(3 + i, c.get(0));
            }
            return out;
        }
        for (int i = 0; i < v.cells().size() && i < v.w() * v.h(); i++) {
            int x = i % v.w();
            int y = i / v.w();
            if (x >= 3 || y >= 3) continue;
            List<ItemStack> c = v.cells().get(i);
            if (!c.isEmpty()) out.set(y * 3 + x, c.get(0));
        }
        return out;
    }

    /** Materiales sin receta necesarios para fabricar 1 unidad (usa siempre la primera receta). */
    public static Map<Item, Integer> baseMaterials(Item item) {
        Map<Item, Integer> out = new LinkedHashMap<>();
        collect(item, 1, out, new HashSet<>());
        return out;
    }

    private static boolean cyclic(Item root, Item cur, int depth) {
        if (depth > 5) return false;
        List<RecipeEntry<?>> recs = recipes(cur);
        if (recs.isEmpty()) return false;
        Recipe<?> r = recs.get(0).value();
        if (r instanceof SmithingRecipe) return false;
        for (Ingredient ing : r.getIngredients()) {
            if (ing.isEmpty()) continue;
            ItemStack[] m = ing.getMatchingStacks();
            if (m.length == 0) continue;
            Item next = m[0].getItem();
            if (next == root) return true;
            if (cyclic(root, next, depth + 1)) return true;
        }
        return false;
    }

    private static void collect(Item item, int qty, Map<Item, Integer> out, Set<Item> path) {
        List<RecipeEntry<?>> recs = recipes(item);
        // lingotes/bloques/pepitas se fabrican unos de otros (ciclo): se tratan como material base
        if (recs.isEmpty() || cyclic(item, item, 0) || SELF.contains(recs.get(0).id()) || path.contains(item) || path.size() > 6) {
            out.merge(item, qty, Integer::sum);
            return;
        }
        Recipe<?> r = recs.get(0).value();
        if (r instanceof SmithingRecipe) {
            out.merge(item, qty, Integer::sum);
            return;
        }
        int per = Math.max(1, r.getResult(lookup()).getCount());
        int crafts = (qty + per - 1) / per;
        path.add(item);
        for (Ingredient ing : r.getIngredients()) {
            if (ing.isEmpty()) continue;
            ItemStack[] m = ing.getMatchingStacks();
            if (m.length == 0) continue;
            collect(m[0].getItem(), crafts, out, path);
        }
        path.remove(item);
    }
}
