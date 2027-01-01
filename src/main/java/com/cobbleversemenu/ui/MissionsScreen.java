package com.cobbleversemenu.ui;

import com.cobbleversemenu.compat.RctBridge;
import com.cobbleversemenu.data.Bosses;
import com.cobbleversemenu.data.Res;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.AdvancementProgress;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

/**
 * Misiones: arbol de menus leido de menu/missions.json (Aventura, Jefes, Torre Batalla, Incursiones).
 * Los nodos con logo son menus; el resto son misiones. Se marcan como hechas si existe un logro del datapack
 * cobbleverse_menu_missions con el mismo titulo; Jefes usa el progreso de RCT.
 */
public class MissionsScreen extends GoldScreen {
    private static final class Node {
        String t;
        String ctx = "";   // titulos de los menus padre, separados por /
        boolean logo;
        final List<Node> c = new ArrayList<>();
    }

    private record Row(String title, boolean done, boolean heading, int cur, int goal, ItemStack icon, String face, String sprite, String key) {}

    private static List<Node> SECTIONS;
    private static final String[] SEC_IDS = {"aventura", "jefes", "torre", "incursiones"};

    private final TileLayout tl = new TileLayout();
    private int section = -1;                 // -1 = inicio
    private final List<Node> stack = new ArrayList<>();
    private List<Row> rows = List.of();
    private boolean listMode;
    private float scrollT, scrollF;   // desplazamiento objetivo y suavizado, en filas
    private Set<String> doneTitles = Set.of();
    private static final int VIS = 7;
    private final java.util.Map<String, Float> pcts = new java.util.HashMap<>();

    public MissionsScreen(Screen parent) {
        super("Misiones", parent);
    }

    private static synchronized void load() {
        if (SECTIONS != null) return;
        SECTIONS = new ArrayList<>();
        JsonObject j = Res.json("menu/missions.json");
        if (j == null) return;
        for (JsonElement e : j.getAsJsonArray("sections")) {
            Node n = new Node();
            JsonObject o = e.getAsJsonObject();
            n.t = o.get("title").getAsString();
            n.ctx = SEC_IDS[Math.min(SECTIONS.size(), SEC_IDS.length - 1)];
            for (JsonElement ch : o.getAsJsonArray("children")) n.c.add(parse(ch.getAsJsonObject(), n.ctx));
            SECTIONS.add(n);
        }
    }

    private static Node parse(JsonObject o, String parentCtx) {
        Node n = new Node();
        n.t = o.get("t").getAsString();
        n.logo = o.has("logo");
        n.ctx = parentCtx + "/" + n.t;
        if (o.has("children")) for (JsonElement e : o.getAsJsonArray("children")) n.c.add(parse(e.getAsJsonObject(), n.ctx));
        return n;
    }

    @Override
    protected void build() {
        load();
        pcts.clear();
        doneTitles = readDone();
        refresh();
    }

    private Node current() {
        return stack.isEmpty() ? (section < SECTIONS.size() ? SECTIONS.get(section) : null) : stack.get(stack.size() - 1);
    }

