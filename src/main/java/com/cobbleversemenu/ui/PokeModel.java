package com.cobbleversemenu.ui;

import com.cobbleversemenu.compat.CobblemonBridge;
import com.cobbleversemenu.data.Res;
import com.cobbleversemenu.data.Types;
import java.util.Set;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * Dibuja un Pokemon en un cuadrado: modelo 3D real de Cobblemon (con sus aspectos: shiny, Mega, variantes),
 * o un sprite opcional del resource pack, o un marcador de color si nada de eso esta disponible.
 */
public final class PokeModel {
    private PokeModel() {}

    public static void draw(DrawContext c, int dex, String type, int x, int y, int size, Set<String> aspects) {
        if (CobblemonBridge.drawModel(c, dex, aspects, x, y, size, size)) return;
        Identifier sp = Identifier.of(Res.NS, "textures/pokemon/" + dex + ".png");
        if (Res.exists(sp)) {
            c.drawTexture(sp, x, y, size, size, 0, 0, 96, 96, 96, 96);
            return;
        }
        int col = 0xFF000000 | Types.COLOR[Math.max(0, Types.index(type))];
        int m = size / 4;
        c.fill(x + m, y + m, x + size - m, y + size - m, col);
        c.drawBorder(x + m, y + m, size - 2 * m, size - 2 * m, Gfx.DK);
    }
}
