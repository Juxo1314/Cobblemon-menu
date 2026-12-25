package com.cobbleversemenu.ui;

import com.cobbleversemenu.data.RecipeIndex;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

/** Dibujo compartido: marco dorado, casillas, tooltips con receta en miniatura. */
public final class Gfx {
    public static final String NS = "cobbleverse_menu";
    public static final int T = 18;
    public static final int DK = 0xFF3B2A08;
    public static final int LT = 0xFFFFE9A0;
    public static final int GOLD = 0xFFE8B730;
    public static final int INK = 0xFF2A1E06;
    public static final int CYAN = 0xFF20B9AD;
    public static final int TOP = 0xFF1A55B5;

    private Gfx() {}

    public static Identifier tex(String path) {
        return Identifier.of(NS, "textures/" + path + ".png");
    }

    public static void blit(DrawContext c, String path, int x, int y, int w, int h, int texW, int texH) {
        c.drawTexture(tex(path), x, y, w, h, 0, 0, texW, texH, texW, texH);
    }

    public static void blit(DrawContext c, String path, int x, int y, int size, int texSize) {
        blit(c, path, x, y, size, size, texSize, texSize);
    }

    /** Reflejo de cristal: una franja rectangular inclinada y tenue que va de la esquina superior izquierda a la inferior derecha, creciendo hasta el centro y encogiendose despues. */
    public static void shine(DrawContext c, int x, int y, int w, int h, long offset, int period) {
        long t = (net.minecraft.util.Util.getMeasuringTimeMs() + offset) % period;
        if (t < 0) t += period;
        int dur = 1500;
        if (t >= dur) return;
        float f = t / (float) dur;
        float grow = (float) Math.sin(Math.PI * f);
        float cx = x + f * w;
        float bw = Math.max(2f, grow * Math.min(48f, w * 0.14f));
        float[] layers = {1f, 0.66f, 0.33f};
        c.enableScissor(x, y, x + w, y + h);
        for (int j = 0; j < h; j++) {
            int sh = (int) ((h / 2f - j) * 0.8f);
            for (float s : layers) {
                int half = Math.max(1, (int) (bw * s / 2));
                c.fill((int) cx + sh - half, y + j, (int) cx + sh + half, y + j + 1, 0x0CFFFFFF);
            }
        }
        c.disableScissor();
    }

    /** Marca de verificacion de 7x6 pixeles dibujada a mano (no depende de la fuente). */
    public static void check(DrawContext c, int x, int y, int color) {
        int[][] px = {{0, 3}, {1, 4}, {2, 5}, {3, 4}, {4, 3}, {5, 2}, {6, 1}, {7, 0}};
        for (int[] p : px) c.fill(x + p[0], y + p[1], x + p[0] + 1, y + p[1] + 1, color);
    }

    /** Rellena un rectangulo repitiendo la textura dorada (32x32). */
    public static void tiled(DrawContext c, int x, int y, int w, int h) {
        for (int yy = 0; yy < h; yy += 32) {
            for (int xx = 0; xx < w; xx += 32) {
                int rw = Math.min(32, w - xx);
                int rh = Math.min(32, h - yy);
                c.drawTexture(tex("gui/gold"), x + xx, y + yy, 0, 0, rw, rh, 32, 32);
            }
        }
    }

    private static final int FRW = 345;
    private static final int FRH = 207;
    private static final int FRC = 44;

    /** Marco dorado (base Pokedex recoloreada) en 9 partes, con el interior en degradado azul-turquesa. */
    public static void frame(DrawContext c, int x, int y, int w, int h) {
        int xa = x + T - 2;
        int ya = y + 12;
        int xb = x + w - T + 2;
        int yb = y + h - 9;
        c.fillGradient(xa, ya, xb, yb, TOP, CYAN);
        fx(c, xa, ya, xb, yb);
        Identifier t = tex("gui/frame");
        int mw = w - 2 * FRC;
        int mh = h - 2 * FRC;
        int sw = FRW - 2 * FRC;
        int sh = FRH - 2 * FRC;
        c.drawTexture(t, x, y, FRC, FRC, 0, 0, FRC, FRC, FRW, FRH);
        c.drawTexture(t, x + w - FRC, y, FRC, FRC, FRW - FRC, 0, FRC, FRC, FRW, FRH);
        c.drawTexture(t, x, y + h - FRC, FRC, FRC, 0, FRH - FRC, FRC, FRC, FRW, FRH);
        c.drawTexture(t, x + w - FRC, y + h - FRC, FRC, FRC, FRW - FRC, FRH - FRC, FRC, FRC, FRW, FRH);
        c.drawTexture(t, x + FRC, y, mw, FRC, FRC, 0, sw, FRC, FRW, FRH);
        c.drawTexture(t, x + FRC, y + h - FRC, mw, FRC, FRC, FRH - FRC, sw, FRC, FRW, FRH);
        c.drawTexture(t, x, y + FRC, FRC, mh, 0, FRC, FRC, sh, FRW, FRH);
        c.drawTexture(t, x + w - FRC, y + FRC, FRC, mh, FRW - FRC, FRC, FRC, sh, FRW, FRH);
    }

