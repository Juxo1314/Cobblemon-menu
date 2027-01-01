package com.cobbleversemenu.data;

import java.util.ArrayList;
import java.util.List;

/** Logica de la calculadora de daño (formula de la gen 9, sin Tera). Sin dependencias de Minecraft. */
public final class CalcData {
    public static final String[] STAT = {"PS", "Ataque", "Defensa", "At. Esp.", "Def. Esp.", "Velocidad"};

    public static final String[] NATURE = {"Fuerte", "Huraña", "Audaz", "Firme", "Pícara", "Osada", "Dócil", "Plácida", "Agitada", "Floja",
            "Miedosa", "Activa", "Seria", "Alegre", "Ingenua", "Modesta", "Afable", "Mansa", "Tímida", "Alocada", "Serena", "Amable",
            "Grosera", "Cauta", "Rara"};
    /** {sube, baja} por naturaleza (indices de STAT); -1 = neutra. */
    private static final int[][] NAT = {{-1, -1}, {1, 2}, {1, 5}, {1, 3}, {1, 4}, {2, 1}, {-1, -1}, {2, 5}, {2, 3}, {2, 4}, {5, 1}, {5, 2},
            {-1, -1}, {5, 3}, {5, 4}, {3, 1}, {3, 2}, {3, 5}, {-1, -1}, {3, 4}, {4, 1}, {4, 2}, {4, 5}, {4, 3}, {-1, -1}};

    public record Item(String id, String name) {}

    public static final Item[] ITEMS = {
        new Item("", "Ninguno"), new Item("choice-band", "Banda Elegida"), new Item("choice-specs", "Gafas Elegidas"), new Item("choice-scarf", "Pañuelo Elegido"),
        new Item("life-orb", "Vida Orbe"), new Item("expert-belt", "Cinta Experto"), new Item("assault-vest", "Chaleco Asalto"),
        new Item("eviolite", "Mineral Evolutivo"), new Item("charcoal", "Carbón"), new Item("mystic-water", "Agua Mística"),
        new Item("miracle-seed", "Semilla Milagro"), new Item("magnet", "Imán"), new Item("never-melt-ice", "Antiderretir"),
        new Item("black-belt", "Cinturón Negro"), new Item("poison-barb", "Flecha Venenosa"), new Item("soft-sand", "Arena Fina"),
        new Item("sharp-beak", "Pico Afilado"), new Item("twisted-spoon", "Cuchara Torcida"), new Item("silver-powder", "Polvo Plata"),
        new Item("hard-stone", "Piedra Dura"), new Item("spell-tag", "Hechizo"), new Item("dragon-fang", "Colmillo Dragón"),
        new Item("black-glasses", "Gafas Negras"), new Item("metal-coat", "Revestimiento Metálico"), new Item("fairy-feather", "Pluma Hada")};

    /** Descripcion breve de cada objeto, mismo orden que ITEMS. */
    public static final String[] ITEM_DESC = {
        "Sin objeto equipado.",
        "Sube el Ataque un 50 %, pero solo permite usar un movimiento.",
        "Sube el At. Esp. un 50 %, pero solo permite usar un movimiento.",
        "Sube la Velocidad un 50 %, pero solo permite usar un movimiento.",
        "Sube el daño un 30 %, pero el portador pierde PS al atacar.",
        "Sube un 20 % el daño de los ataques supereficaces.",
        "Sube la Def. Esp. un 50 %, pero impide usar movimientos de estado.",
        "Sube un 50 % la Defensa y la Def. Esp. de un Pokémon que aún puede evolucionar.",
        "Sube un 20 % el poder de los movimientos de tipo Fuego.",
        "Sube un 20 % el poder de los movimientos de tipo Agua.",
        "Sube un 20 % el poder de los movimientos de tipo Planta.",
        "Sube un 20 % el poder de los movimientos de tipo Eléctrico.",
        "Sube un 20 % el poder de los movimientos de tipo Hielo.",
        "Sube un 20 % el poder de los movimientos de tipo Lucha.",
        "Sube un 20 % el poder de los movimientos de tipo Veneno.",
        "Sube un 20 % el poder de los movimientos de tipo Tierra.",
        "Sube un 20 % el poder de los movimientos de tipo Volador.",
        "Sube un 20 % el poder de los movimientos de tipo Psíquico.",
        "Sube un 20 % el poder de los movimientos de tipo Bicho.",
        "Sube un 20 % el poder de los movimientos de tipo Roca.",
        "Sube un 20 % el poder de los movimientos de tipo Fantasma.",
        "Sube un 20 % el poder de los movimientos de tipo Dragón.",
        "Sube un 20 % el poder de los movimientos de tipo Siniestro.",
        "Sube un 20 % el poder de los movimientos de tipo Acero.",
        "Sube un 20 % el poder de los movimientos de tipo Hada."};

