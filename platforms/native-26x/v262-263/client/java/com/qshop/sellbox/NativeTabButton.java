package com.qshop.sellbox;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.network.chat.Component;

abstract class NativeTabButton extends AbstractButton {
    NativeTabButton(int x, int y, int width, int height, Component title) {
        super(x, y, width, height, title);
    }

    protected abstract void drawContents(GuiGraphicsExtractor graphics);

    @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        drawContents(graphics);
    }
}
