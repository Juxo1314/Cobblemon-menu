package com.cobbleversemenu.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Como se consigue cada baya: mutacion (2 padres) y biomas donde crece de forma natural (menu/berries.json). */
public final class BerryInfo {
    /** parentA + parentB (o una de parentB) = baya; wild = texto de biomas (o null). Todas las claves sin "_berry". */
    public record Info(String parentA, List<String> parentB, String wild) {}

    private static Map<String, Info> MAP;

    private BerryInfo() {}

    private static synchronized void load() {
        if (MAP != null) return;
        MAP = new HashMap<>();
        JsonObject j = Res.json("menu/berries.json");
        if (j == null) return;
        for (Map.Entry<String, JsonElement> e : j.entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            String a = null;
            List<String> b = new ArrayList<>();
            if (o.has("mut")) {
                JsonArray m = o.getAsJsonArray("mut");
                a = m.get(0).getAsString();
                JsonElement pb = m.get(1);
                if (pb.isJsonArray()) for (JsonElement x : pb.getAsJsonArray()) b.add(x.getAsString());
                else b.add(pb.getAsString());
            }
            MAP.put(e.getKey(), new Info(a, b, o.has("wild") ? o.get("wild").getAsString() : null));
        }
    }

    public static Info get(String key) {
        load();
        return MAP.get(key);
    }

    /** Bayas que se obtienen usando esta como uno de los padres. */
    public static List<String> usedFor(String key) {
        load();
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Info> e : MAP.entrySet()) {
            Info i = e.getValue();
            if (i.parentA() == null) continue;
            if (i.parentA().equals(key) || i.parentB().contains(key)) out.add(e.getKey());
        }
        out.sort(String::compareTo);
        return out;
    }
}
