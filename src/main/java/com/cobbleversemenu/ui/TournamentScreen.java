package com.cobbleversemenu.ui;

import com.cobbleversemenu.tournament.TournamentClient;
import com.cobbleversemenu.tournament.TournamentClient.M;
import com.cobbleversemenu.tournament.TournamentClient.Model;
import com.cobbleversemenu.data.Res;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

/** Torneo Pokemon: inscripcion y cuadro de eliminacion (se mueve arrastrando o con la rueda del raton). */
public class TournamentScreen extends GoldScreen {
    private int scrollX, scrollY;
    private boolean dragging;
    private long opened;

    public TournamentScreen(Screen parent) {
        super("Torneo Pokémon", parent);
    }

    @Override
    protected void build() {
        opened = Util.getMeasuringTimeMs();
        TournamentClient.request("state");
    }

    private boolean showBracket, autoEnter;

    private int bodyTop() {
        return iy + 24;
    }

    private boolean inCanvas(double mx, double my) {
        return Gfx.in(mx, my, ix + 4, bodyTop(), iw - 8, ih - 28);
    }

    // ---------- geometria del cuadro (simetrico: mitad izquierda, mitad derecha y final al centro) ----------

    private static final int BW = 92;      // ancho de cada placa
    private static final int PH = 14;      // alto de una placa de jugador
    private static final int MH = 2 * PH + 2;
    private static final int ROW = 38;
    private static final int GAP = 22;
    private static final int COL = BW + GAP;
    private static final int SL = 6;       // inclinacion de la placa
    private static final int TOP = 30;

    private static String roundName(Model m, int r) {
        return switch (m.rounds.get(r).size()) {
            case 1 -> "Final";
            case 2 -> "Semifinales";
            case 4 -> "Cuartos";
            case 8 -> "Octavos";
            default -> "Ronda de " + (m.rounds.get(r).size() * 2);
        };
    }

    private int contentW(Model m) {
        return (2 * m.rounds.size() - 1) * COL - GAP;
    }

    private int contentH(Model m) {
        return TOP + (m.rounds.get(0).size() / 2) * ROW;
    }

    /** {x, y, espejo(0/1)} de un combate, relativo al origen del lienzo. */
    private int[] pos(Model m, int r, int k) {
        int rr = m.rounds.size();
        if (r == rr - 1) return new int[] {(rr - 1) * COL, TOP + yOf(rr - 2, 0), 0};
        int half = m.rounds.get(r).size() / 2;
        boolean mir = k >= half;
        int kk = mir ? k - half : k;
        int col = mir ? 2 * (rr - 1) - r : r;
        return new int[] {col * COL, TOP + yOf(r, kk), mir ? 1 : 0};
    }

    private static int yOf(int level, int k) {
        double span = 1 << level;
        return (int) ((k * span + (span - 1) / 2.0) * ROW);
    }

    // ---------- dibujo ----------

    private String yourPlace(Model m) {
        for (int r = 0; r < m.rounds.size(); r++) {
            for (int k = 0; k < m.rounds.get(r).size(); k++) {
                M mm = m.rounds.get(r).get(k);
                if (mm.a().equals(m.youId) || mm.b().equals(m.youId)) return roundName(m, r) + " · combate " + (k + 1);
            }
        }
        return "";
    }

    private boolean open(Model m) {
        return !m.phase.equals("RUNNING") && !m.phase.equals("FINISHED");
    }

    private int mainBtnX() {
        return fx + fw / 2 - 55;
    }

    private int mainBtnY() {
        return iy + ih / 2 + 2;
    }

    private String mainLabel(Model m) {
        if (!open(m)) return "Ver cuadro";
        return m.registered ? "Retirarme" : "Inscribirse";
    }

    private boolean mainEnabled(Model m) {
        return !open(m) || m.registered || m.canJoin;
    }

