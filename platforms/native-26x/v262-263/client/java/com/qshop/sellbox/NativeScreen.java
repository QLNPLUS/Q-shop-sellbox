package com.qshop.sellbox;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

abstract class NativeScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    NativeScreen(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
    }


    protected boolean showingItems() { return true; }

    protected final void tabsChanged() {
        // Slots before 26.4 are not widgets; the page draw and input guards suffice.
    }

    protected abstract void drawBackground(GuiGraphicsExtractor graphics);
    protected abstract void drawLabels(GuiGraphicsExtractor graphics);
    protected abstract void drawScreen(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick);

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        drawBackground(graphics);
    }

    @Override protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        drawLabels(graphics);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        drawScreen(graphics, mouseX, mouseY, partialTick);
    }

    protected final void drawContainer(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    protected static void drawWidget(AbstractWidget widget, GuiGraphicsExtractor graphics,
                                     int mouseX, int mouseY, float partialTick) {
        widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Defer item tooltips until the tab layer has been extracted.
    }

    protected final void drawItemTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
    }
}
