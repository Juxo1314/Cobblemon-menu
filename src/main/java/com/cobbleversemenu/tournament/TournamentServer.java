package com.cobbleversemenu.tournament;

import com.cobbleversemenu.compat.RctServer;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.WorldSavePath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Torneo Pokemon (lado servidor): inscripcion, cuadro de eliminacion, comandos de administracion
 * y deteccion automatica de combates Cobblemon entre los rivales del cuadro.
 * Se guarda en la carpeta del mundo: cobbleverse_tournament.json
 */
public final class TournamentServer {
    public static final int MIN = 4;
    public static final int MAX = 40;
    /** Entrenador Brendan Level 82 (Radical Red): requisito para inscribirse. */
    public static final String REQUIRED_TRAINER = "trainer_brendan_001a";
    private static final Logger LOG = LoggerFactory.getLogger("cobbleverse_menu");

    private static Tournament T = new Tournament();
    private static MinecraftServer server;
    private static final java.util.Random RND = new java.util.Random();

    private TournamentServer() {}

    public static void init() {
        TournamentNet.registerTypes();
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            load();
            hookCobblemon();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> save());
        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> send(handler.player));
        ServerPlayNetworking.registerGlobalReceiver(TournamentNet.Action.ID,
                (payload, ctx) -> ctx.server().execute(() -> onAction(ctx.player(), payload.action())));
        CommandRegistrationCallback.EVENT.register((d, access, env) -> commands(d));
    }

    // ---------------- persistencia ----------------

    private static Path file() {
        return server.getSavePath(WorldSavePath.ROOT).resolve("cobbleverse_tournament.json");
    }

    private static void load() {
        T = new Tournament();
        try {
            Path f = file();
            if (Files.exists(f)) {
                try (BufferedReader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    T = Tournament.fromJson(JsonParser.parseReader(r).getAsJsonObject());
                }
            }
        } catch (Exception e) {
            LOG.warn("No se pudo leer el torneo: {}", e.getMessage());
        }
    }

    private static void save() {
        if (server == null) return;
        try (BufferedWriter w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
            new Gson().toJson(T.toJson(), w);
        } catch (Exception e) {
            LOG.warn("No se pudo guardar el torneo: {}", e.getMessage());
        }
    }

    // ---------------- estado hacia los clientes ----------------

    private static JsonObject stateFor(ServerPlayerEntity p) {
        JsonObject o = T.toJson();
        o.addProperty("max", MAX);
        o.addProperty("min", MIN);
        JsonObject you = new JsonObject();
        you.addProperty("id", p.getUuidAsString());
        boolean reg = T.players.containsKey(p.getUuid());
        you.addProperty("registered", reg);
        String reason = "";
        boolean ok = false;
        if (T.phase == Tournament.Phase.REGISTRATION && !reg) {
            reason = eligibility(p);
            ok = reason.isEmpty();
            if (ok && T.players.size() >= MAX) {
                ok = false;
                reason = "El torneo está lleno (" + MAX + " jugadores).";
            }
        }
        you.addProperty("canJoin", ok);
        you.addProperty("reason", reason);
        o.add("you", you);
        return o;
    }

    private static void send(ServerPlayerEntity p) {
        if (server == null) return;
        ServerPlayNetworking.send(p, new TournamentNet.State(stateFor(p).toString()));
    }

    private static void broadcastState() {
        save();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) send(p);
    }

    private static void say(String msg) {
        server.getPlayerManager().broadcast(Text.literal("[Torneo] ").formatted(Formatting.GOLD).append(Text.literal(msg).formatted(Formatting.WHITE)), false);
    }

    // ---------------- reglas ----------------

    /** Cadena vacia si puede inscribirse; si no, el motivo. */
    private static String eligibility(ServerPlayerEntity p) {
        Set<String> done = RctServer.defeated(p);
        if (done == null) return "No se pudo comprobar tu progreso de RCT. Pide a un admin que te inscriba.";
        if (!done.contains(REQUIRED_TRAINER)) return "Derrota al Entrenador Brendan (Lv 82)";
        return "";
    }

    private static void onAction(ServerPlayerEntity p, String action) {
        switch (action) {
            case "join" -> {
                if (T.phase != Tournament.Phase.REGISTRATION) {
                    p.sendMessage(Text.literal("Las inscripciones no están abiertas.").formatted(Formatting.RED), false);
                } else if (T.players.containsKey(p.getUuid())) {
                    p.sendMessage(Text.literal("Ya estás inscrito.").formatted(Formatting.YELLOW), false);
                } else if (T.players.size() >= MAX) {
                    p.sendMessage(Text.literal("El torneo está lleno.").formatted(Formatting.RED), false);
                } else {
                    String why = eligibility(p);
                    if (!why.isEmpty()) {
                        p.sendMessage(Text.literal(why).formatted(Formatting.RED), false);
                    } else {
                        T.addRandom(p.getUuid(), p.getGameProfile().getName(), RND);
                        say(p.getGameProfile().getName() + " se inscribió (" + T.players.size() + "/" + MAX + ").");
                    }
                }
                broadcastState();
            }
            case "leave" -> {
                if (T.phase == Tournament.Phase.REGISTRATION && T.players.remove(p.getUuid()) != null) {
                    say(p.getGameProfile().getName() + " retiró su inscripción.");
                    broadcastState();
                } else {
                    send(p);
                }
            }
            default -> send(p);
        }
    }

    private static void announceReady() {
        for (int r = 0; r < T.rounds.size(); r++) {
            for (Tournament.Match m : T.rounds.get(r)) {
                if (m.ready() && !announced.contains(m)) {
                    announced.add(m);
                    say(roundName(r) + ": " + T.name(m.a) + " vs " + T.name(m.b));
                }
            }
        }
    }

    private static final List<Tournament.Match> announced = new ArrayList<>();

    private static String roundName(int r) {
        int m = T.rounds.get(r).size();
        boolean pre = T.rounds.size() > 1 && T.rounds.get(0).size() != 2 * T.rounds.get(1).size() && r == 0;
        if (pre) return "Ronda previa";
        return switch (m) {
            case 1 -> "Final";
            case 2 -> "Semifinal";
            case 4 -> "Cuartos";
            case 8 -> "Octavos";
            default -> "Ronda de " + (m * 2);
        };
    }

    private static void result(int[] rk, UUID winner) {
        T.setWinner(rk[0], rk[1], winner);
        Tournament.Match m = T.rounds.get(rk[0]).get(rk[1]);
        UUID loser = m.a.equals(winner) ? m.b : m.a;
        say(T.name(winner) + " venció a " + T.name(loser) + " (" + roundName(rk[0]) + ").");
        if (T.phase == Tournament.Phase.FINISHED) {
            say("¡" + T.name(T.champion) + " es el campeón del Torneo Pokémon!");
        } else {
            announceReady();
        }
        broadcastState();
    }

    /** Llamado al terminar un combate Cobblemon entre dos jugadores. */
    private static void autoResult(UUID winner, UUID loser) {
        if (T.phase != Tournament.Phase.RUNNING) return;
        int[] rk = T.findReady(winner, loser);
        if (rk != null) result(rk, winner);
    }

    // ---------------- comandos ----------------

    private static void commands(CommandDispatcher<ServerCommandSource> d) {
        d.register(CommandManager.literal("torneo")
                .then(CommandManager.literal("estado").executes(ctx -> {
                    ServerCommandSource s = ctx.getSource();
                    s.sendFeedback(() -> Text.literal("Torneo: " + T.phase + " · inscritos " + T.players.size() + "/" + MAX), false);
                    return 1;
                }))
                .then(CommandManager.literal("reiniciar").requires(s -> s.hasPermissionLevel(2)).executes(ctx -> {
                    T.reset();
                    announced.clear();
                    T.phase = Tournament.Phase.REGISTRATION;
                    say("Torneo reiniciado: inscripciones abiertas. Abre el menú (K) > Torneo Pokémon. Requisito: derrotar al Entrenador Brendan (Lv 82).");
                    broadcastState();
                    return 1;
                }))
                .then(CommandManager.literal("iniciar").requires(s -> s.hasPermissionLevel(2)).executes(ctx -> {
                    if (T.phase != Tournament.Phase.REGISTRATION) {
                        ctx.getSource().sendError(Text.literal("El torneo ya empezó (usa /torneo reiniciar para uno nuevo)."));
                        return 0;
                    }
                    if (T.players.size() < MIN) {
                        ctx.getSource().sendError(Text.literal("Hacen falta al menos " + MIN + " jugadores (hay " + T.players.size() + ")."));
                        return 0;
                    }
                    T.build(System.nanoTime());
                    announced.clear();
                    say("¡Comienza el torneo con " + T.players.size() + " jugadores!");
                    announceReady();
                    broadcastState();
                    return 1;
                }))
                .then(CommandManager.literal("cancelar").requires(s -> s.hasPermissionLevel(2)).executes(ctx -> {
                    T.reset();
                    announced.clear();
                    say("El torneo fue cancelado.");
                    broadcastState();
                    return 1;
                }))
                .then(CommandManager.literal("inscribir").requires(s -> s.hasPermissionLevel(2))
                        .then(CommandManager.argument("jugador", EntityArgumentType.player()).executes(ctx -> {
                            ServerPlayerEntity p = EntityArgumentType.getPlayer(ctx, "jugador");
                            if (T.phase != Tournament.Phase.REGISTRATION || T.players.size() >= MAX) {
                                ctx.getSource().sendError(Text.literal("No se puede inscribir ahora."));
                                return 0;
                            }
                            T.addRandom(p.getUuid(), p.getGameProfile().getName(), RND);
                            say(p.getGameProfile().getName() + " fue inscrito por un admin (" + T.players.size() + "/" + MAX + ").");
                            broadcastState();
                            return 1;
                        })))
                .then(CommandManager.literal("quitar").requires(s -> s.hasPermissionLevel(2))
                        .then(CommandManager.argument("jugador", EntityArgumentType.player()).executes(ctx -> {
                            ServerPlayerEntity p = EntityArgumentType.getPlayer(ctx, "jugador");
                            if (T.phase != Tournament.Phase.REGISTRATION || T.players.remove(p.getUuid()) == null) {
                                ctx.getSource().sendError(Text.literal("Ese jugador no está inscrito (o ya cerraron las inscripciones)."));
                                return 0;
                            }
                            broadcastState();
                            return 1;
                        })))
                .then(CommandManager.literal("ganador").requires(s -> s.hasPermissionLevel(2))
                        .then(CommandManager.argument("jugador", EntityArgumentType.player()).executes(ctx -> {
                            ServerPlayerEntity p = EntityArgumentType.getPlayer(ctx, "jugador");
                            int[] rk = T.phase == Tournament.Phase.RUNNING ? T.findReadyOf(p.getUuid()) : null;
                            if (rk == null) {
                                ctx.getSource().sendError(Text.literal("Ese jugador no tiene un combate pendiente."));
                                return 0;
                            }
                            result(rk, p.getUuid());
                            return 1;
                        }))));
    }

    // ---------------- deteccion de combates (Cobblemon, por reflexion) ----------------

    private static void hookCobblemon() {
        try {
            Class<?> evs = Class.forName("com.cobblemon.mod.common.api.events.CobblemonEvents");
            Object inst = evs.getField("INSTANCE").get(null);
            Object obs = evs.getMethod("getBATTLE_VICTORY").invoke(inst);
            Class<?> f1 = Class.forName("kotlin.jvm.functions.Function1");
            Object unit = Class.forName("kotlin.Unit").getField("INSTANCE").get(null);
            Object handler = Proxy.newProxyInstance(f1.getClassLoader(), new Class<?>[] {f1}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "invoke" -> {
                        onVictory(args[0]);
                        return unit;
                    }
                    case "hashCode" -> {
                        return System.identityHashCode(proxy);
                    }
                    case "equals" -> {
                        return proxy == args[0];
                    }
                    default -> {
                        return "CobbleverseTournamentHandler";
                    }
                }
            });
            for (Method m : obs.getClass().getMethods()) {
                if (!m.getName().equals("subscribe") || m.getParameterCount() != 2 || !m.getParameterTypes()[1].isAssignableFrom(f1)) continue;
                Class<?> prio = m.getParameterTypes()[0];
                Object normal = null;
                for (Object k : prio.getEnumConstants()) if (k.toString().equals("NORMAL")) normal = k;
                m.invoke(obs, normal, handler);
                LOG.info("Torneo: deteccion automatica de combates activada.");
                return;
            }
            LOG.warn("Torneo: no se encontro el metodo subscribe de Cobblemon; usa /torneo ganador <jugador>.");
        } catch (Throwable t) {
            LOG.warn("Torneo: no se pudo enlazar con los combates de Cobblemon ({}); usa /torneo ganador <jugador>.", t.toString());
        }
    }

    private static List<UUID> uuids(Object actors) {
        List<UUID> out = new ArrayList<>();
        if (!(actors instanceof Iterable<?> it)) return out;
        for (Object a : it) {
            try {
                Object r = a.getClass().getMethod("getPlayerUUIDs").invoke(a);
                if (r instanceof Iterable<?> ids) for (Object id : ids) if (id instanceof UUID u) out.add(u);
            } catch (Throwable ignored) {
                // actor sin jugadores (NPC o salvaje)
            }
        }
        return out;
    }

    private static void onVictory(Object ev) {
        try {
            List<UUID> w = uuids(ev.getClass().getMethod("getWinners").invoke(ev));
            List<UUID> l = uuids(ev.getClass().getMethod("getLosers").invoke(ev));
            if (w.size() == 1 && l.size() == 1 && server != null) server.execute(() -> autoResult(w.get(0), l.get(0)));
        } catch (Throwable t) {
            LOG.debug("Torneo: evento de combate no reconocido: {}", t.toString());
        }
    }

    @SuppressWarnings("unused")
    private static String unused() {
        return StringArgumentType.word().toString();
    }
}
