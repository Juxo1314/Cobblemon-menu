package com.cobbleversemenu.ui;

import com.cobbleversemenu.compat.CobblemonBridge;
import com.cobbleversemenu.data.CalcData;
import com.cobbleversemenu.data.Pokedex;
import com.cobbleversemenu.data.Res;
import com.cobbleversemenu.data.Types;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

/**
 * Calculadora de daño estilo Showdown. Dos buscadores (izquierda ataca / derecha defiende y viceversa),
 * modelo 3D, barra de vida y 4 movimientos por Pokémon. "?" abre IV/EV/naturaleza/habilidad/objeto/estado/nivel,
 * a la derecha del modelo: forma, Mega y Dinamax. El boton con la Poké Ball (centro) abre el contexto del combate.
 */
public class CalcScreen extends GoldScreen {
    /** Un lado del combate. */
    static class Side {
        int sp = -1;
        int variant;
        List<CobblemonBridge.Variant> variants = List.of();
        int mega = -1;
        boolean dyn;
        final CalcData.Mon mon = new CalcData.Mon();
        final int[] moves = {-1, -1, -1, -1};
        final int[] mvStack = new int[4];
        int sel;
        List<String> abilities = List.of();
        TextFieldWidget box;
        final List<Integer> sugg = new ArrayList<>();
        boolean suggShown;
    }

    private static List<Pokedex.Species> SP;
    private static List<CalcData.Move> MOVES;
    private static final Map<Integer, List<CobblemonBridge.Variant>> VCACHE = new HashMap<>();

    private final Side[] s = {new Side(), new Side()};
    private final CalcData.Field field = new CalcData.Field();
    private int active;
    private boolean quiet;
    private boolean inited;

    private int pw, lx, rx, boxY, py, mh, movesY, resY, midX;
    private static final int MV_H = 13;

    public CalcScreen(Screen parent) {
        super("Calculadora", parent);
        load();
    }

    private static void load() {
        if (SP != null) return;
        SP = Pokedex.all();
        MOVES = new ArrayList<>();
        JsonObject o = Res.json("menu/moves.json");
        if (o != null && o.has("m")) {
            JsonArray a = o.getAsJsonArray("m");
            for (JsonElement e : a) {
                JsonArray r = e.getAsJsonArray();
                MOVES.add(new CalcData.Move(r.get(0).getAsString(), r.get(1).getAsString(), r.get(2).getAsInt(), r.get(3).getAsInt(), r.size() > 4 ? r.get(4).getAsInt() : 0, r.size() > 5 ? r.get(5).getAsString() : ""));
            }
        }
    }

    private static int findSpecies(String n) {
        for (int i = 0; i < SP.size(); i++) if (SP.get(i).name().equals(n)) return i;
        return -1;
    }

    private static int findMove(String n) {
        for (int i = 0; i < MOVES.size(); i++) if (MOVES.get(i).name().equals(n)) return i;
        return -1;
    }

    // ---------------------------------------------------------------- estado

    private void setSpecies(int side, int idx) {
        Side x = s[side];
        x.sp = idx;
        x.variant = 0;
        x.mega = -1;
        x.dyn = false;
        Pokedex.Species sp = SP.get(idx);
        x.variants = VCACHE.computeIfAbsent(sp.dex(), d -> {
            try {
                return CobblemonBridge.variants(d);
            } catch (Throwable t) {
                return List.of();
            }
        });
        int lvl = x.mon.level;
        java.util.Arrays.fill(x.mon.ev, 0);
        java.util.Arrays.fill(x.mon.iv, 31);
        java.util.Arrays.fill(x.mon.boost, 0);
        x.mon.nature = 0;
        x.mon.status = 0;
        x.mon.item = 0;
        x.mon.level = lvl;
        x.mon.ability = "";
        x.mon.teraOn = false;
        x.mon.teraType = "";
        refresh(side);
        if (x.box != null) {
            quiet = true;
            x.box.setText(sp.name());
            x.box.setFocused(false);
            quiet = false;
        }
    }

