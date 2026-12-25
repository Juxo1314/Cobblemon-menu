package com.cobbleversemenu.compat;

import com.cobbleversemenu.data.Res;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.joml.Quaternionf;

/**
 * Puente por reflexion con Cobblemon 1.8.x (y por tanto con addons como Mega Showdown, que registran sus
 * formas dentro de Cobblemon). No hay dependencia de compilacion: si algo cambia, se desactiva solo y el menu
 * muestra marcadores en lugar de modelos.
 */
public final class CobblemonBridge {
    public record Variant(String label, Set<String> aspects) {}

    private static final String P = "com.cobblemon.mod.common.";
    private static JsonObject cfg;
    private static boolean failed;
    private static boolean logged;

    private static Class<?> speciesRegistry;
    private static Method getByDex;
    private static Method drawDefault;
    private static Constructor<?> floatingCtor;
    private static Method setAspects;
    private static Method updateAge;
    private static Object poseProfile;
    private static Object transformDefault;

    private static final Map<Integer, Identifier> IDS = new HashMap<>();
    private static final Map<Integer, Object> SPECIES = new HashMap<>();
    private static final Map<String, Object[]> STATES = new HashMap<>();   // key -> {state, aspectsKey}
    private static final Map<Identifier, List<Variant>> VARIANTS = new HashMap<>();
    private static Map<String, Object[]> typeMap;
    private static final Map<Identifier, int[]> SHEET = new HashMap<>();

    private CobblemonBridge() {}

    private static void fail(Throwable t) {
        failed = true;
        if (!logged) {
            logged = true;
            System.err.println("[cobbleverse_menu] No se pudo usar Cobblemon por reflexion: " + t);
            t.printStackTrace();
        }
    }

    private static boolean init() {
        if (failed) return false;
        if (drawDefault != null) return true;
        try {
            speciesRegistry = Class.forName(P + "api.pokemon.PokemonSpecies");
            getByDex = speciesRegistry.getMethod("getByPokedexNumber", int.class, String.class);
            Class<?> utils = Class.forName(P + "client.gui.PokemonGuiUtilsKt");
            for (Method m : utils.getMethods()) {
                if (m.getName().equals("drawProfilePokemon$default") && m.getParameterCount() == 19
                        && m.getParameterTypes()[0] == Identifier.class) {
                    drawDefault = m;
                }
            }
            if (drawDefault == null) throw new NoSuchMethodException("drawProfilePokemon$default(Identifier,...)");
            Class<?> floating = Class.forName(P + "client.render.models.blockbench.FloatingState");
            floatingCtor = floating.getConstructor();
            Class<?> posable = Class.forName(P + "client.render.models.blockbench.PosableState");
            setAspects = posable.getMethod("setCurrentAspects", Set.class);
            try {
                updateAge = posable.getMethod("updateAge", int.class);
            } catch (Throwable ignored) {
                updateAge = null;
            }
            Class<?> pose = Class.forName(P + "entity.PoseType");
            Object[] consts = pose.getEnumConstants();
            poseProfile = consts[0];
            for (Object o : consts) if (o.toString().equals("PROFILE")) poseProfile = o;
            Class<?> tt = drawDefault.getParameterTypes()[7];
            Object[] tc = tt.getEnumConstants();
            transformDefault = tc != null && tc.length > 0 ? tc[0] : null;
            return true;
        } catch (Throwable t) {
            fail(t);
            return false;
        }
    }

    public static boolean available() {
        return init();
    }

    // ------------------------------------------------------------ especies

    private static Object species(int dex) {
        if (!init()) return null;
        if (SPECIES.containsKey(dex)) return SPECIES.get(dex);
        Object s = null;
        try {
            s = getByDex.invoke(null, dex, "cobblemon");
        } catch (Throwable t) {
            // sin esa especie
        }
        SPECIES.put(dex, s);
        return s;
    }

