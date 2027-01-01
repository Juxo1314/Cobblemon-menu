package com.cobbleversemenu.reward;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.io.BufferedReader;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Recompensas de misiones: config/cobbleverse_menu/mission_rewards.json (que da cada mision) y bag_loot.json (contenido de las bolsas).
 * Las misiones recogidas se guardan en el mundo: cobbleverse_reward_claims.json
 */
public final class RewardServer {
    private static final Logger LOG = LoggerFactory.getLogger("cobbleverse_menu");

    private record Reward(int bag, List<ItemStack> items) {}

    private static final Map<String, Reward> REWARDS = new HashMap<>();
    private static final Map<UUID, Set<String>> CLAIMED = new HashMap<>();
    private static MinecraftServer server;

    private RewardServer() {}

    public static void init() {
        RewardNet.registerTypes();
        ModItems.register();
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            reload();
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> send(handler.player));
        ServerPlayNetworking.registerGlobalReceiver(RewardNet.Claim.ID, (payload, ctx) -> {
            ServerPlayerEntity p = ctx.player();
            String key = payload.key();
            p.getServer().execute(() -> claim(p, key));
        });
        CommandRegistrationCallback.EVENT.register((d, access, env) -> {
            d.register(CommandManager.literal("recompensas").requires(src -> src.hasPermissionLevel(2))
                    .then(CommandManager.literal("recargar").executes(ctx -> {
                        reload();
                        ctx.getSource().sendFeedback(() -> Text.literal("Recompensas recargadas (" + REWARDS.size() + " misiones con recompensa)."), true);
                        return 1;
                    }))
                    .then(CommandManager.literal("reiniciar").then(CommandManager.argument("jugador", EntityArgumentType.player()).executes(ctx -> {
                        ServerPlayerEntity p = EntityArgumentType.getPlayer(ctx, "jugador");
                        CLAIMED.remove(p.getUuid());
                        saveClaims();
                        send(p);
                        ctx.getSource().sendFeedback(() -> Text.literal("Recompensas de " + p.getName().getString() + " reiniciadas."), true);
                        return 1;
                    }))));
            d.register(CommandManager.literal("bolsa").requires(src -> src.hasPermissionLevel(2))
                    .then(CommandManager.literal("dar").then(CommandManager.argument("jugador", EntityArgumentType.player())
                            .then(CommandManager.argument("tier", IntegerArgumentType.integer(1, 5)).executes(ctx -> giveBag(ctx, 1))
                                    .then(CommandManager.argument("cantidad", IntegerArgumentType.integer(1, 64)).executes(ctx -> giveBag(ctx,
                                            IntegerArgumentType.getInteger(ctx, "cantidad"))))))));
            d.register(CommandManager.literal("listaritems").requires(src -> src.hasPermissionLevel(2)).executes(ctx -> {
                try {
                    TreeSet<String> ids = new TreeSet<>();
                    for (Identifier id : Registries.ITEM.getIds()) ids.add(id.toString());
                    Path f = dir().resolve("items_ids.txt");
                    Files.writeString(f, String.join("\n", ids) + "\n", StandardCharsets.UTF_8);
                    ctx.getSource().sendFeedback(() -> Text.literal(ids.size() + " ids guardados en " + f), false);
                    return 1;
                } catch (Exception e) {
                    ctx.getSource().sendError(Text.literal("No se pudo guardar: " + e.getMessage()));
                    return 0;
                }
            }));
        });
    }

    private static int giveBag(com.mojang.brigadier.context.CommandContext<net.minecraft.server.command.ServerCommandSource> ctx, int n) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity p = EntityArgumentType.getPlayer(ctx, "jugador");
        int tier = IntegerArgumentType.getInteger(ctx, "tier");
        give(p, new ItemStack(ModItems.BAGS[tier - 1], n));
        ctx.getSource().sendFeedback(() -> Text.literal(n + " bolsa(s) tier " + tier + " para " + p.getName().getString()), true);
        return 1;
    }

    // ---------------- archivos ----------------

    public static Path dir() {
        Path d = FabricLoader.getInstance().getConfigDir().resolve("cobbleverse_menu");
        try {
            Files.createDirectories(d);
        } catch (Exception ignored) {
            // se reportara al escribir
        }
        return d;
    }

    /** Devuelve config/cobbleverse_menu/<name>; si no existe lo crea copiando el archivo por defecto del mod. */
    public static Path ensure(String name) throws Exception {
        Path f = dir().resolve(name);
        if (!Files.exists(f)) {
            try (InputStream in = RewardServer.class.getResourceAsStream("/defaults/" + name)) {
                if (in != null) Files.copy(in, f);
            }
        }
        return f;
    }

    public static void reload() {
        REWARDS.clear();
        try {
            Path f = ensure("mission_rewards.json");
            try (BufferedReader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                for (var e : o.entrySet()) {
                    if (e.getKey().startsWith("_") || !e.getValue().isJsonObject()) continue;
                    JsonObject ro = e.getValue().getAsJsonObject();
                    int bag = ro.has("bolsa") ? Math.max(0, Math.min(5, ro.get("bolsa").getAsInt())) : 0;
                    List<ItemStack> items = new ArrayList<>();
                    if (ro.has("items")) {
                        for (JsonElement el : ro.getAsJsonArray("items")) {
                            JsonObject io = el.getAsJsonObject();
                            String id = io.get("id").getAsString();
                            Identifier ident = Identifier.tryParse(id);
                            if (ident == null || !Registries.ITEM.containsId(ident)) {
                                LOG.warn("Recompensa '{}': el objeto '{}' no existe, se ignora.", e.getKey(), id);
                                continue;
                            }
                            items.add(new ItemStack(Registries.ITEM.get(ident), io.has("cantidad") ? Math.max(1, io.get("cantidad").getAsInt()) : 1));
                        }
                    }
                    if (bag > 0 || !items.isEmpty()) REWARDS.put(e.getKey(), new Reward(bag, items));
                }
            }
        } catch (Exception e) {
            LOG.warn("No se pudo leer mission_rewards.json: {}", e.toString());
        }
        BagLoot.load();
        loadClaims();
        if (server != null) for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) send(p);
    }

    private static Path claimsFile() {
        return server.getSavePath(WorldSavePath.ROOT).resolve("cobbleverse_reward_claims.json");
    }

    private static void loadClaims() {
        CLAIMED.clear();
        if (server == null) return;
        try {
            Path f = claimsFile();
            if (!Files.exists(f)) return;
            try (BufferedReader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                for (var e : o.entrySet()) {
                    Set<String> s = new HashSet<>();
                    for (JsonElement el : e.getValue().getAsJsonArray()) s.add(el.getAsString());
                    CLAIMED.put(UUID.fromString(e.getKey()), s);
                }
            }
        } catch (Exception e) {
            LOG.warn("No se pudieron leer las recompensas recogidas: {}", e.toString());
        }
    }

    private static synchronized void saveClaims() {
        if (server == null) return;
        JsonObject o = new JsonObject();
        for (var e : CLAIMED.entrySet()) {
            JsonArray a = new JsonArray();
            for (String k : e.getValue()) a.add(k);
            o.add(e.getKey().toString(), a);
        }
        try {
            Files.writeString(claimsFile(), o.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            LOG.warn("No se pudieron guardar las recompensas recogidas: {}", e.toString());
        }
    }

    // ---------------- entrega ----------------

    public static void give(ServerPlayerEntity p, ItemStack s) {
        int left = s.getCount();
        int max = Math.max(1, s.getMaxCount());
        while (left > 0) {
            int n = Math.min(left, max);
            p.getInventory().offerOrDrop(new ItemStack(s.getItem(), n));
            left -= n;
        }
    }

    private static void claim(ServerPlayerEntity p, String key) {
        Reward r = REWARDS.get(key);
        if (r == null) {
            p.sendMessage(Text.literal("Esa misión no tiene recompensa.").formatted(Formatting.RED), false);
            return;
        }
        Set<String> done = CLAIMED.computeIfAbsent(p.getUuid(), k -> new HashSet<>());
        if (!done.add(key)) {
            send(p);
            return;
        }
        StringBuilder sb = new StringBuilder();
        if (r.bag() > 0) {
            give(p, new ItemStack(ModItems.BAGS[r.bag() - 1], 1));
            sb.append("Bolsa de recompensas tier ").append(r.bag());
        }
        for (ItemStack s : r.items()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(s.getCount()).append("x ").append(s.getName().getString());
            give(p, s);
        }
        saveClaims();
        send(p);
        p.sendMessage(Text.literal("Recompensa recogida: ").formatted(Formatting.GOLD).append(Text.literal(sb.toString()).formatted(Formatting.YELLOW)), false);
    }

    public static void send(ServerPlayerEntity p) {
        JsonObject o = new JsonObject();
        JsonObject r = new JsonObject();
        for (var e : REWARDS.entrySet()) r.addProperty(e.getKey(), e.getValue().bag());
        o.add("r", r);
        JsonArray c = new JsonArray();
        for (String k : CLAIMED.getOrDefault(p.getUuid(), Set.of())) c.add(k);
        o.add("c", c);
        ServerPlayNetworking.send(p, new RewardNet.State(o.toString()));
    }
}
