package com.cobbleversemenu.ui;

import com.cobbleversemenu.data.CalcData;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Contexto del combate: clima, campos, pantallas, reflejo, velo aurora, ayuda, crítico... */
class FieldScreen extends GoldScreen {
    private record Btn(int x, int y, int w, int h, String label, BooleanSupplier on, Runnable toggle) {}

    private final CalcData.Field f;
    private final List<Btn> btns = new ArrayList<>();
    private final List<int[]> titles = new ArrayList<>();
    private final List<String> titleText = new ArrayList<>();

    FieldScreen(Screen parent, CalcData.Field f) {
        super("Combate", parent);
        this.f = f;
    }

    private void title(String t, int x, int y) {
        titles.add(new int[] {x, y});
        titleText.add(t);
    }

    @Override
    protected void build() {
        btns.clear();
        titles.clear();
        titleText.clear();
        int cw = (iw - 16) / 3;
        int x0 = ix + 4;
        int top = iy + 6;
        int h = 17;
        int g = 3;
        for (int side = 0; side < 2; side++) {
            final int sd = side;
            int x = side == 0 ? x0 : x0 + 2 * (cw + 4);
            title(side == 0 ? "Izquierda" : "Derecha", x, top);
            String[] n = {"Reflejo", "Pantalla de Luz", "Velo Aurora", "Ayuda (ataque x1.5)", "Compañero (daño x0.75)", "Golpe crítico"};
            for (int i = 0; i < n.length; i++) {
                final int k = i;
                btns.add(new Btn(x, top + 12 + i * (h + g), cw, h, n[i],
                        () -> switch (k) {
                            case 0 -> f.reflect[sd];
                            case 1 -> f.light[sd];
                            case 2 -> f.veil[sd];
                            case 3 -> f.helping[sd];
                            case 4 -> f.friend[sd];
                            default -> f.crit[sd];
                        },
                        () -> {
                            switch (k) {
                                case 0 -> f.reflect[sd] = !f.reflect[sd];
                                case 1 -> f.light[sd] = !f.light[sd];
                                case 2 -> f.veil[sd] = !f.veil[sd];
                                case 3 -> f.helping[sd] = !f.helping[sd];
                                case 4 -> f.friend[sd] = !f.friend[sd];
                                default -> f.crit[sd] = !f.crit[sd];
                            }
                        }));
            }
        }
        int cx = x0 + cw + 4;
        title("Ambos lados", cx, top);
        int q = cw / 2 - 1;
        for (int i = 1; i <= 4; i++) {
            final int w = i;
            btns.add(new Btn(cx + ((i - 1) % 2) * (q + 2), top + 12 + ((i - 1) / 2) * (h + g), q, h, CalcData.WEATHER[i],
                    () -> f.weather == w, () -> f.weather = f.weather == w ? 0 : w));
        }
        for (int i = 1; i <= 4; i++) {
            final int t = i;
            btns.add(new Btn(cx + ((i - 1) % 2) * (q + 2), top + 12 + 2 * (h + g) + 6 + ((i - 1) / 2) * (h + g), q, h, CalcData.TERRAIN[i],
                    () -> f.terrain == t, () -> f.terrain = f.terrain == t ? 0 : t));
        }
        btns.add(new Btn(cx, top + 12 + 4 * (h + g) + 12, cw, h, "Combate doble", () -> f.doubles, () -> f.doubles = !f.doubles));
        title("Clima", cx + cw - textRenderer.getWidth("Clima") - 2, top);
        titles.remove(titles.size() - 1);
        titleText.remove(titleText.size() - 1);
    }

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        for (int i = 0; i < titles.size(); i++) {
            c.drawText(textRenderer, titleText.get(i), titles.get(i)[0] + 2, titles.get(i)[1], 0xFFFFE9A0, false);
        }
        for (int i = 0; i < btns.size(); i++) {
            Btn b = btns.get(i);
            boolean h = Gfx.in(mx, my, b.x(), b.y(), b.w(), b.h());
            if (h) hov(i);
            boolean on = b.on().getAsBoolean();
            if (on) {
                c.fill(b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), 0xFFE8B730);
                c.drawBorder(b.x(), b.y(), b.w(), b.h(), 0xFF3B2A08);
            } else {
                Gfx.slot(c, b.x(), b.y(), b.w(), b.h(), h);
            }
            String t = textRenderer.trimToWidth(b.label(), b.w() - 4);
            c.drawText(textRenderer, t, b.x() + (b.w() - textRenderer.getWidth(t)) / 2, b.y() + (b.h() - 8) / 2, on ? 0xFF2B1D05 : 0xFFFFFFFF, false);
        }
        int cw = (iw - 16) / 3;
        Gfx.centered(c, textRenderer, "Los efectos se aplican a los cálculos al volver", ix + 4 + cw + 4 + cw / 2, iy + ih - 2, 0xFF999999);
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0) return false;
        for (Btn b : btns) {
            if (Gfx.in(mx, my, b.x(), b.y(), b.w(), b.h())) {
                playClick();
                b.toggle().run();
                return true;
            }
        }
        return false;
    }
}
