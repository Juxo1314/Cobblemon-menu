package com.cobbleversemenu.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;

/**
 * Datos de aparicion de Cobblemon (spawn_pool_world + spawn_detail_presets).
 * Se leen del servidor integrado (mundo local / LAN) o, si no hay, de assets/cobbleverse_menu/menu/spawns.json.
 */
public final class SpawnData {
    public record Spawn(String bucket, String level, String context, String form, List<String> biomes,
                        List<String> excludedBiomes, List<String> conditions) {}

    public enum Status { OK, NO_DATA }

    private static Object loadedFor;
    private static Map<String, List<Spawn>> BY = new HashMap<>();
    private static Status status = Status.NO_DATA;

    private SpawnData() {}

    public static String key(String name) {
        String n = name.toLowerCase();
        int c = n.indexOf(':');
        if (c >= 0) n = n.substring(c + 1);
        return n.replaceAll("[^a-z0-9]", "");
    }

    public static Status status() {
        ensure();
        return status;
    }

    public static List<Spawn> spawns(String speciesKey) {
        ensure();
        return BY.getOrDefault(key(speciesKey), List.of());
    }

    private static void ensure() {
        MinecraftServer server = MinecraftClient.getInstance().getServer();
        Object token = server != null ? server : "bundled";
        if (token == loadedFor) return;
        loadedFor = token;
        BY = new HashMap<>();
        status = Status.NO_DATA;
        try {
            if (server != null) loadFromManager(server.getResourceManager());
        } catch (Throwable t) {
            System.err.println("[cobbleverse_menu] No se pudieron leer los spawns: " + t);
        }
        if (BY.isEmpty()) loadBundled();
        if (!BY.isEmpty()) status = Status.OK;
    }

    private static void loadFromManager(ResourceManager rm) throws Exception {
        Map<String, JsonObject> presets = new HashMap<>();
        for (Map.Entry<Identifier, Resource> e : rm.findResources("spawn_detail_presets", i -> i.getPath().endsWith(".json")).entrySet()) {
            try (BufferedReader r = e.getValue().getReader()) {
                String p = e.getKey().getPath();
                String name = p.substring(p.lastIndexOf('/') + 1, p.length() - 5);
                presets.put(name, JsonParser.parseReader(r).getAsJsonObject());
            } catch (Exception ignored) {
                // preset ilegible
            }
        }
        for (Map.Entry<Identifier, Resource> e : rm.findResources("spawn_pool_world", i -> i.getPath().endsWith(".json")).entrySet()) {
            try (BufferedReader r = e.getValue().getReader()) {
                JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
                if (!root.has("spawns")) continue;
                for (JsonElement se : root.getAsJsonArray("spawns")) add(se.getAsJsonObject(), presets);
            } catch (Exception ignored) {
                // archivo ilegible
            }
        }
    }