    public static Identifier speciesId(int dex) {
        if (IDS.containsKey(dex)) return IDS.get(dex);
        Identifier id = null;
        Object s = species(dex);
        if (s != null) {
            try {
                id = (Identifier) s.getClass().getMethod("getResourceIdentifier").invoke(s);
            } catch (Throwable t) {
                fail(t);
            }
        }
        IDS.put(dex, id);
        return id;
    }

    private static final Map<Identifier, List<Set<String>>> RAW = new HashMap<>();

    /** Todos los conjuntos de aspectos que usan los resolvers de modelo de una especie (Cobblemon y addons). */
    private static List<Set<String>> rawAspectSets(Identifier id) {
        List<Set<String>> cached = RAW.get(id);
        if (cached != null) return cached;
        List<Set<String>> out = new ArrayList<>();
        try {
            Map<Identifier, Resource> found = MinecraftClient.getInstance().getResourceManager()
                    .findResources("bedrock/pokemon/resolvers", i -> i.getPath().endsWith(".json"));
            for (Resource res : found.values()) {
                try (BufferedReader r = res.getReader()) {
                    JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                    if (!o.has("species") || !o.get("species").getAsString().equals(id.toString())) continue;
                    if (o.has("aspects") && o.get("aspects").isJsonArray()) out.add(strSet(o.getAsJsonArray("aspects")));
                    if (!o.has("variations")) continue;
                    for (JsonElement ve : o.getAsJsonArray("variations")) {
                        JsonObject v = ve.getAsJsonObject();
                        if (v.has("aspects") && v.get("aspects").isJsonArray()) out.add(strSet(v.getAsJsonArray("aspects")));
                    }
                } catch (Throwable ignored) {
                    // un resolver ilegible no importa
                }
            }
        } catch (Throwable t) {
            // sin resolvers
        }
        RAW.put(id, out);
        return out;
    }

    private static Set<String> strSet(JsonArray a) {
        Set<String> s = new LinkedHashSet<>();
        for (JsonElement x : a) s.add(x.getAsString());
        return s;
    }

    /** Aspectos de la forma Mega (tag "", "X", "Y", "Z"): primero de los resolvers (exactos), luego de las formas. */
    public static Set<String> megaAspects(int dex, String tag) {
        Identifier id = speciesId(dex);
        if (id != null) {
            String t = tag.toLowerCase();
            Set<String> best = null;
            for (Set<String> set : rawAspectSets(id)) {
                for (String a : set) {
                    String l = a.toLowerCase();
                    if (!l.contains("mega") || l.contains("shiny")) continue;
                    boolean suffix = l.endsWith("x") || l.endsWith("y") || l.endsWith("z");
                    boolean matchesTag = t.isEmpty() ? !suffix : (l.endsWith("_" + t) || l.endsWith("-" + t));
                    if (matchesTag) return set.stream().filter(x -> !x.equalsIgnoreCase("shiny")).collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
                    if (best == null && t.isEmpty()) best = set;
                }
            }
            if (best != null) return best;
        }
        return formAspects(dex, true, tag);
    }

    public static Set<String> gmaxAspects(int dex) {
        Identifier id = speciesId(dex);
        if (id != null) {
            for (Set<String> set : rawAspectSets(id)) {
                for (String a : set) {
                    String l = a.toLowerCase();
                    if ((l.contains("gmax") || l.contains("gigantamax")) && !l.contains("shiny")) return new LinkedHashSet<>(set);
                }
            }
        }
        return formAspects(dex, false, "");
    }

    @SuppressWarnings("unchecked")
    private static Set<String> formAspects(int dex, boolean mega, String tag) {
        Set<String> out = new LinkedHashSet<>();
        Object s = species(dex);
        if (s == null) return out;
        try {
            List<Object> forms = (List<Object>) s.getClass().getMethod("getForms").invoke(s);
            for (Object f : forms) {
                String name = ((String) f.getClass().getMethod("getName").invoke(f)).toLowerCase();
                boolean isMega = name.contains("mega");
                boolean isGmax = name.contains("gmax") || name.contains("gigantamax");
                if (mega ? !isMega : !isGmax) continue;
                if (mega && !tag.isEmpty() && !name.replace("-", "_").endsWith("_" + tag.toLowerCase()) && !name.endsWith(tag.toLowerCase())) continue;
                List<String> asp = (List<String>) f.getClass().getMethod("getAspects").invoke(f);
                out.addAll(asp);
                if (out.isEmpty()) out.add(name);
                return out;
            }
        } catch (Throwable t) {
            fail(t);
        }
        if (out.isEmpty()) out.add(mega ? (tag.isEmpty() ? "mega" : "mega_" + tag.toLowerCase()) : "gmax");
        return out;
    }

