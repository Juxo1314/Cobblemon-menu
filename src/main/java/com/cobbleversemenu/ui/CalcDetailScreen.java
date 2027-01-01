package com.cobbleversemenu.ui;

import com.cobbleversemenu.data.CalcData;
import com.cobbleversemenu.data.Pokedex;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/**
 * Detalle de un Pokemon en la calculadora: IVs, EVs, mejoras, naturaleza, habilidad, objeto, estado y nivel.
 * IV/EV: clic izquierdo = maximo, clic derecho = 0, rueda = ajuste fino.
 */
class CalcDetailScreen extends GoldScreen {
    private record Cell(int x, int y, int w, int h, Supplier<String> value, IntConsumer click, IntConsumer scroll) {}

    private final CalcScreen.Side side;
    private final Runnable changed;
    private final List<Cell> cells = new ArrayList<>();

    CalcDetailScreen(Screen parent, CalcScreen.Side side, Runnable changed) {
        super("Estadísticas", parent);
        this.side = side;
        this.changed = changed;
    }

    private int evTotal() {
        int t = 0;
        for (int v : side.mon.ev) t += v;
        return t;
    }

    private void setEv(int i, int v) {
        v = Math.max(0, Math.min(252, v));
        int others = evTotal() - side.mon.ev[i];
        side.mon.ev[i] = Math.max(0, Math.min(v, 510 - others));
    }

    @Override
    protected void build() {
        cells.clear();
        CalcData.Mon m = side.mon;
        int x0 = ix + 10;
        int top = iy + 30;
        int rh = 16;
        int cIv = x0 + 100;
        int cEv = cIv + 44;
        int cStat = cEv + 44;
        int cBoost = cStat + 48;
        for (int i = 0; i < 6; i++) {
            final int k = i;
            int y = top + i * rh;
            cells.add(new Cell(cIv, y, 38, rh - 2, () -> String.valueOf(m.iv[k]),
                    b -> m.iv[k] = b == 0 ? 31 : 0, d -> m.iv[k] = Math.max(0, Math.min(31, m.iv[k] + d))));
            cells.add(new Cell(cEv, y, 38, rh - 2, () -> String.valueOf(m.ev[k]),
                    b -> setEv(k, b == 0 ? 252 : 0), d -> setEv(k, m.ev[k] + d * 4)));
            if (i > 0) {
                cells.add(new Cell(cBoost, y, 38, rh - 2, () -> (m.boost[k] > 0 ? "+" : "") + m.boost[k],
                        b -> m.boost[k] = Math.max(-6, Math.min(6, m.boost[k] + (b == 0 ? 1 : -1))),
                        d -> m.boost[k] = Math.max(-6, Math.min(6, m.boost[k] + d))));
            }
        }
        int by = top + 6 * rh + 8;
        int half = (iw - 24) / 2;
        int lx = ix + 10;
        int rx = lx + half + 4;
        int vw = half - 62;
        cells.add(new Cell(lx + 62, by, vw, 14, () -> String.valueOf(m.level),
                b -> m.level = Math.max(1, Math.min(100, m.level + (b == 0 ? 5 : -5))), d -> m.level = Math.max(1, Math.min(100, m.level + d))));
        cells.add(new Cell(lx + 62, by + 17, vw, 14, () -> CalcData.NATURE[m.nature],
                b -> pickNature(), d -> m.nature = (m.nature + d + 25) % 25));
        cells.add(new Cell(lx + 62, by + 34, vw, 14, () -> m.ability.isEmpty() ? "-" : Pokedex.ability(m.ability).name(),
                b -> pickAbility(), d -> cycleAbility(d)));
        cells.add(new Cell(rx + 62, by, vw, 14, () -> CalcData.ITEMS[m.item].name(),
                b -> pickItem(), d -> m.item = (m.item + d + CalcData.ITEMS.length) % CalcData.ITEMS.length));
        cells.add(new Cell(rx + 62, by + 17, vw, 14, () -> CalcData.STATUS[m.status],
                b -> m.status = (m.status + (b == 0 ? 1 : -1) + CalcData.STATUS.length) % CalcData.STATUS.length,
                d -> m.status = (m.status + d + CalcData.STATUS.length) % CalcData.STATUS.length));
        cells.add(new Cell(rx + 62, by + 34, vw, 14, () -> "Restablecer",
                b -> {
                    java.util.Arrays.fill(m.ev, 0);
                    java.util.Arrays.fill(m.iv, 31);
                    java.util.Arrays.fill(m.boost, 0);
                    m.nature = 0;
                    m.status = 0;
                    m.item = 0;
                }, null));
    }

    private void cycleAbility(int d) {
        if (side.abilities.isEmpty()) return;
        int i = side.abilities.indexOf(side.mon.ability);
        side.mon.ability = side.abilities.get(((i + d) % side.abilities.size() + side.abilities.size()) % side.abilities.size());
    }

    private void pickNature() {
        List<PickScreen.Row> l = new ArrayList<>();
        for (int i = 0; i < 25; i++) l.add(new PickScreen.Row(ItemSprites.nature(i), CalcData.NATURE[i], CalcData.natureEffect(i)));
        client.setScreen(new PickScreen(this, "Naturaleza", l, new String[]{"Menta", "Naturaleza", "Efecto"}, i -> side.mon.nature = i));
    }

