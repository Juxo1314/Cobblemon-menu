package com.cobbleversemenu.ui;

import com.cobbleversemenu.social.MessageLog;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

/** Mensajes: jugadores conectados a la izquierda, conversacion a la derecha. Usa el comando vanilla /msg. */
public class MessagesScreen extends GoldScreen {
    private TextFieldWidget input;
    private final List<String> names = new ArrayList<>();
    private final TreeSet<String> online = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private String sel;
    private int listScroll;
    private int lx, lw, rx, rw, top, bottom;
    private static final int RH = 14;
    private static final int SEND_W = 46;

    public MessagesScreen(Screen parent) {
        super("Mensajes", parent);
    }

    @Override
    protected void build() {
        lw = Math.min(120, iw / 3);
        lx = ix + 4;
        rx = lx + lw + 6;
        rw = ix + iw - 4 - rx;
        top = iy + 18;
        bottom = iy + ih - 22;
        input = new TextFieldWidget(textRenderer, rx, iy + ih - 18, rw - SEND_W - 4, 16, Text.literal("Mensaje"));
        input.setPlaceholder(Text.literal("Escribe un mensaje..."));
        input.setMaxLength(200);
        addDrawableChild(input);
    }

    @Override
    protected boolean typing() {
        return input != null && input.isFocused();
    }

    private void refreshNames() {
        online.clear();
        String me = client.player != null ? client.player.getGameProfile().getName() : "";
        if (client.getNetworkHandler() != null) {
            Collection<PlayerListEntry> list = client.getNetworkHandler().getPlayerList();
            for (PlayerListEntry e : list) {
                String n = e.getProfile().getName();
                if (!n.equalsIgnoreCase(me)) online.add(n);
            }
        }
        names.clear();
        names.addAll(online);
        for (String n : MessageLog.contacts()) if (!online.contains(n) && !names.contains(n)) names.add(n);
    }

    private void send() {
        if (sel == null || input.getText().isBlank() || client.player == null) return;
        client.player.networkHandler.sendChatCommand("msg " + sel + " " + input.getText().trim());
        input.setText("");
    }

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        refreshNames();
        if (sel != null) MessageLog.markRead(sel);
        Gfx.centeredShadow(c, textRenderer, "Jugadores (" + online.size() + ")", lx + lw / 2, iy + 5, 0xFFFFE9A0);
        c.fill(lx, top, lx + lw, iy + ih - 2, 0x55000000);
        int vis = Math.max(1, (iy + ih - 2 - top) / RH);
        listScroll = Math.max(0, Math.min(listScroll, Math.max(0, names.size() - vis)));
        if (names.isEmpty()) {
            c.drawText(textRenderer, "Nadie más conectado", lx + 4, top + 4, 0xFFAAAAAA, false);
        }
        for (int i = 0; i < vis && i + listScroll < names.size(); i++) {
            String n = names.get(i + listScroll);
            int y = top + i * RH;
            boolean h = Gfx.in(mx, my, lx, y, lw, RH);
            if (h) hov(i);
            boolean s = n.equals(sel);
            if (s || h) c.fill(lx, y, lx + lw, y + RH, s ? 0xFF8A6A1A : 0xFF4A3A10);
            boolean on = online.contains(n);
            c.fill(lx + 3, y + 5, lx + 7, y + 9, on ? 0xFF4CE060 : 0xFF777777);
            c.drawText(textRenderer, textRenderer.trimToWidth(n, lw - 34), lx + 11, y + 3, on ? 0xFFFFFFFF : 0xFF999999, false);
            int u = MessageLog.unread(n);
            if (u > 0) {
                String t = String.valueOf(u);
                int bw = textRenderer.getWidth(t) + 6;
                c.fill(lx + lw - bw - 3, y + 2, lx + lw - 3, y + RH - 2, 0xFFD83030);
                c.drawText(textRenderer, t, lx + lw - bw, y + 3, 0xFFFFFFFF, false);
            }
        }

        // conversacion
        c.fill(rx, top, rx + rw, bottom, 0x55000000);
        if (sel == null) {
            Gfx.centered(c, textRenderer, "Elige un jugador de la lista", rx + rw / 2, top + (bottom - top) / 2 - 4, 0xFFFFE9A0);
        } else {
            Gfx.centeredShadow(c, textRenderer, "Chat con " + sel, rx + rw / 2, iy + 5, 0xFFFFE9A0);
            List<Text> rows = new ArrayList<>();
            for (MessageLog.Line l : MessageLog.lines(sel)) {
                String who = l.mine() ? "Tú: " : sel + ": ";
                boolean first = true;
                for (Text w : com.cobbleversemenu.data.Res.wrap(textRenderer, who + l.text(), rw - 10, l.mine() ? Formatting.AQUA : Formatting.WHITE)) {
                    rows.add(first ? w : Text.literal("  ").append(w));
                    first = false;
                }
            }
            int visR = Math.max(1, (bottom - top - 4) / 10);
            int start = Math.max(0, rows.size() - visR);
            for (int i = start; i < rows.size(); i++) {
                c.drawText(textRenderer, rows.get(i), rx + 4, top + 3 + (i - start) * 10, 0xFFFFFFFF, false);
            }
            if (rows.isEmpty()) c.drawText(textRenderer, "Aún no hay mensajes.", rx + 4, top + 4, 0xFFAAAAAA, false);
        }
        // boton enviar
        int sx = rx + rw - SEND_W;
        boolean hs = Gfx.in(mx, my, sx, iy + ih - 18, SEND_W, 16);
        Gfx.slot(c, sx, iy + ih - 18, SEND_W, 16, hs);
        Gfx.centered(c, textRenderer, "Enviar", sx + SEND_W / 2, iy + ih - 14, 0xFFFFE9A0);
        input.setEditable(sel != null);
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0) return false;
        int vis = Math.max(1, (iy + ih - 2 - top) / RH);
        for (int i = 0; i < vis && i + listScroll < names.size(); i++) {
            if (Gfx.in(mx, my, lx, top + i * RH, lw, RH)) {
                playClick();
                sel = names.get(i + listScroll);
                MessageLog.markRead(sel);
                return true;
            }
        }
        if (Gfx.in(mx, my, rx + rw - SEND_W, iy + ih - 18, SEND_W, 16)) {
            playClick();
            send();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && input.isFocused()) {
            send();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        listScroll -= (int) Math.signum(v);
        return true;
    }
}