    private void refresh(int side) {
        Side x = s[side];
        if (x.sp < 0) return;
        Pokedex.Species sp = SP.get(x.sp);
        List<String> types = sp.types();
        int[] base = sp.stats();
        List<String> ab = new ArrayList<>(sp.abilities());
        if (sp.hidden() != null && !sp.hidden().isEmpty()) ab.add(sp.hidden());
        if (x.mega >= 0 && x.mega < sp.megas().size()) {
            Pokedex.Mega m = sp.megas().get(x.mega);
            types = m.types();
            base = m.stats();
            ab = new ArrayList<>(List.of(m.ability()));
        } else if (x.variant > 0 && x.variant < x.variants.size()) {
            Pokedex.Form f = Pokedex.matchForm(sp, x.variants.get(x.variant).aspects());
            if (f != null) {
                types = f.types();
                base = f.stats();
                ab = new ArrayList<>(f.abilities());
                if (f.hidden() != null && !f.hidden().isEmpty()) ab.add(f.hidden());
            }
        }
        x.abilities = ab;
        x.mon.name = sp.name();
        x.mon.types = new ArrayList<>(types);
        x.mon.base = base.clone();
        x.mon.dynamax = x.dyn;
        if (x.mon.teraType.isEmpty() && !sp.types().isEmpty()) x.mon.teraType = sp.types().get(0);
        if (x.mega >= 0 || x.dyn) x.mon.teraOn = false;
        if (!ab.contains(x.mon.ability)) x.mon.ability = ab.isEmpty() ? "" : ab.get(0);
    }

    private Set<String> aspects(int side) {
        Side x = s[side];
        Set<String> a = new LinkedHashSet<>();
        if (x.sp < 0) return a;
        Pokedex.Species sp = SP.get(x.sp);
        if (x.variant > 0 && x.variant < x.variants.size()) a.addAll(x.variants.get(x.variant).aspects());
        if (x.mega >= 0 && x.mega < sp.megas().size()) a.addAll(CobblemonBridge.megaAspects(sp.dex(), sp.megas().get(x.mega).tag()));
        else if (x.dyn && sp.gmax()) a.addAll(CobblemonBridge.gmaxAspects(sp.dex()));
        return a;
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void build() {
        pw = (iw - 8 - 30) / 2;
        lx = ix + 4;
        rx = ix + iw - 4 - pw;
        midX = lx + pw + 3;
        boxY = iy + 4;
        py = iy + 24;
        mh = Math.max(44, Math.min(90, ih - 24 - 10 - 4 * MV_H - 4 - 28));
        movesY = py + 10 + mh + 2;
        resY = movesY + 4 * MV_H + 3;
        for (int i = 0; i < 2; i++) {
            Side x = s[i];
            x.box = new TextFieldWidget(textRenderer, i == 0 ? lx : rx, boxY, pw, 16, Text.literal("Pokémon"));
            x.box.setPlaceholder(Text.literal(i == 0 ? "Atacante: escribe un Pokémon..." : "Defensor: escribe un Pokémon..."));
            x.box.setMaxLength(30);
            addDrawableChild(x.box);
        }
        if (!inited) {
            inited = true;
            int a = findSpecies("Charizard");
            int d = findSpecies("Blastoise");
            if (a >= 0) {
                setSpecies(0, a);
                s[0].moves[0] = findMove("Lanzallamas");
                s[0].moves[1] = findMove("Pulso Dragón");
                s[0].moves[2] = findMove("Tajo Aéreo");
                s[0].moves[3] = findMove("Terremoto");
            }
            if (d >= 0) {
                setSpecies(1, d);
                s[1].moves[0] = findMove("Surf");
                s[1].moves[1] = findMove("Rayo Hielo");
                s[1].moves[2] = findMove("Terremoto");
                s[1].moves[3] = findMove("Pulso Umbrío");
            }
        }
        for (int i = 0; i < 2; i++) {
            if (s[i].sp >= 0) {
                quiet = true;
                s[i].box.setText(SP.get(s[i].sp).name());
                quiet = false;
            }
        }
    }

    @Override
    protected boolean typing() {
        return (s[0].box != null && s[0].box.isFocused()) || (s[1].box != null && s[1].box.isFocused());
    }

    private int panelX(int side) {
        return side == 0 ? lx : rx;
    }

    // ---------------------------------------------------------------- calculo

    private CalcData.Result res(int atkSide, int slot) {
        Side a = s[atkSide];
        Side d = s[1 - atkSide];
        if (a.sp < 0 || d.sp < 0 || slot < 0 || a.moves[slot] < 0 || a.moves[slot] >= MOVES.size()) return null;
        CalcData.Move mv0 = MOVES.get(a.moves[slot]);
        if (mv0.cat() == 0 || mv0.power() <= 0) return null;
        return CalcData.damage(a.mon, d.mon, MOVES.get(a.moves[slot]), field, atkSide, a.mvStack[slot]);
    }

    private void updateSuggestions() {
        for (int i = 0; i < 2; i++) {
            Side x = s[i];
            x.sugg.clear();
            String q = Res.norm(x.box.getText().trim());
            boolean exact = x.sp >= 0 && Res.norm(SP.get(x.sp).name()).equals(q);
            if (x.box.isFocused() && !q.isEmpty() && !exact) {
                for (int k = 0; k < SP.size() && x.sugg.size() < 6; k++) if (Res.norm(SP.get(k).name()).startsWith(q)) x.sugg.add(k);
                for (int k = 0; k < SP.size() && x.sugg.size() < 6; k++) {
                    String n = Res.norm(SP.get(k).name());
                    if (!n.startsWith(q) && n.contains(q)) x.sugg.add(k);
                }
            }
            x.suggShown = !x.sugg.isEmpty();
        }
    }

    // ---------------------------------------------------------------- dibujo

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        if (MOVES.isEmpty()) {
            Gfx.centered(c, textRenderer, "No se pudieron cargar los movimientos (menu/moves.json).", fx + fw / 2, iy + ih / 2, 0xFFFFFFFF);
            return;
        }
        updateSuggestions();
        // boton de combate
        boolean hb = Gfx.in(mx, my, midX, boxY, 24, 16);
        if (hb) hov(900);
        Gfx.slot(c, midX, boxY, 24, 16, hb);
        ball(c, midX + 12, boxY + 8);
        for (int i = 0; i < 2; i++) side(c, i, mx, my);
        result(c);
    }

