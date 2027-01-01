package com.cobbleversemenu.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

/** Sonidos del menu: los de la Pokedex de Cobblemon (cobblemon:item.pokedex.*), con sonido de Minecraft si no existen. */
public final class Sfx {
    private Sfx() {}

    private static void play(String path, float pitch, float vol, SoundEvent fallback) {
        SoundEvent ev = fallback;
        try {
            SoundEvent found = Registries.SOUND_EVENT.getOrEmpty(Identifier.of("cobblemon", path)).orElse(null);
            if (found != null) ev = found;
        } catch (Throwable ignored) {
            // sin Cobblemon: se usa el de reserva
        }
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(ev, pitch, vol));
    }

    public static void open() {
        play("item.pokedex.open", 1f, 0.8f, SoundEvents.BLOCK_ENDER_CHEST_OPEN);
    }

    public static void close() {
        play("item.pokedex.close", 1f, 0.8f, SoundEvents.BLOCK_ENDER_CHEST_CLOSE);
    }

    public static void click() {
        play("item.pokedex.click_short", 1f, 0.9f, SoundEvents.UI_BUTTON_CLICK.value());
    }

    public static void select() {
        play("item.pokedex.click", 1f, 0.8f, SoundEvents.UI_BUTTON_CLICK.value());
    }

    /** Tic suave al girar la cinta de misiones. */
    public static void tick() {
        play("item.pokedex.click_short", 1.7f, 0.35f, SoundEvents.UI_BUTTON_CLICK.value());
    }

    public static void hover() {
        play("item.pokedex.click_short", 1.5f, 0.25f, SoundEvents.UI_BUTTON_CLICK.value());
    }

    public static void message() {
        play("item.pokedex.scan_register_aspect", 1f, 0.9f, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP);
    }
}
