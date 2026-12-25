package com.cobbleversemenu.ui;

import com.cobbleversemenu.compat.RctBridge;
import com.cobbleversemenu.data.Bosses;
import com.cobbleversemenu.data.Res;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/** Level Cap: jefes de Radical Red con flechas para pasar de uno a otro. */
public class LevelCapScreen extends GoldScreen {
    private List<Bosses.Boss> bosses;
    private Set<String> done;
    private int idx;
    private int arrowY;
    private static final int AW = 26;

    public LevelCapScreen(Screen parent) {
        super("Level Cap", parent);
    }

    @Override
    protected void build() {
        bosses = Bosses.all();
        done = RctBridge.defeated();
        idx = 0;
        for (int i = 0; i < bosses.size(); i++) {
            if (!bosses.get(i).defeated(done)) {
                idx = i;
                break;
            }
        }
        arrowY = iy + ih / 2 - 14;
    }

    private void step(int d) {
        if (bosses.isEmpty()) return;
        idx = (idx + d + bosses.size()) % bosses.size();
        playClick();
    }

    private int nextIndex() {
        for (int i = 0; i < bosses.size(); i++) if (!bosses.get(i).defeated(done) && !bosses.get(i).optional()) return i;
        return -1;
    }

    private void arrow(DrawContext c, int x, boolean left, boolean hov) {
        int w = hov ? 28 : 24;
        int y = arrowY - (w - 24) / 2 - (w - 24) / 2;
        Gfx.blit(c, left ? "gui/icon_arrow_left" : "gui/icon_arrow", x - (w - 24) / 2, arrowY - (w - 24) / 2, w, 16);
    }

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        if (bosses.isEmpty()) {
            Gfx.centered(c, textRenderer, "No se encontraron jefes (bosses.json)", fx + fw / 2, iy + ih / 2, 0xFFFFFFFF);
            return;
        }
        Bosses.Boss b = bosses.get(idx);
        int cx = fx + fw / 2;
        float ts = 1.3f;
        int line = (int) (10 * ts) + 2;
        int overhead = 2 * line + 4 + 6 + 3 * line + 10;
        int scale = Math.max(2, Math.min(9, (ih - overhead) / 32));
        int sw = 16 * scale;
        int sh = 32 * scale;
        int block = 2 * line + 4 + sh + 6 + 3 * line;
        int top = iy + Math.max(2, (ih - block - 8) / 2);
        int sy0 = top + 2 * line + 4;
        arrowY = sy0 + sh / 2 - 12;

        int cap = RctBridge.levelCap();
        String head = cap >= 0 ? "Tu level cap actual: " + cap : (RctBridge.present() ? "Level cap: sin datos" : "RCT no detectado");
        text(c, head, cx, top, 0xFFFFE9A0, ts);
        text(c, "Radical Red · Dificultad 9", cx, top + line, 0xFFCFE6FF, ts);

        if (Gfx.in(mx, my, ix + 4, arrowY - 6, AW, 36)) hov(1);
        if (Gfx.in(mx, my, ix + iw - 4 - AW, arrowY - 6, AW, 36)) hov(2);
        arrow(c, ix + 6, true, Gfx.in(mx, my, ix + 4, arrowY - 6, AW, 36));
        arrow(c, ix + iw - 6 - 24, false, Gfx.in(mx, my, ix + iw - 4 - AW, arrowY - 6, AW, 36));

        int sx = cx - sw / 2;
        int sy = sy0 + (int) Math.round(Math.sin(Util.getMeasuringTimeMs() / 400.0) * 1.5);
        c.fill(cx - sw / 2 - 8, sy0 - 2, cx + sw / 2 + 8, sy0 + sh + 2, 0x55000000);
        Identifier skin = Identifier.of(Res.NS, "textures/boss/" + b.id() + ".png");
        c.drawTexture(skin, sx, sy, sw, sh, 0, 0, 16, 32, 16, 32);

        int ty = sy0 + sh + 6;
        text(c, b.name(), cx, ty, 0xFFFFFFFF, ts);
        text(c, "Level " + b.level(), cx, ty + line, 0xFFFFE9A0, ts);
        boolean d = b.defeated(done);
        String state = d ? "Derrotado" : (idx == nextIndex() ? "Siguiente combate" : (b.optional() ? "Opcional" : "Pendiente"));
        int col = d ? 0xFF7CFF7C : (idx == nextIndex() ? 0xFFFFD23A : 0xFFCCCCCC);
        text(c, Bosses.typeLabel(b.type()) + " · " + state, cx, ty + 2 * line, col, ts);
        Gfx.centered(c, textRenderer, (idx + 1) + " / " + bosses.size(), cx, iy + ih - 6, 0xFFFFFFFF);
    }

    private void text(DrawContext c, String s, int cx, int y, int color, float sc) {
        c.getMatrices().push();
        c.getMatrices().translate(cx, y, 0);
        c.getMatrices().scale(sc, sc, 1f);
        c.drawText(textRenderer, s, -textRenderer.getWidth(s) / 2, 0, color, true);
        c.getMatrices().pop();
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0) return false;
        if (Gfx.in(mx, my, ix + 4, arrowY - 6, AW, 36)) {
            step(-1);
            return true;
        }
        if (Gfx.in(mx, my, ix + iw - 4 - AW, arrowY - 6, AW, 36)) {
            step(1);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_LEFT) {
            step(-1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT) {
            step(1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        step(v > 0 ? -1 : 1);
        return true;
    }
}