    /** Efecto de una naturaleza en texto. */
    public static String natureEffect(int i) {
        int[] n = NAT[i];
        if (n[0] < 0) return "Neutra: no cambia ninguna estadística.";
        return "Sube " + STAT[n[0]] + " un 10 % y baja " + STAT[n[1]] + " un 10 %.";
    }

    private static final String[][] TYPE_ITEM = {{"charcoal", "fire"}, {"mystic-water", "water"}, {"miracle-seed", "grass"},
            {"magnet", "electric"}, {"never-melt-ice", "ice"}, {"black-belt", "fighting"}, {"poison-barb", "poison"},
            {"soft-sand", "ground"}, {"sharp-beak", "flying"}, {"twisted-spoon", "psychic"}, {"silver-powder", "bug"},
            {"hard-stone", "rock"}, {"spell-tag", "ghost"}, {"dragon-fang", "dragon"}, {"black-glasses", "dark"},
            {"metal-coat", "steel"}, {"fairy-feather", "fairy"}};

    public static final String[] STATUS = {"Sano", "Quemado", "Paralizado", "Envenenado", "Gravemente envenenado", "Dormido", "Congelado"};
    public static final String[] WEATHER = {"Ninguno", "Sol", "Lluvia", "Tormenta de arena", "Nieve"};
    public static final String[] TERRAIN = {"Ninguno", "Eléctrico", "Hierba", "Psíquico", "Niebla"};

    private CalcData() {}

    /** Un combatiente. */
    public static class Mon {
        public String name = "";
        public List<String> types = new ArrayList<>();
        public int[] base = {50, 50, 50, 50, 50, 50};
        public int level = 50;
        public int[] iv = {31, 31, 31, 31, 31, 31};
        public int[] ev = new int[6];
        public int[] boost = new int[6];
        public int nature;
        public String ability = "";
        public int item;
        public int status;
        public boolean dynamax;
        /** Teracristalizacion: activa y tipo elegido. */
        public int abStack;
        public boolean teraOn;
        public String teraType = "";
    }

    /** Tipos con los que defiende (el tipo Tera sustituye a los tipos del Pokemon). */
    public static List<String> defTypes(Mon m) {
        return m.teraOn && !m.teraType.isEmpty() ? List.of(m.teraType) : m.types;
    }

    /** Contexto del combate. Los arreglos van por lado: 0 = izquierda, 1 = derecha. */
    public static class Field {
        public int weather;
        public int terrain;
        public boolean doubles;
        public boolean[] reflect = new boolean[2];
        public boolean[] light = new boolean[2];
        public boolean[] veil = new boolean[2];
        public boolean[] helping = new boolean[2];
        public boolean[] friend = new boolean[2];
        public boolean[] crit = new boolean[2];
    }

    public static final int F_PULSE = 1, F_PUNCH = 2, F_BITE = 4, F_SLICE = 8, F_SOUND = 16, F_CONTACT = 32;

    public record Move(String name, String type, int cat, int power, int flags, String id) {}

    /** Maximo del contador de acumulacion de un movimiento (0 = no lleva contador). */
    public static int stackMax(Move m) {
        return switch (m.id()) {
            case "last-respects" -> 5;
            case "rage-fist" -> 6;
            case "echoed-voice" -> 4;
            case "fury-cutter" -> 3;
            case "rollout", "ice-ball" -> 4;
            case "overheat", "draco-meteor", "leaf-storm", "psycho-boost", "fleur-cannon", "make-it-rain", "superpower" -> 3;
            default -> 0;
        };
    }

    public static String stackLabel(Move m) {
        return switch (m.id()) {
            case "last-respects" -> "Aliados debilitados (+50 de poder c/u)";
            case "rage-fist" -> "Golpes recibidos (+50 de poder c/u)";
            case "echoed-voice", "fury-cutter", "rollout", "ice-ball" -> "Usos seguidos anteriores";
            case "superpower" -> "Usos anteriores (-1 Ataque c/u)";
            case "make-it-rain" -> "Usos anteriores (-1 At. Esp. c/u)";
            default -> "Usos anteriores (-2 At. Esp. c/u)";
        };
    }

    public static int abilityStackMax(String ability) {
        return switch (ability) {
            case "supreme-overlord" -> 5;
            case "moxie", "chilling-neigh", "grim-neigh", "as-one-glastrier", "as-one-spectrier" -> 6;
            default -> 0;
        };
    }

