package com.cobbleversemenu.ui;

import com.cobbleversemenu.social.MessageLog;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;

/** Menu principal: 3 opciones arriba, 2 abajo. */
public class MenuScreen extends GoldScreen {
    private final TileLayout tl = new TileLayout();
    private int logoW, logoH;
    private static final int BW = 16;
    private static final int BH = 15;
    private static final int NB = 5;
    private static final String[] BNAME = {"Información", "Ir a casa", "Calculadora", "Torneo Pokémon", "Mensajes"};
    private static final String[] BDESC = {"Guías del mod y la trama del evento", "Te lleva a tu hogar (marca uno con /sethome)",
            "Calculadora de daño Pokémon", "Inscripción y cuadro del torneo", "Jugadores conectados y mensajes privados"};

    private int bx(int i) {
        if (i == 3) return ix + 4; // Torneo: esquina superior izquierda
        int slot = i < 3 ? i : 3;
        return ix + iw - 4 - (4 * BW + 3 * 3) + slot * (BW + 3);
    }

    private int by(int i) {
        return iy + 4;
    }

    private int hoverBtn(double mx, double my) {
        for (int i = 0; i < NB; i++) if (Gfx.in(mx, my, bx(i), by(i), BW, BH)) return i;
        return -1;
    }

    public MenuScreen() {
        super("Cobbleverse", null);
    }

    @Override
    protected void build() {
        tl.tiles.clear();
        Screen self = this;
        tl.tiles.add(new TileLayout.Tile("Misiones", "Logros de la aventura", "gui/icon_quest", 32, null,
                () -> client.setScreen(new MissionsScreen(self))));
        tl.tiles.add(new TileLayout.Tile("Level Cap", "Jefes y nivel maximo", "gui/icon_vs", 32, null,
                () -> client.setScreen(new LevelCapScreen(self))));
        tl.tiles.add(new TileLayout.Tile("Items", "Objetos y recetas", "gui/icon_bag", 32, null,
                () -> client.setScreen(new ItemsScreen(self))));
        tl.tiles.add(new TileLayout.Tile("Pokémon", "Pokédex", "gui/icon_pokedex", 32, null,
                () -> client.setScreen(new PokedexScreen(self))));
        tl.tiles.add(new TileLayout.Tile("PokéRadar", "Pokébrújula: biomas y condiciones de aparición", "gui/icon_compass", 32, null,
                () -> client.setScreen(new PokeRadarScreen(self, 0))));
        tl.tiles.add(new TileLayout.Tile("Tipos", "Tabla de tipos", "gui/icon_types", 72, null,
                () -> client.setScreen(new TypesScreen(self))));
        tl.plain = true;
        logoW = Math.min(iw - 170, 190);
        logoH = logoW * 254 / 800;
        int top = iy + 2 + logoH + 6;
        int th = Math.min(76, (iy + ih - top) / 2 - 4);
        int tw = Math.min(90, (iw - 40) / 3);
        tl.layout(new int[] {3, 3}, ix, top, iw, iy + ih - top, tw, th, 10);
    }

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        Gfx.blit(c, "gui/logo", fx + (fw - logoW) / 2, iy + 2, logoW, logoH, 800, 254);
        tl.render(c, textRenderer, mx, my, delta);
        int hb = hoverBtn(mx, my);
        if (tl.hoveredIdx >= 0) hov(100 + tl.hoveredIdx);
        if (hb >= 0) hov(hb);
        for (int i = 0; i < NB; i++) {
            int x = bx(i);
            int y = by(i);
            c.drawTexture(Gfx.tex("gui/btns"), x, y, BW, BH, i * 38, 0, 38, 36, 190, 36);
            if (hb == i) c.fill(x, y, x + BW, y + BH, 0x33FFFFFF);
        }
        int un = MessageLog.totalUnread();
        if (un > 0) {
            String t = un > 9 ? "9+" : String.valueOf(un);
            int w = textRenderer.getWidth(t) + 6;
            c.getMatrices().push();
            c.getMatrices().translate(0, 0, 200);
            c.fill(bx(4) + BW - w + 2, by(4) - 3, bx(4) + BW + 2, by(4) + 7, 0xFFD83030);
            c.drawText(textRenderer, t, bx(4) + BW - w + 5, by(4) - 2, 0xFFFFFFFF, false);
            c.getMatrices().pop();
        }
    }

    @Override
    protected void overlay(DrawContext c, int mx, int my) {
        int hb = hoverBtn(mx, my);
        if (hb >= 0 && !animating()) {
            int un = hb == 4 ? MessageLog.totalUnread() : 0;
            java.util.List<net.minecraft.text.Text> tip = new java.util.ArrayList<>();
            tip.add(net.minecraft.text.Text.literal(BNAME[hb]).formatted(net.minecraft.util.Formatting.GOLD));
            tip.add(net.minecraft.text.Text.literal(BDESC[hb]).formatted(net.minecraft.util.Formatting.GRAY));
            if (un > 0) tip.add(net.minecraft.text.Text.literal(un + " mensaje(s) sin leer").formatted(net.minecraft.util.Formatting.RED));
            Gfx.tooltip(c, textRenderer, tip, null, mx, my, width, height);
            return;
        }
        TileLayout.Tile t = tl.hovered(mx, my);
        if (t != null && !animating()) {
            Gfx.tooltip(c, textRenderer, java.util.List.of(net.minecraft.text.Text.literal(t.name).formatted(net.minecraft.util.Formatting.GOLD), net.minecraft.text.Text.literal(t.desc).formatted(net.minecraft.util.Formatting.GRAY)), null, mx, my, width, height);
        }
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0) return false;
        int hb = hoverBtn(mx, my);
        if (hb >= 0) {
            playClick();
            Screen self = this;
            switch (hb) {
                case 0 -> client.setScreen(new InfoScreen(self));
                case 1 -> {
                    if (client.player != null) client.player.networkHandler.sendChatCommand("home");
                    client.setScreen(null);
                }
                case 2 -> client.setScreen(new CalcScreen(self));
                case 3 -> client.setScreen(new TournamentScreen(self));
                default -> client.setScreen(new MessagesScreen(self));
            }
            return true;
        }
        return tl.click(mx, my);
    }

    @Override
    public void close() {
        Sfx.close();
        client.setScreen(null);
    }

    @SuppressWarnings("unused")
    private static ItemStack none() {
        return ItemStack.EMPTY;
    }
}