    private void ball(DrawContext c, int cx, int cy) {
        for (int y = -5; y <= 4; y++) {
            for (int x = -5; x <= 4; x++) {
                int d = x * x + y * y;
                if (d > 25) continue;
                int col;
                if (d >= 17 || y == 0) col = 0xFF111111;
                else if (d <= 2) col = 0xFFFFFFFF;
                else if (d <= 5) col = 0xFF111111;
                else col = y < 0 ? 0xFFE03030 : 0xFFF2F2F2;
                c.fill(cx + x, cy + y, cx + x + 1, cy + y + 1, col);
            }
        }
    }

    private void side(DrawContext c, int i, int mx, int my) {
        Side x = s[i];
        int px = panelX(i);
        if (x.sp < 0) {
            Gfx.centered(c, textRenderer, "Escribe un Pokémon arriba", px + pw / 2, py + mh / 2, 0xFFFFE9A0);
            return;
        }
        Pokedex.Species sp = SP.get(x.sp);
        CalcData.Mon m = x.mon;
        int hp = CalcData.stat(m, 0);
        // barra de vida con el daño del movimiento elegido del rival
        CalcData.Result r = res(1 - i, s[1 - i].sel);
        int bw = pw;
        c.fill(px, py, px + bw, py + 8, 0xFF1B1405);
        float pmin = r == null ? 0 : Math.min(1f, r.min() / (float) hp);
        float pmax = r == null ? 0 : Math.min(1f, r.max() / (float) hp);
        int wRem = (int) ((bw - 2) * (1f - pmax));
        int wMid = (int) ((bw - 2) * (1f - pmin));
        int col = (1f - pmax) > 0.5f ? 0xFF3CC84A : (1f - pmax) > 0.2f ? 0xFFE8C030 : 0xFFE04040;
        c.fill(px + 1, py + 1, px + 1 + wRem, py + 7, col);
        c.fill(px + 1 + wRem, py + 1, px + 1 + wMid, py + 7, 0xFFE8B730);
        String hpTxt = r == null || r.max() <= 0 ? hp + " PS" : Math.max(0, hp - r.max()) + "-" + Math.max(0, hp - r.min()) + " / " + hp;
        c.getMatrices().push();
        c.getMatrices().translate(px + bw / 2f, py + 1, 200);
        c.getMatrices().scale(0.7f, 0.7f, 1f);
        c.drawText(textRenderer, hpTxt, -textRenderer.getWidth(hpTxt) / 2, 0, 0xFFFFFFFF, true);
        c.getMatrices().pop();

        // modelo
        int ms = Math.min(mh, pw - 40);
        PokeModel.draw(c, sp.dex(), m.types.isEmpty() ? "normal" : m.types.get(0), px + (pw - ms) / 2, py + 10, ms, aspects(i));
        c.getMatrices().push();
        c.getMatrices().translate(0, 0, 200);
        String nm = m.name + (x.mega >= 0 ? " Mega" + (sp.megas().get(x.mega).tag().isEmpty() ? "" : " " + sp.megas().get(x.mega).tag()) : "") + (x.dyn ? " (Dinamax)" : "") + "  Nv." + m.level;
        Gfx.centeredShadow(c, textRenderer, Gfx.ellipsis(textRenderer, nm, pw), px + pw / 2, py + 10 + mh - 9, 0xFFFFFFFF);
        // tipos (iconos)
        int tx = px + 2;
        for (String t : m.types) {
            if (!CobblemonBridge.drawTypeIcon(c, t, tx, py + 28, 12)) {
                int ti = Math.max(0, Types.index(t));
                c.fill(tx, py + 28, tx + 12, py + 40, 0xFF000000 | Types.COLOR[ti]);
            }
            tx += 14;
        }
        // Teracristalizacion (clic izq. activa, clic der. cambia de tipo)
        teraIcon(c, px + 1, py + 42, m.teraType, m.teraOn, mx, my, 720 + i);
        if (CalcData.abilityStackMax(m.ability) > 0) stackBox(c, px + 17, py + 42, 14, Math.min(m.abStack, CalcData.abilityStackMax(m.ability)), mx, my, 730 + i);
        // boton ?
        sq(c, px + 1, py + 11, 14, mx, my, 700 + i);
        bolt(c, px + 8, py + 18);
        // botones de la derecha
        int k = 0;
        for (int b = 0; b < 3; b++) {
            if (!btnAvail(i, b)) continue;
            int by = py + 11 + k * 16;
            boolean on = b == 1 ? x.mega >= 0 : b == 2 ? x.dyn : x.variant > 0;
            sq(c, px + pw - 15, by, 14, mx, my, 710 + i * 10 + b);
            if (on) c.drawBorder(px + pw - 15, by, 14, 14, Gfx.LT);
            if (b == 0) Gfx.blit(c, "gui/icon_arrow", px + pw - 14, by + 1, 12, 16);
            else c.drawTexture(Gfx.tex("gui/calc"), px + pw - 14, by + 1, 12, 12, b == 1 ? 0 : 32, 0, 32, 32, SW, SH);
            k++;
        }
        c.getMatrices().pop();

        // movimientos
        for (int q = 0; q < 4; q++) {
            int y = movesY + q * MV_H;
            boolean h = Gfx.in(mx, my, px, y, pw, MV_H - 1);
            if (h) hov(100 + i * 10 + q);
            Gfx.slot(c, px, y, pw, MV_H - 1, h);
            boolean selected = x.sel == q;
            int mi = x.moves[q];
            if (mi >= 0 && mi < MOVES.size()) {
                CalcData.Move mv = MOVES.get(mi);
                int ti = Math.max(0, Types.index(mv.type()));
                if (!CobblemonBridge.drawTypeIcon(c, mv.type(), px + 17, y + 1, 11)) c.fill(px + 17, y + 1, px + 28, y + 12, 0xFF000000 | Types.COLOR[ti]);
                CalcData.Result rr = res(i, q);
                String dt = "";
                int dcol = 0xFFFFE9A0;
                if (mv.cat() == 0 || mv.power() <= 0) {
                    dt = mv.cat() == 0 ? "Estado" : "Variable";
                    dcol = 0xFF999999;
                } else if (rr != null) {
                    int hpD = CalcData.stat(s[1 - i].mon, 0);
                    dt = rr.max() <= 0 ? "0%" : String.format("%.1f - %.1f%%", rr.min() * 100f / hpD, rr.max() * 100f / hpD);
                    dcol = rr.eff() > 1f ? 0xFF7CFF7C : rr.eff() < 1f && rr.eff() > 0 ? 0xFFFF9A7C : 0xFFFFE9A0;
                }
                int dw = textRenderer.getWidth(dt);
                int smax = CalcData.stackMax(mv);
                int sw = smax > 0 ? 15 : 0;
                if (smax > 0) stackBox(c, px + pw - 3 - dw - 14, y + 1, MV_H - 3, Math.min(x.mvStack[q], smax), mx, my, 740 + i * 10 + q);
                c.drawText(textRenderer, Gfx.ellipsis(textRenderer, mv.name(), pw - 31 - dw - 6 - sw), px + 31, y + 2, selected ? 0xFFFFE9A0 : 0xFFFFFFFF, false);
                c.drawText(textRenderer, dt, px + pw - 3 - dw, y + 2, dcol, false);
            } else {
                c.drawText(textRenderer, "+ Elegir movimiento", px + 18, y + 2, 0xFF888888, false);
            }
            boolean he = Gfx.in(mx, my, px + 5, y + 1, 10, MV_H - 3);
            c.fill(px + 5, y + 1, px + 15, y + MV_H - 2, he ? 0xFF8A6A1A : 0xFF2A200A);
            c.drawText(textRenderer, "v", px + 8, y + 2, 0xFFFFE9A0, false);
            if (selected) c.drawBorder(px, y, pw, MV_H - 1, Gfx.GOLD);
        }
    }

