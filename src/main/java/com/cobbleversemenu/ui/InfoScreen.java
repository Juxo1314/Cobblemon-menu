package com.cobbleversemenu.ui;

import com.cobbleversemenu.data.Res;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Informacion: guias del mod y de la trama del evento. Se edita en assets/cobbleverse_menu/menu/info.json */
public class InfoScreen extends GoldScreen {
    private record Section(String title, String text) {}

    private final List<Section> sections = new ArrayList<>();
    private int sel;
    private int scroll;
    private int lw, rx, rw, top;
    private List<Text> lines = List.of();
    private static final int RH = 15;

    public InfoScreen(Screen parent) {
        super("Información", parent);
    }

    @Override
    protected void build() {
        sections.clear();
        JsonObject o = Res.json("menu/info.json");
        if (o != null && o.has("sections")) {
            JsonArray a = o.getAsJsonArray("sections");
            for (JsonElement e : a) {
                JsonObject s = e.getAsJsonObject();
                sections.add(new Section(s.get("title").getAsString(), s.get("text").getAsString()));
            }
        }
        lw = Math.min(120, iw / 3);
        rx = ix + 4 + lw + 8;
        rw = ix + iw - 4 - rx;
        top = iy + 6;
        pick(Math.min(sel, Math.max(0, sections.size() - 1)));
    }

    private void pick(int i) {
        sel = i;
        scroll = 0;
        lines = new ArrayList<>();
        if (sections.isEmpty()) return;
        for (String para : sections.get(i).text().split("\n")) {
            if (para.isEmpty()) {
                lines.add(Text.literal(" "));
                continue;
            }
            lines.addAll(Res.wrap(textRenderer, para, rw - 10, Formatting.WHITE));
        }
    }

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        if (sections.isEmpty()) {
            Gfx.centered(c, textRenderer, "No hay información cargada (menu/info.json).", fx + fw / 2, iy + ih / 2, 0xFFFFFFFF);
            return;
        }
        c.fill(ix + 4, top, ix + 4 + lw, iy + ih - 2, 0x55000000);
        for (int i = 0; i < sections.size(); i++) {
            int y = top + 2 + i * RH;
            if (y + RH > iy + ih) break;
            boolean h = Gfx.in(mx, my, ix + 4, y, lw, RH);
            if (h) hov(i);
            if (i == sel || h) c.fill(ix + 4, y, ix + 4 + lw, y + RH, i == sel ? 0xFF8A6A1A : 0xFF4A3A10);
            c.drawText(textRenderer, textRenderer.trimToWidth(sections.get(i).title(), lw - 8), ix + 8, y + 4, 0xFFFFFFFF, false);
        }
        c.fill(rx, top, rx + rw, iy + ih - 2, 0x55000000);
        Gfx.centeredShadow(c, textRenderer, sections.get(sel).title(), rx + rw / 2, top + 4, 0xFFFFE9A0);
        int ty = top + 18;
        int vis = Math.max(1, (iy + ih - 6 - ty) / 10);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, lines.size() - vis)));
        for (int i = 0; i < vis && i + scroll < lines.size(); i++) {
            c.drawText(textRenderer, lines.get(i + scroll), rx + 5, ty + i * 10, 0xFFFFFFFF, false);
        }
        if (lines.size() > vis) {
            int bh = Math.max(10, (iy + ih - 6 - ty) * vis / lines.size());
            int by = ty + (iy + ih - 6 - ty - bh) * scroll / Math.max(1, lines.size() - vis);
            c.fill(rx + rw - 4, by, rx + rw - 1, by + bh, Gfx.GOLD);
        }
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0) return false;
        for (int i = 0; i < sections.size(); i++) {
            if (Gfx.in(mx, my, ix + 4, top + 2 + i * RH, lw, RH)) {
                playClick();
                pick(i);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll -= (int) Math.signum(v) * 2;
        return true;
    }
}