    @Override
    protected void content(DrawContext c, int mx, int my, float delta) {
        Model m = TournamentClient.model;
        if (m == null) {
            Gfx.centeredShadow(c, textRenderer, "Torneo Pokémon", fx + fw / 2, iy + 4, 0xFFFFE9A0);
            String msg = !TournamentClient.serverHasMod()
                    ? "Este servidor no tiene el mod instalado: el torneo no está disponible."
                    : (Util.getMeasuringTimeMs() - opened > 2500 ? "No se recibió respuesta del servidor." : "Cargando torneo...");
            Gfx.centered(c, textRenderer, msg, fx + fw / 2, iy + ih / 2, 0xFFFFFFFF);
            return;
        }
        if (autoEnter && m.registered) {
            showBracket = true;
            autoEnter = false;
            scrollX = 0;
            scrollY = 0;
        }
        if (showBracket) {
            Gfx.centeredShadow(c, textRenderer, "Torneo Pokémon", fx + fw / 2, iy + 3, 0xFFFFE9A0);
            String st = switch (m.phase) {
                case "RUNNING" -> "En curso · " + m.players.size() + " jugadores";
                case "FINISHED" -> "Campeón: " + m.name(m.champion);
                default -> "Previa · " + m.players.size() + " / " + m.max + " inscritos";
            };
            String pl = m.registered ? yourPlace(m) : "";
            if (!pl.isEmpty()) st += " · Tu lugar: " + pl;
            Gfx.centered(c, textRenderer, Gfx.ellipsis(textRenderer, st, iw - 20), fx + fw / 2, iy + 13, m.registered ? 0xFF7FFFF0 : 0xFFFFFFFF);
            if (m.rounds.isEmpty()) {
                Gfx.panel(c, ix + 4, bodyTop(), iw - 8, ih - 28);
                Gfx.centered(c, textRenderer, "Aún no hay suficientes inscritos para formar el cuadro.", fx + fw / 2, bodyTop() + (ih - 28) / 2, 0xFFBBBBBB);
            } else {
                drawBracket(c, m, mx, my);
            }
            return;
        }
        // ---- pantalla principal ----
        float sc = Math.min(3f, (iw - 30) / (float) textRenderer.getWidth("Torneo Pokémon"));
        c.getMatrices().push();
        c.getMatrices().translate(fx + fw / 2f, iy + ih / 4f, 0);
        c.getMatrices().scale(sc, sc, 1f);
        String big = "Torneo Pokémon";
        c.drawText(textRenderer, big, -textRenderer.getWidth(big) / 2, -4, 0xFFFFE9A0, true);
        c.getMatrices().pop();
        String status = switch (m.phase) {
            case "RUNNING" -> "Torneo en curso · " + m.players.size() + " jugadores";
            case "FINISHED" -> "Campeón: " + m.name(m.champion);
            default -> m.players.size() + " / " + m.max + " inscritos";
        };
        Gfx.centered(c, textRenderer, status, fx + fw / 2, iy + ih / 2 - 16, 0xFFFFFFFF);
        // boton principal
        boolean on = mainEnabled(m);
        int bx = mainBtnX();
        int by = mainBtnY();
        boolean h = on && Gfx.in(mx, my, bx, by, 110, 20);
        if (h) hov(1);
        c.fill(bx, by, bx + 110, by + 20, on ? (h ? 0xFFC99A1C : 0xFF8A6A12) : 0xFF3A3A3A);
        c.drawBorder(bx, by, 110, 20, on ? Gfx.GOLD : 0xFF666666);
        String lbl = mainLabel(m);
        c.drawText(textRenderer, lbl, bx + (110 - textRenderer.getWidth(lbl)) / 2, by + 6, on ? 0xFFFFFFFF : 0xFF999999, false);
        int ty = by + 28;
        if (open(m)) {
            if (m.registered) {
                String pl = yourPlace(m);
                Gfx.centered(c, textRenderer, "Estás inscrito" + (pl.isEmpty() ? "" : " · Tu lugar: " + pl), fx + fw / 2, ty, 0xFF7FFFF0);
            } else if (!m.canJoin && !m.reason.isEmpty()) {
                for (Text t : Res.wrap(textRenderer, m.reason, iw - 40, Formatting.RED)) {
                    c.drawText(textRenderer, t, fx + fw / 2 - textRenderer.getWidth(t) / 2, ty, 0xFFFF8080, false);
                    ty += 10;
                }
            }
        }
        // boton superior izquierdo
        String tl = open(m) ? "Previa" : "Cuadro";
        int tw = textRenderer.getWidth(tl) + 14;
        boolean th = Gfx.in(mx, my, ix + 4, iy + 2, tw, 15);
        if (th) hov(2);
        c.fill(ix + 4, iy + 2, ix + 4 + tw, iy + 17, th ? 0xFFC99A1C : 0xFF8A6A12);
        c.drawBorder(ix + 4, iy + 2, tw, 15, Gfx.GOLD);
        c.drawText(textRenderer, tl, ix + 11, iy + 6, 0xFFFFFFFF, false);
    }