    private void refresh() {
        inv = MissionEval.inventory(client);
        scrollT = 0;
        scrollF = 0;
        tl.tiles.clear();
        tl.plain = true;
        if (section < 0) {
            listMode = false;
            addHome("Aventura", "Logros del viaje", "gui/icon_map", 0);
            addHome("Jefes", "Entrenadores derrotados", "gui/icon_crown", 1);
            addHome("Torre Batalla", "Desafíos de la torre", "gui/icon_tower", 2);
            addHome("Incursiones", "Incursiones y raids", "gui/icon_raid", 3);
            int th = Math.min(80, ih - 30);
            int tw = Math.min(80, (iw - 40) / 4);
            tl.layout(new int[] {4}, ix, iy + 10, iw, ih - 10, tw, th, 8);
            return;
        }
        Node cur = current();
        if (cur == null) return;
        boolean root = stack.isEmpty();
        List<Node> navs = new ArrayList<>();
        for (Node ch : cur.c) if (ch.logo || (root && !ch.c.isEmpty())) navs.add(ch);
        if (!navs.isEmpty()) {
            listMode = false;
            for (Node n : navs) {
                int[] pr = progress(n);
                String tex = nodeTex(n);
                TileLayout.Tile tile = new TileLayout.Tile(n.t, pr[0] + " / " + pr[1] + " completadas", tex, tex != null && tex.startsWith("gui/type_") ? 36 : 16, tex == null ? logoStack(n.t) : null, () -> {
                    stack.add(n);
                    refresh();
                });
                int[] wh = tex == null ? null : TEX_DIMS.get(tex);
                if (wh != null) {
                    tile.texW = wh[0];
                    tile.texH = wh[1];
                }
                tl.tiles.add(tile);
            }
            int n = navs.size();
            int per = n <= 5 ? n : n <= 10 ? (n + 1) / 2 : 6;
            int nr = (n + per - 1) / per;
            int[] r = new int[nr];
            for (int i = 0, left = n; i < nr; i++) {
                r[i] = Math.min(per, left);
                left -= r[i];
            }
            int gap = 8;
            int tw = Math.min(70, (iw - 30) / per - gap);
            int th = Math.min(70, (ih - 30) / nr - gap);
            tl.layout(r, ix, iy + 16, iw, ih - 16, tw, th, gap);
            return;
        }
        listMode = true;
        rows = new ArrayList<>();
        if (section == 1 && root) rows = bossRows(cur);
        else flatten(cur, rows, true);
    }

    private void addHome(String name, String desc, String tex, int idx) {
        tl.tiles.add(new TileLayout.Tile(name, desc, tex, 32, null, () -> {
            section = idx;
            stack.clear();
            refresh();
        }));
    }

    private boolean isDone(String title) {
        return doneTitles.contains(Res.norm(title).trim());
    }

    /** Aplana un nodo en filas: titulos de grupo y misiones. */
    private void flatten(Node n, List<Row> out, boolean top) {
        for (Node ch : n.c) {
            if (ch.c.isEmpty()) {
                out.add(mk(ch.t, isDone(ch.t), null, n.ctx));
            } else {
                out.add(new Row(ch.t, false, true, 0, 0, null, null, null, null));
                flatten(ch, out, false);
            }
        }
    }

    /** Filas visibles completas de este cuadro: {indice, x, y, ancho, alto}. */
    private final List<int[]> hits = new ArrayList<>();

    private java.util.Map<net.minecraft.item.Item, Integer> inv = new java.util.HashMap<>();

    private Row mk(String title, boolean done, String face, String ctx) {
        int goal = MissionEval.goalOf(title);
        net.minecraft.item.Item item = MissionEval.itemOf(title);
        if (item == null) item = MissionEval.craftItem(title);
        int cur = MissionEval.current(title, inv, ctx);
        if (MissionEval.ownOnly(title, ctx)) done = false;
        Float pc = MissionEval.ownOnly(title, ctx) ? null : pcts.get(Res.norm(title).trim());
        if (pc != null) cur = Math.max(cur, Math.round(pc * goal));
        if (done) cur = goal;
        cur = Math.min(cur, goal);
        ItemStack icon = face != null ? null : (item != null ? com.cobbleversemenu.data.Categories.stack(item) : logoStack(title));
        return new Row(title, done || cur >= goal, false, cur, goal, icon, face, face != null ? null : MissionEval.spriteKey(title, ctx), ctx + "|" + title);
    }

    private List<Row> bossRows(Node cur) {
        Set<String> done = RctBridge.defeated();
        List<Bosses.Boss> all = Bosses.all();
        List<Row> out = new ArrayList<>();
        for (int i = 0; i < cur.c.size(); i++) {
            boolean d = all.size() == cur.c.size() ? all.get(i).defeated(done) : isDone(cur.c.get(i).t);
            out.add(mk(cur.c.get(i).t, d, all.size() == cur.c.size() ? all.get(i).id() : null, cur.ctx));
        }
        return out;
    }

    /** {hechas, total} de las misiones dentro de un nodo. */
    private int[] progress(Node n) {
        int[] r = new int[2];
        count(n, r);
        return r;
    }

