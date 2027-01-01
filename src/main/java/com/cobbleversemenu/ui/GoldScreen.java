package com.cobbleversemenu.ui;

import com.cobbleversemenu.CobbleverseMenuClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.sound.SoundEvents;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/** Base de todas las pantallas: marco dorado, animacion de entrada, boton de volver (moneda inferior). */
public abstract class GoldScreen extends Screen {
    protected final Screen parent;
    protected int fx, fy, fw, fh;      // marco
    protected int ix, iy, iw, ih;      // interior
    private long opened;
    private int backX, backY;
    private static final int BACK = 22;
    private int frameHover = -1;
    private int lastHover = -1;

    /** Marca el elemento bajo el cursor (id unico por pantalla): suena un toque al entrar en uno nuevo. */
    protected void hov(int id) {
        frameHover = id;
    }

    protected GoldScreen(String title, Screen parent) {
        super(Text.literal(title));
        this.parent = parent;
    }

    @Override
    protected void init() {
        opened = Util.getMeasuringTimeMs();
        fw = Math.min(width - 16, 400);
        fh = Math.min(height - 16, 250);
        fx = (width - fw) / 2;
        fy = (height - fh) / 2;
        ix = fx + Gfx.T + 2;
        iy = fy + Gfx.T + 2;
        iw = fw - 2 * (Gfx.T + 2);
        ih = fh - 2 * (Gfx.T + 2) - 8;
        backX = width / 2 - BACK / 2;
        backY = fy + fh - BACK / 2 - 2;
        build();
    }

    /** Crear widgets y calcular posiciones (ya estan definidos fx, fy, ix, ...). */
    protected void build() {}

    protected abstract void content(DrawContext c, int mx, int my, float delta);

    /** Dibujado encima de todo (tooltips). */
    protected void overlay(DrawContext c, int mx, int my) {}

    protected boolean onClick(double mx, double my, int button) {
        return false;
    }

    /** Si hay un campo de texto activo, la tecla K no debe cerrar el menu. */
    protected boolean typing() {
        return false;
    }

    protected float anim() {
        float t = (Util.getMeasuringTimeMs() - opened) / 180f;
        t = Math.max(0f, Math.min(1f, t));
        return 1f - (1f - t) * (1f - t);
    }

    protected boolean animating() {
        return Util.getMeasuringTimeMs() - opened < 200;
    }

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float delta) {
        // vacio a proposito: Screen.render() lo vuelve a llamar DESPUES del contenido y oscurecia todo
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        c.fill(0, 0, width, height, 0xB0000000);
        float a = anim();
        int dy = (int) ((1f - a) * 24);
        c.getMatrices().push();
        c.getMatrices().translate(0, dy, 0);
        Gfx.frame(c, fx, fy, fw, fh);
        c.enableScissor(ix, iy, ix + iw, iy + ih + 8);
        frameHover = -1;
        content(c, mx, my - dy, delta);
        c.disableScissor();
        if (frameHover != lastHover) {
            if (frameHover >= 0 && !animating()) Sfx.hover();
            lastHover = frameHover;
        }
        // moneda de volver
        boolean hov = Gfx.in(mx, my - dy, backX, backY, BACK, BACK);
        if (hov) frameHover = 9999;
        int s = hov ? BACK + 4 : BACK;
        int o = (BACK - s) / 2;
        Gfx.blit(c, "gui/icon_back", backX + o, backY + o, s, 16);
        c.getMatrices().pop();
        super.render(c, mx, my, delta);   // widgets
        overlay(c, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (animating()) return true;
        if (button == 0 && Gfx.in(mx, my, backX, backY, BACK, BACK)) {
            playClick();
            close();
            return true;
        }
        return onClick(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (super.keyPressed(key, scan, mods)) return true;
        if (!typing() && CobbleverseMenuClient.OPEN != null && CobbleverseMenuClient.OPEN.matchesKey(key, scan)) {
            client.setScreen(null);
            return true;
        }
        if (!typing() && key == GLFW.GLFW_KEY_BACKSPACE) {
            close();
            return true;
        }
        return false;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    public static void playClick() {
        Sfx.click();
    }
}