    // ------------------------------------------------------------ variantes

    /** Variantes de color/aspecto leidas de los resolvers de modelo de Cobblemon (bedrock/pokemon/resolvers). */
    public static List<Variant> variants(int dex) {
        Identifier id = speciesId(dex);
        List<Variant> list = new ArrayList<>();
        list.add(new Variant("Normal", Set.of()));
        if (id == null) return list;
        List<Variant> cached = VARIANTS.get(id);
        if (cached != null) return cached;
        Set<String> seen = new LinkedHashSet<>();
        try {
            Map<Identifier, Resource> found = MinecraftClient.getInstance().getResourceManager()
                    .findResources("bedrock/pokemon/resolvers", i -> i.getPath().endsWith(".json"));
            for (Map.Entry<Identifier, Resource> e : found.entrySet()) {
                try (BufferedReader r = e.getValue().getReader()) {
                    JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                    if (!o.has("species") || !o.get("species").getAsString().equals(id.toString())) continue;
                    if (!o.has("variations")) continue;
                    for (JsonElement ve : o.getAsJsonArray("variations")) {
                        JsonObject v = ve.getAsJsonObject();
                        if (!v.has("aspects")) continue;
                        JsonArray a = v.getAsJsonArray("aspects");
                        Set<String> asp = new LinkedHashSet<>();
                        boolean skip = false;
                        for (JsonElement x : a) {
                            String s = x.getAsString();
                            String l = s.toLowerCase();
                            if (l.contains("shiny") || l.contains("mega") || l.contains("gmax") || l.contains("gigantamax")) skip = true;
                            asp.add(s);
                        }
                        if (skip || asp.isEmpty()) continue;
                        String label = String.join(" + ", asp).replace('_', ' ').replace('-', ' ');
                        if (seen.add(label)) list.add(new Variant(label, asp));
                    }
                } catch (Throwable ignored) {
                    // un resolver ilegible no importa
                }
            }
        } catch (Throwable t) {
            // sin variantes
        }
        VARIANTS.put(id, list);
        return list;
    }

    // ------------------------------------------------------------ modelo 3D

    /**
     * Dibuja el modelo 3D dentro del rectangulo. Devuelve false si no se pudo (el llamador dibuja un marcador).
     * scale/yFrac se leen de menu/settings.json para poder ajustarlos sin recompilar.
     */
    public static boolean drawModel(DrawContext c, int dex, Set<String> aspects, int x, int y, int w, int h) {
        if (!init()) return false;
        Identifier id = speciesId(dex);
        if (id == null) return false;
        if (cfg == null) {
            cfg = Res.json("menu/settings.json");
            if (cfg == null) cfg = new JsonObject();
        }
        float scaleK = cfg.has("model_scale") ? cfg.get("model_scale").getAsFloat() : 0.45f;
        float yFrac = cfg.has("model_y") ? cfg.get("model_y").getAsFloat() : 0.11f;
        float pitch = cfg.has("model_pitch") ? cfg.get("model_pitch").getAsFloat() : 13f;
        float yaw = cfg.has("model_yaw") ? cfg.get("model_yaw").getAsFloat() : 35f;
        MatrixStack ms = c.getMatrices();
        boolean pushed = false;
        try {
            String aKey = String.join(",", aspects);
            String key = id + "|" + aKey;
            Object[] st = STATES.get(key);
            if (st == null) {
                Object state = floatingCtor.newInstance();
                setAspects.invoke(state, new LinkedHashSet<>(aspects));
                st = new Object[] {state};
                STATES.put(key, st);
            }
            if (updateAge != null) updateAge.invoke(st[0], (int) (Util.getMeasuringTimeMs() / 50));
            c.draw();
            ms.push();
            pushed = true;
            ms.translate(x + w / 2.0, y + h * yFrac, 100.0);
            Quaternionf rot = new Quaternionf().rotationXYZ((float) Math.toRadians(pitch), (float) Math.toRadians(yaw), 0f);
            float scale = Math.min(w, h) * scaleK;
            Object[] args = new Object[19];
            args[0] = id;
            args[1] = ms;
            args[2] = rot;
            args[3] = poseProfile;
            args[4] = st[0];
            args[5] = 0f;
            args[6] = scale;
            args[7] = transformDefault;
            args[8] = false;
            args[9] = false;
            for (int i = 10; i <= 15; i++) args[i] = 0f;
            args[16] = 0;
            args[17] = 0x1FF80;   // parametros 7..16 con su valor por defecto de Cobblemon
            args[18] = null;
            drawDefault.invoke(null, args);
            return true;
        } catch (Throwable t) {
            fail(t instanceof java.lang.reflect.InvocationTargetException ite && ite.getCause() != null ? ite.getCause() : t);
            return false;
        } finally {
            if (pushed) ms.pop();
        }
    }