    private void count(Node n, int[] r) {
        for (Node ch : n.c) {
            if (ch.c.isEmpty()) {
                r[1]++;
                if (mk(ch.t, isDone(ch.t), null, n.ctx).done()) r[0]++;
            } else count(ch, r);
        }
    }

    /** Logos improvisados (hasta tener los definitivos): un objeto de Cobblemon segun el nombre. */
    private static final String[][] LOGOS = {
        {"normal", "cobblemon:silk_scarf"}, {"fuego", "cobblemon:charcoal_stick"}, {"agua", "cobblemon:mystic_water"},
        {"electrico", "cobblemon:magnet"}, {"planta", "cobblemon:miracle_seed"}, {"hielo", "cobblemon:never_melt_ice"},
        {"lucha", "cobblemon:black_belt"}, {"veneno", "cobblemon:poison_barb"}, {"tierra", "cobblemon:soft_sand"},
        {"volador", "cobblemon:sharp_beak"}, {"psiquico", "cobblemon:twisted_spoon"}, {"bicho", "cobblemon:silver_powder"},
        {"roca", "cobblemon:hard_stone"}, {"fantasma", "cobblemon:spell_tag"}, {"dragon", "cobblemon:dragon_fang"},
        {"siniestro", "cobblemon:black_glasses"}, {"acero", "cobblemon:metal_coat"}, {"hada", "cobblemon:fairy_feather"},
        {"maestro pokemon", "cobblemon:master_ball"}, {"coleccion de pokeballs", "cobblemon:poke_ball"},
        {"pokecanas", "cobblemon:poke_rod|minecraft:fishing_rod"}, {"pokeballs", "cobblemon:poke_ball"},
        {"herbolario", "cobblemon:oran_berry"}, {"bayas", "cobblemon:cheri_berry"}, {"mentas", "cobblemon:adamant_mint"},
        {"bonguris", "cobblemon:red_apricorn"}, {"semillas", "minecraft:wheat_seeds"}, {"zona arqueologica", "minecraft:brush"},
        {"fosiles", "cobblemon:helix_fossil"}, {"guijarros", "minecraft:gravel"}, {"moneda reliquia", "cobblemon:relic_coin|minecraft:gold_nugget"},
        {"arqueologo", "cobblemon:helix_fossil"}, {"gemas", "minecraft:emerald"}, {"piedras evolutivas", "cobblemon:fire_stone"},
        {"joyeria", "minecraft:diamond"}, {"pokesnaks", "minecraft:cookie"}, {"megapiedras", "cobblemon:charizardite_y"},
        {"megapulsera", "cobblemon:mega_bracelet|minecraft:iron_ingot"}, {"megaevolucion", "cobblemon:charizardite_x"},
        {"cristal z", "cobblemon:normalium_z|minecraft:amethyst_shard"}, {"pulsera z", "cobblemon:z_ring|minecraft:gold_ingot"},
        {"poder z", "cobblemon:normalium_z|minecraft:amethyst_shard"}, {"teralitos", "cobblemon:normal_tera_shard|minecraft:prismarine_crystals"},
        {"teraorbe", "cobblemon:tera_orb|minecraft:end_crystal"}, {"teracristal", "cobblemon:tera_orb|minecraft:prismarine_crystals"},
        {"legendarios", "cobblemon:zygarde_cube|minecraft:nether_star"}, {"sin legendarios", "cobblemon:poke_ball"},
        {"con legendarios", "cobblemon:master_ball"}, {"formato individual", "minecraft:iron_sword"},
        {"formato dobles", "minecraft:crossbow"}, {"formato cooperativo", "minecraft:golden_sword"},
        {"modo estandar", "minecraft:compass"}, {"modo aleatorio", "minecraft:ender_pearl"}, {"modo jefe", "minecraft:wither_skeleton_skull"},
        {"tier", "minecraft:nether_star"}};

    static ItemStack logoStack(String title) {
        String k = Res.norm(title);
        for (String[] l : LOGOS) if (k.contains(l[0])) return com.cobbleversemenu.data.Categories.stackOf(l[1]);
        return com.cobbleversemenu.data.Categories.stackOf("minecraft:paper");
    }