    public static String abilityStackLabel(String ability) {
        return ability.equals("supreme-overlord") ? "Aliados debilitados (+10% c/u)" : "Rivales derrotados (+1 al ataque c/u)";
    }

    public record Result(int min, int max, int hp, float eff) {}

    public static int natureMod(Mon m, int stat) {
        int[] n = NAT[m.nature];
        if (n[0] == stat) return 110;
        if (n[1] == stat) return 90;
        return 100;
    }

    public static String natureLabel(int i) {
        int[] n = NAT[i];
        if (n[0] < 0) return NATURE[i] + " (neutra)";
        return NATURE[i] + " (+" + STAT[n[0]] + ", -" + STAT[n[1]] + ")";
    }

    /** Estadistica final (sin mejoras). El indice 0 es PS. */
    public static int stat(Mon m, int i) {
        int core = (2 * m.base[i] + m.iv[i] + m.ev[i] / 4) * m.level / 100;
        if (i == 0) {
            int hp = core + m.level + 10;
            return m.dynamax ? hp * 2 : hp;
        }
        return (core + 5) * natureMod(m, i) / 100;
    }

    /** Estadistica mostrada: con mejoras, objeto (Banda/Gafas/Pañuelo Elegido, Chaleco Asalto, Mineral Evolutivo) y estado (quemadura, parálisis). */
    public static int shown(Mon m, int i) {
        int v = stat(m, i);
        if (i == 0) return v;
        v = staged(v, m.boost[i]);
        String it = ITEMS[Math.max(0, Math.min(ITEMS.length - 1, m.item))].id();
        if (i == 1 && it.equals("choice-band")) v = v * 3 / 2;
        if (i == 3 && it.equals("choice-specs")) v = v * 3 / 2;
        if (i == 5 && it.equals("choice-scarf")) v = v * 3 / 2;
        if (i == 4 && it.equals("assault-vest")) v = v * 3 / 2;
        if ((i == 2 || i == 4) && it.equals("eviolite")) v = v * 3 / 2;
        if (i == 1 && m.status == 1 && !m.ability.equals("guts")) v = v / 2;
        if (i == 5 && m.status == 2) v = v / 2;
        return v;
    }

    private static int staged(int v, int st) {
        return st >= 0 ? v * (2 + st) / 2 : v * 2 / (2 - st);
    }

    private static boolean grounded(Mon m) {
        return !defTypes(m).contains("flying") && !m.ability.equals("levitate");
    }

    private static String itemId(Mon m) {
        return ITEMS[Math.max(0, Math.min(ITEMS.length - 1, m.item))].id();
    }

    private static final java.util.Set<String> TERA_NO_BOOST = java.util.Set.of(
            "aqua-jet", "quick-attack", "mach-punch", "bullet-punch", "ice-shard", "shadow-sneak", "sucker-punch", "vacuum-wave",
            "fake-out", "accelerock", "jet-punch", "first-impression", "thunderclap", "water-shuriken", "bullet-seed",
            "icicle-spear", "rock-blast", "pin-missile", "tail-slap", "arm-thrust", "fury-swipes", "fury-attack", "double-slap",
            "comet-punch", "barrage", "spike-cannon", "bone-rush", "double-kick", "twineedle", "dual-wingbeat", "dual-chop",
            "triple-axel", "triple-kick", "surging-strikes", "scale-shot", "population-bomb", "tachyon-cutter", "double-iron-bash",
            "gear-grind", "bonemerang", "double-hit", "dragon-darts", "triple-dive");

