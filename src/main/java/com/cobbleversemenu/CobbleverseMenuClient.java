package com.cobbleversemenu;

import com.cobbleversemenu.ui.MenuScreen;
import com.cobbleversemenu.social.MessageLog;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Punto de entrada: registra la tecla K (configurable en Opciones > Controles) y abre el menu. */
public class CobbleverseMenuClient implements ClientModInitializer {
    public static KeyBinding OPEN;

    @Override
    public void onInitializeClient() {
        OPEN = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.cobbleverse_menu.open",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                "key.categories.cobbleverse_menu"));

        com.cobbleversemenu.tournament.TournamentClient.register();
        com.cobbleversemenu.ui.MissionToasts.register();
        com.cobbleversemenu.captures.CaptureClient.register();
        com.cobbleversemenu.reward.RewardClient.register();

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) MessageLog.onGame(message);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN.wasPressed()) {
                if (client.player != null && client.currentScreen == null) {
                    client.setScreen(new MenuScreen());
                    com.cobbleversemenu.ui.Sfx.open();
                }
            }
        });
    }
}
