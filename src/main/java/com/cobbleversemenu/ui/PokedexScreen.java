package com.cobbleversemenu.ui;

import com.cobbleversemenu.compat.CobblemonBridge;
import com.cobbleversemenu.data.Pokedex;
import com.cobbleversemenu.data.Res;
import com.cobbleversemenu.data.Types;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/** Pokedex: lista con buscador (Pokemon / Tipo / Habilidad) y ficha con stats, habilidades, shiny, Mega y Gigamax. */
public class PokedexScreen extends GoldScreen {
    private static final String[] STAT = {"PS", "Ataque", "Defensa", "At. Esp.", "Def. Esp.", "Velocidad"};

    private TextFieldWidget search;
    private final boolean[] mode = {true, false, false};  // Pokemon, Tipo, Habilidad
    private List<Pokedex.Species> shown = new ArrayList<>();
    private int scroll;
    private int cols, rows, gx, gy, gw, gh, cw, ch;

    private Pokedex.Species sel;
    private boolean shiny, gmax;
    private int mega = -1;
    private int variant;
    private Pokedex.Form form;
    private int btnY;
    private long selT, lastT;
    private final float[] disp = new float[6];
    private final List<Object[]> abHits = new ArrayList<>();   // {int[] rect, String id, Boolean hidden}
    private final List<int[]> typeBoxes = new ArrayList<>();
    private List<CobblemonBridge.Variant> variants = List.of();

    public PokedexScreen(Screen parent) {
        super("Pokédex", parent);
    }

    @Override
    protected void build() {
        search = new TextFieldWidget(textRenderer, ix + 4, iy + 4, iw - 8 - 3 * 52, 16, Text.literal("Buscar"));
        search.setPlaceholder(Text.literal("Buscar..."));
        search.setMaxLength(30);
        search.setChangedListener(s -> refresh());
        addDrawableChild(search);
        gx = ix + 4;
        gy = iy + 26;
        gw = iw - 8;
        gh = ih - 28;
        cols = Math.max(6, (gw - 10) / 58);      // minimo 6 columnas
        cw = (gw - 10) / cols;
        rows = Math.max(3, (gh - 2) / 60);       // minimo 3 filas
        ch = (gh - 2) / rows;
        refresh();
        search.visible = sel == null;
    }

    private final List<String> tags = new ArrayList<>();
    private final List<Integer> megaIdx = new ArrayList<>();

    private void refresh() {
        scroll = 0;
        String q = Res.norm(search == null ? "" : search.getText().trim());
        List<Pokedex.Species> out = new ArrayList<>();
        tags.clear();
        megaIdx.clear();
        for (Pokedex.Species s : Pokedex.all()) {
            if (q.isEmpty() || matches(s, q)) {
                out.add(s);
                tags.add("");
                megaIdx.add(-1);
                continue;
            }
            // formas alternativas: Mega y formas regionales/primigenias con otros tipos o habilidades
            if (mode[1] || mode[2]) {
                boolean found = false;
                for (int i = 0; i < s.megas().size() && !found; i++) {
                    Pokedex.Mega m = s.megas().get(i);
                    if (altMatch(m.types(), List.of(m.ability()), q)) {
                        out.add(s);
                        tags.add("Mega" + (m.tag().isEmpty() ? "" : " " + m.tag()));
                        megaIdx.add(i);
                        found = true;
                    }
                }
                for (int i = 0; i < s.forms().size() && !found; i++) {
                    Pokedex.Form f = s.forms().get(i);
                    List<String> ab = new ArrayList<>(f.abilities());
                    if (!f.hidden().isEmpty()) ab.add(f.hidden());
                    if (altMatch(f.types(), ab, q)) {
                        out.add(s);
                        String sf = f.suffix().replace('-', ' ');
                        tags.add(sf.substring(0, 1).toUpperCase() + sf.substring(1));
                        megaIdx.add(-1);
                        found = true;
                    }
                }
            }
        }
        shown = out;
    }

