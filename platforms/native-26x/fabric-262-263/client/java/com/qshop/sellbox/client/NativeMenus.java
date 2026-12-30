package com.qshop.sellbox.client;

import com.qshop.sellbox.*;
import net.minecraft.client.gui.screens.MenuScreens;

final class NativeMenus {
    private NativeMenus() {}
    static void register() {
        MenuScreens.register(SellBoxMod.SELL_BOX_MENU, SellBoxScreen::new);
        MenuScreens.register(SellBoxMod.SELL_BOX_COMMAND_MENU, SellBoxCommandScreen::new);
    }
}