    private void clampScroll(Model m) {
        int vw = iw - 8;
        int vh = ih - 28;
        scrollX = Math.max(0, Math.min(scrollX, Math.max(0, contentW(m) + 8 - vw)));
        scrollY = Math.max(0, Math.min(scrollY, Math.max(0, contentH(m) + 8 - vh)));
    }

    private static Identifier skinOf(String id) {
        try {
            UUID u = UUID.fromString(id);
            var h = MinecraftClient.getInstance().getNetworkHandler();
            net.minecraft.client.network.PlayerListEntry e = h == null ? null : h.getPlayerListEntry(u);
            return (e != null ? e.getSkinTextures() : DefaultSkinHelper.getSkinTextures(u)).texture();
        } catch (Throwable t) {
            return null;
        }
    }

    private void face(DrawContext c, String id, int x, int y) {
        Identifier tex = id.isEmpty() ? null : skinOf(id);
        if (tex == null) {
            c.fill(x, y, x + 10, y + 10, 0xFF0A1530);
            c.drawBorder(x, y, 10, 10, 0xFF3A4A70);
            return;
        }
        c.drawTexture(tex, x, y, 10, 10, 8, 8, 8, 8, 64, 64);
        c.drawTexture(tex, x, y, 10, 10, 40, 8, 8, 8, 64, 64);
        c.drawBorder(x - 1, y - 1, 12, 12, 0xFF0A1530);
    }

    /** Placa inclinada de un jugador (forma de paralelogramo con filo dorado). */
    private void plate(DrawContext c, Model m, String id, String win, int x, int y, boolean mir, boolean ready, long t) {
        boolean empty = id.isEmpty();
        boolean won = !empty && win.equals(id);
        boolean lost = !empty && !win.isEmpty() && !won;
        boolean you = !empty && id.equals(m.youId);
        int fill = empty ? 0xFF0F2347 : won ? 0xFF8A6A12 : lost ? 0xFF16264A : you ? 0xFF1B7F88 : 0xFF1B4A9C;
        int accent = empty ? 0xFF5A4A18 : ready ? (((t / 450) % 2 == 0) ? 0xFFFFE9A0 : 0xFFE8B730) : won ? 0xFFFFE9A0 : Gfx.GOLD;
        for (int j = 0; j < PH; j++) {
            int lean = SL * (PH - 1 - j) / (PH - 1);
            int st = mir ? x + SL - lean : x + lean;
            int en = st + BW - SL;
            c.fill(st, y + j, en, y + j + 1, j < 2 ? accent : fill);
            if (mir) c.fill(en - 2, y + j, en, y + j + 1, accent);
            else c.fill(st, y + j, st + 2, y + j + 1, accent);
            if (j >= PH - 1) c.fill(st, y + j, en, y + j + 1, 0xFF0A1530);
        }
        int fx0 = mir ? x + BW - SL / 2 - 14 : x + SL / 2 + 4;
        face(c, id, fx0, y + 2);
        String name = empty ? "· · ·" : m.name(id);
        int col = empty ? 0xFF667799 : won ? 0xFFFFFFFF : lost ? 0xFF7F8AA8 : 0xFFFFFFFF;
        int tw = BW - SL - 24;
        String nm = Gfx.ellipsis(textRenderer, name, tw);
        int tx = mir ? fx0 - 4 - textRenderer.getWidth(nm) : fx0 + 14;
        c.drawText(textRenderer, nm, tx, y + 3, col, false);
        if (won) Gfx.check(c, mir ? x + SL + 2 : x + BW - SL - 10, y + 4, 0xFFFFE9A0);
    }