    private boolean altMatch(List<String> types, List<String> abilities, String q) {
        if (mode[1]) {
            for (String t : types) {
                int i = Types.index(t);
                if (t.contains(q) || (i >= 0 && Res.norm(Types.NAME[i]).contains(q))) return true;
            }
        }
        if (mode[2]) {
            for (String a : abilities) if (Res.norm(Pokedex.ability(a).name()).contains(q) || a.contains(q)) return true;
        }
        return false;
    }

    private boolean matches(Pokedex.Species s, String q) {
        if (mode[0] && (Res.norm(s.name()).contains(q) || String.valueOf(s.dex()).equals(q.replace("#", "")))) return true;
        if (mode[1]) {
            for (String t : s.types()) {
                int i = Types.index(t);
                if (t.contains(q) || (i >= 0 && Res.norm(Types.NAME[i]).contains(q))) return true;
            }
        }
        if (mode[2]) {
            List<String> all = new ArrayList<>(s.abilities());
            if (!s.hidden().isEmpty()) all.add(s.hidden());
            for (String a : all) if (Res.norm(Pokedex.ability(a).name()).contains(q) || a.contains(q)) return true;
        }
        return false;
    }

    @Override
    protected boolean typing() {
        return sel == null && search != null && search.isFocused();
    }