    static final int SW = 640;
    static final int SH = 46;

    /** Signo de exclamacion (boton de estadisticas), centrado en (cx, cy). */
    private void bolt(DrawContext c, int cx, int cy) {
        int col = 0xFFFFD23A;
        c.fill(cx - 2, cy - 6, cx + 2, cy + 1, col);
        c.fill(cx - 2, cy + 3, cx + 2, cy + 6, col);
    }

    /** Icono de Teracristalizacion del tipo elegido (opaco si esta activa). */
    private void teraIcon(DrawContext c, int x, int y, String type, boolean on, int mx, int my, int id) {
        boolean h = Gfx.in(mx, my, x, y, 14, 14);
        if (h) hov(id);
        int ti = Math.max(0, Types.index(type));
        if (!on) c.setShaderColor(1f, 1f, 1f, h ? 0.75f : 0.45f);
        c.drawTexture(Gfx.tex("gui/calc"), x, y, 14, 14, 64 + ti * 32, 0, 32, 32, SW, SH);
        c.setShaderColor(1f, 1f, 1f, 1f);
    }

    private void gem(DrawContext c, int x, int y, String type, boolean on, int mx, int my, int id) {
        boolean h = Gfx.in(mx, my, x, y, 14, 14);
        if (h) hov(id);
        int ti = Math.max(0, Types.index(type));
        int col = 0xFF000000 | Types.COLOR[ti];
        if (!on) col = 0xFF000000 | (((Types.COLOR[ti] >> 16 & 0xFF) / 2) << 16) | (((Types.COLOR[ti] >> 8 & 0xFF) / 2) << 8) | ((Types.COLOR[ti] & 0xFF) / 2);
        int edge = on ? 0xFFFFFFFF : (h ? 0xFFFFE9A0 : 0xFF777777);
        int cx = x + 7;
        for (int r = 0; r < 14; r++) {
            int hw = r < 7 ? r + 1 : 14 - r;
            c.fill(cx - hw, y + r, cx + hw, y + r + 1, (r == 0 || r == 13) ? edge : col);
            c.fill(cx - hw, y + r, cx - hw + 1, y + r + 1, edge);
            c.fill(cx + hw - 1, y + r, cx + hw, y + r + 1, edge);
        }
        if (on) c.fill(cx - 2, y + 4, cx, y + 6, 0xCCFFFFFF);
    }

