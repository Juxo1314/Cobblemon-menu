package com.cobbleversemenu.captures;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.WorldSavePath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cuenta las capturas de cada jugador por tipo (para las misiones "Captura N Pokemons de Tipo X").
 * Escucha el evento de captura de Cobblemon (reflexion) y guarda cobbleverse_captures.json en el mundo.
 * La primera vez que un jugador entra, se parte de los Pokemon que ya tiene en el equipo y el PC.
 */
public final class CaptureServer {
    private static final Logger LOG = LoggerFactory.getLogger("cobbleverse_menu");
    private static final Map<UUID, Map<String, Integer>> DATA = new HashMap<>();
    private static MinecraftServer server;
    private static String hookStatus = "sin intentar";
    private static String raidStatus = "sin intentar";
    private static String lastRaid = "ninguna incursion detectada todavía";
    private static String towerStatus = "sin intentar";
    private static Object towerMgr;
    private static java.lang.reflect.Method towerGet;
    private static long towerRetryAt;
    private static int tick;
    private static final String[] STEMS = {"preserved_skeleton", "mossy_pond", "suspicious_mound", "submerged_spike", "vibrant_hydrothermal_vents",
        "spruce_tree", "sunscorched_remains", "lush_den", "oak_tree", "sunscorched_den", "mud_pit", "eroded_pillar", "hydrothermal_vents",
        "sandy_den", "rooted_pit", "birch_tree", "dripstone_oasis", "frozen_pond", "powdered_deposit", "underwater_fissure", "frozen_spike",
        "submerged_impact", "enhydro_agate"};
    private static final List<Object[]> FOSSILS = new ArrayList<>();   // {Structure, stem, id}
    private static boolean fossilsInit;
    private static String fossilStatus = "sin intentar";
    private static String lastEvent = "ninguna captura detectada todavía";

    private CaptureServer() {}