    private static final java.util.Map<String, int[]> TEX_DIMS = new java.util.HashMap<>();

    static {
        for (String e : "logo_t_coop:30x30,logo_t_coop_ale:30x30,logo_t_coop_ale_con:30x38,logo_t_coop_ale_sin:30x38,logo_t_coop_est:30x30,logo_t_coop_est_con:30x38,logo_t_coop_est_sin:30x38,logo_t_coop_jefe:30x30,logo_t_coop_jefe_con:30x38,logo_t_coop_jefe_sin:30x38,logo_t_dob:30x30,logo_t_dob_ale:30x30,logo_t_dob_ale_con:30x39,logo_t_dob_ale_sin:30x39,logo_t_dob_est:30x30,logo_t_dob_est_con:30x39,logo_t_dob_est_sin:30x39,logo_t_ind:22x31,logo_t_ind_ale:22x31,logo_t_ind_ale_con:22x35,logo_t_ind_ale_sin:22x35,logo_t_ind_est:22x31,logo_t_ind_est_con:22x35,logo_t_ind_est_sin:22x35,logo_tier1:33x32,logo_tier2:33x32,logo_tier3:33x32,logo_tier4:33x32,logo_tier5:33x32,logo_tier6:33x32,logo_tier7:33x32,logo_tumblestone:16x16".split(",")) {
            String[] a = e.split(":");
            String[] d = a[1].split("x");
            TEX_DIMS.put("gui/" + a[0], new int[] {Integer.parseInt(d[0]), Integer.parseInt(d[1])});
        }
    }

    /** Logo de un nodo del menu: Incursiones (Tier N) y Torre Batalla (formato / modo / legendarios) segun su ruta; el resto por titulo. */
    private static String nodeTex(Node n) {
        String cx = Res.norm(n.ctx);
        java.util.regex.Matcher tm = java.util.regex.Pattern.compile("^incursiones/tier (\\d)$").matcher(cx);
        if (tm.find()) return "gui/logo_tier" + tm.group(1);
        if (cx.startsWith("torre/")) {
            String f = cx.contains("formato individual") ? "ind" : cx.contains("formato dobles") ? "dob" : cx.contains("formato cooperativo") ? "coop" : null;
            if (f == null) return null;
            String r = "gui/logo_t_" + f;
            if (cx.contains("modo estandar")) r += "_est";
            else if (cx.contains("modo aleatorio")) r += "_ale";
            else if (cx.contains("modo jefe")) r += "_jefe";
            else return r;
            if (cx.endsWith("con legendarios")) r += "_con";
            else if (cx.endsWith("sin legendarios")) r += "_sin";
            return r;
        }
        return logoTex(n.t);
    }

    private static String logoTex(String title) {
        return switch (Res.norm(title).trim()) {
            case "megaevolucion" -> "gui/icon_keystone";
            case "poder z" -> "gui/icon_zpower";
            case "teracristal" -> "gui/icon_tera";
            case "maestro pokemon" -> "gui/logo_pokedex_red";
            case "pokeballs" -> "gui/logo_beast_ball";
            case "herbolario" -> "gui/logo_sitrus_berry";
            case "semillas de campo" -> "gui/logo_electric_seed";
            case "fosiles" -> "gui/logo_old_amber_fossil";
            case "guijarros" -> "gui/logo_tumblestone";
            case "joyeria" -> "gui/logo_ghost_gem_cluster";
            case "gemas" -> "gui/logo_dragon_gem";
            case "megapiedras" -> "gui/logo_mega_stone";
            case "megapulsera" -> "gui/logo_mega_bracelet_black";
            case "cristal z" -> "gui/logo_dragonium_z";
            case "pulsera z" -> "gui/logo_z_ring_black";
            case "teralitos" -> "gui/logo_dragon_tera_shard";
            case "teraorbe" -> "gui/logo_dormant_crystal";
            case "obj. legendarios" -> "gui/logo_star_core";
            default -> typeTex(title);
        };
    }