    /** Cuadro con un numero (contador de acumulacion). */
    private void stackBox(DrawContext c, int x, int y, int sz, int n, int mx, int my, int id) {
        boolean h = Gfx.in(mx, my, x, y, sz, sz);
        if (h) hov(id);
        c.fill(x, y, x + sz, y + sz, n > 0 ? 0xFF8A6A1A : (h ? 0xFF4A3A10 : 0xFF2A200A));
        c.drawBorder(x, y, sz, sz, n > 0 ? Gfx.GOLD : 0xFF5A4A20);
        String t = String.valueOf(n);
        c.drawText(textRenderer, t, x + (sz - textRenderer.getWidth(t)) / 2 + 1, y + (sz - 8) / 2 + 1, n > 0 ? 0xFFFFFFFF : 0xFFAAAAAA, false);
    }

    private void sq(DrawContext c, int x, int y, int sz, int mx, int my, int id) {
        boolean h = Gfx.in(mx, my, x, y, sz, sz);
        if (h) hov(id);
        Gfx.slot(c, x, y, sz, sz, h);
    }

    private boolean btnAvail(int side, int b) {
        Side x = s[side];
        if (x.sp < 0) return false;
        if (b == 0) return x.variants.size() > 1;
        if (b == 1) return !SP.get(x.sp).megas().isEmpty();
        return true;
    }

