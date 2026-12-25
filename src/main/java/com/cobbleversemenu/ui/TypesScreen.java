package com.cobbleversemenu.ui;

import com.cobbleversemenu.compat.CobblemonBridge;
import com.cobbleversemenu.data.Types;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Tabla de tipos con barra cruzada blanca semitransparente y lectura de la interseccion. */
public class TypesScreen extends GoldScreen {
    private int cs, gx, gy;

    public TypesScreen(Screen parent) {
        super("Tipos", parent);
    }

    @Override
    protected void build() {
        cs = Math.max(8, Math.min(13, (ih - 2) / 19));
        gx = ix + 3;
        gy = iy + 2;
    }

    private void small(DrawContext c, String s, int cx, int cy, float sc, int color) {
        c.getMatrices().push();
        c.getMatrices().translate(cx, cy, 0);
        c.getMatrices().scale(sc, sc, 1f);
        c.drawText(textRenderer, s, -textRenderer.getWidth(s) / 2, -4, color, false);
        c.getMatrices().pop();
    }

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        // celdas 1..18 (fila = atacante, columna = defensor); fila/columna 0 = cabeceras
        int hc = (mx - gx) / cs - 1;
        int hr = (my - gy) / cs - 1;
        boolean inGrid = mx >= gx && my >= gy && hc >= 0 && hc < 18 && hr >= 0 && hr < 18;
        for (int i = 0; i < 18; i++) {
            int col = 0xFF000000 | Types.COLOR[i];
            int x = gx + (i + 1) * cs;
            int y = gy + (i + 1) * cs;
            if (!CobblemonBridge.drawTypeIcon(c, Types.ID[i], x, gy, cs - 1)) {
                c.fill(x, gy, x + cs - 1, gy + cs - 1, col);
                small(c, Types.ABBR[i], x + cs / 2, gy + cs / 2, 0.5f, 0xFFFFFFFF);
            }
            if (!CobblemonBridge.drawTypeIcon(c, Types.ID[i], gx, y, cs - 1)) {
                c.fill(gx, y, gx + cs - 1, y + cs - 1, col);
                small(c, Types.ABBR[i], gx + cs / 2, y + cs / 2, 0.5f, 0xFFFFFFFF);
            }
        }
        c.fill(gx, gy, gx + cs - 1, gy + cs - 1, 0xFF222222);
        small(c, "A\\D", gx + cs / 2, gy + cs / 2, 0.5f, 0xFFFFE9A0);
        for (int r = 0; r < 18; r++) {
            for (int k = 0; k < 18; k++) {
                float m = Types.mult(r, k);
                int x = gx + (k + 1) * cs;
                int y = gy + (r + 1) * cs;
                int bg = m == 2f ? 0xFF2E9B3A : m == 0.5f ? 0xFFB8482F : m == 0f ? 0xFF222222 : 0xFF2C4C86;
                c.fill(x, y, x + cs - 1, y + cs - 1, bg);
                if (m != 1f) small(c, m == 2f ? "2" : m == 0.5f ? "1/2" : "0", x + cs / 2, y + cs / 2, m == 0.5f ? 0.45f : 0.7f, 0xFFFFFFFF);
            }
        }
        if (inGrid) {
            int gw = 19 * cs;
            // barra cruzada blanca semitransparente (fila y columna)
            c.fill(gx, gy + (hr + 1) * cs, gx + gw - 1, gy + (hr + 2) * cs - 1, 0x55FFFFFF);
            c.fill(gx + (hc + 1) * cs, gy, gx + (hc + 2) * cs - 1, gy + gw - 1, 0x55FFFFFF);
            c.drawBorder(gx + (hc + 1) * cs - 1, gy + (hr + 1) * cs - 1, cs + 1, cs + 1, 0xFFFFFFFF);
        }

        // lectura
        int px = gx + 19 * cs + 8;
        int pw = ix + iw - px - 2;
        Gfx.panel(c, px, gy, pw, ih - 6);
        int ty = gy + 6;
        if (inGrid) {
            float m = Types.mult(hr, hc);
            c.drawText(textRenderer, "Ataque", px + 5, ty, 0xFFAAAAAA, false);
            CobblemonBridge.drawTypeIcon(c, Types.ID[hr], px + 5, ty + 9, 12);
            c.drawText(textRenderer, Types.NAME[hr], px + 20, ty + 11, 0xFFFFFFFF, true);
            c.drawText(textRenderer, "Defensa", px + 5, ty + 26, 0xFFAAAAAA, false);
            CobblemonBridge.drawTypeIcon(c, Types.ID[hc], px + 5, ty + 35, 12);
            c.drawText(textRenderer, Types.NAME[hc], px + 20, ty + 37, 0xFFFFFFFF, true);
            String t = m == 2f ? "Súper eficaz (x2)" : m == 0.5f ? "Poco eficaz (x1/2)" : m == 0f ? "No afecta (x0)" : "Daño normal (x1)";
            int col = m == 2f ? 0xFF7CFF7C : m == 0.5f ? 0xFFFF9A7A : m == 0f ? 0xFFBBBBBB : 0xFFFFFFFF;
            c.drawText(textRenderer, t, px + 5, ty + 54, col, true);
        } else {
            c.drawText(textRenderer, "Mueve el raton", px + 5, ty, 0xFFFFFFFF, false);
            c.drawText(textRenderer, "sobre la tabla", px + 5, ty + 10, 0xFFFFFFFF, false);
        }
        int ly = gy + ih - 50;
        c.fill(px + 5, ly, px + 13, ly + 8, 0xFF2E9B3A);
        c.drawText(textRenderer, "x2", px + 17, ly, 0xFFFFFFFF, false);
        c.fill(px + 5, ly + 11, px + 13, ly + 19, 0xFFB8482F);
        c.drawText(textRenderer, "x1/2", px + 17, ly + 11, 0xFFFFFFFF, false);
        c.fill(px + 5, ly + 22, px + 13, ly + 30, 0xFF222222);
        c.drawText(textRenderer, "x0", px + 17, ly + 22, 0xFFFFFFFF, false);
        c.drawBorder(px + 5, ly + 33, 8, 8, 0xFF888888);
        c.drawText(textRenderer, "x1", px + 17, ly + 33, 0xFFFFFFFF, false);
    }
}
