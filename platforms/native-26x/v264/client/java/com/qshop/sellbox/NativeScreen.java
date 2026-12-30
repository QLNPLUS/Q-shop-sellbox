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

    protected final void tabsChanged() { updateSlotWidgets(); }

    @Override protected void updateSlotWidgets() {
        // In 26.4 slots are interactive widgets. Hiding the draw pass alone would leave
        // focus and hover targets on the settings page, including after a resize.
        if (showingItems()) super.updateSlotWidgets();
        else setSlotWidgets(java.util.List.of());
    }

    protected abstract void drawBackground(GuiGraphicsExtractor graphics);
    protected abstract void drawLabels(GuiGraphicsExtractor graphics);
    protected abstract void drawScreen(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick);

    @Override public void extractBackground(GuiGraphicsExtractor graphics) {
        drawBackground(graphics);
    }

    @Override protected void extractLabels(GuiGraphicsExtractor graphics) {
        drawLabels(graphics);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics) {
        drawScreen(graphics, graphics.mouseX(), graphics.mouseY(), 0F);
    }

    protected final void drawContainer(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics);
    }

    protected static void drawWidget(AbstractWidget widget, GuiGraphicsExtractor graphics,
                                     int mouseX, int mouseY, float partialTick) {
        widget.extractRenderState(graphics);
    }

    protected final void drawItemTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // SlotWidget now emits its own deferred tooltip during container extraction.
    }
}
