package com.cobbleversemenu.social;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;

/**
 * Registro de mensajes privados (/msg) del lado cliente. Escucha los mensajes del juego que envia
 * el servidor al usar /msg (claves commands.message.display.incoming / outgoing), asi funciona en cualquier servidor.
 */
public final class MessageLog {
    public record Line(boolean mine, String text) {}

    private static final Map<String, List<Line>> LOG = new LinkedHashMap<>();
    private static final Map<String, Integer> UNREAD = new HashMap<>();

    private MessageLog() {}

    public static List<Line> lines(String player) {
        return LOG.getOrDefault(player, List.of());
    }

    public static List<String> contacts() {
        return new ArrayList<>(LOG.keySet());
    }

    public static int unread(String player) {
        return UNREAD.getOrDefault(player, 0);
    }

    public static int totalUnread() {
        int n = 0;
        for (int v : UNREAD.values()) n += v;
        return n;
    }

    public static void markRead(String player) {
        UNREAD.remove(player);
    }

    private static String str(Object o) {
        return o instanceof Text t ? t.getString() : String.valueOf(o);
    }

    /** Llamado por cada mensaje de sistema recibido. */
    public static void onGame(Text message) {
        if (!(message.getContent() instanceof TranslatableTextContent t)) return;
        String key = t.getKey();
        boolean in = key.equals("commands.message.display.incoming");
        boolean out = key.equals("commands.message.display.outgoing");
        if (!in && !out) return;
        Object[] a = t.getArgs();
        if (a.length < 2) return;
        String other = str(a[0]);
        String body = str(a[1]);
        LOG.computeIfAbsent(other, k -> new ArrayList<>()).add(new Line(out, body));
        if (in) {
            UNREAD.merge(other, 1, Integer::sum);
            ping();
        }
    }

    /** Sonido de aviso de mensaje nuevo (campanita). */
    public static void ping() {
        com.cobbleversemenu.ui.Sfx.message();
    }
}
