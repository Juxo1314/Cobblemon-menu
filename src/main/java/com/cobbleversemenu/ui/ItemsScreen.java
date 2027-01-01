package com.cobbleversemenu.ui;

import com.cobbleversemenu.data.Categories;
import com.cobbleversemenu.data.RecipeIndex;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

/** Items: categorias -> rejilla de objetos, con buscador global. Clic en un objeto abre su receta. */
public class ItemsScreen extends GoldScreen {
    private static final int CELL = 20;
    private final TileLayout tl = new TileLayout();
    private final List<Categories.Node> path = new ArrayList<>();
    private TextFieldWidget search;
    private List<Item> shown = List.of();
    private boolean grid;
    private int scroll;
    private int gx, gy, gw, gh, cols, rows;

    public ItemsScreen(Screen parent) {
        super("Items", parent);
    }

    @Override
    protected void build() {
        Categories.load();
        search = new TextFieldWidget(textRenderer, ix + 4, iy + 4, iw - 8, 16, Text.literal("Buscar"));
        search.setPlaceholder(Text.literal("Buscar objeto..."));
        search.setMaxLength(40);
        search.setChangedListener(s -> refresh());
        addDrawableChild(search);
        gx = ix + 4;
        gy = iy + 26;
        gw = iw - 8;
        gh = ih - 28;
        cols = Math.max(1, (gw - 8) / CELL);
        rows = Math.max(1, gh / CELL);
        refresh();
    }

    private List<Categories.Node> currentNodes() {
        return path.isEmpty() ? Categories.tree() : path.get(path.size() - 1).children;
    }

    private void refresh() {
        scroll = 0;
        String q = search == null ? "" : search.getText();
        if (!q.isBlank()) {
            grid = true;
            shown = Categories.search(q);
            return;
        }
        Categories.Node cur = path.isEmpty() ? null : path.get(path.size() - 1);
        if (cur != null && cur.children.isEmpty()) {
            grid = true;
            shown = Categories.items(cur);
            return;
        }
        grid = false;
        tl.plain = true;
        tl.tiles.clear();
        for (Categories.Node n : currentNodes()) {
            tl.tiles.add(new TileLayout.Tile(n.name, n.name, n.tex, 16, n.tex == null ? Categories.stackOf(n.icon) : null, () -> {
                path.add(n);
                refresh();
            }));
        }
        int n = tl.tiles.size();
        int perRow = n <= 3 ? n : 3;
        int[] r = n <= 3 ? new int[] {n} : new int[] {3, n - 3};
        int th = Math.min(70, (gh - 8) / 2 - 4);
        tl.layout(r, gx, gy, gw, gh, Math.min(96, (gw - 24) / Math.max(1, perRow)), th, 8);
    }

    @Override
    protected boolean typing() {
        return search != null && search.isFocused();
    }

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        if (!grid) {
            tl.render(c, textRenderer, mx, my, delta);
            if (tl.hoveredIdx >= 0) hov(100 + tl.hoveredIdx);
            return;
        }
        int maxScroll = Math.max(0, (shown.size() + cols - 1) / cols - rows);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        Gfx.panel(c, gx, gy, gw, gh);
        if (shown.isEmpty()) {
            Gfx.centered(c, textRenderer, "Sin resultados", gx + gw / 2, gy + gh / 2 - 4, 0xFFFFE9A0);
            return;
        }
        for (int r = 0; r < rows; r++) {
            for (int k = 0; k < cols; k++) {
                int idx = (r + scroll) * cols + k;
                if (idx >= shown.size()) break;
                int x = gx + 4 + k * CELL;
                int y = gy + 2 + r * CELL;
                boolean h = Gfx.in(mx, my, x, y, CELL - 1, CELL - 1);
                if (h) hov(r * 100 + k);
                Gfx.slot(c, x, y, CELL - 1, CELL - 1, h);
                Gfx.item(c, Categories.stack(shown.get(idx)), x + 1, y + 1, 1f);
                if (RecipeIndex.has(shown.get(idx))) c.fill(x + CELL - 5, y + 1, x + CELL - 2, y + 4, Gfx.GOLD);
            }
        }
        if (maxScroll > 0) {
            int bx = gx + gw - 5;
            int bh = Math.max(10, gh * rows / ((shown.size() + cols - 1) / cols));
            int by = gy + (gh - bh) * scroll / maxScroll;
            c.fill(bx, by, bx + 3, by + bh, Gfx.GOLD);
        }
    }

    private Item itemAt(double mx, double my) {
        if (!grid) return null;
        for (int r = 0; r < rows; r++) {
            for (int k = 0; k < cols; k++) {
                int idx = (r + scroll) * cols + k;
                if (idx >= shown.size()) return null;
                if (Gfx.in(mx, my, gx + 4 + k * CELL, gy + 2 + r * CELL, CELL - 1, CELL - 1)) return shown.get(idx);
            }
        }
        return null;
    }

    @Override
    protected void overlay(DrawContext c, int mx, int my) {
        if (animating()) return;
        Item it = itemAt(mx, my);
        if (it != null) {
            Gfx.itemTooltip(c, textRenderer, Categories.stack(it), true, mx, my, width, height);
        } else if (!grid) {
            TileLayout.Tile t = tl.hovered(mx, my);
            if (t != null) Gfx.tooltip(c, textRenderer, List.of(Text.literal(t.name)), null, mx, my, width, height);
        }
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0) return false;
        if (!grid) return tl.click(mx, my);
        Item it = itemAt(mx, my);
        if (it != null) {
            playClick();
            client.setScreen(new RecipeScreen(this, it));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (grid) {
            scroll -= (int) Math.signum(v);
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public void close() {
        if (search != null && !search.getText().isEmpty()) {
            search.setText("");
            return;
        }
        if (!path.isEmpty()) {
            path.remove(path.size() - 1);
            refresh();
            return;
        }
        super.close();
    }

    @SuppressWarnings("unused")
    private static ItemStack e() {
        return ItemStack.EMPTY;
    }
}
