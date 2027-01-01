package com.cobbleversemenu.captures;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Capturas por tipo (en ingles) recibidas del servidor. */
public final class CaptureClient {
    public static volatile Map<String, Integer> counts = new HashMap<>();

    private CaptureClient() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(CaptureNet.State.ID, (payload, ctx) -> {
            try {
                JsonObject o = JsonParser.parseString(payload.json()).getAsJsonObject();
                Map<String, Integer> m = new HashMap<>();
                for (var e : o.entrySet()) m.put(e.getKey(), e.getValue().getAsInt());
                counts = m;
            } catch (Exception ignored) {
                // se conserva lo anterior
            }
        });
    }
}
