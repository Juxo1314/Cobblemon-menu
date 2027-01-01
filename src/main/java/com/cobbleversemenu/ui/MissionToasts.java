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
        HudRenderCallback.EVENT.register((c, tc) -> renderZone(c));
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
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(
                net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("progresoelabora")
                        .executes(ctx -> {
                            say(MissionEval.debugCraft());
                            return 1;
                        })));
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(
                net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("buscaritem")
                        .executes(ctx -> {
                            MissionEval.setOf("");
                            say("Ids de misiones sin objeto en el juego (" + MissionEval.UNRESOLVED.size() + "): " + MissionEval.UNRESOLVED);
                            return 1;
                        })
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("texto", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    String q = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "texto").toLowerCase();
                                    java.util.List<String> r = new java.util.ArrayList<>();
                                    for (var id : net.minecraft.registry.Registries.ITEM.getIds()) if (id.toString().contains(q)) r.add(id.toString());
                                    say("Objetos con '" + q + "' (" + r.size() + "): " + (r.size() > 40 ? r.subList(0, 40) + " ..." : r));
                                    return 1;
                                }))));
    }

    /** Signo de exclamacion junto a la hotbar: verde (cerca), amarillo (acercandote), rojo (muy cerca de una zona arqueologica). */
    private static void renderZone(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        int d = com.cobbleversemenu.captures.CaptureClient.counts.getOrDefault("zone_dist", -1);
        if (d < 0) return;
        int col = d > 48 ? 0xFF55FF55 : d > 20 ? 0xFFFFD83A : 0xFFFF4040;
        float pulse = d <= 20 ? 1f + 0.12f * (float) Math.sin(Util.getMeasuringTimeMs() / 120.0) : 1f;
        int x = c.getScaledWindowWidth() / 2 + 91 + 12;
        int y = c.getScaledWindowHeight() - 24;
        var m = c.getMatrices();
        m.push();
        m.translate(x, y, 0);
        m.scale(2f * pulse, 2f * pulse, 1f);
        c.drawText(mc.textRenderer, "!", 0, 0, col, true);
        m.pop();
    }

    private static void say(String msg) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) mc.player.sendMessage(net.minecraft.text.Text.literal(msg), false);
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
                    if (!pr.isDone()) continue;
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

    private static final java.util.Set<String> ANNOUNCED = new java.util.HashSet<>();
    private static boolean baseline;

    private static void tick(MinecraftClient mc) {
        if (mc.player == null) {
            baseline = false;
            ANNOUNCED.clear();
            ticks = 0;
            QUEUE.clear();
            cur = null;
            return;
        }
        ticks++;
        if (ticks % 100 == 0 && mc.getNetworkHandler() != null) {
            try {
                mc.getNetworkHandler().sendPacket(new net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket(net.minecraft.network.packet.c2s.play.ClientStatusC2SPacket.Mode.REQUEST_STATS));
            } catch (Throwable ignored) {
                // sin estadisticas
            }
        }
        if (ticks >= 100 && ticks % 10 == 0) MissionEval.trackCrafts(mc);
        if (ticks < 200 || ticks % 40 != 0) return;   // espera a que lleguen logros y capturas al entrar
        try {
            Map<String, String> adv = read(mc);
            if (adv == null) adv = Map.of();
            Map<net.minecraft.item.Item, Integer> inv = MissionEval.inventory(mc);
            java.util.Set<String> boss = com.cobbleversemenu.compat.RctBridge.defeated();
            java.util.List<com.cobbleversemenu.data.Bosses.Boss> bosses = com.cobbleversemenu.data.Bosses.all();
            int nBoss = 0;
            for (MissionEval.Def d : MissionEval.all()) if (d.bossIdx() >= 0) nBoss++;
            int fresh = 0;
            for (MissionEval.Def d : MissionEval.all()) {
                boolean done = (!MissionEval.ownOnly(d.title(), d.ctx()) && adv.containsKey(Res.norm(d.title()).trim()))
                        || MissionEval.current(d.title(), inv, d.ctx()) >= d.goal()
                        || (boss != null && d.bossIdx() >= 0 && bosses.size() == nBoss && bosses.get(d.bossIdx()).defeated(boss));
                if (!done || !ANNOUNCED.add(d.ctx() + "|" + d.title())) continue;
                if (baseline && fresh < 6) {
                    fresh++;
                    net.minecraft.item.Item it = MissionEval.itemOf(d.title());
                    if (it == null) it = MissionEval.craftItem(d.title());
                    QUEUE.add(new Toast(d.title(), it != null ? com.cobbleversemenu.data.Categories.stack(it) : MissionsScreen.logoStack(d.title())));
                }
            }
            baseline = true;
        } catch (Throwable t) {
            // sin datos todavia: se reintenta en el siguiente ciclo
        }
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
