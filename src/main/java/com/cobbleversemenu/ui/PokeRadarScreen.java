package com.cobbleversemenu.ui;

import com.cobbleversemenu.compat.CobblemonBridge;
import com.cobbleversemenu.data.BiomeNames;
import com.cobbleversemenu.data.Pokedex;
import com.cobbleversemenu.data.Res;
import com.cobbleversemenu.data.SpawnData;
import com.cobbleversemenu.data.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

/**
 * PokéRadar (Pokébrújula): elige un Pokémon y muestra en que biomas aparece y que condiciones especiales necesita.
 * Los biomas salen en español con el nombre en ingles entre parentesis.
 */
public class PokeRadarScreen extends GoldScreen {
    private final int openDex;
    private TextFieldWidget search;
    private List<Pokedex.Species> shown = new ArrayList<>();
    private int scroll;
    private int cols, rows, gx, gy, gw, gh, cw, ch;

    private Pokedex.Species sel;
    private boolean fromPokedex;
    private final List<Text> lines = new ArrayList<>();
    private int textScroll;
    private int textX, textY, textW, textH;

    public PokeRadarScreen(Screen parent, int openDex) {
        super("PokéRadar", parent);
        this.openDex = openDex;
    }

    @Override
    protected void build() {
        search = new TextFieldWidget(textRenderer, ix + 4, iy + 4, iw - 8, 16, Text.literal("Buscar"));
        search.setPlaceholder(Text.literal("Buscar Pokémon..."));
        search.setMaxLength(30);
        search.setChangedListener(s -> refresh());
        addDrawableChild(search);
        gx = ix + 4;
        gy = iy + 26;
        gw = iw - 8;
        gh = ih - 28;
        cols = Math.max(6, (gw - 10) / 58);
        cw = (gw - 10) / cols;
        rows = Math.max(3, (gh - 2) / 60);
        ch = (gh - 2) / rows;
        refresh();
        if (openDex > 0 && sel == null) {
            for (Pokedex.Species s : Pokedex.all()) {
                if (s.dex() == openDex) {
                    fromPokedex = true;
                    open(s);
                }
            }
        }
        search.visible = sel == null;
    }

    private void refresh() {
        scroll = 0;
        String q = Res.norm(search == null ? "" : search.getText().trim());
        List<Pokedex.Species> out = new ArrayList<>();
        for (Pokedex.Species s : Pokedex.all()) {
            if (q.isEmpty() || Res.norm(s.name()).contains(q) || String.valueOf(s.dex()).equals(q.replace("#", ""))) out.add(s);
        }
        shown = out;
    }

    @Override
    protected boolean typing() {
        return sel == null && search != null && search.isFocused();
    }

    private static String speciesKey(Pokedex.Species s) {
        Identifier id = CobblemonBridge.speciesId(s.dex());
        return SpawnData.key(id != null ? id.getPath() : s.name());
    }

    private void open(Pokedex.Species s) {
        sel = s;
        search.visible = false;
        textScroll = 0;
        buildLines(s);
    }

    private void add(String text, Formatting f, int indent) {
        String pad = " ".repeat(indent);
        boolean first = true;
        for (Text w : Res.wrap(textRenderer, text, Math.max(40, textW - 6 - indent * 3), f)) {
            lines.add(Text.literal(first ? pad : pad + "  ").append(w));
            first = false;
        }
    }

    private void buildLines(Pokedex.Species s) {
        lines.clear();
        textW = iw - iw * 2 / 5 - 24;
        if (SpawnData.status() == SpawnData.Status.NO_DATA) {
            add("No hay datos de aparición disponibles.", Formatting.GOLD, 0);
            add("Se leen del mundo local (un jugador o LAN). En un servidor dedicado hace falta el archivo menu/spawns.json (ver README).", Formatting.GRAY, 0);
            return;
        }
        List<SpawnData.Spawn> list = SpawnData.spawns(speciesKey(s));
        if (list.isEmpty()) {
            add("No aparece de forma natural en el mundo.", Formatting.GOLD, 0);
            add("Puede obtenerse por evolución, incursiones, estructuras o eventos.", Formatting.GRAY, 0);
            return;
        }
        java.util.LinkedHashSet<String> biomes = new java.util.LinkedHashSet<>();
        java.util.LinkedHashSet<String> conds = new java.util.LinkedHashSet<>();
        java.util.LinkedHashSet<String> where = new java.util.LinkedHashSet<>();
        java.util.LinkedHashSet<String> rarity = new java.util.LinkedHashSet<>();
        java.util.LinkedHashSet<String> times = new java.util.LinkedHashSet<>();
        boolean anywhere = false;
        int lo = 999, hi = 0;
        for (SpawnData.Spawn sp : list) {
            if (sp.biomes().isEmpty()) anywhere = true;
            for (String b : sp.biomes()) biomes.add(BiomeNames.biome(b));
            where.add(SpawnData.contextName(sp.context()));
            if (!sp.bucket().isEmpty()) rarity.add(SpawnData.bucketName(sp.bucket()));
            for (String c : sp.conditions()) {
                if (c.startsWith("Hora: ")) times.add(c.substring(6));
                else conds.add(c);
            }
            for (String t : sp.level().split("-")) {
                try {
                    int v = Integer.parseInt(t.trim());
                    lo = Math.min(lo, v);
                    hi = Math.max(hi, v);
                } catch (NumberFormatException ignored) {
                    // nivel no numerico
                }
            }
        }
        add("Dónde aparece (biomas):", Formatting.GOLD, 0);
        if (anywhere) add("Casi cualquier bioma", Formatting.WHITE, 1);
        for (String b : biomes) add("• " + b, Formatting.WHITE, 1);
        lines.add(Text.literal(" "));
        add("Condiciones para que aparezca:", Formatting.GOLD, 0);
        add("• Lugar: " + String.join(", ", where), Formatting.AQUA, 1);
        if (!times.isEmpty()) add("• Hora: " + String.join(" o ", times), Formatting.AQUA, 1);
        for (String c : conds) add("• " + c, Formatting.AQUA, 1);
        lines.add(Text.literal(" "));
        if (hi > 0) add("Nivel: " + (lo == hi ? String.valueOf(lo) : lo + " a " + hi), Formatting.GRAY, 0);
        if (!rarity.isEmpty()) add("Rareza: " + String.join(", ", rarity), Formatting.GRAY, 0);
    }

