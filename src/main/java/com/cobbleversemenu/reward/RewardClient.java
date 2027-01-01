package com.cobbleversemenu.reward;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Estado de recompensas recibido del servidor (solo cliente). */
public final class RewardClient {
    /** Misiones con recompensa configurada: clave -> tier de bolsa (0 = solo objetos). */
    public static volatile Map<String, Integer> rewards = new HashMap<>();
    public static volatile Set<String> claimed = new HashSet<>();

    private RewardClient() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(RewardNet.State.ID, (payload, ctx) -> {
            try {
                JsonObject o = JsonParser.parseString(payload.json()).getAsJsonObject();
                Map<String, Integer> r = new HashMap<>();
                for (var e : o.getAsJsonObject("r").entrySet()) r.put(e.getKey(), e.getValue().getAsInt());
                Set<String> c = new HashSet<>();
                for (var e : o.getAsJsonArray("c")) c.add(e.getAsString());
                rewards = r;
                claimed = c;
            } catch (Exception ignored) {
                // se conserva lo anterior
            }
        });
    }

    public static boolean pending(String key, boolean done) {
        return done && rewards.containsKey(key) && !claimed.contains(key);
    }

    public static void claim(String key) {
        Set<String> c = new HashSet<>(claimed);
        c.add(key);
        claimed = c;   // se corrige solo con la respuesta del servidor
        try {
            ClientPlayNetworking.send(new RewardNet.Claim(key));
        } catch (Throwable ignored) {
            // sin conexion
        }
    }
}
