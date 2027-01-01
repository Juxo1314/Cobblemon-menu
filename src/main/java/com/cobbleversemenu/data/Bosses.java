package com.cobbleversemenu.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Jefes de Radical Red en orden de progresion (assets/cobbleverse_menu/menu/bosses.json). */
public final class Bosses {
    public record Boss(String id, String name, int level, String type, boolean optional, List<String> variants) {
        /** Un jefe cuenta como derrotado si alguna de sus variantes esta en la lista de derrotados. */
        public boolean defeated(Set<String> done) {
            for (String v : variants) if (done.contains(v)) return true;
            return done.contains(id);
        }
    }

    private static List<Boss> cache;

    private Bosses() {}

    public static List<Boss> all() {
        if (cache != null) return cache;
        List<Boss> out = new ArrayList<>();
        JsonObject root = Res.json("menu/bosses.json");
        // bosses.json es un array en la raiz; Res.json espera objeto, asi que lo envolvemos
        JsonArray arr = null;
        try {
            var res = net.minecraft.client.MinecraftClient.getInstance().getResourceManager()
                    .getResource(net.minecraft.util.Identifier.of(Res.NS, "menu/bosses.json"));
            if (res.isPresent()) {
                try (var r = res.get().getReader()) {
                    arr = com.google.gson.JsonParser.parseReader(r).getAsJsonArray();
                }
            }
        } catch (Exception ignored) {
            // sin datos
        }
        if (arr != null) {
            for (JsonElement e : arr) {
                JsonObject o = e.getAsJsonObject();
                List<String> vars = new ArrayList<>();
                for (JsonElement v : o.getAsJsonArray("variants")) vars.add(v.getAsString());
                out.add(new Boss(o.get("id").getAsString(), o.get("name").getAsString(), o.get("level").getAsInt(),
                        o.get("type").getAsString(), o.get("optional").getAsBoolean(), vars));
            }
        }
        cache = out;
        return out;
    }

    public static String typeLabel(String t) {
        return switch (t) {
            case "leader" -> "Líder de gimnasio";
            case "rival" -> "Rival";
            case "team_rocket" -> "Team Rocket";
            case "e4" -> "Alto Mando";
            case "champ" -> "Campeón";
            default -> "Entrenador";
        };
    }
}