    // ---------------------------------------------------------------- render

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        if (sel == null) list(c, mx, my);
        else detail(c, mx, my);
    }

    private void list(DrawContext c, int mx, int my) {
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

    private void detail(DrawContext c, int mx, int my) {
        int lw = iw * 2 / 5;
        int cx = ix + 4 + lw / 2;
        int ms = Math.min(96, ih - 70);
        int leftH = ms + 4 + 22 + 22;
        int leftTop = iy + Math.max(2, (ih - leftH) / 2);
        PokeModel.draw(c, sel.dex(), sel.types().get(0), cx - ms / 2, leftTop, ms, Set.of());
        c.getMatrices().translate(0, 0, 200);
        int ny = leftTop + ms + 4;
        Gfx.centeredShadow(c, textRenderer, textRenderer.trimToWidth(sel.name(), lw - 8), cx, ny, 0xFFFFFFFF);
        Gfx.centered(c, textRenderer, String.format("N.º %04d", sel.dex()), cx, ny + 11, 0xFFFFE9A0);
        int n = sel.types().size();
        int is = 20;
        int tx = cx - (n * is + (n - 1) * 6) / 2;
        for (String t : sel.types()) {
            int i = Math.max(0, Types.index(t));
            if (!CobblemonBridge.drawTypeIcon(c, t, tx, ny + 22, is)) {
                c.fill(tx, ny + 23, tx + is, ny + 23 + is, 0xFF000000 | Types.COLOR[i]);
            }
            tx += is + 6;
        }

        // texto con scroll
        textX = ix + 4 + lw + 10;
        textY = iy + 22;
        textW = iw - lw - 24;
        textH = ih - 28;
        Gfx.centeredShadow(c, textRenderer, "Hábitat y condiciones", textX + textW / 2, iy + 6, 0xFFFFE9A0);
        c.fill(textX - 4, textY - 3, textX + textW + 4, textY + textH + 1, 0x55000000);
        int vis = Math.max(1, textH / 10);
        int maxScroll = Math.max(0, lines.size() - vis);
        textScroll = Math.max(0, Math.min(textScroll, maxScroll));
        for (int i = 0; i < vis && i + textScroll < lines.size(); i++) {
            c.drawText(textRenderer, lines.get(i + textScroll), textX, textY + i * 10, 0xFFFFFFFF, false);
        }
        if (maxScroll > 0) {
            int bh = Math.max(10, textH * vis / lines.size());
            int by = textY + (textH - bh) * textScroll / maxScroll;
            c.fill(textX + textW + 1, by, textX + textW + 3, by + bh, Gfx.GOLD);
            Gfx.centered(c, textRenderer, "Rueda del ratón: desplazar", textX + textW / 2, iy + ih - 2, 0xFFAAAAAA);
        }
    }

    // ---------------------------------------------------------------- input

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0 || sel != null) return false;
        int ox = gx + 4 + (gw - 10 - cols * cw) / 2;
        for (int r = 0; r < rows; r++) {
            for (int k = 0; k < cols; k++) {
                int idx = (r + scroll) * cols + k;
                if (idx >= shown.size()) return false;
                if (Gfx.in(mx, my, ox + k * cw, gy + 2 + r * ch, cw - 2, ch - 2)) {
                    playClick();
                    open(shown.get(idx));
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (sel == null) scroll -= (int) Math.signum(v);
        else textScroll -= (int) Math.signum(v) * 2;
        return true;
    }

    @Override
    public void close() {
        if (sel != null && !fromPokedex) {
            sel = null;
            search.visible = true;
            return;
        }
        super.close();
    }
}