    private void result(DrawContext c) {
        Side a = s[active];
        Side d = s[1 - active];
        c.fill(ix + 4, resY - 1, ix + iw - 4, iy + ih, 0x55000000);
        CalcData.Result r = res(active, a.sel);
        int cx = fx + fw / 2;
        if (r == null) {
            Gfx.centered(c, textRenderer, "Elige un movimiento para ver el daño", cx, resY + 6, 0xFFFFE9A0);
            return;
        }
        CalcData.Move mv = MOVES.get(a.moves[a.sel]);
        int hp = r.hp();
        String l1 = r.max() <= 0 ? a.mon.name + " " + mv.name() + " vs " + d.mon.name + ": no afecta" : a.mon.name + " " + mv.name() + " vs " + d.mon.name + ": " + r.min() + "-" + r.max() + " (" + String.format("%.1f", r.min() * 100f / hp) + " - " + String.format("%.1f", r.max() * 100f / hp) + "%)";
        Gfx.centeredShadow(c, textRenderer, textRenderer.trimToWidth(l1, iw - 12), cx, resY + 2, 0xFFFFFFFF);
        String eff = r.eff() == 0f ? "Sin efecto" : r.eff() > 1f ? "Súper eficaz (x" + trim(r.eff()) + ")" : r.eff() < 1f ? "Poco eficaz (x" + trim(r.eff()) + ")" : "Daño normal";
        String l2 = eff + (CalcData.ko(r).isEmpty() ? "" : "  ·  " + CalcData.ko(r));
        Gfx.centered(c, textRenderer, textRenderer.trimToWidth(l2, iw - 12), cx, resY + 13, r.eff() > 1f ? 0xFF7CFF7C : 0xFFFFD23A);
    }

    private static String trim(float f) {
        return f == (int) f ? String.valueOf((int) f) : String.valueOf(f);
    }

    // ---------------------------------------------------------------- tooltips y sugerencias

