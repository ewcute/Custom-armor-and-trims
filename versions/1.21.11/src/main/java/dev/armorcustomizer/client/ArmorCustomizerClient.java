package dev.armorcustomizer.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.armorcustomizer.config.ConfigManager;
import dev.armorcustomizer.gui.ArmorScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class ArmorCustomizerClient implements ClientModInitializer {
    private static KeyMapping openKey;

    @Override
    public void onInitializeClient() {
        ConfigManager.load();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("armorcustomizer", "main"));
        openKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.armorcustomizer.open", InputConstants.KEY_K, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.consumeClick()) {
                if (client.screen == null && client.level != null) client.setScreen(new ArmorScreen());
            }
        });
    }
}
