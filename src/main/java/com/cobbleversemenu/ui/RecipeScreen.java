package com.cobbleversemenu.ui;

import com.cobbleversemenu.data.Categories;
import com.cobbleversemenu.data.Res;
import com.cobbleversemenu.data.RecipeIndex;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import com.cobbleversemenu.data.BerryInfo;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

/**
 * Ventana grande de receta. Los ingredientes que tambien tienen receta llevan una marca dorada
 * y se pueden pulsar: se apila una nueva receta (migas de pan arriba). Volver desapila.
 */
public class RecipeScreen extends GoldScreen {
    private final List<Item> chain = new ArrayList<>();
    private int variant;
    private int cell = 28;
    private int ox, oy;
    private final List<int[]> hits = new ArrayList<>(); // x,y,w,h,idxCelda
    private final List<Item> hitItems = new ArrayList<>();
    private final List<Item> usedHits = new ArrayList<>();
    private int usedX, usedY;

    public RecipeScreen(Screen parent, Item item) {
        super("Receta", parent);
        chain.add(item);
    }

    private Item cur() {
        return chain.get(chain.size() - 1);
    }

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        hits.clear();
        hitItems.clear();
        usedHits.clear();
        Item item = cur();
        ItemStack st = Categories.stack(item);
        // migas
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < chain.size(); i++) {
            if (i > 0) sb.append(" > ");
            sb.append(Categories.stack(chain.get(i)).getName().getString());
        }
        String bc = textRenderer.trimToWidth(sb.toString(), iw - 8);
        c.drawText(textRenderer, bc, ix + 4, iy + 3, 0xFFFFE9A0, true);

        List<RecipeEntry<?>> recs = RecipeIndex.recipes(item);
        if (variant >= recs.size()) variant = 0;
        int leftW = iw * 3 / 5;
        ox = ix + 8;
        oy = iy + 22;
        Gfx.panel(c, ix + 4, iy + 16, leftW, ih - 18);

        String bk = berryKey(item);
        if (recs.isEmpty() && bk != null) {
            drawBerry(c, mx, my, item, bk, leftW);
        } else if (recs.isEmpty()) {
            Gfx.item(c, st, ix + 14, iy + 26, 2f);
            c.drawText(textRenderer, st.getName(), ix + 52, iy + 30, 0xFFFFFFFF, true);
            c.drawText(textRenderer, Text.literal("Sin receta de crafteo").formatted(Formatting.GRAY), ix + 52, iy + 42, 0xFFFFFF, false);
            c.drawText(textRenderer, Text.literal("Es un material base u obtenible").formatted(Formatting.GRAY), ix + 14, iy + 64, 0xFFFFFF, false);
        } else {
            RecipeIndex.View v = RecipeIndex.view(recs.get(variant));
            long tick = Util.getMeasuringTimeMs() / 900;
            int cols = v.smithing() ? 3 : v.w();
            int rws = v.smithing() ? 1 : v.h();
            int panelH = ih - 18;
            // el tamaño de casilla se ajusta para llenar todo el cuadro dorado
            cell = Math.max(24, Math.min(60, Math.min((int) ((leftW - 20) / (cols + 1.5)), (panelH - 30) / rws)));
            int gridW = cols * cell;
            int gridH = rws * cell;
            int resSz = (int) (cell * 1.25f);
            int totalW = gridW + 22 + resSz;
            int gx0 = ix + 4 + Math.max(6, (leftW - totalW) / 2);
            int gy0 = iy + 16 + (panelH - gridH) / 2 - (v.smithing() ? 6 : 0);
            float is = (cell - 2 - 6) / 16f;
            for (int i = 0; i < v.cells().size() && i < cols * rws; i++) {
                int x = gx0 + (i % cols) * cell;
                int y = gy0 + (i / cols) * cell;
                List<ItemStack> alts = v.cells().get(i);
                boolean h = Gfx.in(mx, my, x, y, cell - 2, cell - 2);
                if (h) hov(i);
                Gfx.slot(c, x, y, cell - 2, cell - 2, h);
                if (!alts.isEmpty()) {
                    ItemStack s2 = alts.get((int) (tick % alts.size()));
                    Gfx.item(c, s2, x + 3, y + 3, is);
                    if (expandable(s2.getItem()) && s2.getItem() != item) {
                        c.fill(x + cell - 10, y + 1, x + cell - 3, y + 8, Gfx.GOLD);
                        c.drawBorder(x + cell - 10, y + 1, 7, 7, Gfx.DK);
                    }
                    hits.add(new int[] {x, y, cell - 2, cell - 2});
                    hitItems.add(s2.getItem());
                }
            }
            // flecha y resultado
            int ax = gx0 + gridW + 4;
            int ay = gy0 + gridH / 2 - 4;
            c.drawText(textRenderer, "=>", ax, ay, 0xFFFFE9A0, true);
            int rx = ax + 18;
            int ry = gy0 + gridH / 2 - resSz / 2;
            Gfx.slot(c, rx, ry, resSz, resSz, false);
            Gfx.item(c, v.result(), rx + 3, ry + 3, (resSz - 6) / 16f);
            if (v.result().getCount() > 1) c.drawText(textRenderer, "x" + v.result().getCount(), rx + resSz / 2 - 6, ry + resSz + 3, 0xFFFFFFFF, true);
            if (v.smithing()) c.drawText(textRenderer, "Mesa de herreria", gx0, gy0 + gridH + 5, 0xFFAAAAAA, false);
            if (recs.size() > 1) {
                c.drawText(textRenderer, "Receta " + (variant + 1) + "/" + recs.size() + "  (clic aqui)", ix + 12, iy + ih - 12, 0xFFFFE9A0, false);
            }
        }

        // columna derecha: descripcion, materiales, se usa en
        int rx0 = ix + 4 + leftW + 6;
        int rw = iw - leftW - 14;
        c.drawText(textRenderer, st.getName(), rx0, iy + 18, 0xFFFFFFFF, true);
        int y = iy + 30;
        for (Text t : Gfx.itemLines(st).stream().skip(1).limit(3).toList()) {
            for (Text w : Res.wrap(textRenderer, t.getString(), rw, Formatting.GRAY)) {
                c.drawText(textRenderer, w, rx0, y, 0xFFFFFF, false);
                y += 9;
            }
        }
        y += 4;
        if (!recs.isEmpty()) {
            c.drawText(textRenderer, Text.literal("Materiales base").formatted(Formatting.GOLD), rx0, y, 0xFFFFFF, false);
            y += 10;
            int n = 0;
            for (Map.Entry<Item, Integer> e : RecipeIndex.baseMaterials(item).entrySet()) {
                if (n++ >= 5) break;
                Gfx.item(c, Categories.stack(e.getKey()), rx0, y - 2, 0.75f);
                String s = e.getValue() + "x " + textRenderer.trimToWidth(Categories.stack(e.getKey()).getName().getString(), rw - 24);
                c.drawText(textRenderer, s, rx0 + 14, y, 0xFFFFFFFF, false);
                y += 11;
            }
            y += 4;
        }
        List<Item> used = bk != null && recs.isEmpty() ? berryUses(bk) : RecipeIndex.usedIn(item);
        if (!used.isEmpty()) {
            c.drawText(textRenderer, Text.literal(bk != null && recs.isEmpty() ? "Sirve para mutar en" : "Se usa en").formatted(Formatting.GOLD), rx0, y, 0xFFFFFF, false);
            y += 10;
            usedX = rx0;
            usedY = y;
            int per = Math.max(1, rw / 18);
            for (int i = 0; i < Math.min(used.size(), per * 2); i++) {
                int x = rx0 + (i % per) * 18;
                int yy = y + (i / per) * 18;
                boolean h = Gfx.in(mx, my, x, yy, 17, 17);
                if (h) hov(300 + i);
                Gfx.slot(c, x, yy, 17, 17, h);
                Gfx.item(c, Categories.stack(used.get(i)), x + 1, yy + 1, 1f);
                usedHits.add(used.get(i));
            }
        }
    }

    private static boolean expandable(Item it) {
        return RecipeIndex.has(it);
    }

    private static String berryKey(Item item) {
        Identifier id = Registries.ITEM.getId(item);
        String p = id.getPath();
        if (!id.getNamespace().equals("cobblemon") || !p.endsWith("_berry")) return null;
        String k = p.substring(0, p.length() - 6);
        return BerryInfo.get(k) != null ? k : null;
    }

    private static Item berryItem(String key) {
        return Registries.ITEM.getOrEmpty(Identifier.of("cobblemon", key + "_berry")).orElse(null);
    }

    private static List<Item> berryUses(String key) {
        List<Item> out = new ArrayList<>();
        for (String k : BerryInfo.usedFor(key)) {
            Item it = berryItem(k);
            if (it != null) out.add(it);
        }
        return out;
    }

    private void berryIcon(DrawContext c, int mx, int my, Item it, int x, int y, int sz) {
        boolean h = Gfx.in(mx, my, x, y, sz, sz);
        Gfx.slot(c, x, y, sz, sz, h);
        Gfx.item(c, Categories.stack(it), x + 2, y + 2, (sz - 4) / 16f);
        hits.add(new int[] {x, y, sz, sz});
        hitItems.add(it);
    }

    /** Panel de bayas: mutacion y biomas donde crece de forma natural. */
    private void drawBerry(DrawContext c, int mx, int my, Item item, String key, int leftW) {
        BerryInfo.Info info = BerryInfo.get(key);
        int x0 = ix + 12;
        int w = leftW - 16;
        int y = iy + 22;
        c.drawText(textRenderer, Text.literal("Mutación").formatted(Formatting.GOLD), x0, y, 0xFFFFFF, false);
        y += 12;
        if (info.parentA() == null) {
            c.drawText(textRenderer, Text.literal("No se consigue por mutación.").formatted(Formatting.GRAY), x0, y + 4, 0xFFFFFF, false);
            y += 22;
        } else {
            int sz = 26;
            Item a = berryItem(info.parentA());
            int x = x0;
            if (a != null) berryIcon(c, mx, my, a, x, y, sz);
            x += sz + 6;
            c.drawText(textRenderer, "+", x, y + 9, 0xFFFFE9A0, true);
            x += 12;
            boolean single = info.parentB().size() == 1;
            if (single) {
                Item b = berryItem(info.parentB().get(0));
                if (b != null) berryIcon(c, mx, my, b, x, y, sz);
                x += sz + 6;
            } else {
                c.drawText(textRenderer, "una de estas:", x, y + 9, 0xFFFFFFFF, false);
                x += textRenderer.getWidth("una de estas:") + 6;
            }
            if (single) {
                c.drawText(textRenderer, "=>", x, y + 9, 0xFFFFE9A0, true);
                x += 18;
                Gfx.slot(c, x, y, sz, sz, false);
                Gfx.item(c, Categories.stack(item), x + 3, y + 3, (sz - 6) / 16f);
            }
            y += sz + 4;
            if (!single) {
                int per = Math.max(1, w / 18);
                int rows = (info.parentB().size() + per - 1) / per;
                for (int i = 0; i < info.parentB().size(); i++) {
                    Item b = berryItem(info.parentB().get(i));
                    if (b != null) berryIcon(c, mx, my, b, x0 + (i % per) * 18, y + (i / per) * 18, 17);
                }
                y += rows * 18 + 2;
                c.drawText(textRenderer, Text.literal("Resultado: " + Categories.stack(item).getName().getString()).formatted(Formatting.GRAY), x0, y, 0xFFFFFF, false);
                y += 11;
            }
            for (Text t : Res.wrap(textRenderer, "Planta las dos bayas juntas, una al lado de otra (no en diagonal). Tiene un 12,5 % de probabilidad.", w, Formatting.GRAY)) {
                c.drawText(textRenderer, t, x0, y, 0xFFFFFF, false);
                y += 9;
            }
            y += 4;
        }
        c.drawText(textRenderer, Text.literal("Dónde aparece").formatted(Formatting.GOLD), x0, y, 0xFFFFFF, false);
        y += 11;
        String wild = info.wild() == null ? "No aparece de forma natural: solo se consigue por mutación." : info.wild();
        for (Text t : Res.wrap(textRenderer, wild, w, Formatting.WHITE)) {
            c.drawText(textRenderer, t, x0, y, 0xFFFFFF, false);
            y += 9;
        }
    }

    private Item usedAt(double mx, double my) {
        int rw = iw - iw * 3 / 5 - 14;
        int per = Math.max(1, rw / 18);
        for (int i = 0; i < usedHits.size(); i++) {
            if (Gfx.in(mx, my, usedX + (i % per) * 18, usedY + (i / per) * 18, 17, 17)) return usedHits.get(i);
        }
        return null;
    }

    private Item ingredientAt(double mx, double my) {
        for (int i = 0; i < hits.size(); i++) {
            int[] r = hits.get(i);
            if (Gfx.in(mx, my, r[0], r[1], r[2], r[3])) return hitItems.get(i);
        }
        return null;
    }

    @Override
    protected void overlay(DrawContext c, int mx, int my) {
        Item it = ingredientAt(mx, my);
        if (it == null) it = usedAt(mx, my);
        if (it != null) Gfx.itemTooltip(c, textRenderer, Categories.stack(it), expandable(it), mx, my, width, height);
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0) return false;
        Item it = ingredientAt(mx, my);
        if (it == null) it = usedAt(mx, my);
        if (it != null && it != cur() && chain.size() < 12 && (expandable(it) || berryKey(it) != null)) {
            playClick();
            chain.add(it);
            variant = 0;
            return true;
        }
        int n = RecipeIndex.recipes(cur()).size();
        if (n > 1 && Gfx.in(mx, my, ix + 12, iy + ih - 14, 140, 12)) {
            variant = (variant + 1) % n;
            playClick();
            return true;
        }
        return false;
    }

    @Override
    public void close() {
        if (chain.size() > 1) {
            chain.remove(chain.size() - 1);
            variant = 0;
            return;
        }
        super.close();
    }
}
