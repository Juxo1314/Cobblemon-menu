package com.cobbleversemenu.data;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.resource.language.I18n;

/** Nombres de biomas, etiquetas de bioma y otros ids, en español con el nombre en ingles entre parentesis. */
public final class BiomeNames {
    private static final Map<String, String> ES = new HashMap<>();

    static {
        String[] t = {
            "forest", "Bosque", "plains", "Llanura", "jungle", "Jungla", "taiga", "Taiga", "mountain", "Montaña", "hills", "Colinas",
            "desert", "Desierto", "ocean", "Océano", "deep_ocean", "Océano profundo", "river", "Río", "swamp", "Pantano",
            "mangrove", "Manglar", "mangrove_swamp", "Pantano de manglar", "savanna", "Sabana", "badlands", "Páramo", "mesa", "Mesa",
            "beach", "Playa", "snowy", "Nevado", "cold", "Frío", "frozen", "Congelado", "icy", "Helado", "tundra", "Tundra",
            "arid", "Árido", "dry", "Seco", "hot", "Caliente", "warm", "Cálido", "temperate", "Templado", "tropical", "Tropical",
            "lush", "Exuberante", "lush_caves", "Cuevas frondosas", "cave", "Cueva", "dripstone", "Cueva de espeleotemas",
            "dripstone_caves", "Cuevas de espeleotemas", "underground", "Subterráneo", "mushroom", "Hongos", "mushroom_fields", "Campos de hongos",
            "cherry_grove", "Cerezal", "meadow", "Pradera", "grove", "Arboleda", "peaks", "Picos", "jagged_peaks", "Picos escarpados",
            "frozen_peaks", "Picos helados", "stony_peaks", "Picos rocosos", "spooky", "Siniestro", "magical", "Mágico", "floral", "Floral",
            "flower_forest", "Bosque de flores", "sunflower_plains", "Llanura de girasoles", "coniferous", "Conífero", "deciduous", "Caducifolio",
            "birch_forest", "Bosque de abedules", "dark_forest", "Bosque oscuro", "old_growth_birch_forest", "Bosque de abedules maduro",
            "old_growth_pine_taiga", "Taiga de pinos maduros", "old_growth_spruce_taiga", "Taiga de abetos maduros",
            "snowy_taiga", "Taiga nevada", "snowy_plains", "Llanura nevada", "snowy_beach", "Playa nevada", "snowy_slopes", "Laderas nevadas",
            "frozen_ocean", "Océano helado", "deep_frozen_ocean", "Océano helado profundo", "frozen_river", "Río helado",
            "warm_ocean", "Océano cálido", "lukewarm_ocean", "Océano templado", "deep_lukewarm_ocean", "Océano templado profundo",
            "cold_ocean", "Océano frío", "deep_cold_ocean", "Océano frío profundo", "ice_spikes", "Picos de hielo",
            "windswept_hills", "Colinas ventosas", "windswept_forest", "Bosque ventoso", "windswept_gravelly_hills", "Colinas de grava ventosas",
            "windswept_savanna", "Sabana ventosa", "stony_shore", "Costa rocosa", "wooded_badlands", "Páramo arbolado",
            "eroded_badlands", "Páramo erosionado", "bamboo_jungle", "Jungla de bambú", "sparse_jungle", "Jungla dispersa",
            "overworld", "Superficie", "nether", "Nether", "the_end", "End", "end", "End", "is_end", "End",
            "nether_wastes", "Desierto del Nether", "crimson_forest", "Bosque carmesí", "warped_forest", "Bosque distorsionado",
            "soul_sand_valley", "Valle de arena de almas", "basalt_deltas", "Deltas de basalto", "deep_dark", "Oscuridad profunda",
            "dripstone", "Espeleotemas", "plateau", "Meseta", "highlands", "Tierras altas", "island", "Isla", "coast", "Costa",
            "freshwater", "Agua dulce", "saltwater", "Agua salada", "water", "Agua", "land", "Tierra", "lava", "Lava",
            "village", "Aldea", "ancient_city", "Ciudad ancestral", "stronghold", "Fortaleza", "mineshaft", "Mina abandonada",
            "desert_pyramid", "Pirámide del desierto", "jungle_temple", "Templo de la jungla", "ocean_monument", "Monumento oceánico",
            "pillager_outpost", "Puesto de saqueadores", "woodland_mansion", "Mansión del bosque", "shipwreck", "Naufragio",
            "ruined_portal", "Portal en ruinas", "ocean_ruin", "Ruinas oceánicas", "bastion_remnant", "Restos de bastión",
            "nether_fortress", "Fortaleza del Nether", "end_city", "Ciudad del End", "igloo", "Iglú", "swamp_hut", "Cabaña de bruja",
            "trail_ruins", "Ruinas de sendero", "trial_chambers", "Cámaras de desafío", "buried_treasure", "Tesoro enterrado",
            "volcanic", "Volcánico", "is_volcanic", "Volcánico", "city", "Ciudad", "urban", "Urbano", "azalea", "Azalea"
        };
        for (int i = 0; i < t.length; i += 2) ES.put(t[i], t[i + 1]);
    }

    private BiomeNames() {}

    private static String english(String path) {
        String p = path.startsWith("is_") ? path.substring(3) : path;
        StringBuilder sb = new StringBuilder();
        for (String w : p.split("_")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(w.substring(0, 1).toUpperCase(Locale.ROOT)).append(w.substring(1));
        }
        return sb.toString();
    }

    private static String stripNs(String id) {
        int i = id.indexOf(':');
        return i >= 0 ? id.substring(i + 1) : id;
    }

    private static String spanish(String path) {
        String p = path.startsWith("is_") ? path.substring(3) : path;
        String full = ES.get(p);
        if (full != null) return full;
        String[] w = p.split("_");
        StringBuilder sb = new StringBuilder();
        boolean any = false;
        for (String x : w) {
            String e = ES.get(x);
            if (e != null) any = true;
            if (sb.length() > 0) sb.append(' ');
            sb.append(e != null ? e : x);
        }
        return any ? sb.toString() : null;
    }

    /** "Bosque (Forest)". Para etiquetas (#ns:is_forest) agrega "(etiqueta)" al final solo si no hay traduccion. */
    public static String biome(String idOrTag) {
        boolean tag = idOrTag.startsWith("#");
        String id = tag ? idOrTag.substring(1) : idOrTag;
        String path = stripNs(id);
        String en = english(path);
        String es = null;
        if (!tag) {
            int c = id.indexOf(':');
            String ns = c >= 0 ? id.substring(0, c) : "minecraft";
            String key = "biome." + ns + "." + path;
            if (I18n.hasTranslation(key)) {
                String tr = I18n.translate(key);
                if (!tr.equals(en)) es = tr;
            }
        }
        if (es == null) es = spanish(path);
        if (es == null || es.equalsIgnoreCase(en)) return en;
        return es + " (" + en + ")";
    }

    /** Nombre simple (sin ingles) para estructuras, fluidos, etc. */
    public static String plain(String idOrTag) {
        String path = stripNs(idOrTag.startsWith("#") ? idOrTag.substring(1) : idOrTag);
        String es = spanish(path);
        return es != null ? es : english(path);
    }
}