    private void trophy(DrawContext c, int x, int y) {
        int g = 0xFFFFD24A;
        int d = 0xFFC99A1C;
        c.fill(x + 3, y, x + 11, y + 6, g);
        c.fill(x + 8, y, x + 11, y + 6, d);
        c.fill(x + 4, y + 6, x + 10, y + 8, g);
        c.fill(x + 7, y + 6, x + 10, y + 8, d);
        c.fill(x, y + 1, x + 3, y + 2, g);
        c.fill(x, y + 2, x + 1, y + 4, g);
        c.fill(x, y + 4, x + 4, y + 5, g);
        c.fill(x + 11, y + 1, x + 14, y + 2, d);
        c.fill(x + 13, y + 2, x + 14, y + 4, d);
        c.fill(x + 10, y + 4, x + 14, y + 5, d);
        c.fill(x + 6, y + 8, x + 8, y + 11, g);
        c.fill(x + 4, y + 11, x + 10, y + 13, d);
        c.fill(x + 5, y + 1, x + 6, y + 5, 0xFFFFF3C4);
    }

    private void drawBracket(DrawContext c, Model m, int mx, int my) {
        Gfx.panel(c, ix + 4, bodyTop(), iw - 8, ih - 28);
        clampScroll(m);
        int vw = iw - 8;
        int vh = ih - 28;
        int cw = contentW(m);
        int ch = contentH(m);
        int ox = ix + 8 + Math.max(0, (vw - 8 - cw) / 2) - scrollX;
        int oy = bodyTop() + 4 + Math.max(0, (vh - 8 - ch) / 2) - scrollY;
        c.enableScissor(ix + 5, bodyTop() + 1, ix + iw - 5, bodyTop() + ih - 29);
        long t = Util.getMeasuringTimeMs();
        int R = m.rounds.size();
        // conectores
        int line = 0xFFB89A2C;
        for (int r = 1; r < R; r++) {
            for (int k = 0; k < m.rounds.get(r).size(); k++) {
                M mm = m.rounds.get(r).get(k);
                int[] tp = pos(m, r, k);
                for (int side = 0; side < 2; side++) {
                    int src = side == 0 ? mm.sa() : mm.sb();
                    if (src < 0) continue;
                    int[] sp = pos(m, r - 1, src);
                    boolean left = sp[2] == 0;
                    int sx = ox + sp[0] + (left ? BW : 0);
                    int tx = ox + tp[0] + (left ? 0 : BW);
                    int sy = oy + sp[1] + MH / 2;
                    int ty = oy + tp[1] + (side == 0 ? PH / 2 : PH + 2 + PH / 2);
                    int mid = (sx + tx) / 2;
                    c.fill(Math.min(sx, mid), sy, Math.max(sx, mid) + 1, sy + 1, line);
                    c.fill(mid, Math.min(sy, ty), mid + 1, Math.max(sy, ty) + 1, line);
                    c.fill(Math.min(mid, tx), ty, Math.max(mid, tx) + 1, ty + 1, line);
                }
            }
        }
        // nombres de ronda, trofeo y placas
        for (int r = 0; r < R; r++) {
            String rn = roundName(m, r);
            int[] first = pos(m, r, 0);
            c.drawText(textRenderer, rn, ox + first[0] + (BW - textRenderer.getWidth(rn)) / 2, oy + 17, 0xFFFFE9A0, false);
            if (r < R - 1) {
                int[] last = pos(m, r, m.rounds.get(r).size() - 1);
                c.drawText(textRenderer, rn, ox + last[0] + (BW - textRenderer.getWidth(rn)) / 2, oy + 17, 0xFFFFE9A0, false);
            }
        }
        int[] fp = pos(m, R - 1, 0);
        trophy(c, ox + fp[0] + BW / 2 - 7, oy + 1);
        for (int r = 0; r < R; r++) {
            for (int k = 0; k < m.rounds.get(r).size(); k++) {
                M mm = m.rounds.get(r).get(k);
                int[] p = pos(m, r, k);
                boolean ready = !m.phase.equals("REGISTRATION") && !mm.a().isEmpty() && !mm.b().isEmpty() && mm.w().isEmpty();
                boolean mir = p[2] == 1;
                plate(c, m, mm.a(), mm.w(), ox + p[0], oy + p[1], mir, ready, t);
                plate(c, m, mm.b(), mm.w(), ox + p[0], oy + p[1] + PH + 2, mir, ready, t);
            }
        }
        c.disableScissor();
        if (cw + 8 > vw || ch + 8 > vh) {
            String hint = "Arrastra para mover";
            c.drawText(textRenderer, hint, ix + iw - 8 - textRenderer.getWidth(hint), bodyTop() + ih - 38, 0x88FFFFFF, false);
        }
    }

