package com.cobbleversemenu.tournament;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Estado del torneo (solo logica, sin clases de Minecraft salvo UUID de Java).
 * Eliminacion directa: si el numero de jugadores no es potencia de 2, una "ronda previa" reduce el grupo
 * a la potencia de 2 inferior y el resto pasa directo a la siguiente ronda.
 */
public final class Tournament {
    public enum Phase { NONE, REGISTRATION, RUNNING, FINISHED }

    public static final class Match {
        public UUID a, b, winner;
        /** Indice del combate de la ronda anterior del que sale cada participante (-1: jugador directo). */
        public int srcA = -1, srcB = -1;

        public boolean ready() {
            return a != null && b != null && winner == null;
        }
    }

    public Phase phase = Phase.REGISTRATION;
    public final Map<UUID, String> players = new LinkedHashMap<>();
    public final List<List<Match>> rounds = new ArrayList<>();
    public UUID champion;

    /** Inscribe a un jugador en un puesto al azar del cuadro (el orden de `players` es el orden del sorteo). */
    public void addRandom(UUID id, String name, Random rnd) {
        List<Map.Entry<UUID, String>> l = new ArrayList<>(players.entrySet());
        l.add(rnd.nextInt(l.size() + 1), Map.entry(id, name));
        players.clear();
        for (Map.Entry<UUID, String> e : l) players.put(e.getKey(), e.getValue());
    }

    public void reset() {
        phase = Phase.REGISTRATION;
        players.clear();
        rounds.clear();
        champion = null;
    }

    /** Cuadro con huecos: potencia de 2 (minimo 4) que contiene a todos los inscritos, en el orden del sorteo. */
    private void layout() {
        rounds.clear();
        champion = null;
        List<UUID> ids = new ArrayList<>(players.keySet());
        int n = ids.size();
        int cap = 4;
        while (cap < n) cap *= 2;
        int half = cap / 2;
        List<Match> first = new ArrayList<>();
        for (int i = 0; i < half; i++) first.add(new Match());
        // primero el lado A de cada combate y luego el lado B: asi un hueco nunca deja un combate sin jugadores
        for (int i = 0; i < n; i++) {
            if (i < half) first.get(i).a = ids.get(i);
            else first.get(i - half).b = ids.get(i);
        }
        rounds.add(first);
        int size = half;
        while (size > 1) {
            size /= 2;
            List<Match> round = new ArrayList<>();
            for (int k = 0; k < size; k++) {
                Match m = new Match();
                m.srcA = 2 * k;
                m.srcB = 2 * k + 1;
                round.add(m);
            }
            rounds.add(round);
        }
    }

    /** Cuadro provisional mientras hay inscripciones (los huecos libres quedan vacios). */
    public void buildPreview() {
        layout();
    }

    /** Empieza el torneo: los jugadores sin rival pasan directo a la siguiente ronda. */
    public void build(long seed) {
        layout();
        phase = Phase.RUNNING;
        for (int k = 0; k < rounds.get(0).size(); k++) {
            Match m = rounds.get(0).get(k);
            if ((m.a == null) != (m.b == null)) setWinner(0, k, m.a != null ? m.a : m.b);
        }
    }

    /** Marca el ganador de un combate y lo hace avanzar. */
    public void setWinner(int r, int k, UUID w) {
        Match m = rounds.get(r).get(k);
        m.winner = w;
        if (r == rounds.size() - 1) {
            champion = w;
            phase = Phase.FINISHED;
            return;
        }
        for (Match nx : rounds.get(r + 1)) {
            if (nx.srcA == k && nx.a == null) nx.a = w;
            else if (nx.srcB == k && nx.b == null) nx.b = w;
        }
    }

    /** {ronda, combate} del combate listo que enfrenta a estos dos jugadores (en cualquier orden), o null. */
    public int[] findReady(UUID x, UUID y) {
        for (int r = 0; r < rounds.size(); r++) {
            for (int k = 0; k < rounds.get(r).size(); k++) {
                Match m = rounds.get(r).get(k);
                if (!m.ready()) continue;
                if ((m.a.equals(x) && m.b.equals(y)) || (m.a.equals(y) && m.b.equals(x))) return new int[] {r, k};
            }
        }
        return null;
    }

    /** {ronda, combate} del combate listo de este jugador, o null. */
    public int[] findReadyOf(UUID p) {
        for (int r = 0; r < rounds.size(); r++) {
            for (int k = 0; k < rounds.get(r).size(); k++) {
                Match m = rounds.get(r).get(k);
                if (m.ready() && (m.a.equals(p) || m.b.equals(p))) return new int[] {r, k};
            }
        }
        return null;
    }

    public String name(UUID u) {
        return u == null ? "" : players.getOrDefault(u, "?");
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("phase", phase.name());
        JsonArray ps = new JsonArray();
        for (Map.Entry<UUID, String> e : players.entrySet()) {
            JsonObject p = new JsonObject();
            p.addProperty("id", e.getKey().toString());
            p.addProperty("name", e.getValue());
            ps.add(p);
        }
        o.add("players", ps);
        JsonArray rs = new JsonArray();
        List<List<Match>> shown = rounds;
        if (phase == Phase.REGISTRATION) {
            Tournament pv = new Tournament();
            pv.players.putAll(players);
            pv.buildPreview();
            shown = pv.rounds;
        }
        for (List<Match> round : shown) {
            JsonArray ra = new JsonArray();
            for (Match m : round) {
                JsonObject mo = new JsonObject();
                mo.addProperty("a", m.a == null ? "" : m.a.toString());
                mo.addProperty("b", m.b == null ? "" : m.b.toString());
                mo.addProperty("w", m.winner == null ? "" : m.winner.toString());
                mo.addProperty("sa", m.srcA);
                mo.addProperty("sb", m.srcB);
                ra.add(mo);
            }
            rs.add(ra);
        }
        o.add("rounds", rs);
        o.addProperty("champion", champion == null ? "" : champion.toString());
        return o;
    }

    public static Tournament fromJson(JsonObject o) {
        Tournament t = new Tournament();
        try {
            t.phase = Phase.valueOf(o.get("phase").getAsString());
            for (JsonElement e : o.getAsJsonArray("players")) {
                JsonObject p = e.getAsJsonObject();
                t.players.put(UUID.fromString(p.get("id").getAsString()), p.get("name").getAsString());
            }
            for (JsonElement re : o.getAsJsonArray("rounds")) {
                List<Match> round = new ArrayList<>();
                for (JsonElement me : re.getAsJsonArray()) {
                    JsonObject mo = me.getAsJsonObject();
                    Match m = new Match();
                    m.a = uuid(mo.get("a").getAsString());
                    m.b = uuid(mo.get("b").getAsString());
                    m.winner = uuid(mo.get("w").getAsString());
                    m.srcA = mo.get("sa").getAsInt();
                    m.srcB = mo.get("sb").getAsInt();
                    round.add(m);
                }
                t.rounds.add(round);
            }
            t.champion = uuid(o.get("champion").getAsString());
            if (t.phase == Phase.NONE || t.phase == Phase.REGISTRATION) {
                t.phase = Phase.REGISTRATION;
                t.rounds.clear();
            }
        } catch (Exception e) {
            return new Tournament();
        }
        return t;
    }

    private static UUID uuid(String s) {
        return s == null || s.isEmpty() ? null : UUID.fromString(s);
    }
}
