package com.cobbleversemenu.reward;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Contenido posible de cada bolsa (config/cobbleverse_menu/bag_loot.json). */
public final class BagLoot {
    private static final Logger LOG = LoggerFactory.getLogger("cobbleverse_menu");

    private record Entry(Item item, int min, int max, int weight) {}

    private record Tier(int minItems, int maxItems, List<Entry> pool) {}

    private static Tier[] TIERS;

    private BagLoot() {}

    public static synchronized void load() {
        Tier[] t = new Tier[5];
        try {
            java.nio.file.Path f = RewardServer.ensure("bag_loot.json");
            try (BufferedReader r = java.nio.file.Files.newBufferedReader(f, java.nio.charset.StandardCharsets.UTF_8)) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                for (int i = 0; i < 5; i++) {
                    JsonObject to = o.has("tier" + (i + 1)) ? o.getAsJsonObject("tier" + (i + 1)) : null;
                    List<Entry> pool = new ArrayList<>();
                    int mn = 1;
                    int mx = 3;
                    if (to != null) {
                        mn = to.has("min_items") ? to.get("min_items").getAsInt() : 1;
                        mx = to.has("max_items") ? to.get("max_items").getAsInt() : 3;
                        JsonArray arr = to.has("pool") ? to.getAsJsonArray("pool") : new JsonArray();
                        for (JsonElement e : arr) {
                            JsonObject eo = e.getAsJsonObject();
                            Identifier id = Identifier.tryParse(eo.get("id").getAsString());
                            if (id == null || !Registries.ITEM.containsId(id)) {
                                LOG.warn("Bolsa tier {}: el objeto '{}' no existe, se ignora.", i + 1, eo.get("id").getAsString());
                                continue;
                            }
                            int a = eo.has("min") ? eo.get("min").getAsInt() : 1;
                            int b = eo.has("max") ? eo.get("max").getAsInt() : a;
                            int w = eo.has("weight") ? eo.get("weight").getAsInt() : 1;
                            pool.add(new Entry(Registries.ITEM.get(id), Math.max(1, a), Math.max(Math.max(1, a), b), Math.max(1, w)));
                        }
                    }
                    t[i] = new Tier(Math.max(0, mn), Math.max(Math.max(0, mn), mx), pool);
                }
            }
        } catch (Exception e) {
            LOG.warn("No se pudo leer bag_loot.json: {}", e.toString());
        }
        TIERS = t;
    }

    public static synchronized List<ItemStack> roll(int tier, Random rnd) {
        if (TIERS == null) load();
        List<ItemStack> out = new ArrayList<>();
        Tier t = tier >= 1 && tier <= 5 ? TIERS[tier - 1] : null;
        if (t == null || t.pool().isEmpty()) return out;
        int k = t.minItems() + rnd.nextInt(t.maxItems() - t.minItems() + 1);
        List<Entry> left = new ArrayList<>(t.pool());
        for (int n = 0; n < k && !left.isEmpty(); n++) {
            int total = 0;
            for (Entry e : left) total += e.weight();
            int pick = rnd.nextInt(total);
            Entry chosen = left.get(left.size() - 1);
            for (Entry e : left) {
                pick -= e.weight();
                if (pick < 0) {
                    chosen = e;
                    break;
                }
            }
            left.remove(chosen);
            out.add(new ItemStack(chosen.item(), chosen.min() + rnd.nextInt(chosen.max() - chosen.min() + 1)));
        }
        return out;
    }
}
