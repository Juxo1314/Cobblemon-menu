package com.cobbleversemenu.ui;

import com.cobbleversemenu.data.Res;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/** Selector generico con buscador: devuelve el indice elegido en la lista original. */
public class PickScreen extends GoldScreen {
    private final List<String> labels;
    private final IntConsumer onPick;
    private final List<Integer> shown = new ArrayList<>();
    private TextFieldWidget search;
    private List<com.cobbleversemenu.data.CalcData.Move> moves;
    private int scroll;
    private static final int RH0 = 12;
    /** Fila con sprite: icono, nombre y descripcion (modo de 3 columnas). */
    public record Row(net.minecraft.item.ItemStack icon, String name, String desc) {}
    private List<Row> rows;
    private String[] heads;
    private int hoverIdx = -1;
    private long hoverSince;

    private int RH() {
        return rows != null ? 16 : RH0;
    }

    public PickScreen(Screen parent, String title, List<String> labels, IntConsumer onPick) {
        super(title, parent);
        this.labels = labels;
        this.onPick = onPick;
    }

    /** Selector de movimientos con columnas: tipo, movimiento, clase y poder. */
    public PickScreen(Screen parent, String title, List<String> labels, List<com.cobbleversemenu.data.CalcData.Move> moves, IntConsumer onPick) {
        this(parent, title, labels, onPick);
        this.moves = moves;
    }

    /** Selector de 3 columnas con sprite, nombre y descripcion (texto corredizo al pasar el raton). */
    public PickScreen(Screen parent, String title, List<Row> rows, String[] heads, IntConsumer onPick) {
        this(parent, title, names(rows), onPick);
        this.rows = rows;
        this.heads = heads;
    }

    private static List<String> names(List<Row> rows) {
        List<String> l = new ArrayList<>();
        for (Row r : rows) l.add(r.name());
        return l;
    }

    private int top() {
        return moves != null || rows != null ? iy + 34 : iy + 24;
    }

    @Override
    protected void build() {
        search = new TextFieldWidget(textRenderer, ix + 4, iy + 4, iw - 8, 16, Text.literal("Buscar"));
        search.setPlaceholder(Text.literal("Buscar..."));
        search.setMaxLength(30);
        search.setChangedListener(s -> refresh());
        addDrawableChild(search);
        setInitialFocus(search);
        refresh();
    }

    private void refresh() {
        scroll = 0;
        shown.clear();
        String q = Res.norm(search == null ? "" : search.getText().trim());
        for (int i = 0; i < labels.size(); i++) {
            if (q.isEmpty() || Res.norm(labels.get(i)).contains(q)) shown.add(i);
        }
    }

    @Override
    protected boolean typing() {
        return search != null && search.isFocused();
    }