    /** Formato de reserva: {"especie":[ {entrada de spawn}, ... ]} */
    private static void loadBundled() {
        JsonObject o = Res.json("menu/spawns.json");
        if (o == null) return;
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            if (!e.getValue().isJsonArray()) continue;
            for (JsonElement se : e.getValue().getAsJsonArray()) {
                JsonObject s = se.getAsJsonObject();
                if (!s.has("pokemon")) s.addProperty("pokemon", e.getKey());
                add(s, Map.of());
            }
        }
    }

    private static void add(JsonObject e, Map<String, JsonObject> presets) {
        if (e.has("herdablePokemon")) {
            for (JsonElement h : e.getAsJsonArray("herdablePokemon")) {
                JsonObject copy = e.deepCopy();
                copy.remove("herdablePokemon");
                copy.addProperty("pokemon", h.getAsJsonObject().get("pokemon").getAsString());
                add(copy, presets);
            }
            return;
        }
        if (!e.has("pokemon") || !e.get("pokemon").isJsonPrimitive()) return;
        String[] tokens = e.get("pokemon").getAsString().trim().split("\\s+");
        String species = key(tokens[0]);
        String form = "";
        for (String t : tokens) if (t.toLowerCase().startsWith("form=")) form = t.substring(5);
        JsonObject cond = e.has("condition") ? e.getAsJsonObject("condition").deepCopy() : new JsonObject();
        JsonObject anti = e.has("anticondition") ? e.getAsJsonObject("anticondition").deepCopy() : new JsonObject();
        String context = e.has("context") ? e.get("context").getAsString() : "grounded";
        String bucket = e.has("bucket") ? e.get("bucket").getAsString() : "";
        if (e.has("presets")) {
            for (JsonElement pe : e.getAsJsonArray("presets")) {
                JsonObject p = presets.get(pe.getAsString());
                if (p == null) continue;
                if (p.has("condition")) merge(cond, p.getAsJsonObject("condition"));
                if (p.has("anticondition")) merge(anti, p.getAsJsonObject("anticondition"));
                if (!e.has("context") && p.has("context")) context = p.get("context").getAsString();
                if (!e.has("bucket") && p.has("bucket")) bucket = p.get("bucket").getAsString();
            }
        }
        List<String> biomes = strings(cond, "biomes");
        List<String> excluded = strings(anti, "biomes");
        List<String> lines = new ArrayList<>(describe(cond, false));
        lines.addAll(describe(anti, true));
        String level = e.has("level") ? e.get("level").getAsString() : "";
        Spawn s = new Spawn(bucket, level, context, form, biomes, excluded, lines);
        List<Spawn> list = BY.computeIfAbsent(species, k -> new ArrayList<>());
        if (!list.contains(s)) list.add(s);
    }

    private static void merge(JsonObject dst, JsonObject src) {
        for (Map.Entry<String, JsonElement> e : src.entrySet()) {
            if (!dst.has(e.getKey())) {
                dst.add(e.getKey(), e.getValue().deepCopy());
            } else if (dst.get(e.getKey()).isJsonArray() && e.getValue().isJsonArray()) {
                Set<String> have = new LinkedHashSet<>();
                for (JsonElement x : dst.getAsJsonArray(e.getKey())) have.add(x.toString());
                for (JsonElement x : e.getValue().getAsJsonArray()) if (have.add(x.toString())) dst.getAsJsonArray(e.getKey()).add(x.deepCopy());
            }
        }
    }

    private static List<String> strings(JsonObject o, String k) {
        List<String> out = new ArrayList<>();
        if (!o.has(k)) return out;
        JsonElement v = o.get(k);
        if (v.isJsonArray()) for (JsonElement x : v.getAsJsonArray()) out.add(x.getAsString());
        else if (v.isJsonPrimitive()) out.add(v.getAsString());
        return out;
    }

    // ---------------------------------------------------------------- condiciones en español

    private static String blockName(String id) {
        if (id.startsWith("#")) return BiomeNames.plain(id);
        try {
            Identifier ident = Identifier.tryParse(id);
            if (ident != null && Registries.BLOCK.containsId(ident)) {
                Block b = Registries.BLOCK.get(ident);
                return b.getName().getString();
            }
        } catch (Throwable ignored) {
            // id raro
        }
        return BiomeNames.plain(id);
    }

    private static String join(List<String> l) {
        return String.join(", ", l);
    }

    private static String time(String t) {
        return switch (t.toLowerCase()) {
            case "day" -> "Día";
            case "night" -> "Noche";
            case "dawn" -> "Amanecer";
            case "dusk" -> "Atardecer";
            case "noon" -> "Mediodía";
            case "midnight" -> "Medianoche";
            case "any" -> "Cualquier hora";
            default -> t;
        };
    }

    public static String contextName(String c) {
        return switch (c.toLowerCase()) {
            case "grounded" -> "En tierra";
            case "submerged" -> "Bajo el agua";
            case "surface" -> "Superficie del agua";
            case "seafloor" -> "Fondo marino";
            case "lavafloor" -> "Fondo de lava";
            case "lavasurface" -> "Superficie de lava";
            case "air", "flying" -> "En el aire";
            default -> c;
        };
    }

    public static String bucketName(String b) {
        return switch (b.toLowerCase()) {
            case "common" -> "Común";
            case "uncommon" -> "Poco común";
            case "rare" -> "Raro";
            case "ultra-rare" -> "Ultra raro";
            default -> b;
        };
    }

    private static boolean allTags(List<String> l) {
        for (String x : l) if (!x.startsWith("#")) return false;
        return true;
    }

    private static List<String> noTags(List<String> l) {
        List<String> o = new ArrayList<>();
        for (String x : l) if (!x.startsWith("#")) o.add(x);
        return o;
    }

    /** Condiciones en lenguaje sencillo. Las "anti" solo muestran lo importante (clima, hora, estructuras). */
    private static List<String> describe(JsonObject c, boolean anti) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : c.entrySet()) {
            String k = e.getKey();
            JsonElement v = e.getValue();
            String s = null;
            try {
                if (anti) {
                    switch (k) {
                        case "structures" -> s = "No aparece en: " + join(mapList(v, SpawnData::pretty));
                        case "timeRange" -> s = "No aparece de: " + time(v.getAsString());
                        case "isRaining" -> s = v.getAsBoolean() ? "No aparece con lluvia" : "Solo aparece con lluvia";
                        case "isThundering" -> s = v.getAsBoolean() ? "No aparece con tormenta" : "Solo aparece con tormenta";
                        default -> { }
                    }
                } else {
                    switch (k) {
                        case "timeRange" -> s = "Hora: " + time(v.getAsString());
                        case "isRaining" -> s = v.getAsBoolean() ? "Cuando llueve" : "Con clima despejado";
                        case "isThundering" -> s = v.getAsBoolean() ? "Durante tormentas" : null;
                        case "canSeeSky" -> s = v.getAsBoolean() ? "Al aire libre (con cielo visible)" : "Bajo techo o en cuevas";
                        case "minSkyLight" -> s = v.getAsInt() >= 8 ? "Al aire libre (con cielo visible)" : null;
                        case "maxSkyLight" -> s = v.getAsInt() <= 7 ? "Bajo techo o en cuevas" : null;
                        case "minLight" -> s = v.getAsInt() >= 8 ? "En lugares con luz" : null;
                        case "maxLight" -> s = v.getAsInt() <= 7 ? "En lugares oscuros" : null;
                        case "minY" -> s = "A partir de la altura Y=" + v.getAsInt();
                        case "maxY" -> s = "Hasta la altura Y=" + v.getAsInt();
                        case "moonPhase" -> s = "Con cierta fase lunar";
                        case "neededBaseBlocks" -> {
                            List<String> l = noTags(mapList(v, SpawnData::blockName));
                            if (!l.isEmpty()) s = "Sobre el bloque: " + join(l);
                        }
                        case "neededNearbyBlocks" -> {
                            List<String> l = noTags(mapList(v, SpawnData::blockName));
                            if (!l.isEmpty()) s = "Cerca del bloque: " + join(l);
                        }
                        case "structures" -> s = "Dentro de: " + join(mapList(v, SpawnData::pretty));
                        case "dimensions" -> s = "Dimensión: " + join(mapList(v, SpawnData::pretty));
                        case "fluidIsSource" -> s = null;
                        case "fluidBlock" -> s = "En: " + join(mapList(v, SpawnData::blockName));
                        case "isSlimeChunk" -> s = v.getAsBoolean() ? "En chunks de slimes" : null;
                        default -> { }
                    }
                }
            } catch (Throwable ignored) {
                s = null;
            }
            if (s != null) out.add(s);
        }
        return out;
    }

    private static String pretty(String id) {
        String p = BiomeNames.plain(id);
        return switch (p.toLowerCase()) {
            case "village", "aldea" -> "Aldea";
            default -> p;
        };
    }

    private static List<String> mapList(JsonElement v, java.util.function.Function<String, String> f) {
        List<String> out = new ArrayList<>();
        if (v.isJsonArray()) {
            for (JsonElement x : (JsonArray) v) out.add(f.apply(x.getAsString()));
        } else {
            out.add(f.apply(v.getAsString()));
        }
        return out;
    }
}
