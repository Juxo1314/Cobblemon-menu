package com.cobbleversemenu.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.resource.Resource;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

/** Utilidades para leer recursos del mod (assets/cobbleverse_menu/...) y texto. */
public final class Res {
    public static final String NS = "cobbleverse_menu";
    private static final Map<Identifier, Boolean> EXISTS = new HashMap<>();

    private Res() {}

    /** Lee assets/cobbleverse_menu/&lt;path&gt; como JSON (puede ser sobrescrito por un resource pack). */
    public static JsonObject json(String path) {
        try {
            Optional<Resource> r = MinecraftClient.getInstance().getResourceManager().getResource(Identifier.of(NS, path));
            if (r.isEmpty()) return null;
            try (BufferedReader reader = r.get().getReader()) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean exists(Identifier id) {
        return EXISTS.computeIfAbsent(id, k -> MinecraftClient.getInstance().getResourceManager().getResource(k).isPresent());
    }

    public static String norm(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** Parte un texto en lineas de ancho maximo `w` (en pixeles de GUI). */
    public static List<Text> wrap(TextRenderer tr, String s, int w, Formatting f) {
        List<Text> out = new ArrayList<>();
        for (StringVisitable v : tr.getTextHandler().wrapLines(s, w, Style.EMPTY)) {
            out.add(Text.literal(v.getString()).formatted(f));
        }
        return out;
    }
}
