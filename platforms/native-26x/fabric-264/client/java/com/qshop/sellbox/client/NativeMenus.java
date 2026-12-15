package com.qshop.sellbox.client;

import com.qshop.sellbox.*;
import net.minecraft.client.gui.screens.MenuScreens;

final class NativeMenus {
    private NativeMenus() {}
    static void register() {
        var registry = net.minecraft.client.core.registries.BuiltInClientRegistries.MENU_SCREEN;
        net.minecraft.core.Registry.register(registry, SellBoxMod.id("sell_box"),
                (MenuScreens.ScreenConstructor<SellBoxMenu, SellBoxScreen>) SellBoxScreen::new);
        net.minecraft.core.Registry.register(registry, SellBoxMod.id("sell_box_command"),
                (MenuScreens.ScreenConstructor<SellBoxCommandMenu, SellBoxCommandScreen>) SellBoxCommandScreen::new);
    }
}