    public static Result damage(Mon a, Mon d, Move mv, Field f, int aSide, int ms) {
        int dSide = 1 - aSide;
        int cat = mv.cat();
        // Teraexplosion: toma el teratipo y es fisica si el Ataque supera al At. Esp.
        String mtype = mv.type();
        if (mv.id().equals("tera-blast") && a.teraOn && !a.teraType.isEmpty()) {
            mtype = a.teraType;
            cat = shown(a, 1) > shown(a, 3) ? 1 : 2;
        }
        String aa = a.ability;
        String da = d.ability;
        String ai = itemId(a);
        String di = itemId(d);
        int hp = stat(d, 0);

        // habilidades que cambian el tipo del movimiento Normal (+20%)
        String ty = mtype;
        float pm = 1f;
        if (ty.equals("normal")) {
            String nt = aa.equals("aerilate") ? "flying" : aa.equals("pixilate") ? "fairy" : aa.equals("refrigerate") ? "ice" : aa.equals("galvanize") ? "electric" : null;
            if (nt != null) {
                ty = nt;
                pm *= 1.2f;
            }
        }
        int mt = Types.index(ty);

        float eff = 1f;
        for (String t : defTypes(d)) {
            int k = Types.index(t);
            if (mt >= 0 && k >= 0) eff *= Types.mult(mt, k);
        }
        boolean immune = (ty.equals("ground") && da.equals("levitate"))
                || (ty.equals("water") && (da.equals("water-absorb") || da.equals("storm-drain") || da.equals("dry-skin")))
                || (ty.equals("electric") && (da.equals("volt-absorb") || da.equals("lightning-rod") || da.equals("motor-drive")))
                || (ty.equals("fire") && da.equals("flash-fire"))
                || (ty.equals("grass") && da.equals("sap-sipper"))
                || (da.equals("wonder-guard") && eff <= 1f);
        if (immune) eff = 0f;
        if (eff == 0f) return new Result(0, 0, hp, 0f);

        int fl = mv.flags();
        int bp = mv.power();
        switch (mv.id()) {
            case "last-respects", "rage-fist" -> bp = 50 + 50 * ms;
            case "echoed-voice" -> bp = 40 * (ms + 1);
            case "fury-cutter" -> bp = Math.min(160, 40 << ms);
            case "rollout", "ice-ball" -> bp = 30 << ms;
            default -> { }
        }
        // Teracristalizacion: los movimientos del tipo Tera con menos de 60 de poder pasan a 60
        // (salvo prioridad y golpes multiples).
        boolean techBlock = aa.equals("technician") && bp * 3 / 2 >= 60;
        if (a.teraOn && mtype.equals(a.teraType) && bp > 0 && bp < 60 && !techBlock && !TERA_NO_BOOST.contains(mv.id())) bp = 60;
        int abn = Math.min(a.abStack, abilityStackMax(aa));
        if (aa.equals("supreme-overlord")) pm *= 1f + 0.1f * abn;
        if (aa.equals("technician") && bp <= 60) pm *= 1.5f;
        if (f.helping[aSide]) pm *= 1.5f;
        if (aa.equals("mega-launcher") && (fl & F_PULSE) != 0) pm *= 1.5f;
        if (aa.equals("iron-fist") && (fl & F_PUNCH) != 0) pm *= 1.2f;
        if (aa.equals("strong-jaw") && (fl & F_BITE) != 0) pm *= 1.5f;
        if (aa.equals("sharpness") && (fl & F_SLICE) != 0) pm *= 1.5f;
        if (aa.equals("tough-claws") && (fl & F_CONTACT) != 0) pm *= 1.3f;
        if (aa.equals("punk-rock") && (fl & F_SOUND) != 0) pm *= 1.3f;
        if (aa.equals("dragons-maw") && ty.equals("dragon")) pm *= 1.5f;
        if (aa.equals("steelworker") && ty.equals("steel")) pm *= 1.5f;
        if (aa.equals("transistor") && ty.equals("electric")) pm *= 1.3f;
        if (aa.equals("rocky-payload") && ty.equals("rock")) pm *= 1.5f;
        if (aa.equals("water-bubble") && ty.equals("water")) pm *= 2f;
        int power = Math.round(bp * pm);

        int as = a.boost[cat == 1 ? 1 : 3];
        int drop = switch (mv.id()) {
            case "overheat", "draco-meteor", "leaf-storm", "psycho-boost", "fleur-cannon" -> cat == 2 ? 2 : 0;
            case "make-it-rain" -> cat == 2 ? 1 : 0;
            case "superpower" -> cat == 1 ? 1 : 0;
            default -> 0;
        };
        as -= drop * ms;
        if (cat == 1 && (aa.equals("moxie") || aa.equals("chilling-neigh") || aa.equals("as-one-glastrier"))) as += abn;
        if (cat == 2 && (aa.equals("grim-neigh") || aa.equals("as-one-spectrier"))) as += abn;
        as = Math.max(-6, Math.min(6, as));
        int ds = d.boost[cat == 1 ? 2 : 4];
        if (f.crit[aSide]) {
            as = Math.max(0, as);
            ds = Math.min(0, ds);
        }
        int atk = staged(stat(a, cat == 1 ? 1 : 3), as);
        if (cat == 1 && (aa.equals("huge-power") || aa.equals("pure-power"))) atk *= 2;
        if (cat == 1 && aa.equals("guts") && a.status > 0) atk = atk * 3 / 2;
        if (cat == 1 && ai.equals("choice-band")) atk = atk * 3 / 2;
        if (cat == 2 && ai.equals("choice-specs")) atk = atk * 3 / 2;

        int def = staged(stat(d, cat == 1 ? 2 : 4), ds);
        if (cat == 1 && da.equals("marvel-scale") && d.status > 0) def = def * 3 / 2;
        if (cat == 1 && da.equals("fur-coat")) def *= 2;
        if (cat == 2 && di.equals("assault-vest")) def = def * 3 / 2;
        if (di.equals("eviolite")) def = def * 3 / 2;
        if (f.weather == 3 && cat == 2 && defTypes(d).contains("rock")) def = def * 3 / 2;
        if (f.weather == 4 && cat == 1 && defTypes(d).contains("ice")) def = def * 3 / 2;

        int base = (2 * a.level / 5 + 2) * power * atk / Math.max(1, def) / 50 + 2;
        if (f.weather == 1) base = ty.equals("fire") ? base * 3 / 2 : ty.equals("water") ? base / 2 : base;
        if (f.weather == 2) base = ty.equals("water") ? base * 3 / 2 : ty.equals("fire") ? base / 2 : base;
        if (grounded(a)) {
            if (f.terrain == 1 && ty.equals("electric")) base = base * 13 / 10;
            if (f.terrain == 2 && ty.equals("grass")) base = base * 13 / 10;
            if (f.terrain == 3 && ty.equals("psychic")) base = base * 13 / 10;
        }
        if (f.terrain == 4 && ty.equals("dragon") && grounded(d)) base = base / 2;
        if (f.crit[aSide]) base = base * 3 / 2;

        // STAB (con Teracristalizacion: mismo tipo original = x2, tipo nuevo = x1.5; Adaptabilidad: x2 / x2.25)
        boolean orig = a.types.contains(ty);
        boolean adapt = aa.equals("adaptability");
        int stab4 = 4;
        if (a.teraOn && ty.equals(a.teraType)) stab4 = orig ? (adapt ? 9 : 8) : (adapt ? 8 : 6);
        else if (orig) stab4 = adapt ? 8 : 6;

        int[] out = new int[2];
        for (int k = 0; k < 2; k++) {
            int r = k == 0 ? 85 : 100;
            int dmg = base * r / 100;
            dmg = (dmg * stab4 + 1) / 4;
            dmg = (int) (dmg * eff);
            if (a.status == 1 && cat == 1 && !aa.equals("guts")) dmg /= 2;
            if (!f.crit[aSide]) {
                boolean screen = f.veil[dSide] || (cat == 1 ? f.reflect[dSide] : f.light[dSide]);
                if (screen) dmg = f.doubles ? dmg * 2 / 3 : dmg / 2;
            }
            if (f.friend[dSide]) dmg = dmg * 3 / 4;
            if (ai.equals("life-orb")) dmg = dmg * 13 / 10;
            if (ai.equals("expert-belt") && eff > 1f) dmg = dmg * 12 / 10;
            for (String[] ti : TYPE_ITEM) if (ti[0].equals(ai) && ti[1].equals(ty)) dmg = dmg * 12 / 10;
            if (aa.equals("tinted-lens") && eff < 1f) dmg *= 2;
            if (eff > 1f && (da.equals("solid-rock") || da.equals("filter") || da.equals("prism-armor"))) dmg = dmg * 3 / 4;
            if (da.equals("thick-fat") && (ty.equals("fire") || ty.equals("ice"))) dmg /= 2;
            if (da.equals("heatproof") && ty.equals("fire")) dmg /= 2;
            if (da.equals("ice-scales") && cat == 2) dmg /= 2;
            if (da.equals("punk-rock") && (fl & F_SOUND) != 0) dmg /= 2;
            if (da.equals("fluffy")) {
                if ((fl & F_CONTACT) != 0) dmg /= 2;
                if (ty.equals("fire")) dmg *= 2;
            }
            out[k] = Math.max(1, dmg);
        }
        return new Result(out[0], out[1], hp, eff);
    }

    public static String ko(Result r) {
        if (r.max() <= 0) return "";
        if (r.min() >= r.hp()) return "KO seguro en 1 golpe (OHKO)";
        int sure = (r.hp() + r.min() - 1) / r.min();
        int poss = (r.hp() + r.max() - 1) / r.max();
        if (poss == 1) return "Posible OHKO, seguro en " + sure + " golpes";
        if (sure == poss) return "KO seguro en " + sure + " golpes";
        return "KO en " + poss + " a " + sure + " golpes";
    }
}
