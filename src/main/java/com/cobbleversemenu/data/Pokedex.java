package com.cobbleversemenu.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Datos de la Pokedex (assets/cobbleverse_menu/menu/pokedex.json, generado desde PokeAPI). */
public final class Pokedex {
    public record Mega(String tag, int[] stats, List<String> types, String ability) {}

    public record Species(int dex, String name, List<String> types, int[] stats, List<String> abilities, String hidden,
                          List<Mega> megas, boolean gmax, List<Form> forms) {}

    public record Form(String suffix, List<String> types, int[] stats, List<String> abilities, String hidden) {}

    public record Ability(String name, String desc) {}

    private static List<Species> species;
    private static final Map<String, Ability> ABILITIES = new HashMap<>();

    private Pokedex() {}

    public static List<Species> all() {
        if (species != null) return species;
        List<Species> out = new ArrayList<>();
        JsonObject j = Res.json("menu/pokedex.json");
        if (j != null) {
            for (Map.Entry<String, JsonElement> e : j.getAsJsonObject("abilities").entrySet()) {
                JsonObject o = e.getValue().getAsJsonObject();
                ABILITIES.put(e.getKey(), new Ability(o.get("n").getAsString(), o.get("d").getAsString()));
            }
            for (JsonElement el : j.getAsJsonArray("species")) {
                JsonObject o = el.getAsJsonObject();
                List<String> types = strings(o.getAsJsonArray("t"));
                List<String> abil = strings(o.getAsJsonArray("a"));
                String hidden = o.has("h") && !o.get("h").isJsonNull() ? o.get("h").getAsString() : "";
                List<Mega> megas = new ArrayList<>();
                if (o.has("m")) {
                    for (JsonElement me : o.getAsJsonArray("m")) {
                        JsonArray a = me.getAsJsonArray();
                        megas.add(new Mega(a.get(0).getAsString(), ints(a.get(1).getAsJsonArray()), strings(a.get(2).getAsJsonArray()), a.get(3).getAsString()));
                    }
                }
                List<Form> forms = new ArrayList<>();
                if (o.has("f")) {
                    for (JsonElement fe : o.getAsJsonArray("f")) {
                        JsonArray a = fe.getAsJsonArray();
                        forms.add(new Form(a.get(0).getAsString(), strings(a.get(1).getAsJsonArray()), ints(a.get(2).getAsJsonArray()),
                                strings(a.get(3).getAsJsonArray()), a.get(4).getAsString()));
                    }
                }
                boolean g = o.has("g") && o.get("g").getAsInt() != 0;
                out.add(new Species(o.get("i").getAsInt(), o.get("n").getAsString(), types, ints(o.getAsJsonArray("s")), abil,
                        hidden, megas, g, forms));
            }
        }
        species = out;
        return out;
    }

    private static String alias(String t) {
        return switch (t) {
            case "hisuian" -> "hisui";
            case "alolan" -> "alola";
            case "galarian" -> "galar";
            case "paldean" -> "paldea";
            default -> t;
        };
    }

    /** Forma de datos (regional, primigenia, etc.) que corresponde a los aspectos de una variante, o null. */
    public static Form matchForm(Species s, java.util.Set<String> aspects) {
        if (s.forms().isEmpty() || aspects.isEmpty()) return null;
        java.util.Set<String> at = new java.util.HashSet<>();
        for (String a : aspects) for (String t : a.toLowerCase().split("[^a-z0-9]+")) if (!t.isEmpty()) at.add(alias(t));
        Form best = null;
        int bestScore = 0;
        for (Form f : s.forms()) {
            String[] ft = f.suffix().toLowerCase().split("-");
            int overlap = 0;
            for (String t : ft) if (at.contains(t)) overlap++;
            if (overlap == 0) continue;
            int score = overlap * 10 - (ft.length - overlap);
            if (score > bestScore) {
                bestScore = score;
                best = f;
            }
        }
        return best;
    }

    public static Ability ability(String id) {
        all();
        Ability a = ABILITIES.get(id);
        return a != null ? a : new Ability(id, "Sin descripcion.");
    }

    private static List<String> strings(JsonArray a) {
        List<String> l = new ArrayList<>();
        for (JsonElement e : a) l.add(e.getAsString());
        return l;
    }

    private static int[] ints(JsonArray a) {
        int[] r = new int[a.size()];
        for (int i = 0; i < r.length; i++) r[i] = a.get(i).getAsInt();
        return r;
    }
}
