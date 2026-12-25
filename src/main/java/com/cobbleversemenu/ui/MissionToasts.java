package com.cobbleversemenu.ui;

import com.cobbleversemenu.data.Res;
import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.AdvancementProgress;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Util;

/**
 * Aviso estilo logro de Minecraft (con el aspecto dorado/azul del menu) al completar una mision:
 * se detecta cuando un logro del datapack pasa a completado mientras se juega.
 */
public final class MissionToasts {
    private record Toast(String title, ItemStack icon) {}

    private static final ArrayDeque<Toast> QUEUE = new ArrayDeque<>();
    private static Map<String, String> known;     // titulo normalizado -> titulo original (ya completados)
    private static int ticks;
    private static Toast cur;
    private static long start;

    private static final int W = 200;
    private static final int H = 48;
    private static final int IN = 350, STAY = 4200, OUT = 350;

    private MissionToasts() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(MissionToasts::tick);
        HudRenderCallback.EVENT.register((c, tc) -> render(c));
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(
                net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("avisomision")
                        .executes(ctx -> {
                            preview("Derrota al Lider Brock");
                            return 1;
                        })
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("nombre", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    preview(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "nombre"));
                                    return 1;
                                }))));
    }

    /** Pone en cola un aviso de prueba (comando /avisomision). */
    public static void preview(String title) {
        QUEUE.add(new Toast(title, MissionsScreen.logoStack(title)));
    }

    private static Map<String, String> read(MinecraftClient mc) {
        Map<String, String> out = new HashMap<>();
        try {
            Object mgr = mc.player.networkHandler.getAdvancementHandler();
            for (Field f : mgr.getClass().getDeclaredFields()) {
                if (!Map.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                if (!(f.get(mgr) instanceof Map<?, ?> map)) continue;
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    if (!(e.getKey() instanceof AdvancementEntry adv) || !(e.getValue() instanceof AdvancementProgress pr)) continue;
                    if (!adv.id().getNamespace().equals(Res.NS) || !pr.isDone()) continue;
                    var d = adv.value().display();
                    if (d.isPresent()) {
                        String t = d.get().getTitle().getString();
                        out.put(Res.norm(t).trim(), t);
                    }
                }
            }
        } catch (Throwable t) {
            return null;
        }
        return out;
    }

    private static void tick(MinecraftClient mc) {
        if (mc.player == null) {
            known = null;
            ticks = 0;
            QUEUE.clear();
            cur = null;
            return;
        }
        ticks++;
        if (ticks < 200 || ticks % 20 != 0) return;   // espera a que el servidor envie los logros al entrar
        Map<String, String> now = read(mc);
        if (now == null) return;
        if (known == null) {
            known = now;
            return;
        }
        for (Map.Entry<String, String> e : now.entrySet()) {
            if (!known.containsKey(e.getKey())) QUEUE.add(new Toast(e.getValue(), MissionsScreen.logoStack(e.getValue())));
        }
        known = now;
    }

    private static void render(DrawContext c) {
        long t = Util.getMeasuringTimeMs();
        if (cur == null) {
            cur = QUEUE.poll();
            if (cur == null) return;
            start = t;
            try {
                MinecraftClient.getInstance().getSoundManager().play(
                        net.minecraft.client.sound.PositionedSoundInstance.master(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f));
            } catch (Throwable ignored) {
                // sin sonido
            }
        }
        long age = t - start;
        if (age > IN + STAY + OUT) {
            cur = null;
            return;
        }
        float slide = age < IN ? age / (float) IN : age > IN + STAY ? 1f - (age - IN - STAY) / (float) OUT : 1f;
        slide = slide * slide * (3 - 2 * slide);
        MinecraftClient mc = MinecraftClient.getInstance();
        int sw = mc.getWindow().getScaledWidth();
        int x = sw - (int) ((W + 6) * slide);
        int y = 6;
        net.minecraft.client.font.TextRenderer tr = mc.textRenderer;
        c.getMatrices().push();
        c.getMatrices().translate(0, 0, 400);
        // marco del menu (la textura del marco, reducida a la mitad)
        c.getMatrices().push();
        c.getMatrices().translate(x, y, 0);
        c.getMatrices().scale(0.5f, 0.5f, 1f);
        Gfx.frame(c, 0, 0, W * 2, H * 2);
        c.getMatrices().pop();
        c.fill(x + 13, y + 12, x + 35, y + 34, 0xFF0B1B38);
        c.drawBorder(x + 13, y + 12, 22, 22, Gfx.GOLD);
        c.drawItem(cur.icon(), x + 16, y + 15);
        int tx = x + 44;
        c.drawText(tr, "MISIÓN", tx, y + 9, 0xFFFFE9A0, true);
        c.drawText(tr, Gfx.ellipsis(tr, cur.title(), W - 62), tx, y + 20, 0xFFFFFFFF, true);
        Gfx.check(c, tx, y + 32, 0xFF7CFF7C);
        c.drawText(tr, "Completado", tx + 10, y + 31, 0xFF7CFF7C, true);
        Gfx.shine(c, x + 9, y + 6, W - 18, H - 12, -start + 300, 1600);
        c.getMatrices().pop();
    }
}