    private void pickAbility() {
        List<String> l = new ArrayList<>();
        for (String a : side.abilities) l.add(Pokedex.ability(a).name());
        if (l.isEmpty()) return;
        client.setScreen(new PickScreen(this, "Habilidad", l, i -> side.mon.ability = side.abilities.get(i)));
    }

    private void pickItem() {
        List<PickScreen.Row> l = new ArrayList<>();
        for (int i = 0; i < CalcData.ITEMS.length; i++) {
            CalcData.Item it = CalcData.ITEMS[i];
            l.add(new PickScreen.Row(ItemSprites.item(it.id()), it.name(), CalcData.ITEM_DESC[i]));
        }
        client.setScreen(new PickScreen(this, "Objeto", l, new String[]{"Objeto", "Nombre", "Descripción"}, i -> side.mon.item = i));
    }

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        CalcData.Mon m = side.mon;
        int x0 = ix + 10;
        int top = iy + 30;
        int rh = 16;
        int cIv = x0 + 100;
        int cEv = cIv + 44;
        int cStat = cEv + 44;
        int cBoost = cStat + 48;
        Gfx.centeredShadow(c, textRenderer, m.name + "  ·  Nivel " + m.level, fx + fw / 2, iy + 3, 0xFFFFE9A0);
        int hy = top - 9;
        c.drawText(textRenderer, "Base", x0 + 58, hy, 0xFFAAAAAA, false);
        c.drawText(textRenderer, "IV", cIv + 14, hy, 0xFFAAAAAA, false);
        c.drawText(textRenderer, "EV", cEv + 14, hy, 0xFFAAAAAA, false);
        c.drawText(textRenderer, "Total", cStat + 8, hy, 0xFFAAAAAA, false);
        c.drawText(textRenderer, "Mejora", cBoost + 4, hy, 0xFFAAAAAA, false);
        for (int i = 0; i < 6; i++) {
            int y = top + i * rh;
            c.drawText(textRenderer, CalcData.STAT[i], x0, y + 3, 0xFFFFFFFF, false);
            c.drawText(textRenderer, String.valueOf(m.base[i]), x0 + 62, y + 3, 0xFFDDDDDD, false);
            int raw = CalcData.stat(m, i);
            int st = CalcData.shown(m, i);
            int nm = i == 0 ? 100 : CalcData.natureMod(m, i);
            int col = st > raw ? 0xFF7CFF7C : st < raw ? 0xFFFF7C7C : nm > 100 ? 0xFFA8F0A8 : nm < 100 ? 0xFFFFB09A : 0xFFFFE9A0;
            c.drawText(textRenderer, String.valueOf(st), cStat + 8, y + 3, col, false);
        }
        int by = top + 6 * rh + 8;
        int half = (iw - 24) / 2;
        int lx = ix + 10;
        int rx = lx + half + 4;
        c.drawText(textRenderer, "Nivel", lx, by + 3, 0xFFFFFFFF, false);
        c.drawText(textRenderer, "Naturaleza", lx, by + 20, 0xFFFFFFFF, false);
        c.drawText(textRenderer, "Habilidad", lx, by + 37, 0xFFFFFFFF, false);
        c.drawText(textRenderer, "Objeto", rx, by + 3, 0xFFFFFFFF, false);
        c.drawText(textRenderer, "Estado", rx, by + 20, 0xFFFFFFFF, false);
        int left = 510 - evTotal();
        c.drawText(textRenderer, "EVs restantes: " + left, lx + 2, by + 54, left < 0 ? 0xFFFF6060 : 0xFFAAAAAA, false);
        for (int i = 0; i < cells.size(); i++) {
            Cell ce = cells.get(i);
            boolean h = Gfx.in(mx, my, ce.x(), ce.y(), ce.w(), ce.h());
            if (h) hov(i);
            Gfx.slot(c, ce.x(), ce.y(), ce.w(), ce.h(), h);
            String v = textRenderer.trimToWidth(ce.value().get(), ce.w() - 4);
            c.drawText(textRenderer, v, ce.x() + (ce.w() - textRenderer.getWidth(v)) / 2, ce.y() + (ce.h() - 8) / 2, 0xFFFFE9A0, false);
        }
        Gfx.centered(c, textRenderer, "Clic izq.: máximo · Clic der.: 0 · Rueda: ajuste fino", fx + fw / 2, iy + ih - 2, 0xFF999999);
    }

    private Cell at(double mx, double my) {
        for (Cell ce : cells) if (Gfx.in(mx, my, ce.x(), ce.y(), ce.w(), ce.h())) return ce;
        return null;
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        Cell ce = at(mx, my);
        if (ce == null || (button != 0 && button != 1)) return false;
        playClick();
        ce.click().accept(button);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        Cell ce = at(mx, my);
        if (ce == null || ce.scroll() == null) return false;
        ce.scroll().accept(v > 0 ? 1 : -1);
        return true;
    }

    @Override
    public void close() {
        changed.run();
        super.close();
    }
}
