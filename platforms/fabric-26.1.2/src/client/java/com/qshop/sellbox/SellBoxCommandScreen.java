package com.qshop.sellbox;

import com.qshop.sellbox.client.SellBoxTextures;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Item page only: no owner tab and no sell-mode/interval controls. */
public final class SellBoxCommandScreen extends AbstractContainerScreen<SellBoxCommandMenu> {
    private static final int DARK_TEXT_COLOR = 0xFF555555;

    public SellBoxCommandScreen(SellBoxCommandMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        inventoryLabelY = 74;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                   float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.nextStratum();
        super.extractTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Render after the container contents so the item tooltip cannot be occluded.
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                  float partialTick) {
        graphics.fill(0, 0, width, height, 0x66000000);
        SellBoxTextures.commandBackground(graphics, leftPos, topPos);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Match the item page of the block screen: dark text without a drop shadow.
        graphics.text(font, title, 8, 6, DARK_TEXT_COLOR, false);
        graphics.text(font, Component.translatable("container.inventory"),
                8, inventoryLabelY - 1, DARK_TEXT_COLOR, false);
    }
}