    @Override
    protected void overlay(DrawContext c, int mx, int my) {
        if (MOVES.isEmpty()) return;
        Gfx.onTop(c);
        c.getMatrices().push();
        c.getMatrices().translate(0, 0, 300);
        for (int i = 0; i < 2; i++) {
            Side x = s[i];
            if (!x.suggShown) continue;
            int bx = panelX(i);
            for (int k = 0; k < x.sugg.size(); k++) {
                int y = boxY + 17 + k * 11;
                boolean h = Gfx.in(mx, my, bx, y, pw, 11);
                c.fill(bx, y, bx + pw, y + 11, h ? 0xFF6B5416 : 0xFF1B1405);
                c.drawBorder(bx, y, pw, 11, Gfx.GOLD);
                c.drawText(textRenderer, SP.get(x.sugg.get(k)).name(), bx + 4, y + 2, 0xFFFFFFFF, false);
            }
        }
        c.getMatrices().pop();
        if (animating()) return;
        for (int i = 0; i < 2; i++) {
            if (s[i].sp < 0) continue;
            int amax = CalcData.abilityStackMax(s[i].mon.ability);
            if (amax > 0 && Gfx.in(mx, my, panelX(i) + 17, py + 42, 14, 14)) tip(c, mx, my, Pokedex.ability(s[i].mon.ability).name(), CalcData.abilityStackLabel(s[i].mon.ability), "Clic izq. +1 · Clic der. -1");
            for (int q = 0; q < 4; q++) {
                int mi = s[i].moves[q];
                if (mi >= 0 && mi < MOVES.size() && CalcData.stackMax(MOVES.get(mi)) > 0) {
                    CalcData.Move smv = MOVES.get(mi);
                    CalcData.Result r0 = res(i, q);
                    String dt0 = smv.cat() == 0 || smv.power() <= 0 ? (smv.cat() == 0 ? "Estado" : "Variable") : r0 == null ? "" : r0.max() <= 0 ? "0%" : String.format("%.1f - %.1f%%", r0.min() * 100f / CalcData.stat(s[1 - i].mon, 0), r0.max() * 100f / CalcData.stat(s[1 - i].mon, 0));
                    if (Gfx.in(mx, my, panelX(i) + pw - 3 - textRenderer.getWidth(dt0) - 14, movesY + q * MV_H + 1, MV_H - 3, MV_H - 3)) tip(c, mx, my, smv.name(), CalcData.stackLabel(smv), "Clic izq. +1 · Clic der. -1");
                }
                if (Gfx.in(mx, my, panelX(i) + 5, movesY + q * MV_H + 1, 10, MV_H - 3)) tip(c, mx, my, "Cambiar movimiento", "Clic der. también");
            }
        }
        if (Gfx.in(mx, my, midX, boxY, 24, 16)) tip(c, mx, my, "Combate", "Clima, campos y pantallas");
        for (int i = 0; i < 2; i++) {
            Side x = s[i];
            if (x.sp < 0) continue;
            int px = panelX(i);
            if (Gfx.in(mx, my, px + 1, py + 42, 14, 14)) {
                int ti = Math.max(0, Types.index(x.mon.teraType));
                tip(c, mx, my, "Tera: " + Types.NAME[ti] + (x.mon.teraOn ? " (activa)" : ""), "Clic izq.: activar", "Clic der.: cambiar tipo");
            }
            if (Gfx.in(mx, my, px + 1, py + 11, 14, 14)) tip(c, mx, my, "Estadísticas", "IVs, EVs, objeto y más");
            int k = 0;
            for (int b = 0; b < 3; b++) {
                if (!btnAvail(i, b)) continue;
                if (Gfx.in(mx, my, px + pw - 15, py + 11 + k * 16, 14, 14)) {
                    if (b == 0) tip(c, mx, my, "Forma", x.variants.get(x.variant).label() + " (" + (x.variant + 1) + "/" + x.variants.size() + ")");
                    else if (b == 1) tip(c, mx, my, "Megaevolución", x.mega < 0 ? "Clic: megaevolucionar" : "Clic: cambiar o quitar");
                    else tip(c, mx, my, "Dinamax", x.dyn ? "Activo (PS x2)" : "Clic: activar (PS x2)");
                }
                k++;
            }
        }
    }

    private void tip(DrawContext c, int mx, int my, String a, String b, String b2) {
        Gfx.tooltip(c, textRenderer, List.of(Text.literal(a).formatted(Formatting.GOLD), Text.literal(b).formatted(Formatting.GRAY), Text.literal(b2).formatted(Formatting.GRAY)), null, mx, my, width, height);
    }

    private void tip(DrawContext c, int mx, int my, String a, String b) {
        Gfx.tooltip(c, textRenderer, List.of(Text.literal(a).formatted(Formatting.GOLD), Text.literal(b).formatted(Formatting.GRAY)), null, mx, my, width, height);
    }