    /** Animacion futurista sutil: cuadricula que se desplaza, barrido de luz y particulas que suben. */
    private static void fx(DrawContext c, int xa, int ya, int xb, int yb) {
        long t = net.minecraft.util.Util.getMeasuringTimeMs();
        int w = xb - xa;
        int h = yb - ya;
        c.enableScissor(xa, ya, xb, yb);
        int g = 22;
        int ox = (int) (t / 90 % g);
        int oy = (int) (t / 140 % g);
        for (int gx = -g + ox; gx < w; gx += g) c.fill(xa + gx, ya, xa + gx + 1, yb, 0x0DFFFFFF);
        for (int gy = oy; gy < h; gy += g) c.fill(xa, yb - gy - 1, xb, yb - gy, 0x0DFFFFFF);
        // barrido de luz vertical
        int period = 7000;
        int bandH = 36;
        int by = ya - bandH + (int) ((t % period) * (h + bandH) / period);
        c.fillGradient(xa, by, xb, by + bandH / 2, 0x00BFEFFF, 0x1ABFEFFF);
        c.fillGradient(xa, by + bandH / 2, xb, by + bandH, 0x1ABFEFFF, 0x00BFEFFF);
        // particulas
        for (int i = 0; i < 16; i++) {
            int px = xa + (i * 7919 + 131) % Math.max(1, w);
            int speed = 14 + (i * 37) % 22;
            int py = yb - (int) (((t * speed / 1000) + i * 53) % Math.max(1, h));
            int a = 0x18 + (int) (0x20 * (0.5 + 0.5 * Math.sin(t / 700.0 + i)));
            int sz = i % 3 == 0 ? 2 : 1;
            c.fill(px, py, px + sz, py + sz, (a << 24) | 0xCFEFFF);
        }
        c.disableScissor();
    }

    /** Casilla hundida (como un slot). */
    public static void slot(DrawContext c, int x, int y, int w, int h, boolean hover) {
        c.fill(x, y, x + w, y + h, 0xFF1B1405);
        c.fill(x + 1, y + 1, x + w - 1, y + h - 1, hover ? 0xFF6B5416 : 0xFF3F3010);
        c.fill(x + 1, y + 1, x + w - 1, y + 2, 0x33000000);
        if (hover) c.drawBorder(x, y, w, h, LT);
    }

    /** Panel claro con borde dorado. */
    public static void panel(DrawContext c, int x, int y, int w, int h) {
        c.fill(x, y, x + w, y + h, 0xCC10203A);
        c.drawBorder(x, y, w, h, GOLD);
    }

    public static void item(DrawContext c, ItemStack s, int x, int y, float scale) {
        if (s.isEmpty()) return;
        c.getMatrices().push();
        c.getMatrices().translate(x, y, 0);
        c.getMatrices().scale(scale, scale, 1f);
        c.drawItem(s, 0, 0);
        c.getMatrices().pop();
    }

    public static void shine(DrawContext c, int x, int y, int w, int h, float t) {
        int sx = x + (int) ((w + 20) * t) - 10;
        for (int i = 0; i < 6; i++) {
            int a = 0x44 - i * 6;
            if (a <= 0) break;
            int x0 = Math.max(x, sx + i * 2);
            int x1 = Math.min(x + w, sx + i * 2 + 2);
            if (x1 > x0) c.fill(x0, y, x1, y + h, (a << 24) | 0xFFFFFF);
        }
    }

    /** Recorta el texto con puntos suspensivos si no cabe en `w` pixeles. */
    public static String ellipsis(net.minecraft.client.font.TextRenderer tr, String s, int w) {
        if (tr.getWidth(s) <= w) return s;
        int dots = tr.getWidth("...");
        return tr.trimToWidth(s, Math.max(0, w - dots)) + "...";
    }

