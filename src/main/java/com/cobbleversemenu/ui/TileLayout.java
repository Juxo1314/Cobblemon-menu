package com.cobbleversemenu.ui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Util;

/** Fila(s) de casillas grandes con animacion al pasar el raton (salto, zoom y destello). */
public final class TileLayout {
    public static final class Tile {
        public final String name;
        public final String desc;
        public final String tex;      // textura gui (o null)
        public final int texSize;
        public final ItemStack stack; // o un item (o null)
        public final Runnable action;
        public int texW, texH;   // textura no cuadrada (0 = cuadrada)
        int x, y, w, h;
        float hover;   // 0..1 suavizado
        long enter = -1;

        public Tile(String name, String desc, String tex, int texSize, ItemStack stack, Runnable action) {
            this.name = name;
            this.desc = desc;
            this.tex = tex;
            this.texSize = texSize;
            this.stack = stack;
            this.action = action;
        }
    }

    public final List<Tile> tiles = new ArrayList<>();
    /** Sin tarjeta dorada: solo el icono y su nombre. */
    public boolean plain;

    /** rows = cuantas casillas por fila, p.ej. {3,2}. Se centra todo en el area dada. */
    public void layout(int[] rows, int ax, int ay, int aw, int ah, int tw, int th, int gap) {
        int total = rows.length * th + (rows.length - 1) * gap;
        int y = ay + (ah - total) / 2;
        int i = 0;
        for (int r : rows) {
            int rowW = r * tw + (r - 1) * gap;
            int x = ax + (aw - rowW) / 2;
            for (int k = 0; k < r && i < tiles.size(); k++, i++) {
                Tile t = tiles.get(i);
                t.x = x + k * (tw + gap);
                t.y = y;
                t.w = tw;
                t.h = th;
            }
            y += th + gap;
        }
    }

    public Tile hovered(double mx, double my) {
        for (Tile t : tiles) if (Gfx.in(mx, my, t.x, t.y, t.w, t.h)) return t;
        return null;
    }

    public boolean click(double mx, double my) {
        Tile t = hovered(mx, my);
        if (t == null) return false;
        GoldScreen.playClick();
        t.action.run();
        return true;
    }

    /** Indice del icono bajo el cursor en el ultimo render (-1 si ninguno). */
    public int hoveredIdx = -1;

    public void render(DrawContext c, TextRenderer tr, int mx, int my, float delta) {
        long now = Util.getMeasuringTimeMs();
        hoveredIdx = -1;
        for (int ti = 0; ti < tiles.size(); ti++) {
            Tile t = tiles.get(ti);
            boolean h = Gfx.in(mx, my, t.x, t.y, t.w, t.h);
            if (h) hoveredIdx = ti;
            if (h && t.enter < 0) t.enter = now;
            if (!h) t.enter = -1;
            t.hover += ((h ? 1f : 0f) - t.hover) * Math.min(1f, delta * 0.45f);
            float e = t.hover;
            if (plain) {
                renderPlain(c, tr, t, h, e, now);
                continue;
            }
            float bob = h ? (float) Math.sin((now - t.enter) / 110.0) * 2f : 0f;
            int grow = Math.round(e * 6);
            int x = t.x - grow / 2;
            int y = t.y - grow / 2 - Math.round(e * 3 + bob);
            int w = t.w + grow;
            int hh = t.h + grow;
            // tarjeta
            Gfx.tiled(c, x, y, w, hh);
            c.drawBorder(x, y, w, hh, Gfx.DK);
            c.fill(x + 3, y + 3, x + w - 3, y + hh - 16, h ? 0xFF4A6FB0 : 0xFF2C4C86);
            c.drawBorder(x + 3, y + 3, w - 6, hh - 19, Gfx.DK);
            // icono
            int box = Math.min(w - 12, hh - 28);
            int ix = x + (w - box) / 2;
            int iy = y + 4 + (hh - 19 - box) / 2;
            if (t.tex != null) {
                blitTile(c, t, ix, iy, box);
            } else if (t.stack != null) {
                Gfx.item(c, t.stack, ix, iy, box / 16f);
            }
            // destello
            if (h) {
                float s = ((now - t.enter) % 900) / 600f;
                if (s <= 1f) Gfx.shine(c, x + 3, y + 3, w - 6, hh - 19, s);
            }
            Gfx.centered(c, tr, t.name, x + w / 2, y + hh - 12, h ? 0xFFFFFFFF : Gfx.INK);
        }
    }

    private void renderPlain(DrawContext c, TextRenderer tr, Tile t, boolean h, float e, long now) {
        float bob = h ? (float) Math.sin((now - t.enter) / 110.0) * 2f : 0f;
        int base = Math.min(t.w, t.h) - 6;
        int size = base + Math.round(e * 10);
        int x = t.x + (t.w - size) / 2;
        int y = t.y + (t.h - base) / 2 - Math.round(e * 5 + bob);
        // sombra suave bajo el icono
        if (t.tex != null) {
            blitTile(c, t, x, y, size);
        } else if (t.stack != null) {
            Gfx.item(c, t.stack, x, y, size / 16f);
        }
    }

    private static void blitTile(DrawContext c, Tile t, int x, int y, int size) {
        if (t.texW <= 0 || t.texH <= 0) {
            Gfx.blit(c, t.tex, x, y, size, t.texSize);
            return;
        }
        float k = size / (float) Math.max(t.texW, t.texH);
        int dw = Math.round(t.texW * k);
        int dh = Math.round(t.texH * k);
        Gfx.blit(c, t.tex, x + (size - dw) / 2, y + (size - dh) / 2, dw, dh, t.texW, t.texH);
    }
}
