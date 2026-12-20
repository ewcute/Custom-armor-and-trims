package dev.armorcustomizer.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.armorcustomizer.config.ConfigManager;
import dev.armorcustomizer.gui.ArmorScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/**
 * 26.x flavour. UNVERIFIED on 26.3: KeyMappingHelper#registerKeyMapping (renamed from KeyBindingHelper in 26.1)
 * and Minecraft#gui.setScreen (setScreen moved to Gui in 26.2).
 */
public final class ArmorCustomizerClient implements ClientModInitializer {
    private static KeyMapping openKey;

    @Override
    public void onInitializeClient() {
        ConfigManager.load();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("armorcustomizer", "main"));
        openKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.armorcustomizer.open", InputConstants.KEY_K, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.consumeClick()) {
                if (client.gui.screen() == null && client.level != null) client.gui.setScreen(new ArmorScreen());
            }
        });
    }
}