    // ---------------------------------------------------------------- entrada

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0 && button != 1) return false;
        for (int i = 0; i < 2; i++) {
            Side x = s[i];
            if (!x.suggShown) continue;
            int bx = panelX(i);
            for (int k = 0; k < x.sugg.size(); k++) {
                if (Gfx.in(mx, my, bx, boxY + 17 + k * 11, pw, 11)) {
                    playClick();
                    setSpecies(i, x.sugg.get(k));
                    return true;
                }
            }
        }
        if (Gfx.in(mx, my, midX, boxY, 24, 16)) {
            playClick();
            client.setScreen(new FieldScreen(this, field));
            return true;
        }
        for (int i = 0; i < 2; i++) {
            Side x = s[i];
            if (x.sp < 0) continue;
            int px = panelX(i);
            if (Gfx.in(mx, my, px + 1, py + 42, 14, 14)) {
                playClick();
                if (button == 0) {
                    x.mon.teraOn = !x.mon.teraOn;
                    if (x.mon.teraOn) {
                        x.mega = -1;
                        x.dyn = false;
                    }
                } else {
                    int ti = (Math.max(0, Types.index(x.mon.teraType)) + 1) % Types.ID.length;
                    x.mon.teraType = Types.ID[ti];
                }
                refresh(i);
                return true;
            }
            if (Gfx.in(mx, my, px + 1, py + 11, 14, 14)) {
                playClick();
                active = i;
                final int sideIdx = i;
                client.setScreen(new CalcDetailScreen(this, x, () -> refresh(sideIdx)));
                return true;
            }
            int k = 0;
            for (int b = 0; b < 3; b++) {
                if (!btnAvail(i, b)) continue;
                if (Gfx.in(mx, my, px + pw - 15, py + 11 + k * 16, 14, 14)) {
                    playClick();
                    Pokedex.Species sp = SP.get(x.sp);
                    if (b == 0) {
                        x.variant = (x.variant + 1) % x.variants.size();
                        x.mega = -1;
                    } else if (b == 1) {
                        x.mega = x.mega + 1 >= sp.megas().size() ? -1 : x.mega + 1;
                        x.dyn = false;
                        if (x.mega >= 0) x.mon.teraOn = false;
                    } else {
                        x.dyn = !x.dyn;
                        x.mega = -1;
                        if (x.dyn) x.mon.teraOn = false;
                    }
                    refresh(i);
                    return true;
                }
                k++;
            }
            int amax = CalcData.abilityStackMax(x.mon.ability);
            if (amax > 0 && Gfx.in(mx, my, px + 17, py + 42, 14, 14)) {
                playClick();
                x.mon.abStack = ((Math.min(x.mon.abStack, amax) + (button == 0 ? 1 : -1)) % (amax + 1) + amax + 1) % (amax + 1);
                return true;
            }
            for (int q = 0; q < 4; q++) {
                if (x.moves[q] >= 0 && x.moves[q] < MOVES.size()) {
                    CalcData.Move smv = MOVES.get(x.moves[q]);
                    int smax = CalcData.stackMax(smv);
                    if (smax > 0) {
                        CalcData.Result rr0 = res(i, q);
                        String dt0 = smv.cat() == 0 || smv.power() <= 0 ? (smv.cat() == 0 ? "Estado" : "Variable") : rr0 == null ? "" : rr0.max() <= 0 ? "0%" : String.format("%.1f - %.1f%%", rr0.min() * 100f / CalcData.stat(s[1 - i].mon, 0), rr0.max() * 100f / CalcData.stat(s[1 - i].mon, 0));
                        int bxs = px + pw - 3 - textRenderer.getWidth(dt0) - 14;
                        if (Gfx.in(mx, my, bxs, movesY + q * MV_H + 1, MV_H - 3, MV_H - 3)) {
                            playClick();
                            x.mvStack[q] = ((Math.min(x.mvStack[q], smax) + (button == 0 ? 1 : -1)) % (smax + 1) + smax + 1) % (smax + 1);
                            active = i;
                            x.sel = q;
                            return true;
                        }
                    }
                }
                if (!Gfx.in(mx, my, px, movesY + q * MV_H, pw, MV_H - 1)) continue;
                playClick();
                active = i;
                x.sel = q;
                if (button == 1 || x.moves[q] < 0 || Gfx.in(mx, my, px + 5, movesY + q * MV_H + 1, 10, MV_H - 3)) pickMove(x, q);
                return true;
            }
        }
        return false;
    }

    private void pickMove(Side x, int slot) {
        List<String> names = new ArrayList<>();
        List<CalcData.Move> mvs = new ArrayList<>();
        names.add("(vacío)");
        mvs.add(null);
        for (CalcData.Move m : MOVES) {
            int ti = Types.index(m.type());
            names.add(m.name() + " " + (ti >= 0 ? Types.NAME[ti] : m.type()) + " " + (m.cat() == 0 ? "Estado" : m.cat() == 1 ? "Físico" : "Especial"));
            mvs.add(m);
        }
        client.setScreen(new PickScreen(this, "Elegir movimiento", names, mvs, i -> x.moves[slot] = i - 1));
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            for (int i = 0; i < 2; i++) {
                if (s[i].box.isFocused() && !s[i].sugg.isEmpty()) {
                    setSpecies(i, s[i].sugg.get(0));
                    return true;
                }
            }
        }
        return super.keyPressed(key, scan, mods);
    }
}
