package com.cobbleversemenu.data;

/** Tabla de tipos (generacion 6+): 18 tipos, multiplicador atacante -> defensor. */
public final class Types {
    public static final String[] ID = {"normal", "fire", "water", "electric", "grass", "ice", "fighting", "poison", "ground",
            "flying", "psychic", "bug", "rock", "ghost", "dragon", "dark", "steel", "fairy"};
    public static final String[] NAME = {"Normal", "Fuego", "Agua", "Eléctrico", "Planta", "Hielo", "Lucha", "Veneno", "Tierra",
            "Volador", "Psíquico", "Bicho", "Roca", "Fantasma", "Dragón", "Siniestro", "Acero", "Hada"};
    public static final String[] ABBR = {"NOR", "FUE", "AGU", "ELE", "PLA", "HIE", "LUC", "VEN", "TIE", "VOL", "PSI", "BIC", "ROC",
            "FAN", "DRA", "SIN", "ACE", "HAD"};
    public static final int[] COLOR = {0xA8A878, 0xF08030, 0x4A86F0, 0xE8C020, 0x5CBF48, 0x6CC8C8, 0xC03028, 0xA040A0, 0xC8A850,
            0x8E78E8, 0xF85888, 0x98A818, 0xA89030, 0x705898, 0x6030E8, 0x705848, 0x9A9AB8, 0xE07090};

    // por cada atacante: {super eficaz, poco eficaz, inmune}
    private static final String[][] EF = {
        {"", "rock steel", "ghost"},
        {"grass ice bug steel", "fire water rock dragon", ""},
        {"fire ground rock", "water grass dragon", ""},
        {"water flying", "electric grass dragon", "ground"},
        {"water ground rock", "fire grass poison flying bug dragon steel", ""},
        {"grass ground flying dragon", "fire water ice steel", ""},
        {"normal ice rock dark steel", "poison flying psychic bug fairy", "ghost"},
        {"grass fairy", "poison ground rock ghost", "steel"},
        {"fire electric poison rock steel", "grass bug", "flying"},
        {"grass fighting bug", "electric rock steel", ""},
        {"fighting poison", "psychic steel", "dark"},
        {"grass psychic dark", "fire fighting poison flying ghost steel fairy", ""},
        {"fire ice flying bug", "fighting ground steel", ""},
        {"psychic ghost", "dark", "normal"},
        {"dragon", "steel", "fairy"},
        {"psychic ghost", "fighting dark fairy", ""},
        {"ice rock fairy", "fire water electric steel", ""},
        {"fighting dragon dark", "fire poison steel", ""}};

    private Types() {}

    public static int index(String id) {
        for (int i = 0; i < ID.length; i++) if (ID[i].equals(id)) return i;
        return -1;
    }

    private static boolean has(String list, String id) {
        for (String s : list.split(" ")) if (s.equals(id)) return true;
        return false;
    }

    public static float mult(int atk, int def) {
        String[] e = EF[atk];
        String d = ID[def];
        if (has(e[0], d)) return 2f;
        if (has(e[1], d)) return 0.5f;
        if (has(e[2], d)) return 0f;
        return 1f;
    }
}
