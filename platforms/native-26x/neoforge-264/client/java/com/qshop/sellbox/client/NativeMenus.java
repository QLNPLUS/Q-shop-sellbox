package com.qshop.sellbox.client;

import com.qshop.sellbox.SellBoxMod;
import com.qshop.sellbox.SellBoxMenu;
import com.qshop.sellbox.SellBoxCommandMenu;
import com.qshop.sellbox.SellBoxScreen;
import com.qshop.sellbox.SellBoxCommandScreen;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.registries.RegisterEvent;

public final class NativeMenus {
    private NativeMenus() {}

    public static void registerMenuScreens(RegisterEvent event) {
        event.register(ClientRegistries.MENU_SCREEN, Identifier.fromNamespaceAndPath(SellBoxMod.MODID, "sell_box"),
                () -> (MenuScreens.ScreenConstructor<SellBoxMenu, SellBoxScreen>) SellBoxScreen::new);
        event.register(ClientRegistries.MENU_SCREEN, Identifier.fromNamespaceAndPath(SellBoxMod.MODID, "sell_box_command"),
                () -> (MenuScreens.ScreenConstructor<SellBoxCommandMenu, SellBoxCommandScreen>) SellBoxCommandScreen::new);
    }
}
