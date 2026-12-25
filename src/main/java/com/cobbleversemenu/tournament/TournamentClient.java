package com.cobbleversemenu.tournament;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Ultimo estado del torneo recibido del servidor (lado cliente). */
public final class TournamentClient {
    public record M(String a, String b, String w, int sa, int sb) {}

    public static final class Model {
        public String phase = "NONE";
        public final List<String[]> players = new ArrayList<>();   // {id, nombre}
        public final Map<String, String> names = new HashMap<>();
        public final List<List<M>> rounds = new ArrayList<>();
        public String champion = "";
        public int max = 40;
        public int min = 4;
        public String youId = "";
        public boolean registered;
        public boolean canJoin;
        public String reason = "";

        public String name(String id) {
            return id == null || id.isEmpty() ? "" : names.getOrDefault(id, "?");
        }
    }

    public static Model model;
    public static long received;

    private TournamentClient() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(TournamentNet.State.ID, (payload, ctx) -> set(payload.json()));
    }

    private static void set(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            Model m = new Model();
            m.phase = o.get("phase").getAsString();
            m.max = o.get("max").getAsInt();
            m.min = o.get("min").getAsInt();
            for (JsonElement e : o.getAsJsonArray("players")) {
                JsonObject p = e.getAsJsonObject();
                m.players.add(new String[] {p.get("id").getAsString(), p.get("name").getAsString()});
                m.names.put(p.get("id").getAsString(), p.get("name").getAsString());
            }
            for (JsonElement re : o.getAsJsonArray("rounds")) {
                List<M> round = new ArrayList<>();
                for (JsonElement me : re.getAsJsonArray()) {
                    JsonObject mo = me.getAsJsonObject();
                    round.add(new M(mo.get("a").getAsString(), mo.get("b").getAsString(), mo.get("w").getAsString(),
                            mo.get("sa").getAsInt(), mo.get("sb").getAsInt()));
                }
                m.rounds.add(round);
            }
            m.champion = o.get("champion").getAsString();
            JsonObject you = o.getAsJsonObject("you");
            m.youId = you.get("id").getAsString();
            m.registered = you.get("registered").getAsBoolean();
            m.canJoin = you.get("canJoin").getAsBoolean();
            m.reason = you.get("reason").getAsString();
            model = m;
            received = System.currentTimeMillis();
        } catch (Exception ignored) {
            // estado ilegible: se conserva el anterior
        }
    }

    /** "state", "join" o "leave". */
    public static void request(String action) {
        if (ClientPlayNetworking.canSend(TournamentNet.Action.ID)) ClientPlayNetworking.send(new TournamentNet.Action(action));
    }

    public static boolean serverHasMod() {
        return ClientPlayNetworking.canSend(TournamentNet.Action.ID);
    }
}
