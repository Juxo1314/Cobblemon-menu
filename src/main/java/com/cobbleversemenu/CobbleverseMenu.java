package com.cobbleversemenu;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.world.World;

/**
 * Parte de servidor (tambien corre en un jugador): comandos /sethome y /home.
 * Cada jugador tiene UN solo hogar; /sethome reemplaza el anterior.
 * Se guarda en la carpeta del mundo: cobbleverse_homes.json
 */
public class CobbleverseMenu implements ModInitializer {
    @Override
    public void onInitialize() {
        com.cobbleversemenu.tournament.TournamentServer.init();
        com.cobbleversemenu.captures.CaptureServer.init();
        com.cobbleversemenu.reward.RewardServer.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<ServerCommandSource> d) {
        d.register(CommandManager.literal("sethome").executes(ctx -> {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity p = src.getPlayerOrThrow();
            JsonObject h = new JsonObject();
            h.addProperty("world", p.getServerWorld().getRegistryKey().getValue().toString());
            h.addProperty("x", p.getX());
            h.addProperty("y", p.getY());
            h.addProperty("z", p.getZ());
            h.addProperty("yaw", p.getYaw());
            h.addProperty("pitch", p.getPitch());
            try {
                JsonObject all = load(src.getServer());
                all.add(p.getUuidAsString(), h);   // reemplaza el hogar anterior
                save(src.getServer(), all);
            } catch (Exception e) {
                src.sendError(Text.literal("No se pudo guardar tu hogar: " + e.getMessage()));
                return 0;
            }
            src.sendFeedback(() -> Text.literal("Hogar guardado. Usa /home para volver (el hogar anterior se reemplazó)."), false);
            return 1;
        }));

        d.register(CommandManager.literal("home").executes(ctx -> {
            ServerCommandSource src = ctx.getSource();
            ServerPlayerEntity p = src.getPlayerOrThrow();
            JsonObject all;
            try {
                all = load(src.getServer());
            } catch (Exception e) {
                src.sendError(Text.literal("No se pudo leer tu hogar: " + e.getMessage()));
                return 0;
            }
            if (!all.has(p.getUuidAsString())) {
                src.sendError(Text.literal("No tienes hogar. Usa /sethome donde quieras guardarlo."));
                return 0;
            }
            JsonObject h = all.getAsJsonObject(p.getUuidAsString());
            Identifier id = Identifier.tryParse(h.get("world").getAsString());
            ServerWorld w = id == null ? null : src.getServer().getWorld(RegistryKey.of(RegistryKeys.WORLD, id));
            if (w == null) w = src.getServer().getOverworld();
            p.stopRiding();
            p.teleport(w, h.get("x").getAsDouble(), h.get("y").getAsDouble(), h.get("z").getAsDouble(),
                    h.get("yaw").getAsFloat(), h.get("pitch").getAsFloat());
            src.sendFeedback(() -> Text.literal("Bienvenido a casa."), false);
            return 1;
        }));
    }

    private static Path file(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("cobbleverse_homes.json");
    }

    private static JsonObject load(MinecraftServer server) throws Exception {
        Path f = file(server);
        if (!Files.exists(f)) return new JsonObject();
        try (BufferedReader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        }
    }

    private static void save(MinecraftServer server, JsonObject all) throws Exception {
        try (BufferedWriter w = Files.newBufferedWriter(file(server), StandardCharsets.UTF_8)) {
            new Gson().toJson(all, w);
        }
    }

    @SuppressWarnings("unused")
    private static RegistryKey<World> unused() {
        return World.OVERWORLD;
    }
}
