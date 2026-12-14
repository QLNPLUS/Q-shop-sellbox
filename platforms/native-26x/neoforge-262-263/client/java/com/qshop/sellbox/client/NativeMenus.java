package com.qshop.sellbox.client;

import com.qshop.sellbox.SellBoxMod;
import com.qshop.sellbox.SellBoxScreen;
import com.qshop.sellbox.SellBoxCommandScreen;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class NativeMenus {
    private NativeMenus() {}
    public static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(SellBoxMod.SELL_BOX_MENU.get(), SellBoxScreen::new);
        event.register(SellBoxMod.SELL_BOX_COMMAND_MENU.get(), SellBoxCommandScreen::new);
    }
}