    private static final String[][] TYPE_TEX = {
        {"normal", "normal"}, {"fuego", "fire"}, {"agua", "water"}, {"planta", "grass"}, {"electrico", "electric"}, {"hielo", "ice"},
        {"lucha", "fighting"}, {"veneno", "poison"}, {"tierra", "ground"}, {"volador", "flying"}, {"psiquico", "psychic"},
        {"bicho", "bug"}, {"roca", "rock"}, {"fantasma", "ghost"}, {"dragon", "dragon"}, {"siniestro", "dark"}, {"acero", "steel"}, {"hada", "fairy"}};

    /** Icono de tipo (types.png) para los nodos "Tipo X" de Maestro Pokemon. */
    private static String typeTex(String title) {
        String k = Res.norm(title).trim();
        if (!k.startsWith("tipo ")) return null;
        for (String[] t : TYPE_TEX) if (k.equals("tipo " + t[0])) return "gui/type_" + t[1];
        return null;
    }

    /** Titulos (normalizados) de los logros del datapack ya completados. */
    private Set<String> readDone() {
        Set<String> out = new HashSet<>();
        try {
            Object mgr = client.player.networkHandler.getAdvancementHandler();
            for (Field f : mgr.getClass().getDeclaredFields()) {
                if (!Map.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                Object o = f.get(mgr);
                if (!(o instanceof Map<?, ?> map)) continue;
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    if (!(e.getKey() instanceof AdvancementEntry adv) || !(e.getValue() instanceof AdvancementProgress pr)) continue;
                    
                    var disp = adv.value().display();
                    if (disp.isEmpty()) continue;
                    String key = Res.norm(disp.get().getTitle().getString()).trim();
                    pcts.put(key, pr.getProgressBarPercentage());
                    if (pr.isDone()) out.add(key);
                }
            }
        } catch (Throwable t) {
            // sin acceso: nada se marca como hecho
        }
        return out;
    }

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        if (section < 0) {
            tl.render(c, textRenderer, mx, my, delta);
            if (tl.hoveredIdx >= 0) hov(100 + tl.hoveredIdx);
            return;
        }
        Node cur = current();
        String title = cur == null ? "" : cur.t;
        if (!listMode) {
            Gfx.centeredShadow(c, textRenderer, title, fx + fw / 2, iy + 4, 0xFFFFE9A0);
            tl.render(c, textRenderer, mx, my, delta);
            if (tl.hoveredIdx >= 0) hov(100 + tl.hoveredIdx);
            return;
        }
        int done = 0;
        int total = 0;
        for (Row r : rows) {
            if (r.heading()) continue;
            total++;
            if (r.done()) done++;
        }
        Gfx.centeredShadow(c, textRenderer, textRenderer.trimToWidth(title, iw - 60), fx + fw / 2, iy + 9, 0xFFFFE9A0);
        // cinta: 7 filas completas; las de arriba y abajo se ven pequenas y transparentes
        int viewTop = iy + 38;
        int rh = Math.max(19, (ih - 68) / VIS);
        float maxScroll = Math.max(0, rows.size() - VIS);
        scrollT = Math.max(0, Math.min(scrollT, maxScroll));
        scrollF += (scrollT - scrollF) * 0.3f;
        if (Math.abs(scrollT - scrollF) < 0.005f) scrollF = scrollT;
        hits.clear();
        c.enableScissor(ix + 2, viewTop - 14, ix + iw - 2, viewTop + VIS * rh + 14);
        for (int i = 0; i < rows.size(); i++) {
            float p = i - scrollF;
            if (p < -2.2f || p > VIS + 1.2f) continue;
            float d = p < 0 ? -p : p > VIS - 1 ? p - (VIS - 1) : 0f;
            float t1 = Math.min(d, 1f);
            t1 = t1 * t1 * (3 - 2 * t1);
            float scale = 1f - 0.2f * t1;
            float alpha = 1f - 0.62f * t1;
            if (d > 1f) {
                scale *= Math.max(0.7f, 1f - 0.15f * (d - 1f));
                alpha *= Math.max(0f, 1f - (d - 1f));
            }
            if (alpha <= 0.01f) continue;
            float cyf = p < 0 ? viewTop + (p * 0.7f + 0.5f) * rh
                    : p > VIS - 1 ? viewTop + ((VIS - 1) + (p - (VIS - 1)) * 0.8f + 0.5f) * rh
                    : viewTop + (p + 0.5f) * rh;
            drawRow(c, rows.get(i), i, (int) cyf, rh - 2, scale, alpha, d == 0f);
            if (d == 0f) hits.add(new int[] {i, ix + 8, (int) cyf - (rh - 2) / 2, iw - 22, rh - 2});
        }
        c.disableScissor();
        if (rows.size() > VIS) {
            int th = VIS * rh;
            int bh = Math.max(10, th * VIS / rows.size());
            int by = viewTop + (int) ((th - bh) * scrollF / maxScroll);
            c.fill(ix + iw - 8, by, ix + iw - 5, by + bh, Gfx.GOLD);
        }
        Gfx.centered(c, textRenderer, done + " / " + total + " completadas", fx + fw / 2, iy + ih - 13, 0xFFFFE9A0);
    }

    private static int al(int argb, float a) {
        int A = Math.round((argb >>> 24) * a);
        return (A << 24) | (argb & 0xFFFFFF);
    }

    /** Dibuja una fila centrada verticalmente en cy, con escala y transparencia (para el efecto de cinta). */
    private void drawRow(DrawContext c, Row r, int idx, int cy, int h, float scale, float alpha, boolean full) {
        int rx = ix + 8;
        int rw = iw - 22;
        int y = cy - h / 2;
        float cxm = rx + rw / 2f;
        c.getMatrices().push();
        c.getMatrices().translate(cxm, cy, 0);
        c.getMatrices().scale(scale, scale, 1f);
        c.getMatrices().translate(-cxm, -cy, 0);
        if (r.heading()) {
            c.fill(rx, y, rx + rw, y + h, al(0x66806A1E, alpha));
            c.drawText(textRenderer, textRenderer.trimToWidth(r.title(), rw - 12), rx + 6, y + (h - 8) / 2, al(0xFFFFE9A0, alpha), true);
            c.getMatrices().pop();
            return;
        }
        c.fill(rx, y, rx + rw, y + h, al(r.done() ? 0x66307A3A : 0x44000000, alpha));
        boolean pend = r.key() != null && com.cobbleversemenu.reward.RewardClient.pending(r.key(), r.done());
        if (pend) {
            float pu = 0.55f + 0.45f * (float) Math.sin(net.minecraft.util.Util.getMeasuringTimeMs() / 260.0);
            c.drawBorder(rx, y, rw, h, al(0xFFFFD83A, alpha * pu));
            c.drawBorder(rx + 1, y + 1, rw - 2, h - 2, al(0x88FFD83A, alpha * pu));
        }
        int col = al(r.done() ? 0xFF9CFF9C : 0xFFFFFFFF, alpha);
        int ixx = rx + 4;
        int iyy = y + (h - 16) / 2;
        int iconW = 16;
        int[] spr = r.sprite() == null ? null : MissionEval.sprite(r.sprite());
        if (spr != null) {
            float k = (h - 4) / (float) spr[3];
            int dw = Math.max(1, Math.round(spr[2] * k));
            int dh = Math.max(1, Math.round(spr[3] * k));
            iconW = Math.max(16, dw);
            int sy = y + (h - dh) / 2;
            c.drawTexture(net.minecraft.util.Identifier.of(Res.NS, "textures/gui/sprites.png"), ixx, sy, dw, dh, spr[0], spr[1], spr[2], spr[3], MissionEval.SPR_W, MissionEval.SPR_H);
            if (alpha < 0.99f) c.fill(ixx, sy, ixx + dw, sy + dh, al(0xFF0E2548, (1f - alpha) * 0.85f));
        } else if (r.face() != null) {
            c.drawTexture(net.minecraft.util.Identifier.of(Res.NS, "textures/boss/" + r.face() + ".png"), ixx, iyy, 16, 16, 4, 0, 8, 8, 16, 32);
            c.drawBorder(ixx - 1, iyy - 1, 18, 18, al(0xFF6B5416, alpha));
        } else if (r.icon() != null) {
            c.drawItem(r.icon(), ixx, iyy);
        }
        if (spr == null && alpha < 0.99f) c.fill(ixx - 1, iyy - 1, ixx + 17, iyy + 17, al(0xFF0E2548, (1f - alpha) * 0.85f));
        int barW = 64;
        int barX = rx + rw - 6 - barW;
        int tx = rx + 10 + iconW;
        int textW = barX - tx - (r.key() != null && com.cobbleversemenu.reward.RewardClient.pending(r.key(), r.done()) ? 26 : 6);
        List<Text> lines = Res.wrap(textRenderer, r.title(), textW, net.minecraft.util.Formatting.WHITE);
        if (lines.size() <= 1) {
            c.drawText(textRenderer, r.title(), tx, y + (h - 8) / 2, col, false);
        } else {
            c.drawText(textRenderer, lines.get(0), tx, y + (h - 17) / 2, col, false);
            c.drawText(textRenderer, Gfx.ellipsis(textRenderer, lines.get(1).getString(), textW), tx, y + (h - 17) / 2 + 9, col, false);
        }
        if (pend) {
            int tier = com.cobbleversemenu.reward.RewardClient.rewards.getOrDefault(r.key(), 0);
            if (tier > 0) {
                c.drawTexture(net.minecraft.util.Identifier.of(Res.NS, "textures/item/reward_bag_" + tier + ".png"), barX - 20, y + (h - 16) / 2, 16, 16, 0, 0, 16, 16, 16, 16);
            }
            c.drawText(textRenderer, "¡Recoger!", barX, y + 1, al(0xFFFFD83A, alpha), true);
        }
        String num = r.cur() + "/" + r.goal();
        c.drawText(textRenderer, num, barX + barW - textRenderer.getWidth(num), y + 1, al(r.done() ? 0xFF9CFF9C : 0xFFCCCCCC, alpha), false);
        int by = y + h - 7;
        c.fill(barX, by, barX + barW, by + 6, al(0xFF1A1A1A, alpha));
        int fill = (int) ((barW - 2) * (long) r.cur() / Math.max(1, r.goal()));
        if (fill > 0) c.fill(barX + 1, by + 1, barX + 1 + fill, by + 5, al(r.done() ? 0xFF3FD055 : 0xFF35B84A, alpha));
        c.drawBorder(barX, by, barW, 6, al(r.done() ? 0xFF2E8F3E : 0xFF5A5A5A, alpha));
        if (r.done() && full) Gfx.shine(c, rx, y, rw, h, idx * 260L, 3600);
        c.getMatrices().pop();
    }

    @Override
    protected void overlay(DrawContext c, int mx, int my) {
        if (!listMode && !animating()) {
            TileLayout.Tile t = tl.hovered(mx, my);
            if (t != null) Gfx.tooltip(c, textRenderer, List.of(Text.literal(t.name).formatted(net.minecraft.util.Formatting.GOLD), Text.literal(t.desc).formatted(net.minecraft.util.Formatting.GRAY)), null, mx, my, width, height);
        }
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button == 0 && listMode) {
            for (int[] h : hits) {
                if (mx >= h[1] && mx < h[1] + h[3] && my >= h[2] && my < h[2] + h[4]) {
                    Row r = rows.get(h[0]);
                    if (r.key() != null && com.cobbleversemenu.reward.RewardClient.pending(r.key(), r.done())) {
                        com.cobbleversemenu.reward.RewardClient.claim(r.key());
                        Sfx.tick();
                        return true;
                    }
                }
            }
            return false;
        }
        return button == 0 && !listMode && tl.click(mx, my);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (listMode) {
            float before = scrollT;
            scrollT = Math.max(0, Math.min(scrollT - (float) Math.signum(v), Math.max(0, rows.size() - VIS)));
            if (scrollT != before) Sfx.tick();
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public void close() {
        if (!stack.isEmpty()) {
            stack.remove(stack.size() - 1);
            refresh();
            return;
        }
        if (section >= 0) {
            section = -1;
            refresh();
            return;
        }
        super.close();
    }
}