    // ------------------------------------------------------------ iconos de tipo

    @SuppressWarnings("unchecked")
    private static Map<String, Object[]> types() {
        if (typeMap != null) return typeMap;
        Map<String, Object[]> m = new HashMap<>();
        try {
            if (init()) {
                Collection<Object> all = (Collection<Object>) speciesRegistry.getMethod("getImplemented").invoke(null);
                for (Object s : all) {
                    for (String getter : new String[] {"getPrimaryType", "getSecondaryType"}) {
                        Object t = s.getClass().getMethod(getter).invoke(s);
                        if (t == null || m.size() >= 18) continue;
                        String name = String.valueOf(t.getClass().getMethod("getName").invoke(t)).toLowerCase();
                        if (m.containsKey(name)) continue;
                        Identifier tex = (Identifier) t.getClass().getMethod("getResourceLocation").invoke(t);
                        int idx = (Integer) t.getClass().getMethod("getTextureXMultiplier").invoke(t);
                        m.put(name, new Object[] {tex, idx});
                    }
                    if (m.size() >= 18) break;
                }
            }
        } catch (Throwable t) {
            fail(t);
        }
        if (!m.isEmpty()) typeMap = m;   // si todavia no hay especies, se reintenta
        return m;
    }

    private static final String[] TYPE_ORDER = {"normal", "fire", "water", "grass", "electric", "ice", "fighting", "poison",
            "ground", "flying", "psychic", "bug", "rock", "ghost", "dragon", "dark", "steel", "fairy"};
    private static final Identifier TYPES_TEX = Identifier.of("cobblemon", "textures/gui/types.png");
    private static int[] typesDim;

    /** Dibuja el icono redondo de tipo de Cobblemon (tira types.png: 18 iconos cuadrados). false si no esta. */
    public static boolean drawTypeIcon(DrawContext c, String type, int x, int y, int size) {
        int idx = -1;
        for (int i = 0; i < TYPE_ORDER.length; i++) if (TYPE_ORDER[i].equals(type)) idx = i;
        if (idx < 0) return false;
        if (typesDim == null) {
            try (var in = MinecraftClient.getInstance().getResourceManager().getResource(TYPES_TEX).orElseThrow().getInputStream();
                 NativeImage img = NativeImage.read(in)) {
                typesDim = new int[] {img.getWidth(), img.getHeight()};
            } catch (Throwable t) {
                typesDim = new int[] {0, 0};
            }
        }
        if (typesDim[0] == 0) return false;
        int cell = typesDim[1];
        c.drawTexture(TYPES_TEX, x, y, size, size, idx * cell, 0, cell, cell, typesDim[0], typesDim[1]);
        return true;
    }
}