    private int vis() {
        return Math.max(1, (iy + ih - top() - 4) / RH());
    }

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        int top = top();
        c.fill(ix + 4, top - 2, ix + iw - 4, iy + ih, 0x55000000);
        int vis = vis();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, shown.size() - vis)));
        for (int i = 0; i < vis && i + scroll < shown.size(); i++) {
            int y = top + i * RH();
            boolean h = Gfx.in(mx, my, ix + 6, y, iw - 16, RH());
            if (h) hov(i);
            if (h) c.fill(ix + 6, y, ix + iw - 10, y + RH(), 0xFF6B5416);
            int idx = shown.get(i + scroll);
            int col = h ? 0xFFFFE9A0 : 0xFFFFFFFF;
            com.cobbleversemenu.data.CalcData.Move mv = moves != null ? moves.get(idx) : null;
            if (rows != null) {
                Row r = rows.get(idx);
                if (!r.icon().isEmpty()) c.drawItem(r.icon(), ix + 9, y);
                else c.fill(ix + 11, y + 2, ix + 21, y + 12, 0x55FFFFFF);
                int ncx = ix + 32;
                int dcx = ix + 32 + 108;
                int dw = ix + iw - 12 - dcx;
                c.drawText(textRenderer, Gfx.ellipsis(textRenderer, r.name(), dcx - ncx - 6), ncx, y + 4, col, false);
                int tw = textRenderer.getWidth(r.desc());
                int dcol = h ? 0xFFFFFFFF : 0xFFBBBBBB;
                if (!h || tw <= dw) {
                    if (h && hoverIdx == idx) hoverIdx = -1;
                    c.drawText(textRenderer, h ? r.desc() : Gfx.ellipsis(textRenderer, r.desc(), dw), dcx, y + 4, dcol, false);
                } else {
                    if (hoverIdx != idx) {
                        hoverIdx = idx;
                        hoverSince = net.minecraft.util.Util.getMeasuringTimeMs();
                    }
                    long t = net.minecraft.util.Util.getMeasuringTimeMs() - hoverSince - 500;
                    int over = tw - dw + 4;
                    int off = (int) Math.max(0, Math.min(over, t * 0.04));
                    c.enableScissor(dcx, y, dcx + dw, y + RH());
                    c.drawText(textRenderer, r.desc(), dcx - off, y + 4, dcol, false);
                    c.disableScissor();
                }
            } else if (moves == null || mv == null) {
                c.drawText(textRenderer, textRenderer.trimToWidth(labels.get(idx), iw - 24), ix + 9, y + 2, col, false);
            } else {
                int tcol = ix + 9;
                int ncol = ix + 32;
                int ccol = ix + iw - 96;
                if (!com.cobbleversemenu.compat.CobblemonBridge.drawTypeIcon(c, mv.type(), tcol, y, 11)) {
                    c.fill(tcol, y, tcol + 11, y + 11, 0xFF666666);
                }
                c.drawText(textRenderer, Gfx.ellipsis(textRenderer, mv.name(), ccol - ncol - 6), ncol, y + 2, col, false);
                c.drawTexture(Gfx.tex("gui/calc"), ccol, y + 1, 20, 10, mv.cat() * 28, 32, 28, 14, CalcScreen.SW, CalcScreen.SH);
                if (mv.power() > 0) {
                    String pw = String.valueOf(mv.power());
                    c.drawText(textRenderer, pw, ix + iw - 20 - textRenderer.getWidth(pw), y + 2, col, false);
                }
            }
        }
        if (rows != null) {
            int hy = iy + 23;
            c.drawText(textRenderer, heads[0], ix + 8, hy, 0xFFAAAAAA, false);
            c.drawText(textRenderer, heads[1], ix + 32, hy, 0xFFAAAAAA, false);
            c.drawText(textRenderer, heads[2], ix + 32 + 108, hy, 0xFFAAAAAA, false);
        }
        if (moves != null) {
            int hy = iy + 23;
            c.drawText(textRenderer, "Tipo", ix + 8, hy, 0xFFAAAAAA, false);
            c.drawText(textRenderer, "Movimiento", ix + 32, hy, 0xFFAAAAAA, false);
            c.drawText(textRenderer, "Clase", ix + iw - 96, hy, 0xFFAAAAAA, false);
            c.drawText(textRenderer, "Poder", ix + iw - 20 - textRenderer.getWidth("Poder"), hy, 0xFFAAAAAA, false);
        }
        if (shown.isEmpty()) Gfx.centered(c, textRenderer, "Sin resultados", fx + fw / 2, top + 20, 0xFFFFE9A0);
        if (shown.size() > vis) {
            int bh = Math.max(10, (ih - 26) * vis / shown.size());
            int by = top + (ih - 26 - bh) * scroll / Math.max(1, shown.size() - vis);
            c.fill(ix + iw - 8, by, ix + iw - 5, by + bh, Gfx.GOLD);
        }
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0) return false;
        int top = top();
        int vis = vis();
        for (int i = 0; i < vis && i + scroll < shown.size(); i++) {
            if (Gfx.in(mx, my, ix + 6, top + i * RH(), iw - 16, RH())) {
                playClick();
                onPick.accept(shown.get(i + scroll));
                client.setScreen(parent);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll -= (int) Math.signum(v) * 3;
        return true;
    }
}
