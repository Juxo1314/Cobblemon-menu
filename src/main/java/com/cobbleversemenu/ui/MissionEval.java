package com.cobbleversemenu.ui;

import com.cobbleversemenu.captures.CaptureClient;
import com.cobbleversemenu.data.Categories;
import com.cobbleversemenu.data.Res;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;

/** Reglas comunes de las misiones: objetivo numerico, progreso actual y lista plana de todas las misiones. */
public final class MissionEval {
    public record Def(String title, int goal, int bossIdx, String ctx) {}

    private static List<Def> ALL;
    private static final Map<String, Item> ITEMS = new HashMap<>();
    private static final Pattern NUM = Pattern.compile("(\\d+)");

    private static final String[][] TYPES = {
        {"normal", "normal"}, {"fuego", "fire"}, {"agua", "water"}, {"electrico", "electric"}, {"planta", "grass"},
        {"hielo", "ice"}, {"lucha", "fighting"}, {"veneno", "poison"}, {"tierra", "ground"}, {"volador", "flying"},
        {"psiquico", "psychic"}, {"bicho", "bug"}, {"roca", "rock"}, {"fantasma", "ghost"}, {"dragon", "dragon"},
        {"siniestro", "dark"}, {"acero", "steel"}, {"hada", "fairy"}};

    private MissionEval() {}

    public static int goalOf(String t) {
        Matcher tm = Pattern.compile("(?i)^supera el piso (\\d+)").matcher(Res.norm(t).trim());
        if (tm.find()) return Math.max(1, Integer.parseInt(tm.group(1)));
        if (zonas(t)) return 23;
        if (Res.norm(t).startsWith("supera")) return 1;
        Matcher m = NUM.matcher(t);
        return m.find() ? Math.max(1, Integer.parseInt(m.group(1))) : 1;
    }

    /** Objeto de una mision "Consigue N X" (null si no se reconoce). */
    private static Map<String, String> OVERRIDES;

    private static Item override(String title) {
        if (OVERRIDES == null) {
            OVERRIDES = new HashMap<>();
            JsonObject j = Res.json("menu/itemids.json");
            if (j != null) for (Map.Entry<String, JsonElement> e : j.entrySet()) OVERRIDES.put(e.getKey(), e.getValue().getAsString());
        }
        String id = OVERRIDES.get(Res.norm(title).trim());
        if (id == null) return null;
        for (String one : id.split("\\|")) {
            net.minecraft.util.Identifier ident = net.minecraft.util.Identifier.tryParse(one.trim());
            Item it = ident == null ? null : net.minecraft.registry.Registries.ITEM.get(ident);
            if (it != null && it != net.minecraft.item.Items.AIR) return it;
        }
        return null;
    }

    public static Item itemOf(String title) {
        Item ov = override(title);
        if (ov != null) return ov;
        List<List<Item>> gs = setOf(title);
        if (gs != null) {
            for (List<Item> g : gs) if (!g.isEmpty()) return g.get(0);
            return null;
        }
        if (!Res.norm(title).trim().startsWith("consigue")) return null;
        return ITEMS.computeIfAbsent(title, k -> {
            String rest = k.replaceFirst("(?i)^consigue\\s+(\\d+|un|una|el|la|los|las)\\s+", "").trim();
            return Categories.itemByName(rest);
        });
    }

