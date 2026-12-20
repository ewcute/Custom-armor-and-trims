package dev.armorcustomizer.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;

/** 1.21.11 flavour: immediate-mode GuiGraphics + Screen#render. */
public final class ArmorScreen extends ArmorScreenBase {
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick); // background + all widgets
        LocalPlayer player = this.minecraft.player;
        if (player == null) return;
        int x1 = previewX1(), y1 = previewY1(), x2 = previewX2(), y2 = previewY2();
        int scale = Math.max(20, Math.min((y2 - y1) * 10 / 26, (x2 - x1) * 10 / 14));
        withPreview(() -> InventoryScreen.renderEntityInInventoryFollowsMouse(
                graphics, x1, y1, x2, y2, scale, 0.0625F, mouseX, mouseY, player));
    }
}