    public static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static void centered(DrawContext c, TextRenderer tr, String s, int cx, int y, int color) {
        c.drawText(tr, s, cx - tr.getWidth(s) / 2, y, color, false);
    }

    public static void centeredShadow(DrawContext c, TextRenderer tr, String s, int cx, int y, int color) {
        c.drawText(tr, s, cx - tr.getWidth(s) / 2, y, color, true);
    }

    /** Lineas de tooltip normales de un item. */
    public static List<Text> itemLines(ItemStack s) {
        MinecraftClient mc = MinecraftClient.getInstance();
        try {
            return s.getTooltip(Item.TooltipContext.create(mc.world), mc.player, TooltipType.BASIC);
        } catch (Throwable t) {
            return List.of(s.getName());
        }
    }

    /** Tooltip con lineas de texto y, opcionalmente, una receta 3x3 en miniatura al final. */
    /** Dibuja lo siguiente por encima de todo, incluso de los modelos 3D (limpia la profundidad). */
    public static void onTop(DrawContext c) {
        c.draw();
        com.mojang.blaze3d.systems.RenderSystem.clear(256, net.minecraft.client.MinecraftClient.IS_SYSTEM_MAC);
    }

    public static void tooltip(DrawContext c, TextRenderer tr, List<Text> lines, List<ItemStack> mini, int mx, int my, int sw, int sh) {
        // ancho maximo del recuadro: el texto largo se parte en varias lineas
        int maxW = Math.max(90, Math.min(150, sw / 3));
        List<OrderedText> ls = new ArrayList<>();
        for (Text t : lines) ls.addAll(tr.wrapLines(t, maxW));
        int w = 0;
        for (OrderedText t : ls) w = Math.max(w, tr.getWidth(t));
        int slotSz = 14;
        int miniW = slotSz * 3;
        List<OrderedText> hint = mini == null ? List.of() : tr.wrapLines(Text.literal("Clic: receta completa").formatted(Formatting.GRAY), maxW - miniW - 8);
        int hintW = 0;
        for (OrderedText t : hint) hintW = Math.max(hintW, tr.getWidth(t));
        int h = ls.size() * 10;
        if (mini != null) {
            w = Math.max(w, miniW + 6 + hintW);
            h += 4 + 10 + slotSz * 3 + 2;
        }
        w += 8;
        h += 8;
        int x = mx + 12;
        int y = my - 12;
        if (x + w > sw - 2) x = mx - w - 8;
        if (x < 2) x = 2;
        if (y + h > sh - 2) y = sh - h - 2;
        if (y < 2) y = 2;
        onTop(c);
        c.getMatrices().push();
        c.getMatrices().translate(0, 0, 400);
        c.fill(x, y, x + w, y + h, 0xF0100810);
        c.drawBorder(x, y, w, h, 0xFFE8B730);
        int ty = y + 4;
        for (OrderedText t : ls) {
            c.drawText(tr, t, x + 4, ty, 0xFFFFFF, true);
            ty += 10;
        }
        if (mini != null) {
            ty += 2;
            c.drawText(tr, Text.literal("Receta").formatted(Formatting.GOLD), x + 4, ty - 1, 0xFFFFFF, false);
            int gx = x + 4;
            int gy = ty + 9;
            for (int i = 0; i < 9; i++) {
                int cx = gx + (i % 3) * 14;
                int cy = gy + (i / 3) * 14;
                c.fill(cx, cy, cx + 13, cy + 13, 0xFF2B2108);
                c.drawBorder(cx, cy, 13, 13, 0xFF6B5416);
                ItemStack st = mini.get(i);
                if (!st.isEmpty()) item(c, st, cx - 1, cy - 1, 0.8125f);
            }
            int hy = gy + 14;
            for (OrderedText t : hint) {
                c.drawText(tr, t, gx + miniW + 6, hy, 0xFFFFFF, false);
                hy += 10;
            }
        }
        c.getMatrices().pop();
    }

    public static void itemTooltip(DrawContext c, TextRenderer tr, ItemStack s, boolean withRecipe, int mx, int my, int sw, int sh) {
        List<Text> lines = new ArrayList<>(itemLines(s));
        List<ItemStack> mini = withRecipe ? RecipeIndex.preview(s.getItem()) : null;
        tooltip(c, tr, lines, mini, mx, my, sw, sh);
    }

    public static List<OrderedText> unused() {
        return List.of();
    }
}
