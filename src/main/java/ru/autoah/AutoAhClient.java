package ru.autoah;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class AutoAhClient implements ClientModInitializer {
    public static final String MOD_ID = "autoah";
    public static KeyMapping OPEN_KEY;

    @Override
    public void onInitializeClient() {
        AhConfig.load();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "main"));

        OPEN_KEY = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.autoah.open",
                InputConstants.Type.KEYSYM,
                InputConstants.KEY_RSHIFT,
                category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_KEY.consumeClick()) {
                if (client.player != null && client.screen == null) {
                    client.setScreen(new AhScreen());
                }
            }
            AutoSeller.tick(client);
        });

        // сообщения сервера (в т.ч. "у вас купили ...")
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) AutoSeller.onMessage(message.getString());
        });
    }
}