    // ---------------------------------------------------------------- render

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        if (sel == null) list(c, mx, my);
        else detail(c, mx, my);
    }

    private int chipX(int i) {
        return ix + iw - 4 - (3 - i) * 52;
    }

    private void list(DrawContext c, int mx, int my) {
        String[] names = {"Pokémon", "Tipo", "Habilid."};
        for (int i = 0; i < 3; i++) {
            int x = chipX(i);
            boolean on = mode[i];
            boolean h = Gfx.in(mx, my, x, iy + 4, 50, 16);
            if (h) hov(500 + i);
            c.fill(x, iy + 4, x + 50, iy + 20, on ? Gfx.GOLD : (h ? 0xFF6B5416 : 0xFF3F3010));
            c.drawBorder(x, iy + 4, 50, 16, Gfx.DK);
            Gfx.centered(c, textRenderer, names[i], x + 25, iy + 8, on ? Gfx.INK : 0xFFFFE9A0);
        }
        c.fill(gx, gy, gx + gw, gy + gh, 0x55000000);
        int maxScroll = Math.max(0, (shown.size() + cols - 1) / cols - rows);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        if (shown.isEmpty()) Gfx.centered(c, textRenderer, "Sin resultados", gx + gw / 2, gy + gh / 2 - 4, 0xFFFFE9A0);
        int ox = gx + 4 + (gw - 10 - cols * cw) / 2;
        for (int r = 0; r < rows; r++) {
            for (int k = 0; k < cols; k++) {
                int idx = (r + scroll) * cols + k;
                if (idx >= shown.size()) break;
                Pokedex.Species sp = shown.get(idx);
                int x = ox + k * cw;
                int y = gy + 2 + r * ch;
                boolean h = Gfx.in(mx, my, x, y, cw - 2, ch - 2);
                if (h) hov(r * 100 + k);
                c.fill(x, y, x + cw - 2, y + ch - 2, h ? 0xFF6B5416 : 0x55000000);
                c.drawBorder(x, y, cw - 2, ch - 2, h ? Gfx.LT : 0xFF3F3010);
                int ms = Math.min(cw - 8, ch - 15);
                PokeModel.draw(c, sp.dex(), sp.types().get(0), x + (cw - 2 - ms) / 2, y + 2, ms, Set.of());
                c.getMatrices().push();
                c.getMatrices().translate(0, 0, 200);
                c.getMatrices().push();
                c.getMatrices().translate(x + 2, y + 2, 0);
                c.getMatrices().scale(0.7f, 0.7f, 1f);
                c.drawText(textRenderer, String.format("%04d", sp.dex()), 0, 0, 0xFFAAAAAA, false);
                c.getMatrices().pop();
                String tg = idx < tags.size() ? tags.get(idx) : "";
                if (!tg.isEmpty()) {
                    c.getMatrices().push();
                    c.getMatrices().translate(x + cw - 4 - textRenderer.getWidth(tg) * 0.65f, y + 2, 0);
                    c.getMatrices().scale(0.65f, 0.65f, 1f);
                    c.drawText(textRenderer, tg, 0, 0, 0xFFFFD23A, true);
                    c.getMatrices().pop();
                }
                String nm = sp.name();
                float sc = textRenderer.getWidth(nm) > cw - 6 ? Math.max(0.6f, (cw - 6f) / textRenderer.getWidth(nm)) : 1f;
                c.getMatrices().push();
                c.getMatrices().translate(x + (cw - 2) / 2f, y + ch - 11, 0);
                c.getMatrices().scale(sc, sc, 1f);
                c.drawText(textRenderer, nm, -textRenderer.getWidth(nm) / 2, 0, 0xFFFFFFFF, false);
                c.getMatrices().pop();
                c.getMatrices().pop();
            }
        }
        if (maxScroll > 0) {
            int bh = Math.max(10, gh * rows / Math.max(1, (shown.size() + cols - 1) / cols));
            int by = gy + (gh - bh) * scroll / maxScroll;
            c.fill(gx + gw - 4, by, gx + gw - 1, by + bh, Gfx.GOLD);
        }
    }

    private int[] stats() {
        if (mega >= 0 && mega < sel.megas().size()) return sel.megas().get(mega).stats();
        if (form != null && !gmax) return form.stats();
        return sel.stats();
    }

    private Set<String> aspects() {
        Set<String> a = new LinkedHashSet<>();
        if (variant > 0 && variant < variants.size()) a.addAll(variants.get(variant).aspects());
        if (mega >= 0 && mega < sel.megas().size()) a.addAll(CobblemonBridge.megaAspects(sel.dex(), sel.megas().get(mega).tag()));
        else if (gmax) a.addAll(CobblemonBridge.gmaxAspects(sel.dex()));
        if (shiny) a.add("shiny");
        return a;
    }

    private List<String> curTypes() {
        if (mega >= 0 && mega < sel.megas().size()) return sel.megas().get(mega).types();
        if (form != null && !gmax) return form.types();
        return sel.types();
    }

    private int btnX(int i) {
        return ix + iw - 4 - (5 - i) * 24;
    }

    private void detail(DrawContext c, int mx, int my) {
        int lw = iw * 2 / 5;
        int cx = ix + 4 + lw / 2;
        int ms = Math.min(96, ih - 70);
        int nAb = shownAbilities().size() + (curHidden().isEmpty() ? 0 : 1);
        int leftH = ms + 4 + 22 + 22;
        int rightH = 22 + 8 + 72 + 16 + 11 + nAb * 12;
        int leftTop = iy + Math.max(2, (ih - leftH) / 2);
        int rightTop = iy + Math.max(2, (ih - rightH) / 2);

        // modelo
        int mxp = cx - ms / 2;
        int myp = leftTop;
        PokeModel.draw(c, sel.dex(), curTypes().get(0), mxp, myp, ms, aspects());
        c.getMatrices().translate(0, 0, 200);   // texto por encima del modelo 3D
        if (shiny) c.drawText(textRenderer, "★", mxp + 2, myp + 2, 0xFFFFD23A, true);
        String name = sel.name() + (mega >= 0 ? " Mega" + tag() : "") + (gmax ? " Gigamax" : "") + (variant > 0 && variant < variants.size() ? " (" + variants.get(variant).label() + ")" : "");
        int ny = myp + ms + 4;
        Gfx.centeredShadow(c, textRenderer, textRenderer.trimToWidth(name, lw - 8), cx, ny, 0xFFFFFFFF);
        Gfx.centered(c, textRenderer, String.format("N.º %04d", sel.dex()), cx, ny + 11, 0xFFFFE9A0);
        // tipos (solo icono; clic = buscar ese tipo)
        typeBoxes.clear();
        int n = curTypes().size();
        int is = 20;
        int tx = cx - (n * is + (n - 1) * 6) / 2;
        for (String t : curTypes()) {
            int i = Math.max(0, Types.index(t));
            boolean th = Gfx.in(mx, my, tx, ny + 22, is, is);
            int sz = th ? is + 2 : is;
            int off = (is - sz) / 2;
            if (!CobblemonBridge.drawTypeIcon(c, t, tx + off, ny + 22 + off, sz)) {
                c.fill(tx, ny + 23, tx + is, ny + 23 + is, 0xFF000000 | Types.COLOR[i]);
                c.drawBorder(tx, ny + 23, is, is, Gfx.DK);
            }
            typeBoxes.add(new int[] {tx, ny + 22, is, i});
            tx += is + 6;
        }

        // botones: shiny, mega, gmax, variante
        btnY = rightTop;
        for (int i = 0; i < 5; i++) {
            boolean avail = i == 0 || i == 4 || (i == 1 && !sel.megas().isEmpty()) || (i == 2 && sel.gmax()) || (i == 3 && variants.size() > 1);
            if (!avail) continue;
            boolean on = i == 0 ? shiny : i == 1 ? mega >= 0 : i == 2 ? gmax : i == 3 && variant > 0;
            int x = btnX(i);
            boolean h = Gfx.in(mx, my, x, btnY, 22, 22);
            if (h) hov(600 + i);
            c.fill(x, btnY, x + 22, btnY + 22, on ? Gfx.GOLD : (h ? 0xFF6B5416 : 0xFF3F3010));
            c.drawBorder(x, btnY, 22, 22, Gfx.DK);
            Gfx.blit(c, i == 0 ? "gui/icon_star" : i == 1 ? "gui/icon_mega" : i == 2 ? "gui/icon_gmax" : i == 3 ? "gui/icon_arrow" : "gui/icon_compass", x + 3, btnY + 3, 16, i == 1 || i == 2 || i == 4 ? 32 : 16);
        }

        // stats con barras animadas
        int rx = ix + 4 + lw + 8;
        int rw = iw - lw - 16;
        int[] st = stats();
        int[] base = sel.stats();
        int y = rightTop + 30;
        int labelW = 46;
        int valW = mega >= 0 ? 44 : 22;
        int barW = rw - labelW - valW;
        long now = Util.getMeasuringTimeMs();
        float dt = Math.min(100f, Math.max(0f, now - lastT));
        lastT = now;
        float k = 1f - (float) Math.exp(-dt / 110f);
        int total = 0;
        for (int i = 0; i < 6; i++) {
            total += st[i];
            float target = now - selT < i * 80L ? 0f : st[i];
            disp[i] += (target - disp[i]) * k;
            c.drawText(textRenderer, STAT[i], rx, y + 1, 0xFFFFFFFF, false);
            int bx = rx + labelW;
            c.fill(bx, y + 1, bx + barW, y + 8, 0x66000000);
            int w = Math.min(barW, Math.round(disp[i] * barW / 200f));
            if (w > 0) {
                c.fill(bx, y + 1, bx + w, y + 8, statColor(st[i]));
                c.fill(bx, y + 1, bx + w, y + 2, 0x33FFFFFF);
            }
            String v = String.valueOf(st[i]);
            c.drawText(textRenderer, v, bx + barW + 3, y, 0xFFFFFFFF, false);
            if (mega >= 0 && st[i] != base[i]) {
                int d = st[i] - base[i];
                c.drawText(textRenderer, (d > 0 ? "+" : "") + d, bx + barW + 3 + textRenderer.getWidth(v) + 3, y, d > 0 ? 0xFF7CFF7C : 0xFFFF7C7C, false);
            }
            y += 12;
        }
        c.drawText(textRenderer, "Total " + total, rx, y + 1, 0xFFFFE9A0, false);
        y += 16;
        // habilidades (clic = buscar esa habilidad)
        c.drawText(textRenderer, "Habilidades", rx, y, 0xFFFFE9A0, true);
        y += 11;
        abHits.clear();
        for (String a : shownAbilities()) {
            abilityRow(c, a, false, rx, y, rw, mx, my);
            y += 12;
        }
        if (!curHidden().isEmpty()) abilityRow(c, curHidden(), true, rx, y, rw, mx, my);
    }

    /** Con Mega activa solo hay una habilidad (la de la Mega). */
    private List<String> shownAbilities() {
        if (mega >= 0 && mega < sel.megas().size()) return List.of(sel.megas().get(mega).ability());
        if (form != null && !gmax) return form.abilities();
        return sel.abilities();
    }

    private String curHidden() {
        if (mega >= 0) return "";
        if (form != null && !gmax) return form.hidden();
        return sel.hidden();
    }

    /** Vuelve a la lista con el buscador relleno: modo 1 = Tipo, 2 = Habilidad. */
    private void jumpSearch(int modeIdx, String text) {
        sel = null;
        search.visible = true;
        java.util.Arrays.fill(mode, false);
        mode[modeIdx] = true;
        search.setText(text);
        refresh();
    }

    private void updateForm() {
        form = null;
        if (variant > 0 && variant < variants.size()) form = Pokedex.matchForm(sel, variants.get(variant).aspects());
    }

    private void abilityRow(DrawContext c, String id, boolean hidden, int x, int y, int w, int mx, int my) {
        boolean h = Gfx.in(mx, my, x, y - 1, w, 11);
        abHits.add(new Object[] {new int[] {x, y - 1, w, 11}, id, hidden});
        c.fill(x, y - 1, x + w, y + 10, h ? 0xFF6B5416 : 0x33000000);
        String label = Pokedex.ability(id).name();
        c.drawText(textRenderer, label, x + 3, y + 1, hidden ? 0xFFFFA8E8 : 0xFFFFFFFF, false);
        if (hidden) c.drawText(textRenderer, "(oculta)", x + w - 40, y + 1, 0xFFFFA8E8, false);
    }

    private String tag() {
        if (mega < 0 || mega >= sel.megas().size()) return "";
        String t = sel.megas().get(mega).tag();
        return t.isEmpty() ? "" : " " + t;
    }

    private static int statColor(int v) {
        if (v < 50) return 0xFFE05050;
        if (v < 80) return 0xFFE89030;
        if (v < 100) return 0xFFE8D030;
        if (v < 130) return 0xFF60C850;
        return 0xFF30D8D0;
    }

    // ---------------------------------------------------------------- overlay / input

    @Override
    protected void overlay(DrawContext c, int mx, int my) {
        if (sel == null || animating()) return;
        for (int[] tb : typeBoxes) {
            if (Gfx.in(mx, my, tb[0], tb[1], tb[2], tb[2])) {
                Gfx.tooltip(c, textRenderer, List.of(Text.literal(Types.NAME[tb[3]])), null, mx, my, width, height);
                return;
            }
        }
        for (Object[] ah : abHits) {
            int[] r = (int[]) ah[0];
            if (Gfx.in(mx, my, r[0], r[1], r[2], r[3])) {
                abilityTip(c, (String) ah[1], (Boolean) ah[2], mx, my);
                return;
            }
        }
        for (int i = 0; i < 5; i++) {
            if (!Gfx.in(mx, my, btnX(i), btnY, 22, 22)) continue;
            if (i == 4) Gfx.tooltip(c, textRenderer, List.of(Text.literal("PokéRadar"), Text.literal("Ver biomas y condiciones de aparición").formatted(Formatting.GRAY)), null, mx, my, width, height);
            if (i == 0) Gfx.tooltip(c, textRenderer, List.of(Text.literal("Versión shiny")), null, mx, my, width, height);
            if (i == 1 && !sel.megas().isEmpty()) Gfx.tooltip(c, textRenderer, List.of(Text.literal("Megaevolución"), Text.literal("Muestra las nuevas estadísticas").formatted(Formatting.GRAY)), null, mx, my, width, height);
            if (i == 2 && sel.gmax()) Gfx.tooltip(c, textRenderer, List.of(Text.literal("Gigamax")), null, mx, my, width, height);
            if (i == 3 && variants.size() > 1) Gfx.tooltip(c, textRenderer, List.of(Text.literal("Variante: " + variants.get(variant).label()), Text.literal("Clic para cambiar (" + (variant + 1) + "/" + variants.size() + ")").formatted(Formatting.GRAY)), null, mx, my, width, height);
        }
    }

    private void abilityTip(DrawContext c, String id, boolean hidden, int mx, int my) {
        Pokedex.Ability a = Pokedex.ability(id);
        List<Text> l = new ArrayList<>();
        l.add(Text.literal(a.name()).formatted(hidden ? Formatting.LIGHT_PURPLE : Formatting.GOLD));
        l.addAll(Res.wrap(textRenderer, a.desc(), 170, Formatting.GRAY));
        l.add(Text.literal(""));
        l.add(Text.literal("Para cambiarla:").formatted(Formatting.YELLOW));
        l.add(Text.literal(hidden ? "Parche Habilidad" : "Cápsula Habilidad").formatted(Formatting.WHITE));
        l.add(Text.literal("Clic: buscar Pokémon con esta habilidad").formatted(Formatting.DARK_GRAY));
        Gfx.tooltip(c, textRenderer, l, null, mx, my, width, height);
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0) return false;
        if (sel == null) {
            for (int i = 0; i < 3; i++) {
                if (Gfx.in(mx, my, chipX(i), iy + 4, 50, 16)) {
                    mode[i] = !mode[i];
                    if (!mode[0] && !mode[1] && !mode[2]) mode[i] = true;
                    playClick();
                    refresh();
                    return true;
                }
            }
            for (int r = 0; r < rows; r++) {
                for (int k = 0; k < cols; k++) {
                    int idx = (r + scroll) * cols + k;
                    if (idx >= shown.size()) return false;
                    if (Gfx.in(mx, my, gx + 4 + (gw - 10 - cols * cw) / 2 + k * cw, gy + 2 + r * ch, cw - 2, ch - 2)) {
                        sel = shown.get(idx);
                        shiny = false;
                        gmax = false;
                        mega = idx < megaIdx.size() ? megaIdx.get(idx) : -1;
                        variant = 0;
                        form = null;
                        selT = Util.getMeasuringTimeMs();
                        java.util.Arrays.fill(disp, 0f);
                        variants = CobblemonBridge.variants(sel.dex());
                        search.visible = false;
                        playClick();
                        return true;
                    }
                }
            }
            return false;
        }
        for (int[] tb : typeBoxes) {
            if (Gfx.in(mx, my, tb[0], tb[1], tb[2], tb[2])) {
                playClick();
                jumpSearch(1, Types.NAME[tb[3]]);
                return true;
            }
        }
        for (Object[] ah : abHits) {
            int[] r = (int[]) ah[0];
            if (Gfx.in(mx, my, r[0], r[1], r[2], r[3])) {
                playClick();
                jumpSearch(2, Pokedex.ability((String) ah[1]).name());
                return true;
            }
        }
        if (Gfx.in(mx, my, btnX(0), btnY, 22, 22)) {
            shiny = !shiny;
            playClick();
            return true;
        }
        if (!sel.megas().isEmpty() && Gfx.in(mx, my, btnX(1), btnY, 22, 22)) {
            mega = mega + 1 >= sel.megas().size() ? -1 : mega + 1;  // cicla X / Y / sin mega
            gmax = false;
            playClick();
            return true;
        }
        if (Gfx.in(mx, my, btnX(4), btnY, 22, 22)) {
            playClick();
            client.setScreen(new PokeRadarScreen(this, sel.dex()));
            return true;
        }
        if (variants.size() > 1 && Gfx.in(mx, my, btnX(3), btnY, 22, 22)) {
            variant = (variant + 1) % variants.size();
            updateForm();
            playClick();
            return true;
        }
        if (sel.gmax() && Gfx.in(mx, my, btnX(2), btnY, 22, 22)) {
            gmax = !gmax;
            mega = -1;
            playClick();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (sel == null) {
            scroll -= (int) Math.signum(v);
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public void close() {
        if (sel != null) {
            sel = null;
            search.visible = true;
            return;
        }
        super.close();
    }
}