    public static void init() {
        CaptureNet.registerTypes();
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            load();
            hook();
            hookRaid();
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> {
            if (++tick % 40 == 0) {
                pollTower(s);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> save());
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d, access, env) -> d.register(
                net.minecraft.server.command.CommandManager.literal("capturas")
                        .executes(ctx -> {
                            net.minecraft.server.command.ServerCommandSource src = ctx.getSource();
                            ServerPlayerEntity pl = src.getPlayer();
                            String mine = pl == null ? "-" : String.valueOf(DATA.getOrDefault(pl.getUuid(), Map.of()));
                            src.sendFeedback(() -> net.minecraft.text.Text.literal("[Capturas] Enlace con Cobblemon: " + hookStatus
                                    + "\nÚltimo evento: " + lastEvent + "\nTus capturas por tipo: " + mine
                                    + "\n[Incursiones] Enlace: " + raidStatus + " | última: " + lastRaid
                                    + "\n[Zonas] " + fossilStatus
                                    + "\n[Torre] Enlace: " + towerStatus + " | " + (pl == null ? "-" : describeTower(pl))), false);
                            return 1;
                        })
                        .then(net.minecraft.server.command.CommandManager.literal("dar").requires(s2 -> s2.hasPermissionLevel(2))
                                .then(net.minecraft.server.command.CommandManager.argument("jugador", net.minecraft.command.argument.EntityArgumentType.player())
                                        .then(net.minecraft.server.command.CommandManager.argument("tipo", com.mojang.brigadier.arguments.StringArgumentType.word())
                                                .then(net.minecraft.server.command.CommandManager.argument("cantidad", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 10000))
                                                        .executes(ctx -> {
                                                            ServerPlayerEntity pl = net.minecraft.command.argument.EntityArgumentType.getPlayer(ctx, "jugador");
                                                            String t = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "tipo").toLowerCase();
                                                            int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "cantidad");
                                                            DATA.computeIfAbsent(pl.getUuid(), k -> new HashMap<>()).merge(t, n, Integer::sum);
                                                            save();
                                                            send(pl);
                                                            ctx.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("Sumadas " + n + " capturas de tipo " + t + "."), true);
                                                            return 1;
                                                        })))))));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> {
            ServerPlayerEntity p = handler.player;
            if (!DATA.containsKey(p.getUuid())) {
                DATA.put(p.getUuid(), seed(p));
                save();
            }
            send(p);
        });
    }

    private static Path file() {
        return server.getSavePath(WorldSavePath.ROOT).resolve("cobbleverse_captures.json");
    }

    private static void load() {
        DATA.clear();
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            try (BufferedReader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                for (var e : o.entrySet()) {
                    Map<String, Integer> m = new HashMap<>();
                    for (var t : e.getValue().getAsJsonObject().entrySet()) m.put(t.getKey(), t.getValue().getAsInt());
                    DATA.put(UUID.fromString(e.getKey()), m);
                }
            }
        } catch (Exception e) {
            LOG.warn("No se pudieron leer las capturas: {}", e.getMessage());
        }
    }

    private static synchronized void save() {
        if (server == null) return;
        JsonObject o = new JsonObject();
        for (var e : DATA.entrySet()) {
            JsonObject m = new JsonObject();
            for (var t : e.getValue().entrySet()) m.addProperty(t.getKey(), t.getValue());
            o.add(e.getKey().toString(), m);
        }
        try (BufferedWriter w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
            new Gson().toJson(o, w);
        } catch (Exception e) {
            LOG.warn("No se pudieron guardar las capturas: {}", e.getMessage());
        }
    }

    private static void send(ServerPlayerEntity p) {
        JsonObject o = new JsonObject();
        for (var t : DATA.getOrDefault(p.getUuid(), Map.of()).entrySet()) o.addProperty(t.getKey(), t.getValue());
        Integer zd = ZONE_SENT.get(p.getUuid());
        if (zd != null) o.addProperty("zone_dist", zd);
        ServerPlayNetworking.send(p, new CaptureNet.State(o.toString()));
    }

    // ---------------- tipos de un Pokemon (reflexion) ----------------

    private static List<String> typesOf(Object pokemon) {
        List<String> out = new ArrayList<>();
        try {
            Object form = pokemon.getClass().getMethod("getForm").invoke(pokemon);
            for (String m : new String[] {"getPrimaryType", "getSecondaryType"}) {
                Object t = form.getClass().getMethod(m).invoke(form);
                if (t == null) continue;
                Object n = t.getClass().getMethod("getName").invoke(t);
                if (n != null) out.add(n.toString().toLowerCase());
            }
        } catch (Throwable t) {
            LOG.debug("Capturas: no se pudo leer el tipo: {}", t.toString());
        }
        return out;
    }

    private static Map<String, Integer> seed(ServerPlayerEntity p) {
        Map<String, Integer> m = new HashMap<>();
        try {
            Class<?> cob = Class.forName("com.cobblemon.mod.common.Cobblemon");
            Object storage = cob.getMethod("getStorage").invoke(cob.getField("INSTANCE").get(null));
            for (String g : new String[] {"getParty", "getPC"}) {
                for (Method me : storage.getClass().getMethods()) {
                    if (!me.getName().equals(g) || me.getParameterCount() != 1 || me.getParameterTypes()[0] != UUID.class) continue;
                    Object store = me.invoke(storage, p.getUuid());
                    if (store instanceof Iterable<?> it) {
                        for (Object pk : it) for (String t : typesOf(pk)) m.merge(t, 1, Integer::sum);
                    }
                    break;
                }
            }
        } catch (Throwable t) {
            LOG.warn("Capturas: no se pudo leer el equipo/PC inicial ({}).", t.toString());
        }
        return m;
    }

    // ---------------- evento de captura ----------------

    private static void hook() {
        try {
            Class<?> evs = Class.forName("com.cobblemon.mod.common.api.events.CobblemonEvents");
            Object obs = com.cobbleversemenu.compat.CobblemonHooks.event("POKEMON_CAPTURED");
            Class<?> f1 = Class.forName("kotlin.jvm.functions.Function1");
            Object unit = Class.forName("kotlin.Unit").getField("INSTANCE").get(null);
            Object handler = Proxy.newProxyInstance(f1.getClassLoader(), new Class<?>[] {f1}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "invoke" -> {
                        onCapture(args[0]);
                        return unit;
                    }
                    case "hashCode" -> {
                        return System.identityHashCode(proxy);
                    }
                    case "equals" -> {
                        return proxy == args[0];
                    }
                    default -> {
                        return "CobbleverseCaptureHandler";
                    }
                }
            });
            for (Method m : obs.getClass().getMethods()) {
                if (!m.getName().equals("subscribe") || m.getParameterCount() != 2 || !m.getParameterTypes()[1].isAssignableFrom(f1)) continue;
                Object normal = null;
                for (Object k : m.getParameterTypes()[0].getEnumConstants()) if (k.toString().equals("NORMAL")) normal = k;
                m.invoke(obs, normal, handler);
                hookStatus = "ACTIVO";
                LOG.info("Capturas: conteo por tipo activado.");
                return;
            }
            hookStatus = "FALLO: no se encontró subscribe";
            LOG.warn("Capturas: no se encontro subscribe en el evento de captura de Cobblemon.");
        } catch (Throwable t) {
            hookStatus = "FALLO: " + t;
            LOG.warn("Capturas: no se pudo enlazar con Cobblemon ({}).", t.toString());
        }
    }

    private static void onCapture(Object ev) {
        try {
            Object pokemon = ev.getClass().getMethod("getPokemon").invoke(ev);
            Object player = ev.getClass().getMethod("getPlayer").invoke(ev);
            if (!(player instanceof ServerPlayerEntity p) || server == null) {
                lastEvent = "evento recibido pero sin jugador (" + player + ")";
                return;
            }
            List<String> types = typesOf(pokemon);
            lastEvent = "captura de " + p.getGameProfile().getName() + ", tipos " + types;
            server.execute(() -> {
                Map<String, Integer> m = DATA.computeIfAbsent(p.getUuid(), k -> new HashMap<>());
                for (String t : types) m.merge(t, 1, Integer::sum);
                save();
                send(p);
            });
        } catch (Throwable t) {
            lastEvent = "error leyendo el evento: " + t;
            LOG.warn("Capturas: evento no reconocido: {}", t.toString());
        }
    }

    // ---------------- incursiones (Cobblemon Raid Dens) ----------------

    private static void hookRaid() {
        try {
            Class<?> ev = Class.forName("com.necro.raid.dens.common.events.RaidEvents");
            Object obs = ev.getField("RAID_END").get(null);
            Class<?> f1 = Class.forName("kotlin.jvm.functions.Function1");
            Object unit = Class.forName("kotlin.Unit").getField("INSTANCE").get(null);
            for (Method m : obs.getClass().getMethods()) {
                if (!m.getName().equals("subscribe") || m.getParameterCount() != 2 || !m.getParameterTypes()[0].isEnum()) continue;
                Class<?> hp = m.getParameterTypes()[1];
                Object normal = null;
                for (Object k : m.getParameterTypes()[0].getEnumConstants()) if (k.toString().equals("NORMAL")) normal = k;
                Object handler;
                if (hp == java.util.function.Consumer.class) {
                    handler = (java.util.function.Consumer<Object>) CaptureServer::onRaidEnd;
                } else if (hp.isAssignableFrom(f1)) {
                    handler = Proxy.newProxyInstance(f1.getClassLoader(), new Class<?>[] {f1}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "invoke" -> {
                                onRaidEnd(args[0]);
                                return unit;
                            }
                            case "hashCode" -> {
                                return System.identityHashCode(proxy);
                            }
                            case "equals" -> {
                                return proxy == args[0];
                            }
                            default -> {
                                return "CobbleverseRaidHandler";
                            }
                        }
                    });
                } else {
                    continue;
                }
                m.invoke(obs, normal, handler);
                raidStatus = "ACTIVO";
                LOG.info("Incursiones: conteo por tier activado.");
                return;
            }
            raidStatus = "FALLO: no se encontró subscribe";
        } catch (ClassNotFoundException e) {
            raidStatus = "Raid Dens no está instalado";
        } catch (Throwable t) {
            raidStatus = "FALLO: " + t;
            LOG.warn("Incursiones: no se pudo enlazar ({}).", t.toString());
        }
    }

    private static void onRaidEnd(Object ev) {
        try {
            Object player = ev.getClass().getMethod("player").invoke(ev);
            Object boss = ev.getClass().getMethod("raidBoss").invoke(ev);
            boolean win = (Boolean) ev.getClass().getMethod("isWin").invoke(ev);
            int tier = tierOf(boss);
            lastRaid = (player instanceof ServerPlayerEntity pp ? pp.getGameProfile().getName() : "?") + ", tier " + tier + ", " + (win ? "victoria" : "derrota");
            if (!win || tier <= 0 || !(player instanceof ServerPlayerEntity p) || server == null) return;
            server.execute(() -> {
                DATA.computeIfAbsent(p.getUuid(), k -> new HashMap<>()).merge("raid_t" + tier, 1, Integer::sum);
                save();
                send(p);
            });
        } catch (Throwable t) {
            lastRaid = "error leyendo el evento: " + t;
            LOG.warn("Incursiones: evento no reconocido: {}", t.toString());
        }
    }

    private static int tierOf(Object boss) throws Exception {
        Object tier = null;
        try {
            java.lang.reflect.Field f = boss.getClass().getDeclaredField("raidTier");
            f.setAccessible(true);
            tier = f.get(boss);
        } catch (NoSuchFieldException e) {
            for (String n : new String[] {"getTier", "getRaidTier", "tier", "raidTier"}) {
                try {
                    tier = boss.getClass().getMethod(n).invoke(boss);
                    break;
                } catch (NoSuchMethodException ignored) {
                    // siguiente nombre
                }
            }
        }
        return tier instanceof Enum<?> en ? en.ordinal() + 1 : -1;
    }

    // ---------------- Torre Batalla (Cobblemon Battle Tower) ----------------

    private static boolean initTower() {
        if (towerGet != null) return true;
        long now = System.currentTimeMillis();
        if (now < towerRetryAt) return false;
        towerRetryAt = now + 30_000;
        try {
            Class<?> tdm = Class.forName("battle.tower.data.TowerDataManager");
            Method g = tdm.getMethod("getPlayerData", UUID.class);
            Object mgr = null;
            if (!java.lang.reflect.Modifier.isStatic(g.getModifiers())) {
                for (String cn : new String[] {"battle.tower.BattleTower", "battle.tower.battle.BattleTowerManager", "battle.tower.fabric.BattleTowerFabric", "battle.tower.data.TowerDataManager"}) {
                    if (mgr != null) break;
                    Class<?> c;
                    try {
                        c = Class.forName(cn);
                    } catch (ClassNotFoundException e) {
                        continue;
                    }
                    mgr = findManager(c, null, tdm);
                    if (mgr == null) {
                        for (Method m : c.getDeclaredMethods()) {
                            if (java.lang.reflect.Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 0 && m.getReturnType() == c) {
                                m.setAccessible(true);
                                Object inst = m.invoke(null);
                                if (inst != null) mgr = findManager(c, inst, tdm);
                            }
                        }
                    }
                    if (mgr == null) {
                        for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                            if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) && f.getType() == c) {
                                f.setAccessible(true);
                                Object inst = f.get(null);
                                if (inst != null) mgr = findManager(c, inst, tdm);
                            }
                        }
                    }
                }
                if (mgr == null) {
                    towerStatus = "FALLO: no se encontró el gestor de datos de la Torre";
                    return false;
                }
            }
            towerMgr = mgr;
            towerGet = g;
            towerStatus = "ACTIVO";
            LOG.info("Torre Batalla: conteo de pisos activado.");
            return true;
        } catch (ClassNotFoundException e) {
            towerStatus = "Battle Tower no está instalado";
        } catch (Throwable t) {
            towerStatus = "FALLO: " + t;
            LOG.warn("Torre Batalla: no se pudo enlazar ({}).", t.toString());
        }
        return false;
    }

    private static Object findManager(Class<?> c, Object inst, Class<?> tdm) throws Exception {
        for (java.lang.reflect.Field f : c.getDeclaredFields()) {
            boolean st = java.lang.reflect.Modifier.isStatic(f.getModifiers());
            if (f.getType() != tdm || (inst == null) != st) continue;
            f.setAccessible(true);
            Object v = f.get(st ? null : inst);
            if (v != null) return v;
        }
        for (Method m : c.getDeclaredMethods()) {
            boolean st = java.lang.reflect.Modifier.isStatic(m.getModifiers());
            if (m.getReturnType() != tdm || m.getParameterCount() != 0 || (inst == null) != st) continue;
            m.setAccessible(true);
            Object v = m.invoke(st ? null : inst);
            if (v != null) return v;
        }
        return null;
    }

    /** {modo, equipo, legendarios, piso, activa} del jugador, o null si no se pudo leer. */
    private static Object[] readTower(ServerPlayerEntity p) throws Exception {
        if (!initTower()) return null;
        Object pd = towerGet.invoke(towerMgr, p.getUuid());
        if (pd == null) return null;
        boolean active = (Boolean) pd.getClass().getMethod("isRunActive").invoke(pd);
        int floor = (Integer) pd.getClass().getMethod("getCurrentFloor").invoke(pd);
        Object st = pd.getClass().getMethod("getBattleSettings").invoke(pd);
        Object mode = st.getClass().getMethod("getBattleMode").invoke(st);
        Object team = st.getClass().getMethod("getTeamMode").invoke(st);
        boolean leg = (Boolean) st.getClass().getMethod("isAllowLegendaries").invoke(st);
        String ms = mode instanceof Enum<?> e1 ? e1.name() : String.valueOf(mode);
        String ts = team instanceof Enum<?> e2 ? e2.name() : String.valueOf(team);
        return new Object[] {ms, ts, leg, floor, active};
    }

    private static String describeTower(ServerPlayerEntity p) {
        try {
            Object[] r = readTower(p);
            if (r == null) return "sin datos";
            return "modo " + r[0] + ", equipo " + r[1] + ", legendarios " + r[2] + ", piso actual " + r[3] + ", carrera activa " + r[4];
        } catch (Throwable t) {
            return "error: " + t;
        }
    }

    private static void pollTower(MinecraftServer s) {
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            try {
                Object[] r = readTower(p);
                if (r == null || !(Boolean) r[4]) continue;
                String mode = (String) r[0];
                String key = "tower:" + mode + ":" + (mode.equals("BOSS") ? "*" : r[1]) + ":" + ((Boolean) r[2] ? "L" : "N");
                int floor = (Integer) r[3];
                Map<String, Integer> m = DATA.computeIfAbsent(p.getUuid(), k -> new HashMap<>());
                if (floor > m.getOrDefault(key, 0)) {
                    m.put(key, floor);
                    save();
                    send(p);
                }
            } catch (Throwable t) {
                towerStatus = "FALLO leyendo datos: " + t;
            }
        }
    }

    // ---------------- zonas arqueologicas (estructuras de fosiles de Cobblemon) ----------------

    private static void initFossils(MinecraftServer s) {
        fossilsInit = true;
        try {
            var reg = s.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE);
            List<String> cob = new ArrayList<>();
            for (var id : reg.getIds()) {
                if (!id.getNamespace().equals("cobblemon")) continue;
                cob.add(id.getPath());
                String last = id.getPath().substring(id.getPath().lastIndexOf('/') + 1).replaceFirst("^prehistoric_", "");
                for (String stem : STEMS) {
                    if (last.equals(stem)) FOSSILS.add(new Object[] {reg.get(id), stem, id.toString()});
                }
            }
            if (FOSSILS.isEmpty()) {
                for (var id : reg.getIds()) {
                    String pth = id.getPath();
                    if (id.getNamespace().equals("cobblemon") && (pth.contains("fossil") || pth.contains("prehistoric") || pth.contains("archaeo"))) {
                        FOSSILS.add(new Object[] {reg.get(id), pth.substring(pth.lastIndexOf('/') + 1), id.toString()});
                    }
                }
            }
            fossilStatus = FOSSILS.isEmpty()
                    ? "FALLO: ninguna estructura coincide. Estructuras cobblemon: " + cob
                    : "ACTIVO (" + FOSSILS.size() + " estructuras enlazadas)";
        } catch (Throwable t) {
            fossilStatus = "FALLO: " + t;
        }
    }

    private static final Map<UUID, Integer> ZONE_SENT = new HashMap<>();

    private static void pollFossils(MinecraftServer s) {
        if (!fossilsInit) initFossils(s);
        if (FOSSILS.isEmpty()) return;
        java.util.Map<Object, String> stems = new java.util.IdentityHashMap<>();
        for (Object[] f : FOSSILS) stems.put(f[0], (String) f[1]);
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            try {
                var w = p.getServerWorld();
                int pcx = p.getBlockPos().getX() >> 4;
                int pcz = p.getBlockPos().getZ() >> 4;
                double px = p.getX();
                double pz = p.getZ();
                Map<String, Integer> m = DATA.computeIfAbsent(p.getUuid(), k -> new HashMap<>());
                boolean changed = false;
                int best = Integer.MAX_VALUE;
                for (int dx = -6; dx <= 6; dx++) {
                    for (int dz = -6; dz <= 6; dz++) {
                        var ch = w.getChunk(pcx + dx, pcz + dz, net.minecraft.world.chunk.ChunkStatus.STRUCTURE_STARTS, false);
                        if (ch == null) continue;
                        for (var en : ch.getStructureStarts().entrySet()) {
                            String stem = stems.get(en.getKey());
                            if (stem == null || !en.getValue().hasChildren()) continue;
                            var bb = en.getValue().getBoundingBox();
                            double ddx = Math.max(Math.max(bb.getMinX() - px, 0), px - bb.getMaxX());
                            double ddz = Math.max(Math.max(bb.getMinZ() - pz, 0), pz - bb.getMaxZ());
                            int dist = (int) Math.sqrt(ddx * ddx + ddz * ddz);
                            String key = "fossil:" + stem;
                            if (dist <= 10 && !m.containsKey(key)) {
                                m.put(key, 1);
                                changed = true;
                            } else if (!m.containsKey(key)) {
                                best = Math.min(best, dist);
                            }
                        }
                    }
                }
                int zd = best > 96 ? -1 : best;
                Integer last = ZONE_SENT.get(p.getUuid());
                boolean zoneChanged = last == null || (zd < 0) != (last < 0) || (zd >= 0 && Math.abs(zd - last) >= 3);
                if (zoneChanged) ZONE_SENT.put(p.getUuid(), zd);
                if (changed) save();
                if (changed || zoneChanged) send(p);
            } catch (Throwable t) {
                fossilStatus = "FALLO leyendo: " + t;
            }
        }
    }
}