    /** Objeto de una mision "Elabora N X" (null si no se reconoce). */
    public static Item craftItem(String title) {
        if (!Res.norm(title).trim().startsWith("elabora")) return null;
        return ITEMS.computeIfAbsent(title, k -> {
            String rest = k.replaceFirst("(?i)^elabora\\s+(\\d+|un|una|el|la|los|las)\\s+", "").trim();
            String key = Res.norm(rest).replace(" ", "");
            if (key.endsWith("s")) key = key.substring(0, key.length() - 1);
            if (key.equals("pokesnak") || key.equals("pokesnack")) {
                Item it = net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of("cobblemon", "poke_snack"));
                if (it != net.minecraft.item.Items.AIR) return it;
            }
            return Categories.itemByName(rest);
        });
    }

    /** Clave del contador de incursiones ganadas: "Completa N Incursiones de Tier T" -> raid_tT. */
    public static String raidKey(String title) {
        Matcher m = Pattern.compile("(?i)^completa\\s+\\d+\\s+incursion\\w*\\s+de\\s+tier\\s+(\\d+)").matcher(Res.norm(title).trim());
        return m.find() ? "raid_t" + m.group(1) : null;
    }

    /**
     * Clave del contador de la Torre Batalla para "Supera el Piso N en Formato X (Modo Y y Con/Sin Legendarios)":
     * tower:MODO_DE_BATALLA:MODO_DE_EQUIPO:L|N (el contador guarda el piso mas alto alcanzado).
     */
    public static String towerKey(String title, String ctx) {
        if (ctx == null || !Res.norm(title).trim().startsWith("supera el piso")) return null;
        String n = Res.norm(ctx);
        String mode;
        if (n.contains("formato individual")) mode = "SINGLES";
        else if (n.contains("formato dobles")) mode = "DOUBLES";
        else if (n.contains("formato cooperativo")) mode = n.contains("modo jefe") ? "BOSS" : "COOP_DOUBLES";
        else return null;
        String team = mode.equals("BOSS") ? "*" : n.contains("modo aleatorio") ? "RANDOM" : "NORMAL";
        String leg = n.contains("con legendarios") ? "L" : "N";
        return "tower:" + mode + ":" + team + ":" + leg;
    }

    /** Tipo (en ingles, como Cobblemon) de una mision "Captura N Pokemons de Tipo X"; null si no es de captura. */
    public static String captureType(String title) {
        String n = Res.norm(title).trim();
        if (!n.startsWith("captura")) return null;
        int i = n.indexOf("tipo ");
        if (i < 0) return null;
        String sp = n.substring(i + 5).trim();
        for (String[] t : TYPES) if (sp.equals(t[0])) return t[1];
        return null;
    }

    public static Map<Item, Integer> inventory(MinecraftClient mc) {
        Map<Item, Integer> out = new HashMap<>();
        if (mc == null || mc.player == null) return out;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            var st = inv.getStack(i);
            if (!st.isEmpty()) out.merge(st.getItem(), st.getCount(), Integer::sum);
        }
        return out;
    }

    /** Progreso actual medible por el mod (objetos en la mochila o capturas contadas); 0 si no hay fuente. */
    public static int current(String title, Map<Item, Integer> inv, String ctx) {
        int v = raw(title, inv, ctx);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return v;
        return storeMax(mc.player.getUuid() + "|" + ctx + "|" + title, v);
    }

    /** Misiones que solo cuentan con los contadores propios (los logros de otros mods no valen). */
    public static boolean ownOnly(String title, String ctx) {
        return towerKey(title, ctx) != null || raidKey(title) != null;
    }

    // ---- progreso guardado: una mision completada no se pierde al soltar los objetos ----
    private static com.google.gson.JsonObject store;
    private static long lastSave;
    private static boolean dirty;

    private static java.nio.file.Path storeFile() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("cobbleverse_menu_progress.json");
    }

    private static synchronized com.google.gson.JsonObject store() {
        if (store == null) {
            try {
                java.nio.file.Path p = storeFile();
                store = java.nio.file.Files.exists(p)
                        ? com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(p)).getAsJsonObject()
                        : new com.google.gson.JsonObject();
            } catch (Throwable t) {
                store = new com.google.gson.JsonObject();
            }
        }
        return store;
    }

    private static synchronized int storeMax(String key, int v) {
        com.google.gson.JsonObject s = store();
        int old = s.has(key) ? s.get(key).getAsInt() : 0;
        if (v > old) {
            s.addProperty(key, v);
            dirty = true;
            old = v;
        }
        long now = System.currentTimeMillis();
        if (dirty && now - lastSave > 5000) {
            lastSave = now;
            dirty = false;
            try {
                java.nio.file.Files.writeString(storeFile(), s.toString());
            } catch (Throwable ignored) {
                // sin disco
            }
        }
        return old;
    }

    private static int storeGet(String key) {
        com.google.gson.JsonObject s = store();
        return s.has(key) ? s.get(key).getAsInt() : 0;
    }

    public static boolean zonas(String t) {
        return Res.norm(t).contains("zonas arqueologicas");
    }

    private static Map<String, List<List<Item>>> SETS;
    public static final List<String> UNRESOLVED = new ArrayList<>();

    /** Misiones "Consigue las N X": lista de grupos (cada grupo = alternativas de un mismo objeto); null si no es de conjunto. */
    public static synchronized List<List<Item>> setOf(String title) {
        if (SETS == null) {
            SETS = new HashMap<>();
            JsonObject j = Res.json("menu/idsets.json");
            if (j != null) {
                for (Map.Entry<String, JsonElement> e : j.entrySet()) {
                    List<List<Item>> gs = new ArrayList<>();
                    for (JsonElement el : e.getValue().getAsJsonArray()) {
                        List<Item> g = new ArrayList<>();
                        for (String id : el.getAsString().split("\\|")) {
                            net.minecraft.util.Identifier ident = net.minecraft.util.Identifier.tryParse(id.trim());
                            if (ident == null) continue;
                            Item it = net.minecraft.registry.Registries.ITEM.get(ident);
                            if (it != net.minecraft.item.Items.AIR) g.add(it);
                        }
                        if (g.isEmpty()) UNRESOLVED.add(el.getAsString());
                        gs.add(g);
                    }
                    SETS.put(e.getKey(), gs);
                }
            }
        }
        return SETS.get(Res.norm(title).trim());
    }

    /** Objetos de una mision "Elabora": los PokeSnaks cuentan cualquier objeto "snack" de Cobblemon. */
    private static List<Item> craftItems(String title) {
        if (!Res.norm(title).trim().startsWith("elabora")) return List.of();
        List<Item> out = new ArrayList<>();
        if (Res.norm(title).contains("snak") || Res.norm(title).contains("snack")) {
            for (Item it : net.minecraft.registry.Registries.ITEM) {
                net.minecraft.util.Identifier id = net.minecraft.registry.Registries.ITEM.getId(it);
                if (id.getPath().contains("snack") && !id.getNamespace().equals("minecraft")) out.add(it);
            }
        } else {
            Item it = craftItem(title);
            if (it != null) out.add(it);
        }
        return out;
    }

    private static String craftGroup(String title) {
        String n = Res.norm(title);
        return n.contains("snak") || n.contains("snack") ? "snack" : n.replaceFirst("^elabora\\s+\\d+\\s+", "").trim();
    }

    /** Suma los aumentos de objetos "Elabora" en la mochila: sirve cuando la olla de Cobblemon no cuenta como crafteo. */
    public static void trackCrafts(MinecraftClient mc) {
        if (mc == null || mc.player == null) return;
        Map<Item, Integer> inv = inventory(mc);
        Map<String, Integer> seen = new HashMap<>();
        for (Def d : all()) {
            String grp = craftGroup(d.title());
            if (!d.title().toLowerCase().startsWith("elabora") || seen.containsKey(grp)) continue;
            int now = 0;
            for (Item it : craftItems(d.title())) now += inv.getOrDefault(it, 0);
            seen.put(grp, now);
        }
        for (Map.Entry<String, Integer> e : seen.entrySet()) {
            Integer prev = LASTG.put(e.getKey(), e.getValue());
            if (prev != null && e.getValue() > prev) {
                String k = mc.player.getUuid() + "|craft|" + e.getKey();
                storeMax(k, storeGet(k) + (e.getValue() - prev));
            }
        }
    }
    public static String debugCraft() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return "sin jugador";
        Map<Item, Integer> inv = inventory(mc);
        List<String> ids = new ArrayList<>();
        int now = 0;
        for (Item it : craftItems("Elabora 10 PokeSnaks")) {
            ids.add(net.minecraft.registry.Registries.ITEM.getId(it).toString());
            now += inv.getOrDefault(it, 0);
        }
        return "Objetos snack reconocidos: " + ids + " | en mochila: " + now + " | guardado: "
                + storeGet(mc.player.getUuid() + "|craft|snack") + " | ultimo visto: " + LASTG.get("snack");
    }

    private static final Map<String, Integer> LASTG = new HashMap<>();

    private static int raw(String title, Map<Item, Integer> inv, String ctx) {
        if (zonas(title)) {
            int n = 0;
            for (Map.Entry<String, Integer> e : CaptureClient.counts.entrySet()) if (e.getKey().startsWith("fossil:") && e.getValue() > 0) n++;
            return n;
        }
        List<List<Item>> gs = setOf(title);
        if (gs != null) {
            MinecraftClient m0 = MinecraftClient.getInstance();
            if (m0.player == null) return 0;
            int n = 0;
            for (int i = 0; i < gs.size(); i++) {
                String k = m0.player.getUuid() + "|set|" + Res.norm(title).trim() + "|" + i;
                boolean has = false;
                for (Item it : gs.get(i)) if (inv.getOrDefault(it, 0) > 0) has = true;
                if (has) storeMax(k, 1);
                n += storeGet(k);
            }
            return n;
        }
        String tk = towerKey(title, ctx);
        if (tk != null) return Math.max(0, CaptureClient.counts.getOrDefault(tk, 0) - 1);
        String rk = raidKey(title);
        if (rk != null) return CaptureClient.counts.getOrDefault(rk, 0);
        Item it = itemOf(title);
        if (it != null) return inv.getOrDefault(it, 0);
        if (Res.norm(title).trim().startsWith("elabora")) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null) return 0;
            int stat = 0;
            for (Item cr : craftItems(title)) stat += mc.player.getStatHandler().getStat(net.minecraft.stat.Stats.CRAFTED.getOrCreateStat(cr));
            return Math.max(stat, storeGet(mc.player.getUuid() + "|craft|" + craftGroup(title)));
        }
        String type = captureType(title);
        if (type != null) return CaptureClient.counts.getOrDefault(type, 0);
        return 0;
    }

    // ---- iconos por mision (atlas textures/gui/sprites.png + menu/sprites.json) ----
    private static Map<String, int[]> SPR;
    public static int SPR_W = 2048, SPR_H = 1024;

    public static synchronized int[] sprite(String key) {
        if (SPR == null) {
            SPR = new HashMap<>();
            JsonObject j = Res.json("menu/sprites.json");
            if (j != null) {
                SPR_W = j.get("w").getAsInt();
                SPR_H = j.get("h").getAsInt();
                for (Map.Entry<String, JsonElement> e : j.getAsJsonObject("s").entrySet()) {
                    var a = e.getValue().getAsJsonArray();
                    SPR.put(e.getKey(), new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsInt()});
                }
            }
        }
        return key == null ? null : SPR.get(key);
    }

    /** Clave del icono propio de una mision (capturas, pokeballs, incursiones, torre) o null si no tiene. */
    public static String spriteKey(String title, String ctx) {
        int n = goalOf(title);
        String tk = towerKey(title, ctx);
        if (tk != null) {
            String cx = Res.norm(ctx);
            String f = cx.contains("formato individual") ? "ind" : cx.contains("formato dobles") ? "dob" : "coop";
            String m = cx.contains("modo aleatorio") ? "ale" : cx.contains("modo jefe") ? "jefe" : "est";
            String l = cx.contains("con legendarios") ? "con" : "sin";
            Matcher fm = Pattern.compile("(?i)piso (\\d+)").matcher(title);
            String k = fm.find() ? "tower_" + f + "_" + m + "_" + l + "_" + fm.group(1) : null;
            return sprite(k) != null ? k : null;
        }
        String rk = raidKey(title);
        if (rk != null) {
            Matcher rm = Pattern.compile("(?i)^completa\\s+(\\d+)").matcher(title.trim());
            String k = rm.find() ? "raid_" + rk.substring(6) + "_" + rm.group(1) : null;
            return sprite(k) != null ? k : null;
        }
        String ty = captureType(title);
        if (ty != null) {
            String k = "cap_" + ty + "_" + n;
            return sprite(k) != null ? k : null;
        }
        Item it = itemOf(title);
        if (it != null && Res.norm(title).trim().startsWith("consigue") && Res.norm(title).contains("ball")) {
            String k = "ball_" + net.minecraft.registry.Registries.ITEM.getId(it).getPath() + "_" + n;
            return sprite(k) != null ? k : null;
        }
        return null;
    }

    /** Todas las misiones (hojas del arbol de missions.json); las de Jefes llevan su indice de jefe. */
    public static synchronized List<Def> all() {
        if (ALL != null) return ALL;
        List<Def> out = new ArrayList<>();
        JsonObject j = Res.json("menu/missions.json");
        if (j != null) {
            for (JsonElement e : j.getAsJsonArray("sections")) {
                JsonObject s = e.getAsJsonObject();
                boolean jefes = s.has("id") && s.get("id").getAsString().equals("jefes");
                int[] idx = {0};
                for (JsonElement ch : s.getAsJsonArray("children")) leaves(ch.getAsJsonObject(), jefes, idx, out, s.get("id").getAsString());
            }
        }
        ALL = out;
        return out;
    }

    private static void leaves(JsonObject o, boolean jefes, int[] idx, List<Def> out, String ctx) {
        if (o.has("children")) {
            for (JsonElement e : o.getAsJsonArray("children")) leaves(e.getAsJsonObject(), jefes, idx, out, ctx + "/" + o.get("t").getAsString());
        } else {
            String t = o.get("t").getAsString();
            out.add(new Def(t, goalOf(t), jefes ? idx[0]++ : -1, ctx));
        }
    }
}