    // ---------- entrada ----------

    @Override
    protected void overlay(DrawContext c, int mx, int my) {
        Model m = TournamentClient.model;
        if (m == null || animating() || showBracket) return;
        if (open(m) && !m.registered && !m.canJoin && !m.reason.isEmpty() && Gfx.in(mx, my, mainBtnX(), mainBtnY(), 110, 20)) {
            Gfx.tooltip(c, textRenderer, List.of(Text.literal("No puedes inscribirte").formatted(Formatting.RED), Text.literal(m.reason).formatted(Formatting.GRAY)), null, mx, my, width, height);
        }
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        Model m = TournamentClient.model;
        if (m == null || button != 0) return false;
        if (showBracket) {
            if (inCanvas(mx, my)) dragging = true;
            return true;
        }
        int tw = textRenderer.getWidth(open(m) ? "Previa" : "Cuadro") + 14;
        if (Gfx.in(mx, my, ix + 4, iy + 2, tw, 15)) {
            playClick();
            showBracket = true;
            scrollX = 0;
            scrollY = 0;
            return true;
        }
        if (Gfx.in(mx, my, mainBtnX(), mainBtnY(), 110, 20) && mainEnabled(m)) {
            playClick();
            if (!open(m)) {
                showBracket = true;
            } else if (m.registered) {
                TournamentClient.request("leave");
            } else {
                autoEnter = true;
                TournamentClient.request("join");
            }
            return true;
        }
        return false;
    }

    @Override
    public void close() {
        if (showBracket) {
            showBracket = false;
            return;
        }
        super.close();
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        Model m = TournamentClient.model;
        if (dragging && button == 0 && m != null) {
            scrollX -= (int) dx;
            scrollY -= (int) dy;
            clampScroll(m);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        Model m = TournamentClient.model;
        if (m != null && showBracket && inCanvas(mx, my)) {
            if (net.minecraft.client.gui.screen.Screen.hasShiftDown()) scrollX -= (int) (v * 20);
            else scrollY -= (int) (v * 20);
            clampScroll(m);
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }
}
