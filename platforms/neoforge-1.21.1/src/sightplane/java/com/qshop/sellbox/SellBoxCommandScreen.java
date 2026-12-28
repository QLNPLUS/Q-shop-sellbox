package com.qshop.sellbox;

import com.qshop.sellbox.client.SellBoxTextures;
import com.qshop.sellbox.client.SellBoxSurface;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Item page only: no owner tab and no sell-mode/interval controls. */
public final class SellBoxCommandScreen extends AbstractContainerScreen<SellBoxCommandMenu> {
    private static final int DARK_TEXT_COLOR = 0xFF555555;

    public SellBoxCommandScreen(SellBoxCommandMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 74;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 700);
        super.renderTooltip(graphics, mouseX, mouseY);
        graphics.flush();
        graphics.pose().popPose();
    }

    @Override
    public void removed() {
        SellBoxSurface.closeScreen();
        super.removed();
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        // Render after the container contents so the item tooltip cannot be occluded.
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (!SellBoxSurface.inventory(graphics, menu, leftPos, topPos, imageWidth, imageHeight)) {
            SellBoxTextures.commandBackground(graphics, leftPos, topPos);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (SellBoxSurface.enabled()) {
            SellBoxSurface.text(graphics, title, 8, 4, imageWidth - 16, 12, "heading", false,
                    SellBoxSurface.color("text", 0xFFFFFFFF));
            SellBoxSurface.text(graphics, Component.translatable("container.inventory"),
                    8, inventoryLabelY - 2, imageWidth - 16, 11, "body", false,
                    SellBoxSurface.color("muted", 0xFFBBBBBB));
            return;
        }
        // Match the item page of the block screen: dark text without a drop shadow.
        graphics.drawString(font, title, 8, 6, DARK_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("container.inventory"),
                8, inventoryLabelY - 1, DARK_TEXT_COLOR, false);
    }
}
